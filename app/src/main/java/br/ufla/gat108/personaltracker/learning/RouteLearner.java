package br.ufla.gat108.personaltracker.learning;

import br.ufla.gat108.personaltracker.domain.Fix;
import br.ufla.gat108.personaltracker.domain.GeoMath;

/**
 * Aprende a rota recorrente do deslocamento e prevê ONDE o aparelho estará daqui a horizonMs.
 *
 * Contexto = célula atual + célula anterior distinta (a direção). A cada fix, a previsão feita
 * horizonMs antes é comparada com a posição real (teste) e SÓ DEPOIS usada para aprender (treino).
 * Memória fixa: uma tabela de 1024 contextos x 3 destinos e um anel de 128 fixes.
 *
 * Bases de comparação: "continua com a velocidade dos últimos ~5 s" e "fica parado".
 * Com freeze() o modelo para de aprender e só é pontuado.
 */
public final class RouteLearner {
    private static final int RING = 128;
    private static final int NONE = RouteTable.NONE;

    private final RouteConfig cfg;
    private final RouteTable table = new RouteTable();
    private RouteScore score = new RouteScore();
    private boolean frozen;

    private boolean hasOrigin;
    private double lat0;
    private double lon0;
    private double dLat;
    private double dLon;

    // anel (um item por fix aceito)
    private final long[] ts = new long[RING];
    private final double[] lat = new double[RING];
    private final double[] lon = new double[RING];
    private final int[] cx = new int[RING];
    private final int[] cy = new int[RING];
    private final int[] px = new int[RING];
    private final int[] py = new int[RING];
    private final boolean[] predicted = new boolean[RING];
    private final double[] predLat = new double[RING];
    private final double[] predLon = new double[RING];
    private final double[] velLat = new double[RING];
    private final double[] velLon = new double[RING];
    private int head;    // próxima posição de escrita
    private int size;
    private int curX = NONE;
    private int curY = NONE;
    private int prevX = NONE;
    private int prevY = NONE;
    private long lastTs = Long.MIN_VALUE;

    public RouteLearner(RouteConfig cfg) {
        this.cfg = cfg.copy();
    }

    public void freeze() {
        frozen = true;
        endSegment();
    }

    public void resetScore() {
        score = new RouteScore();
    }

    public RouteScore score() {
        RouteScore copy = new RouteScore();
        copy.add(score);
        return copy;
    }

    public RouteTable table() {
        return table;
    }

    /** Fim de um arquivo/trecho: esquece o anel (a próxima previsão não atravessa a lacuna). */
    public void endSegment() {
        size = 0;
        head = 0;
        curX = NONE;
        curY = NONE;
        prevX = NONE;
        prevY = NONE;
        lastTs = Long.MIN_VALUE;
    }

    private int cellX(double lon) {
        return (int) Math.floor((lon - lon0) / dLon);
    }

    private int cellY(double lat) {
        return (int) Math.floor((lat - lat0) / dLat);
    }

    private double centerLat(int y) {
        return lat0 + (y + 0.5) * dLat;
    }

    private double centerLon(int x) {
        return lon0 + (x + 0.5) * dLon;
    }

    public void onFix(Fix f) {
        if (f.getAccuracy() > cfg.maxAccuracyM) {
            return;
        }
        long t = f.getTimestamp();
        if (!hasOrigin) {
            hasOrigin = true;
            lat0 = f.getLatitude();
            lon0 = f.getLongitude();
            dLat = cfg.cellM / 110_574.0;
            dLon = cfg.cellM / (111_320.0 * Math.cos(Math.toRadians(lat0)));
        }
        if (size > 0 && t - lastTs > cfg.maxGapMs) {
            endSegment();
        }
        if (size > 0 && t <= lastTs) {
            return;
        }
        int x = cellX(f.getLongitude());
        int y = cellY(f.getLatitude());
        if (curX == NONE) {
            curX = x;
            curY = y;
        } else if (x != curX || y != curY) {
            prevX = curX;
            prevY = curY;
            curX = x;
            curY = y;
        }

        // 1) resolve a previsão feita horizonMs atrás
        int e = findTarget(t - cfg.horizonMs);
        if (e >= 0) {
            resolve(e, f);
        }

        // 2) guarda este fix e faz a previsão para daqui a horizonMs
        int i = head;
        ts[i] = t;
        lat[i] = f.getLatitude();
        lon[i] = f.getLongitude();
        cx[i] = curX;
        cy[i] = curY;
        px[i] = prevX;
        py[i] = prevY;
        RouteTable.Best b = table.best(curX, curY, prevX, prevY);
        if (b != null && b.total >= cfg.minObservations) {
            predicted[i] = true;
            predLat[i] = centerLat(b.y);
            predLon[i] = centerLon(b.x);
        } else {
            predicted[i] = false;
        }
        velocityBaseline(i, t, f);
        head = (head + 1) % RING;
        if (size < RING) {
            size++;
        }
        lastTs = t;
    }

    /** Índice do item do anel cujo instante é o mais próximo de "wanted" (dentro da tolerância), ou -1. */
    private int findTarget(long wanted) {
        int best = -1;
        long bestD = cfg.matchTolMs + 1;
        for (int k = 0; k < size; k++) {
            int idx = ((head - 1 - k) % RING + RING) % RING;
            long d = Math.abs(ts[idx] - wanted);
            if (d < bestD) {
                bestD = d;
                best = idx;
            }
            if (ts[idx] < wanted - cfg.matchTolMs) {
                break;
            }
        }
        return best;
    }

    private void velocityBaseline(int i, long t, Fix f) {
        velLat[i] = Double.NaN;
        velLon[i] = Double.NaN;
        long wanted = t - cfg.velocityWindowMs;
        int idx = -1;
        for (int k = 0; k < size; k++) {
            int j = ((head - 1 - k) % RING + RING) % RING;
            if (ts[j] <= wanted) {
                idx = j;
                break;
            }
        }
        if (idx < 0) {
            return;
        }
        double dt = (t - ts[idx]) / 1000.0;
        double vEast = GeoMath.eastMeters(f.getLatitude(), lon[idx], f.getLongitude()) / dt;
        double vNorth = GeoMath.northMeters(lat[idx], f.getLatitude()) / dt;
        double h = cfg.horizonMs / 1000.0;
        velLat[i] = GeoMath.latitudeFromNorth(f.getLatitude(), vNorth * h);
        velLon[i] = GeoMath.longitudeFromEast(f.getLatitude(), f.getLongitude(), vEast * h);
    }

    private void resolve(int e, Fix now) {
        score.resolved++;
        double stay = GeoMath.distanceMeters(lat[e], lon[e], now.getLatitude(), now.getLongitude());
        if (!predicted[e]) {
            score.abstained++;
        } else if (!Double.isNaN(velLat[e])) {
            score.modelErr.add(GeoMath.distanceMeters(predLat[e], predLon[e], now.getLatitude(), now.getLongitude()));
            score.velocityErr.add(GeoMath.distanceMeters(velLat[e], velLon[e], now.getLatitude(), now.getLongitude()));
            score.stayErr.add(stay);
        }
        // só depois de pontuar, aprende com o desfecho
        if (!frozen) {
            table.observe(cx[e], cy[e], px[e], py[e], cellX(now.getLongitude()), cellY(now.getLatitude()));
        }
    }
}
