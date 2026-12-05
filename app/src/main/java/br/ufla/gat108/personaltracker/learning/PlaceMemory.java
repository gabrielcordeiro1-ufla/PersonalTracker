package br.ufla.gat108.personaltracker.learning;

import br.ufla.gat108.personaltracker.domain.GeoMath;

/**
 * Memória de lugares com capacidade FIXA (CAPACITY vetores de tamanho constante). Cada lugar guarda
 * só estatísticas: centro (média móvel), visitas, tempo total de permanência, dias distintos e a
 * última visita. Nenhum histórico de fixes ou de paradas é retido.
 *
 * Cheia, a memória substitui o lugar menos visitado (empate: o menos recente).
 */
public final class PlaceMemory {
    public static final int CAPACITY = 16;
    private static final int MAX_CENTER_WEIGHT = 50;

    private final double assignRadiusM;
    private final boolean[] used = new boolean[CAPACITY];
    private final double[] lat = new double[CAPACITY];
    private final double[] lon = new double[CAPACITY];
    private final int[] visits = new int[CAPACITY];
    private final long[] dwellMs = new long[CAPACITY];
    private final int[] days = new int[CAPACITY];
    private final long[] lastDay = new long[CAPACITY];
    private final long[] lastVisitMs = new long[CAPACITY];
    private int evicted = -1;

    public PlaceMemory(double assignRadiusM) {
        this.assignRadiusM = assignRadiusM;
    }

    /** Lugar conhecido mais próximo dentro do raio, ou -1. Não altera a memória. */
    public int find(double latitude, double longitude) {
        int best = -1;
        double bestD = assignRadiusM;
        for (int i = 0; i < CAPACITY; i++) {
            if (!used[i]) {
                continue;
            }
            double d = GeoMath.distanceMeters(lat[i], lon[i], latitude, longitude);
            if (d <= bestD) {
                bestD = d;
                best = i;
            }
        }
        return best;
    }

    /** Aprende uma parada: cria ou atualiza um lugar e devolve o índice. */
    public int learn(Stay s, long dayIndex) {
        int i = find(s.latitude, s.longitude);
        if (i < 0) {
            i = freeSlot();
            if (i < 0) {
                i = victim();
                evicted = i;
            }
            used[i] = true;
            lat[i] = s.latitude;
            lon[i] = s.longitude;
            visits[i] = 0;
            dwellMs[i] = 0;
            days[i] = 0;
            lastDay[i] = Long.MIN_VALUE;
        } else {
            double w = 1.0 / Math.min(visits[i] + 1, MAX_CENTER_WEIGHT);
            lat[i] += (s.latitude - lat[i]) * w;
            lon[i] += (s.longitude - lon[i]) * w;
        }
        visits[i]++;
        dwellMs[i] += s.durationMs();
        if (lastDay[i] != dayIndex) {
            days[i]++;
            lastDay[i] = dayIndex;
        }
        lastVisitMs[i] = s.endMs;
        return i;
    }

    /** Índice do lugar substituído na última chamada de learn, ou -1. Lê e zera. */
    public int takeEvicted() {
        int e = evicted;
        evicted = -1;
        return e;
    }

    private int freeSlot() {
        for (int i = 0; i < CAPACITY; i++) {
            if (!used[i]) {
                return i;
            }
        }
        return -1;
    }

    private int victim() {
        int v = 0;
        for (int i = 1; i < CAPACITY; i++) {
            if (visits[i] < visits[v] || (visits[i] == visits[v] && lastVisitMs[i] < lastVisitMs[v])) {
                v = i;
            }
        }
        return v;
    }

    public boolean isUsed(int i) { return used[i]; }

    public int placeCount() {
        int c = 0;
        for (boolean u : used) {
            if (u) {
                c++;
            }
        }
        return c;
    }

    public double latitude(int i) { return lat[i]; }

    public double longitude(int i) { return lon[i]; }

    public int visits(int i) { return visits[i]; }

    public long dwellMs(int i) { return dwellMs[i]; }

    public int days(int i) { return days[i]; }

    /** Recorrente: visto em pelo menos 2 dias distintos. */
    public boolean isRecurrent(int i) { return used[i] && days[i] >= 2; }

    /** Lugar mais visitado, exceto "except"; -1 se não há. */
    public int mostVisitedExcept(int except) {
        int best = -1;
        for (int i = 0; i < CAPACITY; i++) {
            if (used[i] && i != except && (best < 0 || visits[i] > visits[best])) {
                best = i;
            }
        }
        return best;
    }
}
