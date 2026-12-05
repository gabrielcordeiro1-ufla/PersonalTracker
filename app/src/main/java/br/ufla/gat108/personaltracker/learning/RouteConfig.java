package br.ufla.gat108.personaltracker.learning;

/** Parâmetros do aprendizado de rota recorrente (D-49). */
public final class RouteConfig {
    /** Lado da célula da grade (m). */
    public double cellM = 15.0;
    /** Horizonte da previsão (ms): onde o aparelho estará daqui a este tempo. */
    public long horizonMs = 30_000L;
    /** Tolerância para casar o fix de "agora" com o instante previsto (ms). */
    public long matchTolMs = 1_500L;
    /** Janela para estimar a velocidade da base de comparação (ms). */
    public long velocityWindowMs = 5_500L;
    /** Intervalo sem fixes que reinicia o trecho (ms). */
    public long maxGapMs = 10_000L;
    /** Fixes com acurácia pior que isto são ignorados (m). */
    public double maxAccuracyM = 30.0;
    /** Observações mínimas no contexto; abaixo disso o modelo se abstém. */
    public int minObservations = 2;
    /** Erro máximo para contar como acerto (m). */
    public double hitM = 30.0;

    public RouteConfig copy() {
        RouteConfig c = new RouteConfig();
        c.cellM = cellM;
        c.horizonMs = horizonMs;
        c.matchTolMs = matchTolMs;
        c.velocityWindowMs = velocityWindowMs;
        c.maxGapMs = maxGapMs;
        c.maxAccuracyM = maxAccuracyM;
        c.minObservations = minObservations;
        c.hitM = hitM;
        return c;
    }
}
