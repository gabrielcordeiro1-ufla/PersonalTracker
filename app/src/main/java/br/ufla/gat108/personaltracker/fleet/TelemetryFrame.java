package br.ufla.gat108.personaltracker.fleet;

import br.ufla.gat108.personaltracker.domain.Event;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;

/**
 * Quadro de telemetria entre nós: um evento observado. Privacidade por minimização: a posição vai
 * quantizada em milésimos de grau (células de ~110 m), nunca a coordenada exata. Formato de texto
 * compacto (cada byte é energia de rádio):
 *   v1|nó|seq|enviadoEm|TIPO|instanteDoEvento|latE3|lonE3|deslocamentoParaOHub
 * Todos os instantes são no relógio do nó que enviou; deslocamentoParaOHub (hub - nó) os leva ao
 * relógio do hub.
 */
public final class TelemetryFrame {

    public static final String VERSION = "v1";
    private static final Pattern NODE_ID = Pattern.compile("[A-Za-z0-9_-]{1,16}");
    private static final long MAX_OFFSET_MS = 86_400_000L;   // mais de um dia de diferença é absurdo

    public final String nodeId;
    public final long seq;
    public final long sentAtMs;
    public final Event.Type type;
    public final long eventTimeMs;
    public final int latE3;
    public final int lonE3;
    public final long offsetToHubMs;

    public TelemetryFrame(String nodeId, long seq, long sentAtMs, Event.Type type, long eventTimeMs,
                          int latE3, int lonE3, long offsetToHubMs) {
        if (nodeId == null || !NODE_ID.matcher(nodeId).matches()) {
            throw new InvalidFrameException("Identificador de nó inválido: " + nodeId);
        }
        if (seq < 0 || sentAtMs < 0 || eventTimeMs < 0) {
            throw new InvalidFrameException("Sequência e instantes não podem ser negativos.");
        }
        if (type == null) {
            throw new InvalidFrameException("Tipo de evento ausente.");
        }
        if (latE3 < -90_000 || latE3 > 90_000 || lonE3 < -180_000 || lonE3 > 180_000) {
            throw new InvalidFrameException("Célula de posição fora da faixa.");
        }
        if (Math.abs(offsetToHubMs) > MAX_OFFSET_MS) {
            throw new InvalidFrameException("Deslocamento de relógio absurdo: " + offsetToHubMs);
        }
        this.nodeId = nodeId;
        this.seq = seq;
        this.sentAtMs = sentAtMs;
        this.type = type;
        this.eventTimeMs = eventTimeMs;
        this.latE3 = latE3;
        this.lonE3 = lonE3;
        this.offsetToHubMs = offsetToHubMs;
    }

    /** Cria o quadro quantizando a posição em células de milésimo de grau. */
    public static TelemetryFrame of(String nodeId, long seq, long sentAtMs, Event.Type type, long eventTimeMs,
                                    double lat, double lon, long offsetToHubMs) {
        return new TelemetryFrame(nodeId, seq, sentAtMs, type, eventTimeMs,
                (int) Math.round(lat * 1000.0), (int) Math.round(lon * 1000.0), offsetToHubMs);
    }

    /** Instante do evento no relógio do hub. */
    public long correctedTimeMs() {
        return eventTimeMs + offsetToHubMs;
    }

    public String serialize() {
        return VERSION + "|" + nodeId + "|" + seq + "|" + sentAtMs + "|" + type.name() + "|" + eventTimeMs
                + "|" + latE3 + "|" + lonE3 + "|" + offsetToHubMs;
    }

    public static TelemetryFrame parse(String line) {
        if (line == null) {
            throw new InvalidFrameException("Quadro nulo.");
        }
        String[] f = line.split("\\|", -1);
        if (f.length != 9 || !VERSION.equals(f[0])) {
            throw new InvalidFrameException("Quadro com formato ou versão inválidos.");
        }
        try {
            return new TelemetryFrame(f[1], Long.parseLong(f[2]), Long.parseLong(f[3]),
                    Event.Type.valueOf(f[4]), Long.parseLong(f[5]),
                    Integer.parseInt(f[6]), Integer.parseInt(f[7]), Long.parseLong(f[8]));
        } catch (InvalidFrameException e) {
            throw e;
        } catch (IllegalArgumentException e) {   // inclui NumberFormatException e tipo de evento desconhecido
            throw new InvalidFrameException("Campo inválido no quadro: " + e.getMessage());
        }
    }

    /** Vários quadros, um por linha. Linhas em branco são ignoradas. */
    public static List<TelemetryFrame> parseAll(String text) {
        List<TelemetryFrame> frames = new ArrayList<>();
        for (String line : text.split("\n")) {
            if (!line.trim().isEmpty()) {
                frames.add(parse(line.trim()));
            }
        }
        return frames;
    }

    public static String serializeAll(List<TelemetryFrame> frames) {
        StringBuilder sb = new StringBuilder();
        for (TelemetryFrame f : frames) {
            sb.append(f.serialize()).append('\n');
        }
        return sb.toString();
    }
}
