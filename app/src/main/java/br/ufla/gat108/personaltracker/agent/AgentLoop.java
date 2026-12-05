package br.ufla.gat108.personaltracker.agent;

import br.ufla.gat108.personaltracker.contracts.Agent;
import br.ufla.gat108.personaltracker.domain.Fix;
import br.ufla.gat108.personaltracker.domain.Track;
import br.ufla.gat108.personaltracker.profiling.Profiler;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.LongSupplier;

/**
 * O agente: percebe (contexto), decide (motor), valida (OutputValidator), age (ferramentas) e fecha
 * a malha (as ferramentas reconfiguram a camada 1). O código é nosso; o motor principal (um modelo)
 * é opcional e substituível, e pode ser removido em execução.
 *
 * Garantias:
 *  - Nunca propaga exceção: qualquer falha vira Decision com error = true.
 *  - Orçamento de latência: o motor principal tem budgetMillis para responder; se estourar, entrar
 *    em erro ou devolver saída inválida, a decisão sai do RuleEngine (recuo seguro).
 *  - Abstenção: um alerta de erro grosseiro sem corroboração do detector vira abstenção.
 *
 * Limite conhecido: Future.cancel(true) NÃO interrompe uma chamada nativa já em execução. O tempo
 * limite faz o laço seguir adiante, mas a inferência continua consumindo CPU até terminar; enquanto
 * ela dura, o motor é tratado como ocupado e as decisões saem do RuleEngine.
 */
public final class AgentLoop implements Agent {

    /** Fixes da janela que o agente analisa em act(Track). */
    public static final int WINDOW = 30;

    private final RuleEngine fallback = new RuleEngine();
    private final OutputValidator validator = new OutputValidator();
    private final ToolRegistry registry;
    private final AgentState state;
    private final long budgetMillis;
    private final LongSupplier wallClock;
    private final AgentStats stats = new AgentStats();
    private final ExecutorService executor = Executors.newSingleThreadExecutor(r -> {
        Thread t = new Thread(r, "agente-motor");
        t.setDaemon(true);
        return t;
    });
    private final AtomicBoolean engineBusy = new AtomicBoolean(false);
    private volatile InferenceEngine primary;
    private volatile Profiler profiler;

    /** @param primary motor principal (modelo), ou null para operar só com o RuleEngine */
    public AgentLoop(InferenceEngine primary, AgentState state, long budgetMillis, LongSupplier wallClock) {
        if (budgetMillis <= 0) {
            throw new IllegalArgumentException("O orçamento de latência deve ser positivo.");
        }
        this.primary = primary;
        this.state = state;
        this.budgetMillis = budgetMillis;
        this.wallClock = wallClock;
        this.registry = AgentTools.registry(state);
    }

    /** Troca ou REMOVE (null) o motor principal em execução. O sistema continua pelo RuleEngine. */
    public void setPrimary(InferenceEngine engine) {
        this.primary = engine;
    }

    public void setProfiler(Profiler profiler) {
        this.profiler = profiler;
    }

    public AgentStats stats() { return stats; }

    public ToolRegistry registry() { return registry; }

    public AgentState state() { return state; }

    public void close() {
        executor.shutdownNow();
    }

    @Override
    public void act(Track track) {
        try {
            List<Fix> all = track.getFixes();
            List<Fix> window = new ArrayList<>(all.subList(Math.max(0, all.size() - WINDOW), all.size()));
            step(ContextBuilder.build(window, wallClock.getAsLong(), state.getThreshold(), state.getSamplingPeriodMs()));
        } catch (Throwable t) {
            stats.error();
        }
    }

    /** Um ciclo de decisão. Nunca lança. */
    public synchronized Decision step(AgentContext ctx) {
        long t0 = System.nanoTime();
        try {
            stats.decision();
            final InferenceEngine p = primary;
            ToolCall call = null;
            String raw = null;
            String engine = null;
            String reason = null;

            if (p != null) {
                if (engineBusy.get()) {
                    stats.busy();
                    reason = "motor ainda ocupado com a chamada anterior";
                } else {
                    stats.primaryAttempt();
                    Future<String> future = executor.submit(() -> {
                        engineBusy.set(true);
                        try {
                            return p.infer(ctx);
                        } finally {
                            engineBusy.set(false);
                        }
                    });
                    try {
                        raw = future.get(budgetMillis, TimeUnit.MILLISECONDS);
                        call = validator.validate(raw, registry);
                        engine = p.name();
                    } catch (TimeoutException e) {
                        future.cancel(true);
                        stats.timeout();
                        reason = "orçamento de latência estourado (" + budgetMillis + " ms)";
                    } catch (InvalidToolCallException e) {
                        stats.invalid();
                        reason = "saída inválida: " + e.getMessage();
                    } catch (ExecutionException e) {
                        stats.engineError();
                        reason = "erro do motor: " + e.getCause();
                    } catch (InterruptedException e) {
                        Thread.currentThread().interrupt();
                        stats.engineError();
                        reason = "interrompido";
                    }
                }
            }

            if (call == null) {
                if (p != null) {
                    stats.fallback();
                }
                raw = fallback.infer(ctx);
                call = validator.validate(raw, registry);
                engine = fallback.name();
            }

            call = corroborate(call, ctx);
            registry.execute(call);
            boolean abstained = call.name.equals(AgentTools.ABSTAIN);
            stats.executed(call.name, abstained);

            long latency = System.nanoTime() - t0;
            Profiler prof = profiler;
            if (prof != null) {
                prof.record("agente", latency);
            }
            return new Decision(engine, call.name, call.toJson(), abstained, reason, raw, latency, false);
        } catch (Throwable t) {
            stats.error();
            return Decision.failed(String.valueOf(t), System.nanoTime() - t0);
        }
    }

    /** Alerta de erro grosseiro sem o detector ter passado do limiar: abstém-se em vez de alertar. */
    private ToolCall corroborate(ToolCall call, AgentContext ctx) throws InvalidToolCallException {
        if (call.name.equals(AgentTools.ALERT) && "ERRO_GROSSEIRO".equals(call.args().get("tipo"))
                && ctx.maxNormalizedResidual < ctx.detectorThreshold) {
            stats.uncorroborated();
            Map<String, Object> args = new LinkedHashMap<>();
            args.put("motivo", String.format(java.util.Locale.US,
                    "alerta de erro grosseiro sem corroboração do detector (z = %.1f)", ctx.maxNormalizedResidual));
            return registry.validate(AgentTools.ABSTAIN, args);
        }
        return call;
    }
}
