package br.ufla.gat108.personaltracker.validation;

import java.util.Arrays;
import java.util.List;
import java.util.Locale;

/**
 * As quatro métricas do ensaio cego, iguais para todos os motores:
 *  1. acurácia entre as decisões tomadas (sem contar as abstenções);
 *  2. taxa de abstenção (a cobertura é 1 menos isto);
 *  3. taxa de saída inválida do motor principal (inválidas por chamada; NaN se não houve chamada);
 *  4. latência da decisão, mediana e p95, em milissegundos.
 * Detalhe da acurácia: recall nos ensaios com salto e falso alarme nos limpos.
 */
public final class EngineScore {
    public final String label;
    public final int trials;
    public final int decided;
    public final int correct;
    public final int abstained;
    public final double invalidRate;
    public final double latencyP50Ms;
    public final double latencyP95Ms;
    public final int jumpTrials;
    public final int jumpAlerted;
    public final int cleanTrials;
    public final int cleanAlerted;
    public final int errors;

    EngineScore(String label, int trials, int decided, int correct, int abstained, double invalidRate,
                long[] latenciesNanos, int jumpTrials, int jumpAlerted, int cleanTrials, int cleanAlerted,
                int errors) {
        this.label = label;
        this.trials = trials;
        this.decided = decided;
        this.correct = correct;
        this.abstained = abstained;
        this.invalidRate = invalidRate;
        long[] sorted = latenciesNanos.clone();
        Arrays.sort(sorted);
        this.latencyP50Ms = percentile(sorted, 0.50) / 1e6;
        this.latencyP95Ms = percentile(sorted, 0.95) / 1e6;
        this.jumpTrials = jumpTrials;
        this.jumpAlerted = jumpAlerted;
        this.cleanTrials = cleanTrials;
        this.cleanAlerted = cleanAlerted;
        this.errors = errors;
    }

    static double percentile(long[] sorted, double p) {
        if (sorted.length == 0) {
            return Double.NaN;
        }
        int idx = (int) Math.ceil(p * sorted.length) - 1;
        return sorted[Math.max(0, Math.min(sorted.length - 1, idx))];
    }

    public double accuracy() {
        return decided == 0 ? Double.NaN : (double) correct / decided;
    }

    public double abstentionRate() {
        return trials == 0 ? Double.NaN : (double) abstained / trials;
    }

    public double jumpRecall() {
        return jumpTrials == 0 ? Double.NaN : (double) jumpAlerted / jumpTrials;
    }

    public double falseAlarmRate() {
        return cleanTrials == 0 ? Double.NaN : (double) cleanAlerted / cleanTrials;
    }

    public static String pct(double v) {
        return Double.isNaN(v) ? "n/a" : String.format(Locale.US, "%.1f%%", 100.0 * v);
    }

    public static String table(List<EngineScore> scores, List<String> descriptions) {
        StringBuilder sb = new StringBuilder();
        sb.append("| Motor | Ensaios | **1. Acurácia** (entre as decididas) | **2. Abstenção** | **3. Saída inválida** | ")
          .append("**4. Latência** mediana / p95 | Recall de salto | Falso alarme (limpos) |\n");
        sb.append("|---|---|---|---|---|---|---|---|\n");
        for (int i = 0; i < scores.size(); i++) {
            EngineScore s = scores.get(i);
            sb.append(String.format(Locale.US, "| %s | %d | %s (%d/%d) | %s (%d/%d) | %s | %.3f / %.3f ms | %s (%d/%d) | %s (%d/%d) |%n",
                    descriptions.get(i), s.trials, pct(s.accuracy()), s.correct, s.decided,
                    pct(s.abstentionRate()), s.abstained, s.trials, pct(s.invalidRate),
                    s.latencyP50Ms, s.latencyP95Ms, pct(s.jumpRecall()), s.jumpAlerted, s.jumpTrials,
                    pct(s.falseAlarmRate()), s.cleanAlerted, s.cleanTrials));
        }
        return sb.toString();
    }
}
