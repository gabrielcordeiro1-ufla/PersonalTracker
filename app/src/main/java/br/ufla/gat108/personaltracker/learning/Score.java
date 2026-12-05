package br.ufla.gat108.personaltracker.learning;

/** Contadores de uma avaliação de previsão (um dobramento ou o total). */
public final class Score {
    public int stays;
    /** Transições válidas: duas paradas seguidas no mesmo dia, com intervalo curto. */
    public int transitions;
    public int unknownOrigin;       // origem não está na memória (só no modo congelado)
    public int unknownDestination;  // destino não está na memória (só no modo congelado)
    public int predicted;           // o preditor se arriscou
    public int correct;
    public int abstained;
    public int baselineCorrect;     // "vai para o lugar mais visitado", nas mesmas transições com origem conhecida

    /** Transições em que havia origem conhecida: o universo da previsão. */
    public int scored() {
        return transitions - unknownOrigin;
    }

    /** Acerto quando o preditor se arrisca. NaN se nunca previu. */
    public double accuracyWhenPredicting() {
        return predicted == 0 ? Double.NaN : correct / (double) predicted;
    }

    /** Fração das transições com origem conhecida em que o preditor se arriscou. */
    public double coverage() {
        return scored() == 0 ? Double.NaN : predicted / (double) scored();
    }

    /** Acerto contando a abstenção como erro. */
    public double accuracyOverall() {
        return scored() == 0 ? Double.NaN : correct / (double) scored();
    }

    public double baselineAccuracy() {
        return scored() == 0 ? Double.NaN : baselineCorrect / (double) scored();
    }

    public void add(Score o) {
        stays += o.stays;
        transitions += o.transitions;
        unknownOrigin += o.unknownOrigin;
        unknownDestination += o.unknownDestination;
        predicted += o.predicted;
        correct += o.correct;
        abstained += o.abstained;
        baselineCorrect += o.baselineCorrect;
    }
}
