package br.ufla.gat108.personaltracker.agent;

import java.util.Locale;

/**
 * Motor determinístico: o piso de comportamento do sistema e a referência de comparação. Quatro
 * saídas: agir (alerta ou reconfigurar), não fazer nada, ou abster-se por evidência insuficiente.
 *
 * Regras, em ordem:
 *  1. janela curta, silêncio do GPS ou acurácia muito ruim  -> abstenção
 *  2. qui² alto E várias remoções (ruído acima do declarado) -> sobe o limiar do detector (ou abstém, se já no máximo)
 *  3. fix removido: com z >= 1,3 x limiar -> alerta de erro grosseiro; senão -> abstenção (evidência fraca)
 *  4. acurácia média ruim                                    -> alerta de acurácia degradada
 *  5. nada a fazer
 */
public final class RuleEngine implements InferenceEngine {

    static final int MIN_WINDOW = 10;
    static final double MAX_SILENCE_SECONDS = 10.0;
    static final double MAX_ACCURACY_METERS = 50.0;
    static final double NOISE_CHI = 2.0;
    static final double CORROBORATION_FACTOR = 1.3;
    static final double ACCURACY_ALERT_METERS = 25.0;
    static final double THRESHOLD_STEP = 0.5;

    @Override
    public String name() {
        return "regras";
    }

    @Override
    public String infer(AgentContext c) {
        if (c.windowSize < MIN_WINDOW || c.secondsSinceLastFix > MAX_SILENCE_SECONDS
                || c.meanAccuracyMeters > MAX_ACCURACY_METERS) {
            return abstain(String.format(Locale.US, "dados insuficientes: janela %d, silêncio %.0f s, acurácia %.0f m",
                    c.windowSize, Math.min(c.secondsSinceLastFix, 9999.0), c.meanAccuracyMeters));
        }
        if (c.normalizedChiSquare > NOISE_CHI && c.removedCount >= 2) {
            if (c.detectorThreshold + THRESHOLD_STEP <= AgentTools.MAX_THRESHOLD) {
                return "{\"tool\":\"" + AgentTools.THRESHOLD + "\",\"args\":{\"valor\":"
                        + MiniJson.number(c.detectorThreshold + THRESHOLD_STEP) + "}}";
            }
            return abstain(String.format(Locale.US, "ruído acima do declarado (qui2/gl %.1f) e limiar já no máximo",
                    c.normalizedChiSquare));
        }
        if (c.removedCount >= 1) {
            if (c.maxNormalizedResidual >= c.detectorThreshold * CORROBORATION_FACTOR) {
                return "{\"tool\":\"" + AgentTools.ALERT + "\",\"args\":{\"tipo\":\"ERRO_GROSSEIRO\",\"motivo\":"
                        + MiniJson.quote(String.format(Locale.US, "z = %.1f, %d fix removido(s)",
                        c.maxNormalizedResidual, c.removedCount)) + "}}";
            }
            return abstain(String.format(Locale.US, "erro grosseiro possível, evidência fraca: z = %.1f",
                    c.maxNormalizedResidual));
        }
        if (c.meanAccuracyMeters > ACCURACY_ALERT_METERS) {
            return "{\"tool\":\"" + AgentTools.ALERT + "\",\"args\":{\"tipo\":\"ACURACIA_DEGRADADA\",\"motivo\":"
                    + MiniJson.quote(String.format(Locale.US, "acurácia média de %.0f m", c.meanAccuracyMeters)) + "}}";
        }
        return "{\"tool\":\"" + AgentTools.NOOP + "\",\"args\":{}}";
    }

    private static String abstain(String reason) {
        return "{\"tool\":\"" + AgentTools.ABSTAIN + "\",\"args\":{\"motivo\":" + MiniJson.quote(reason) + "}}";
    }
}
