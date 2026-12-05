package br.ufla.gat108.personaltracker.learning;

import java.util.Locale;

/** Textos do aprendizado (tela e evidência). Lugares aparecem como L1, L2… sem coordenadas. */
public final class LearningReport {
    private LearningReport() {
    }

    public static String places(PlaceLearner l) {
        PlaceMemory m = l.memory();
        StringBuilder sb = new StringBuilder();
        sb.append("| lugar | visitas | dias distintos | permanência total (min) | recorrente |\n|---|---|---|---|---|\n");
        int rows = 0;
        for (int i = 0; i < PlaceMemory.CAPACITY; i++) {
            if (m.isUsed(i)) {
                sb.append(String.format(Locale.US, "| L%d | %d | %d | %.0f | %s |%n",
                        i + 1, m.visits(i), m.days(i), m.dwellMs(i) / 60000.0, m.isRecurrent(i) ? "sim" : "não"));
                rows++;
            }
        }
        if (rows == 0) {
            sb.append("| (nenhum lugar aprendido) | | | | |\n");
        }
        return sb.toString();
    }

    public static String transitions(PlaceLearner l) {
        PlaceMemory m = l.memory();
        NextPlacePredictor p = l.predictor();
        StringBuilder sb = new StringBuilder();
        sb.append("| de | para | vezes |\n|---|---|---|\n");
        int rows = 0;
        for (int i = 0; i < PlaceMemory.CAPACITY; i++) {
            for (int j = 0; j < PlaceMemory.CAPACITY; j++) {
                if (m.isUsed(i) && m.isUsed(j) && p.count(i, j) > 0) {
                    sb.append(String.format(Locale.US, "| L%d | L%d | %d |%n", i + 1, j + 1, p.count(i, j)));
                    rows++;
                }
            }
        }
        if (rows == 0) {
            sb.append("| (nenhuma transição) | | |\n");
        }
        return sb.toString();
    }

    private static String pct(double v) {
        return Double.isNaN(v) ? "n/d" : String.format(Locale.US, "%.0f%%", v * 100.0);
    }

    public static String folds(LearningEvaluator.Result r) {
        StringBuilder sb = new StringBuilder();
        sb.append("Esquema: ").append(r.scheme).append("\n\n");
        sb.append("| dia testado | dias no treino | lugares | transições | origem desconhecida | previu | acertou | absteve | acerto ao prever | acerto da base (mais visitado) |\n");
        sb.append("|---|---|---|---|---|---|---|---|---|---|\n");
        for (LearningEvaluator.Fold f : r.folds) {
            Score s = f.score;
            sb.append(String.format(Locale.US, "| %s | %d | %d | %d | %d | %d | %d | %d | %s | %s |%n",
                    f.testLabel, f.trainDays, f.placesKnown, s.transitions, s.unknownOrigin,
                    s.predicted, s.correct, s.abstained, pct(s.accuracyWhenPredicting()), pct(s.baselineAccuracy())));
        }
        Score t = r.total;
        sb.append(String.format(Locale.US, "| **total** | | | %d | %d | %d | %d | %d | %s | %s |%n",
                t.transitions, t.unknownOrigin, t.predicted, t.correct, t.abstained,
                pct(t.accuracyWhenPredicting()), pct(t.baselineAccuracy())));
        sb.append(String.format(Locale.US, "%nCobertura (previu / transições com origem conhecida): %s. Acerto contando abstenção como erro: %s. "
                        + "Destinos em lugar desconhecido: %d.%n",
                pct(t.coverage()), pct(t.accuracyOverall()), t.unknownDestination));
        return sb.toString();
    }
}
