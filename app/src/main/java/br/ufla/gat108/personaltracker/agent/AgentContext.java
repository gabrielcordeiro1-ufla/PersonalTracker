package br.ufla.gat108.personaltracker.agent;

import java.util.Locale;

/** O que o agente percebe num ciclo, resumido de uma janela de leituras. Imutável. */
public final class AgentContext {

    public final int windowSize;
    public final double maxNormalizedResidual;     // maior |z| da janela, antes de remover qualquer fix
    public final double normalizedChiSquare;
    public final int removedCount;                 // fixes que o detector removeu
    public final double meanAccuracyMeters;
    public final double meanSpeedMps;
    public final double secondsSinceLastFix;
    public final double detectorThreshold;
    public final int samplingPeriodMs;

    public AgentContext(int windowSize, double maxNormalizedResidual, double normalizedChiSquare, int removedCount,
                        double meanAccuracyMeters, double meanSpeedMps, double secondsSinceLastFix,
                        double detectorThreshold, int samplingPeriodMs) {
        this.windowSize = windowSize;
        this.maxNormalizedResidual = maxNormalizedResidual;
        this.normalizedChiSquare = normalizedChiSquare;
        this.removedCount = removedCount;
        this.meanAccuracyMeters = meanAccuracyMeters;
        this.meanSpeedMps = meanSpeedMps;
        this.secondsSinceLastFix = secondsSinceLastFix;
        this.detectorThreshold = detectorThreshold;
        this.samplingPeriodMs = samplingPeriodMs;
    }

    /** Contexto em JSON, para o prompt de um modelo e para o registro. */
    public String toJson() {
        return String.format(Locale.US,
                "{\"janela\":%d,\"z_max\":%.2f,\"qui2_gl\":%.2f,\"removidos\":%d,\"acuracia_m\":%.1f,"
              + "\"velocidade_ms\":%.2f,\"silencio_s\":%.1f,\"limiar\":%.2f,\"periodo_ms\":%d}",
                windowSize, maxNormalizedResidual, normalizedChiSquare, removedCount, meanAccuracyMeters,
                meanSpeedMps, secondsSinceLastFix, detectorThreshold, samplingPeriodMs);
    }
}
