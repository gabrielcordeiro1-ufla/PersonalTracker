package br.ufla.gat108.personaltracker.validation;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.CountDownLatch;

/**
 * Experimento de Amdahl: mede o tempo de uma carga de trabalho de n itens independentes com 1, 2, 4...
 * fios, repetindo cada configuração várias vezes, e estima a fração paralelizável.
 *
 * Speedup por repetição: S = mediaT1 / Tp (a média das repetições com 1 fio é a referência).
 * Fração serial estimada por Karp-Flatt, por configuração: e = (1/S - 1/p) / (1 - 1/p).
 * Fração paralelizável: f = 1 - e. Se p passa o número de núcleos, o ganho satura e e sobe: isto é
 * medida, não erro. Os tempos incluem a parte serial real (montar as tarefas e juntar o resultado).
 */
public final class AmdahlExperiment {

    /** Item de trabalho independente. */
    public interface Workload {
        int size();

        void process(int index);

        /** Parte serial depois de todos terminarem (juntar resultados). */
        void merge();
    }

    public static final class Config {
        public final int threads;
        public final double[] seconds;
        public final double meanSeconds;
        public final double stdSeconds;
        public double meanSpeedup;
        public double stdSpeedup;
        public double karpFlattSerial = Double.NaN;      // e, para p > 1
        public double parallelFraction = Double.NaN;     // f = 1 - e
        public double parallelFractionStd = Double.NaN;  // desvio de f entre as repetições
        public double amdahlPredictedAt;                 // speedup previsto por Amdahl com a f estimada

        Config(int threads, double[] seconds) {
            this.threads = threads;
            this.seconds = seconds;
            this.meanSeconds = mean(seconds);
            this.stdSeconds = std(seconds);
        }
    }

    public static final class Result {
        public final int cores;
        public final int repetitions;
        public final int items;
        public final List<Config> configs;

        Result(int cores, int repetitions, int items, List<Config> configs) {
            this.cores = cores;
            this.repetitions = repetitions;
            this.items = items;
            this.configs = configs;
        }

        /** Configuração usada como estimativa: a de maior p que não passa dos núcleos (mínimo p = 2). */
        public Config estimate() {
            Config best = null;
            for (Config c : configs) {
                if (c.threads > 1 && (c.threads <= cores || best == null)) {
                    best = c;
                }
            }
            return best;
        }

