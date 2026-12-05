package br.ufla.gat108.personaltracker.agent;

/** O que o agente decidiu num ciclo. Imutável. */
public final class Decision {
    public final String engine;              // quem produziu a chamada que foi executada
    public final String tool;
    public final String callJson;            // a chamada de ferramenta, em JSON
    public final boolean abstained;
    public final String fallbackReason;      // null se o motor principal foi usado (ou não havia)
    public final String rawOutput;
    public final long latencyNanos;
    public final boolean error;              // true: algo inesperado falhou e nada foi executado

    Decision(String engine, String tool, String callJson, boolean abstained, String fallbackReason,
             String rawOutput, long latencyNanos, boolean error) {
        this.engine = engine;
        this.tool = tool;
        this.callJson = callJson;
        this.abstained = abstained;
        this.fallbackReason = fallbackReason;
        this.rawOutput = rawOutput;
        this.latencyNanos = latencyNanos;
        this.error = error;
    }

    static Decision failed(String reason, long latencyNanos) {
        return new Decision("-", AgentTools.NOOP, "", false, reason, "", latencyNanos, true);
    }

    @Override
    public String toString() {
        return "[" + engine + "] " + callJson + (fallbackReason == null ? "" : "  (recuo: " + fallbackReason + ")");
    }
}
