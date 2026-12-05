package br.ufla.gat108.personaltracker.learning;

/**
 * Prevê o próximo lugar a partir do lugar atual e do período do dia, contando transições.
 * Estado: BUCKETS x CAPACITY x CAPACITY contadores (constante, 4 x 16 x 16 = 1024 inteiros).
 *
 * Previsão: usa a linha do período; se tem poucas observações, recua para a soma dos períodos;
 * se ainda assim tem menos que minObservations, se ABSTÉM em vez de chutar.
 */
public final class NextPlacePredictor {
    public static final int BUCKETS = 4;   // 0-6 h, 6-12 h, 12-18 h, 18-24 h
    private static final int CAP = PlaceMemory.CAPACITY;
    private static final int HALVE_AT = 1_000_000;

    private final int[][][] counts = new int[BUCKETS][CAP][CAP];

    /** Resultado de uma previsão. */
    public static final class Prediction {
        public final int place;          // -1 se abstenção
        public final double confidence;  // fração das observações que apontam para "place"
        public final int support;        // observações usadas
        public final boolean abstained;

        Prediction(int place, double confidence, int support, boolean abstained) {
            this.place = place;
            this.confidence = confidence;
            this.support = support;
            this.abstained = abstained;
        }
    }

    public static int bucketOf(long timeMs, long utcOffsetMs) {
        long hour = Math.floorMod(Math.floorDiv(timeMs + utcOffsetMs, 3_600_000L), 24L);
        return (int) (hour / 6L);
    }

    public void observe(int from, int to, int bucket) {
        if (from < 0 || to < 0 || from == to) {
            return;
        }
        counts[bucket][from][to]++;
        if (counts[bucket][from][to] > HALVE_AT) {
            for (int j = 0; j < CAP; j++) {
                counts[bucket][from][j] /= 2;
            }
        }
    }

    public Prediction predict(int from, int bucket, int minObservations) {
        if (from < 0) {
            return new Prediction(-1, 0.0, 0, true);
        }
        int[] row = counts[bucket][from];
        int total = sum(row);
        if (total < minObservations) {
            int[] all = new int[CAP];
            for (int b = 0; b < BUCKETS; b++) {
                for (int j = 0; j < CAP; j++) {
                    all[j] += counts[b][from][j];
                }
            }
            row = all;
            total = sum(row);
        }
        if (total < minObservations || total == 0) {
            return new Prediction(-1, 0.0, total, true);
        }
        int best = 0;
        for (int j = 1; j < CAP; j++) {
            if (row[j] > row[best]) {
                best = j;
            }
        }
        return new Prediction(best, row[best] / (double) total, total, false);
    }

    /** Esquece tudo sobre um lugar (linha e coluna), quando a memória o substitui. */
    public void clearPlace(int place) {
        for (int b = 0; b < BUCKETS; b++) {
            for (int j = 0; j < CAP; j++) {
                counts[b][place][j] = 0;
                counts[b][j][place] = 0;
            }
        }
    }

    public int count(int from, int to) {
        int c = 0;
        for (int b = 0; b < BUCKETS; b++) {
            c += counts[b][from][to];
        }
        return c;
    }

    /** Tamanho fixo do estado, em contadores. Não cresce com os dados. */
    public static int stateSize() {
        return BUCKETS * CAP * CAP;
    }

    private static int sum(int[] row) {
        int s = 0;
        for (int v : row) {
            s += v;
        }
        return s;
    }
}