        /** Gráfico SVG: speedup medido com barra de dispersão (desvio), ideal e curva de Amdahl da estimativa. */
        public String svg() {
            int w = 640, h = 400, ml = 60, mr = 20, mt = 40, mb = 50;
            int maxP = configs.get(configs.size() - 1).threads;
            double maxY = maxP;
            StringBuilder sb = new StringBuilder();
            sb.append(String.format(Locale.US, "<svg xmlns=\"http://www.w3.org/2000/svg\" viewBox=\"0 0 %d %d\" font-family=\"sans-serif\" font-size=\"12\">%n", w, h));
            sb.append(String.format(Locale.US, "<rect width=\"%d\" height=\"%d\" fill=\"white\"/>%n", w, h));
            sb.append(String.format(Locale.US, "<text x=\"%d\" y=\"22\" font-size=\"14\" font-weight=\"bold\">Speedup do ciclo do agente (média e desvio de %d repetições)</text>%n", ml, repetitions));
            sb.append(String.format(Locale.US, "<line x1=\"%d\" y1=\"%d\" x2=\"%d\" y2=\"%d\" stroke=\"#333\"/>%n", ml, mt, ml, h - mb));
            sb.append(String.format(Locale.US, "<line x1=\"%d\" y1=\"%d\" x2=\"%d\" y2=\"%d\" stroke=\"#333\"/>%n", ml, h - mb, w - mr, h - mb));
            for (int p = 1; p <= maxP; p++) {
                double x = ml + (w - ml - mr) * (p - 1.0) / Math.max(1, maxP - 1);
                sb.append(String.format(Locale.US, "<text x=\"%.1f\" y=\"%d\" text-anchor=\"middle\">%d</text>%n", x, h - mb + 18, p));
            }
            for (int v = 1; v <= maxP; v++) {
                double y = (h - mb) - (h - mb - mt) * (v - 1.0) / Math.max(1.0, maxY - 1.0);
                sb.append(String.format(Locale.US, "<line x1=\"%d\" y1=\"%.1f\" x2=\"%d\" y2=\"%.1f\" stroke=\"#ddd\"/>%n", ml, y, w - mr, y));
                sb.append(String.format(Locale.US, "<text x=\"%d\" y=\"%.1f\" text-anchor=\"end\">%d</text>%n", ml - 6, y + 4, v));
            }
            sb.append(String.format(Locale.US, "<text x=\"%d\" y=\"%d\" text-anchor=\"middle\">fios (p)   |   núcleos visíveis: %d</text>%n", (ml + w - mr) / 2, h - 10, cores));
            Config est = estimate();
            StringBuilder ideal = new StringBuilder();
            StringBuilder amd = new StringBuilder();
            StringBuilder meas = new StringBuilder();
            for (int p = 1; p <= maxP; p++) {
                double x = ml + (w - ml - mr) * (p - 1.0) / Math.max(1, maxP - 1);
                ideal.append(String.format(Locale.US, "%.1f,%.1f ", x, y(p, h, mb, mt, maxY)));
                if (est != null) {
                    double f = est.parallelFraction;
                    amd.append(String.format(Locale.US, "%.1f,%.1f ", x, y(1.0 / ((1 - f) + f / p), h, mb, mt, maxY)));
                }
            }
            sb.append("<polyline fill=\"none\" stroke=\"#999\" stroke-dasharray=\"5,4\" points=\"").append(ideal).append("\"/>\n");
            if (est != null) {
                sb.append("<polyline fill=\"none\" stroke=\"#d9822b\" points=\"").append(amd).append("\"/>\n");
            }
            for (Config c : configs) {
                double x = ml + (w - ml - mr) * (c.threads - 1.0) / Math.max(1, maxP - 1);
                double yc = y(c.meanSpeedup, h, mb, mt, maxY);
                double lo = y(c.meanSpeedup - c.stdSpeedup, h, mb, mt, maxY);
                double hi = y(c.meanSpeedup + c.stdSpeedup, h, mb, mt, maxY);
                sb.append(String.format(Locale.US, "<line x1=\"%.1f\" y1=\"%.1f\" x2=\"%.1f\" y2=\"%.1f\" stroke=\"#1f5fa8\" stroke-width=\"2\"/>%n", x, lo, x, hi));
                sb.append(String.format(Locale.US, "<circle cx=\"%.1f\" cy=\"%.1f\" r=\"4\" fill=\"#1f5fa8\"/>%n", x, yc));
                meas.append(String.format(Locale.US, "%.1f,%.1f ", x, yc));
            }
            sb.append("<polyline fill=\"none\" stroke=\"#1f5fa8\" points=\"").append(meas).append("\"/>\n");
            sb.append(String.format(Locale.US, "<text x=\"%d\" y=\"%d\" fill=\"#1f5fa8\">medido (barra = 1 desvio)</text>%n", ml + 10, mt + 14));
            sb.append(String.format(Locale.US, "<text x=\"%d\" y=\"%d\" fill=\"#999\">ideal (S = p)</text>%n", ml + 10, mt + 30));
            if (est != null) {
                sb.append(String.format(Locale.US, "<text x=\"%d\" y=\"%d\" fill=\"#d9822b\">Amdahl com f = %.2f (estimada em p = %d)</text>%n", ml + 10, mt + 46, est.parallelFraction, est.threads));
            }
            sb.append("</svg>\n");
            return sb.toString();
        }

        private static double y(double v, int h, int mb, int mt, double maxY) {
            return (h - mb) - (h - mb - mt) * (v - 1.0) / Math.max(1.0, maxY - 1.0);
        }

