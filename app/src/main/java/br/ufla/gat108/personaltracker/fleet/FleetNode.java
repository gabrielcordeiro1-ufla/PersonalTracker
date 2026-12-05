package br.ufla.gat108.personaltracker.fleet;

import br.ufla.gat108.personaltracker.domain.Event;

import java.io.IOException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.LongSupplier;

/**
 * Um nó da frota. O hub escuta; os demais nós iniciam as trocas (assim só o hub precisa ser
 * alcançável, o que serve também a um emulador). Fluxo:
 *  1. syncWith: mede a deriva do relógio em relação ao hub (formato NTP, com os quatro instantes).
 *  2. report: registra um evento local, no relógio do próprio nó.
 *  3. push: manda os eventos ao hub, já com a deriva medida, e recebe os dos outros nós.
 *  4. fuse: junta as observações do mesmo evento, nos instantes já corrigidos, em um alerta só.
 */
public final class FleetNode implements AutoCloseable {

    /** Resultado da sincronização de relógio. */
    public static final class SyncResult {
        public final long offsetMs;     // hub - este nó
        public final long roundTripMs;
        public final int rounds;

        SyncResult(long offsetMs, long roundTripMs, int rounds) {
            this.offsetMs = offsetMs;
            this.roundTripMs = roundTripMs;
            this.rounds = rounds;
        }
    }

    private static final class LocalEvent {
        final long seq;
        final Event.Type type;
        final long timeMs;
        final double lat;
        final double lon;

        LocalEvent(long seq, Event.Type type, long timeMs, double lat, double lon) {
            this.seq = seq;
            this.type = type;
            this.timeMs = timeMs;
            this.lat = lat;
            this.lon = lon;
        }
    }

    private final String nodeId;
    private final LongSupplier clock;
    private final SecureCodec codec;
    private final List<LocalEvent> local = new ArrayList<>();
    private final Map<String, TelemetryFrame> received = new LinkedHashMap<>();
    private long nextSeq;
    private long offsetToHubMs;
    private NodeServer server;

    public FleetNode(String nodeId, LongSupplier clock, SecureCodec codec) {
        this.nodeId = nodeId;
        this.clock = clock;
        this.codec = codec;
    }

    /**
     * Deriva do relógio, no formato NTP. t0 e t3 são do cliente; t1 e t2, do servidor.
     * Positivo: o relógio do servidor está adiantado. O erro máximo é metade do atraso de ida e volta.
     */
    public static long estimateClockOffsetMs(long t0, long t1, long t2, long t3) {
        return ((t1 - t0) + (t2 - t3)) / 2;
    }

    /** Atraso de ida e volta, sem o tempo que o servidor levou para responder. */
    public static long roundTripMs(long t0, long t1, long t2, long t3) {
        return (t3 - t0) - (t2 - t1);
    }

    public String nodeId() {
        return nodeId;
    }

    public synchronized long offsetToHubMs() {
        return offsetToHubMs;
    }

    // ---------------- hub ----------------

    /** Passa a atuar como hub. Devolve a porta. */
    public synchronized int startHub(int port) throws IOException {
        server = new NodeServer(codec, clock, this::onExchange);
        return server.start(port);
    }

    private String onExchange(String plainRequest) {
        List<TelemetryFrame> frames = TelemetryFrame.parseAll(plainRequest);   // quadro inválido: a troca é recusada
        synchronized (this) {
            for (TelemetryFrame f : frames) {
                if (!f.nodeId.equals(nodeId)) {
                    received.put(f.nodeId + "|" + f.seq, f);   // a versão mais nova (com a deriva atualizada) vence
                }
            }
            List<TelemetryFrame> all = ownFrames();
            all.addAll(received.values());
            return TelemetryFrame.serializeAll(all);
        }
    }

    // ---------------- cliente ----------------

    /** Mede a deriva em 'rounds' trocas e fica com a de menor atraso (a mais confiável). */
    public SyncResult syncWith(String host, int port, int rounds) throws Exception {
        if (rounds < 1) {
            throw new IllegalArgumentException("Pelo menos uma rodada.");
        }
        long bestOffset = 0;
        long bestRtt = Long.MAX_VALUE;
        for (int i = 0; i < rounds; i++) {
            NodeClient.Exchange ex = NodeClient.exchange(host, port, "", codec, clock);
            if (ex.roundTripMs() < bestRtt) {
                bestRtt = ex.roundTripMs();
                bestOffset = ex.offsetMs();
            }
        }
        synchronized (this) {
            offsetToHubMs = bestOffset;
        }
        return new SyncResult(bestOffset, bestRtt, rounds);
    }

    /** Envia os eventos locais ao hub (com a deriva medida) e guarda os quadros dos outros nós. */
    public void push(String host, int port) throws Exception {
        String body;
        synchronized (this) {
            body = TelemetryFrame.serializeAll(ownFrames());
        }
        NodeClient.Exchange ex = NodeClient.exchange(host, port, body, codec, clock);
        List<TelemetryFrame> frames = TelemetryFrame.parseAll(ex.remoteFrames);
        synchronized (this) {
            for (TelemetryFrame f : frames) {
                if (!f.nodeId.equals(nodeId)) {
                    received.put(f.nodeId + "|" + f.seq, f);
                }
            }
        }
    }

    // ---------------- eventos e fusão ----------------

    /** Registra um evento local. O instante é o do relógio deste nó. */
    public synchronized void report(Event.Type type, long eventTimeMs, double lat, double lon) {
        local.add(new LocalEvent(nextSeq++, type, eventTimeMs, lat, lon));
    }

    private List<TelemetryFrame> ownFrames() {
        List<TelemetryFrame> frames = new ArrayList<>();
        long now = clock.getAsLong();
        for (LocalEvent e : local) {
            frames.add(TelemetryFrame.of(nodeId, e.seq, now, e.type, e.timeMs, e.lat, e.lon, offsetToHubMs));
        }
        return frames;
    }

    /** Observações conhecidas por este nó: as próprias e as recebidas. */
    public synchronized List<ObservedEvent> observations(boolean correctClocks) {
        List<TelemetryFrame> all = ownFrames();
        all.addAll(received.values());
        List<ObservedEvent> list = new ArrayList<>();
        for (TelemetryFrame f : all) {
            list.add(new ObservedEvent(f.nodeId, f.type, correctClocks ? f.correctedTimeMs() : f.eventTimeMs,
                    f.latE3, f.lonE3));
        }
        return list;
    }

    /**
     * Alertas fundidos. Com correctClocks = true usa o instante no relógio do hub (a deriva medida
     * aplicada); com false, os instantes brutos de cada nó, para mostrar o "antes".
     */
    public List<FusedAlert> fuse(long windowMs, int cellTolerance, boolean correctClocks) {
        return EventFusion.fuse(observations(correctClocks), windowMs, cellTolerance);
    }

    @Override
    public synchronized void close() {
        if (server != null) {
            server.close();
        }
    }
}
