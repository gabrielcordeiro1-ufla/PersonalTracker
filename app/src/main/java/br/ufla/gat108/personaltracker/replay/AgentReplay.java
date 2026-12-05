package br.ufla.gat108.personaltracker.replay;

import br.ufla.gat108.personaltracker.agent.AgentContext;
import br.ufla.gat108.personaltracker.agent.AgentLoop;
import br.ufla.gat108.personaltracker.agent.AgentStats;
import br.ufla.gat108.personaltracker.agent.ContextBuilder;
import br.ufla.gat108.personaltracker.agent.Decision;
import br.ufla.gat108.personaltracker.domain.Fix;
import br.ufla.gat108.personaltracker.fault.FaultInjector;
import br.ufla.gat108.personaltracker.fault.FaultSpec;

import java.util.ArrayList;
import java.util.List;

/**
 * Ensaio do agente: injeta falhas num registro (semente fixa), corta em janelas disjuntas e entrega
 * cada janela ao agente, que decide. O limiar e o período que o agente reconfigura valem já para a
 * janela seguinte (malha fechada). Opcionalmente REMOVE o motor principal no meio da execução.
 */
public final class AgentReplay {

    /** Uma janela e o que o agente fez com ela. */
    public static final class Step {
        public final int window;
        public final AgentContext context;
        public final Decision decision;
        public final boolean modelRemovedHere;

        Step(int window, AgentContext context, Decision decision, boolean modelRemovedHere) {
            this.window = window;
            this.context = context;
            this.decision = decision;
            this.modelRemovedHere = modelRemovedHere;
        }
    }

    public static final class Report {
        public final long seed;
        public final List<Step> steps;
        public final List<Integer> injected;       // saltos injetados, índices no registro degradado
        public final AgentStats.Snapshot stats;

        Report(long seed, List<Step> steps, List<Integer> injected, AgentStats.Snapshot stats) {
            this.seed = seed;
            this.steps = steps;
            this.injected = injected;
            this.stats = stats;
        }
    }

    /**
     * @param removeModelAtWindow número (a partir de 1) da janela em que o motor principal é removido;
     *                            0 ou negativo = nunca
     */
    public Report run(List<Fix> recorded, FaultSpec spec, long seed, int windowSize, AgentLoop agent,
                      int removeModelAtWindow) {
        if (windowSize < 4) {
            throw new IllegalArgumentException("A janela precisa de pelo menos 4 fixes.");
        }
        FaultInjector.Result injection = new FaultInjector(seed).inject(recorded, spec);
        List<Fix> degraded = injection.getFixes();
        int windows = degraded.size() / windowSize;

        List<Step> steps = new ArrayList<>();
        for (int w = 1; w <= windows; w++) {
            boolean removed = false;
            if (w == removeModelAtWindow) {
                agent.setPrimary(null);
                removed = true;
            }
            List<Fix> window = new ArrayList<>(degraded.subList((w - 1) * windowSize, w * windowSize));
            long now = window.get(window.size() - 1).getTimestamp() + 1000L;
            AgentContext ctx = ContextBuilder.build(window, now, agent.state().getThreshold(),
                    agent.state().getSamplingPeriodMs());
            steps.add(new Step(w, ctx, agent.step(ctx), removed));
        }
        return new Report(seed, steps, injection.getJumpIndices(), agent.stats().snapshot());
    }
}
