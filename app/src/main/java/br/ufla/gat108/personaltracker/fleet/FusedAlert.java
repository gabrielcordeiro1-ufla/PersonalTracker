package br.ufla.gat108.personaltracker.fleet;

import br.ufla.gat108.personaltracker.domain.Event;

import java.util.Collections;
import java.util.List;

/** Alerta único resultante da fusão de observações do mesmo evento. Imutável. */
public final class FusedAlert {
    public final Event.Type type;
    public final long timeMs;               // mediana dos instantes observados
    public final List<String> nodes;        // nós distintos que viram o evento, em ordem alfabética
    public final int observations;          // observações brutas fundidas
    public final int latE3;
    public final int lonE3;

    FusedAlert(Event.Type type, long timeMs, List<String> nodes, int observations, int latE3, int lonE3) {
        this.type = type;
        this.timeMs = timeMs;
        this.nodes = Collections.unmodifiableList(nodes);
        this.observations = observations;
        this.latE3 = latE3;
        this.lonE3 = lonE3;
    }

    /** Confirmado por mais de um nó. */
    public boolean confirmed() {
        return nodes.size() >= 2;
    }

    @Override
    public String toString() {
        return type + " t=" + timeMs + " ms, nós " + nodes + (confirmed() ? " (CONFIRMADO)" : " (um só nó)");
    }
}
