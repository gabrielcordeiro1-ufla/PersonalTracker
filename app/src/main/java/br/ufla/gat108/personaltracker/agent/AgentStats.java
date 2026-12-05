package br.ufla.gat108.personaltracker.agent;

import java.util.Collections;
import java.util.Map;
import java.util.TreeMap;

/** Contadores do agente. Sincronizado: o agente escreve e a tela lê. */
public final class AgentStats {

    private long decisions;
    private long primaryAttempts;
    private long invalidOutputs;
    private long timeouts;
    private long engineErrors;
    private long busy;
    private long fallbacks;
    private long abstentions;
    private long uncorroborated;
    private long errors;
    private final Map<String, Long> byTool = new TreeMap<>();

    synchronized void decision() { decisions++; }
    synchronized void primaryAttempt() { primaryAttempts++; }
    synchronized void invalid() { invalidOutputs++; }
    synchronized void timeout() { timeouts++; }
    synchronized void engineError() { engineErrors++; }
    synchronized void busy() { busy++; }
    synchronized void fallback() { fallbacks++; }
    synchronized void uncorroborated() { uncorroborated++; }
    synchronized void error() { errors++; }

    synchronized void executed(String tool, boolean abstained) {
        Long n = byTool.get(tool);
        byTool.put(tool, n == null ? 1L : n + 1L);
        if (abstained) {
            abstentions++;
        }
    }

    public synchronized Snapshot snapshot() {
        return new Snapshot(decisions, primaryAttempts, invalidOutputs, timeouts, engineErrors, busy, fallbacks,
                abstentions, uncorroborated, errors, new TreeMap<>(byTool));
    }

    /** Foto imutável. */
    public static final class Snapshot {
        public final long decisions;
        public final long primaryAttempts;      // vezes em que o motor principal foi chamado
        public final long invalidOutputs;       // saídas do motor principal que o validador recusou
        public final long timeouts;
        public final long engineErrors;
        public final long busy;                 // motor principal ainda ocupado: nem foi chamado
        public final long fallbacks;            // decisões tomadas pelo RuleEngine por falha do principal
        public final long abstentions;
        public final long uncorroborated;       // alertas trocados por abstenção por falta de corroboração
        public final long errors;
        public final Map<String, Long> byTool;

        Snapshot(long decisions, long primaryAttempts, long invalidOutputs, long timeouts, long engineErrors,
                 long busy, long fallbacks, long abstentions, long uncorroborated, long errors,
                 Map<String, Long> byTool) {
            this.decisions = decisions;
            this.primaryAttempts = primaryAttempts;
            this.invalidOutputs = invalidOutputs;
            this.timeouts = timeouts;
            this.engineErrors = engineErrors;
            this.busy = busy;
            this.fallbacks = fallbacks;
            this.abstentions = abstentions;
            this.uncorroborated = uncorroborated;
            this.errors = errors;
            this.byTool = Collections.unmodifiableMap(byTool);
        }

        /** Saídas inválidas por chamada do motor principal. NaN se ele nunca foi chamado. */
        public double invalidRate() {
            return primaryAttempts == 0 ? Double.NaN : (double) invalidOutputs / primaryAttempts;
        }
    }
}
