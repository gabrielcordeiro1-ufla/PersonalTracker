package br.ufla.gat108.personaltracker.learning;

/** Parâmetros do aprendizado de lugares. Valores padrão justificados em DECISIONS (D-46). */
public final class LearningConfig {
    /** Raio dentro do qual o aparelho é considerado "parado no mesmo lugar" (m). */
    public double stayRadiusM = 40.0;
    /** Permanência mínima para contar como parada (ms). */
    public long minDwellMs = 120_000L;
    /** Intervalo sem fixes que encerra uma parada em andamento (ms). */
    public long maxGapMs = 60_000L;
    /** Fixes com acurácia pior que isto são ignorados pelo detector (m). */
    public double maxAccuracyM = 30.0;
    /** Raio para dizer que uma parada pertence a um lugar já conhecido (m). */
    public double assignRadiusM = 75.0;
    /** Maior intervalo entre o fim de uma parada e o início da seguinte para valer como transição (ms). */
    public long maxTransitionGapMs = 4L * 60L * 60L * 1000L;
    /** Observações mínimas para o preditor se arriscar; abaixo disso ele se abstém. */
    public int minObservations = 2;
    /** Deslocamento do fuso em relação ao UTC (ms). Padrão: UTC-3, sem horário de verão. */
    public long utcOffsetMs = -3L * 60L * 60L * 1000L;

    public LearningConfig copy() {
        LearningConfig c = new LearningConfig();
        c.stayRadiusM = stayRadiusM;
        c.minDwellMs = minDwellMs;
        c.maxGapMs = maxGapMs;
        c.maxAccuracyM = maxAccuracyM;
        c.assignRadiusM = assignRadiusM;
        c.maxTransitionGapMs = maxTransitionGapMs;
        c.minObservations = minObservations;
        c.utcOffsetMs = utcOffsetMs;
        return c;
    }
}