        public String markdown() {
            StringBuilder sb = new StringBuilder();
            sb.append(String.format(Locale.US, "Núcleos visíveis à JVM: %d. Itens por execução: %d. Repetições por configuração: %d.%n%n",
                    cores, items, repetitions));
            sb.append("| Fios (p) | Tempo médio (s) | Desvio (s) | Speedup médio | Desvio do speedup | Fração serial e (Karp-Flatt) | **Fração paralelizável f** | Speedup de Amdahl com esse f |\n");
            sb.append("|---|---|---|---|---|---|---|---|\n");
            for (Config c : configs) {
                sb.append(String.format(Locale.US, "| %d | %.4f | %.4f | %.2f | %.2f | %s | %s | %s |%n",
                        c.threads, c.meanSeconds, c.stdSeconds, c.meanSpeedup, c.stdSpeedup,
                        Double.isNaN(c.karpFlattSerial) ? "-" : String.format(Locale.US, "%.3f", c.karpFlattSerial),
                        Double.isNaN(c.parallelFraction) ? "-" : String.format(Locale.US, "%.3f", c.parallelFraction),
                        Double.isNaN(c.parallelFraction) ? "-" : String.format(Locale.US, "%.2f", c.amdahlPredictedAt)));
            }
            Config est = estimate();
            if (est != null) {
                sb.append(String.format(Locale.US, "%n**Fração paralelizável estimada: f = %.3f ± %.3f** (p = %d, o maior p que não passa dos %d núcleos; média e desvio das %d repetições). Fração serial e = %.3f.%n",
                        est.parallelFraction, est.parallelFractionStd, est.threads, cores, repetitions, est.karpFlattSerial));
            }
            sb.append("\nTempos de cada repetição (s):\n\n");
            for (Config c : configs) {
                sb.append(String.format(Locale.US, "- p = %d: ", c.threads));
                for (int i = 0; i < c.seconds.length; i++) {
                    sb.append(String.format(Locale.US, "%s%.4f", i == 0 ? "" : "; ", c.seconds[i]));
                }
                sb.append('\n');
            }
            return sb.toString();
        }
    }

    private final int repetitions;

    public AmdahlExperiment(int repetitions) {
        if (repetitions < 2) {
            throw new IllegalArgumentException("Repetições: pelo menos 2 para ter dispersão.");
        }
        this.repetitions = repetitions;
    }

    public Result run(Workload work, int[] threadCounts, int cores) {
        // aquecimento: deixa o JIT compilar antes de medir
        runOnce(work, threadCounts[0]);
        runOnce(work, threadCounts[threadCounts.length - 1]);

        List<double[]> all = new ArrayList<>();
        for (int p : threadCounts) {
            double[] s = new double[repetitions];
            for (int r = 0; r < repetitions; r++) {
                s[r] = runOnce(work, p);
            }
            all.add(s);
        }
        double base = mean(all.get(0));    // threadCounts[0] deve ser 1
        List<Config> configs = new ArrayList<>();
        for (int i = 0; i < threadCounts.length; i++) {
            Config c = new Config(threadCounts[i], all.get(i));
            double[] sp = new double[repetitions];
            double[] fr = new double[repetitions];
            for (int r = 0; r < repetitions; r++) {
                sp[r] = base / c.seconds[r];
                if (c.threads > 1) {
                    fr[r] = 1.0 - karpFlatt(sp[r], c.threads);
                }
            }
            c.meanSpeedup = mean(sp);
            c.stdSpeedup = std(sp);
            if (c.threads > 1) {
                double p = c.threads;
                c.karpFlattSerial = karpFlatt(c.meanSpeedup, c.threads);
                c.parallelFraction = 1.0 - c.karpFlattSerial;
                c.amdahlPredictedAt = 1.0 / ((1.0 - c.parallelFraction) + c.parallelFraction / p);
                c.parallelFractionStd = std(fr);
            }
            configs.add(c);
        }
        return new Result(cores, repetitions, work.size(), configs);
    }

    /** Fração serial de Karp-Flatt a partir do speedup medido com p fios (p > 1). */
    public static double karpFlatt(double speedup, int p) {
        return (1.0 / speedup - 1.0 / p) / (1.0 - 1.0 / p);
    }

    /** Uma execução completa com p fios; devolve segundos. Particiona em blocos contíguos. */
    static double runOnce(Workload work, int p) {
        final int n = work.size();
        long t0 = System.nanoTime();
        if (p <= 1) {
            for (int i = 0; i < n; i++) {
                work.process(i);
            }
        } else {
            CountDownLatch done = new CountDownLatch(p);
            for (int k = 0; k < p; k++) {
                final int from = (int) ((long) n * k / p);
                final int to = (int) ((long) n * (k + 1) / p);
                Thread t = new Thread(() -> {
                    try {
                        for (int i = from; i < to; i++) {
                            work.process(i);
                        }
                    } finally {
                        done.countDown();
                    }
                }, "amdahl-" + k);
                t.setDaemon(true);
                t.start();
            }
            try {
                done.await();
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        }
        work.merge();
        return (System.nanoTime() - t0) / 1e9;
    }

    static double mean(double[] v) {
        double s = 0;
        for (double x : v) {
            s += x;
        }
        return s / v.length;
    }

    static double std(double[] v) {
        if (v.length < 2) {
            return 0;
        }
        double m = mean(v);
        double s = 0;
        for (double x : v) {
            s += (x - m) * (x - m);
        }
        return Math.sqrt(s / (v.length - 1));
    }
}
