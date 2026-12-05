package br.ufla.gat108.personaltracker.learning;

import br.ufla.gat108.personaltracker.domain.Fix;
import br.ufla.gat108.personaltracker.domain.GeoMath;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/** Rotina sintética para os testes: lugares fixos em metros, paradas e caminhadas com ruído, semente fixa. */
final class SyntheticRoutine {
    static final double LAT0 = -21.0;
    static final double LON0 = -44.0;
    static final long OFFSET_MS = -3L * 3_600_000L;
    static final long BASE_DAY = 20_400L;
    /** 0 casa, 1 trabalho, 2 mercado, 3 academia (leste, norte em metros). */
    static final double[][] PLACES = {{0, 0}, {800, 0}, {400, 600}, {-500, 300}, {1500, 900}};

    private final Random rnd;

    SyntheticRoutine(long seed) {
        this.rnd = new Random(seed);
    }

    static long dayStartMs(long dayIndex, int hour) {
        return dayIndex * 86_400_000L - OFFSET_MS + hour * 3_600_000L;
    }

    private Fix fix(long ts, double east, double north, double noise, float acc) {
        double e = east + rnd.nextGaussian() * noise;
        double n = north + rnd.nextGaussian() * noise;
        return new Fix(ts, GeoMath.latitudeFromNorth(LAT0, n), GeoMath.longitudeFromEast(LAT0, LON0, e),
                0.5f, acc, 0.114f, 0f);
    }

    /** Um dia: para cada item da rota, fica "dwellMin" minutos no lugar e caminha até o próximo. */
    List<Fix> day(long dayIndex, int startHour, int[] route, int[] dwellMin) {
        List<Fix> fixes = new ArrayList<>();
        long ts = dayStartMs(dayIndex, startHour);
        for (int k = 0; k < route.length; k++) {
            double[] p = PLACES[route[k]];
            int steps = dwellMin[k] * 30;   // 1 fix a cada 2 s
            for (int i = 0; i < steps; i++) {
                fixes.add(fix(ts, p[0], p[1], 4.0, 8f));
                ts += 2000L;
            }
            if (k + 1 < route.length) {
                double[] q = PLACES[route[k + 1]];
                double dist = Math.hypot(q[0] - p[0], q[1] - p[1]);
                int walkSteps = (int) Math.ceil(dist / 1.4 / 2.0);
                for (int i = 1; i <= walkSteps; i++) {
                    double f = i / (double) walkSteps;
                    fixes.add(fix(ts, p[0] + (q[0] - p[0]) * f, p[1] + (q[1] - p[1]) * f, 3.0, 8f));
                    ts += 2000L;
                }
            }
        }
        return fixes;
    }

    /** Rotina padrão: casa -> trabalho -> mercado -> casa. */
    List<Fix> typicalDay(long dayIndex) {
        return day(dayIndex, 8, new int[]{0, 1, 2, 0}, new int[]{10, 20, 8, 10});
    }

    /** Parada isolada num ponto, para testar o detector. */
    List<Fix> stationary(double east, double north, long startMs, int seconds) {
        List<Fix> fixes = new ArrayList<>();
        for (int s = 0; s <= seconds; s += 2) {
            fixes.add(fix(startMs + s * 1000L, east, north, 4.0, 8f));
        }
        return fixes;
    }

    /** Caminhada contínua (1,4 m/s, 1 fix a cada 2 s) pelos pontos dados, deslocada de (offE, offN). */
    List<Fix> path(double[][] waypoints, long startMs, double offE, double offN) {
        List<Fix> fixes = new ArrayList<>();
        long ts = startMs;
        double e = waypoints[0][0];
        double n = waypoints[0][1];
        fixes.add(fix(ts, e + offE, n + offN, 3.0, 8f));
        for (int k = 1; k < waypoints.length; k++) {
            double dist = Math.hypot(waypoints[k][0] - e, waypoints[k][1] - n);
            int steps = (int) Math.ceil(dist / 1.4 / 2.0);
            double e0 = e;
            double n0 = n;
            for (int i = 1; i <= steps; i++) {
                double f = i / (double) steps;
                ts += 2000L;
                fixes.add(fix(ts, e0 + (waypoints[k][0] - e0) * f + offE, n0 + (waypoints[k][1] - n0) * f + offN, 3.0, 8f));
            }
            e = waypoints[k][0];
            n = waypoints[k][1];
        }
        return fixes;
    }

    /** Percurso em escada: cinco trechos de 150 m com quatro curvas de 90 graus. */
    static final double[][] STAIRS = {{0, 0}, {150, 0}, {150, 150}, {300, 150}, {300, 300}, {450, 300}};
}
