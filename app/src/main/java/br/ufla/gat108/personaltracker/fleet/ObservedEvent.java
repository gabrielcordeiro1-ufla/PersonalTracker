package br.ufla.gat108.personaltracker.fleet;

import br.ufla.gat108.personaltracker.domain.Event;

/** Um evento observado por um nó, com o instante no relógio de referência (o do hub). Imutável. */
public final class ObservedEvent {
    public final String nodeId;
    public final Event.Type type;
    public final long timeMs;
    public final int latE3;
    public final int lonE3;

    public ObservedEvent(String nodeId, Event.Type type, long timeMs, int latE3, int lonE3) {
        this.nodeId = nodeId;
        this.type = type;
        this.timeMs = timeMs;
        this.latE3 = latE3;
        this.lonE3 = lonE3;
    }
}
