package br.ufla.gat108.personaltracker.validation;

import br.ufla.gat108.personaltracker.agent.AgentContext;

/** Um ensaio: o contexto que o motor vê e a verdade que só o avaliador vê. */
public final class BlindTrial {
    public final int id;
    public final AgentContext context;
    final Truth truth;
    public final String origin;   // de que janela e falha veio (só para auditoria)

    BlindTrial(int id, AgentContext context, Truth truth, String origin) {
        this.id = id;
        this.context = context;
        this.truth = truth;
        this.origin = origin;
    }

    public Truth truth() {
        return truth;
    }
}
