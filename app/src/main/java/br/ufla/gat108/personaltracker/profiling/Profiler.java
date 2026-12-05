package br.ufla.gat108.personaltracker.profiling;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Instrumentação das tarefas: registra o tempo de execução de cada tarefa (Ci) e devolve média,
 * desvio-padrão, mínimo, máximo e percentis.
 *
 * Memória constante: guarda só as últimas WINDOW amostras de cada tarefa. Contagem, média, desvio,
 * mínimo e máximo valem para TODAS as amostras (média e variância incrementais, método de Welford);
 * os percentis valem para a janela das últimas amostras.
 */
public final class Profiler {

    public static final int WINDOW = 2048;

    private final ConcurrentHashMap<String, Series> series = new ConcurrentHashMap<>();

    /** Registra uma execução da tarefa, em nanossegundos. */
    public void record(String task, long nanos) {
        if (task == null || task.isEmpty() || nanos < 0) {
            throw new IllegalArgumentException("Tarefa vazia ou tempo negativo.");
        }
        series.computeIfAbsent(task, k -> new Series()).add(nanos);
    }

    /** Estatísticas da tarefa, ou null se nada foi registrado. */
    public Stats stats(String task) {
        Series s = series.get(task);
        return s == null ? null : s.snapshot(task);
    }

    /** Nomes das tarefas com amostras, em ordem alfabética. */
    public List<String> tasks() {
        List<String> names = new ArrayList<>(series.keySet());
        Collections.sort(names);
        return names;
    }

    public void reset() {
        series.clear();
    }

    /** Foto imutável das estatísticas de uma tarefa. Tempos em nanossegundos. */
    public static final class Stats {
        public final String task;
        public final long count;
        public final double meanNanos;
        public final double stdNanos;
        public final long minNanos;
        public final long p50Nanos;
        public final long p95Nanos;
        public final long p99Nanos;
        public final long maxNanos;
        public final int windowCount;

        Stats(String task, long count, double meanNanos, double stdNanos, long minNanos,
              long p50Nanos, long p95Nanos, long p99Nanos, long maxNanos, int windowCount) {
            this.task = task;
            this.count = count;
            this.meanNanos = meanNanos;
            this.stdNanos = stdNanos;
            this.minNanos = minNanos;
            this.p50Nanos = p50Nanos;
            this.p95Nanos = p95Nanos;
            this.p99Nanos = p99Nanos;
            this.maxNanos = maxNanos;
            this.windowCount = windowCount;
        }
    }

    private static final class Series {
        private long count;
        private double mean;
        private double m2;
        private long min = Long.MAX_VALUE;
        private long max = Long.MIN_VALUE;
        private final long[] ring = new long[WINDOW];
        private int next;
        private int filled;

        synchronized void add(long nanos) {
            count++;
            double delta = nanos - mean;
            mean += delta / count;
            m2 += delta * (nanos - mean);
            min = Math.min(min, nanos);
            max = Math.max(max, nanos);
            ring[next] = nanos;
            next = (next + 1) % WINDOW;
            if (filled < WINDOW) {
                filled++;
            }
        }

        synchronized Stats snapshot(String task) {
            long[] sorted = Arrays.copyOf(ring, filled);
            Arrays.sort(sorted);
            double std = count > 1 ? Math.sqrt(m2 / (count - 1)) : 0.0;
            return new Stats(task, count, mean, std, min,
                    percentile(sorted, 50), percentile(sorted, 95), percentile(sorted, 99), max, filled);
        }

        /** Posto mais próximo. */
        private static long percentile(long[] sorted, int p) {
            int index = (int) Math.ceil(p / 100.0 * sorted.length) - 1;
            return sorted[Math.max(0, Math.min(index, sorted.length - 1))];
        }
    }
}
