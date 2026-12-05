package br.ufla.gat108.personaltracker.learning;

import br.ufla.gat108.personaltracker.domain.Fix;

import java.util.ArrayList;
import java.util.List;

/**
 * Validação em dados retidos. Em todos os esquemas o modelo é TREINADO, depois CONGELADO e só então
 * pontuado no dia retido: o dia pontuado nunca ensina o modelo que o pontua.
 *
 *  - holdout: treina nos dias dados e testa nos dias retidos (a separação que o relatório congela).
 *  - forwardChaining: para cada dia, treina só nos dias anteriores (é a previsão do futuro de verdade).
 *  - leaveOneDayOut: cada dia é retido uma vez e o modelo treina nos demais (aproveita pouco dado,
 *    mas usa dias futuros no treino: deve ser declarado assim).
 */
public final class LearningEvaluator {
    private LearningEvaluator() {
    }

    /** Um dobramento: o dia (ou dias) testado e quanto o modelo tinha visto. */
    public static final class Fold {
        public final String testLabel;
        public final int trainDays;
        public final int placesKnown;
        public final Score score;

        Fold(String testLabel, int trainDays, int placesKnown, Score score) {
            this.testLabel = testLabel;
            this.trainDays = trainDays;
            this.placesKnown = placesKnown;
            this.score = score;
        }
    }

    public static final class Result {
        public final String scheme;
        public final List<Fold> folds = new ArrayList<>();
        public final Score total = new Score();

        Result(String scheme) {
            this.scheme = scheme;
        }

        void add(Fold f) {
            folds.add(f);
            total.add(f.score);
        }
    }

    public static void feedDay(PlaceLearner learner, DayData day) {
        for (List<Fix> segment : day.segments) {
            for (Fix f : segment) {
                learner.onFix(f);
            }
            learner.endSegment();
        }
        learner.endDay();
    }

    /** Modelo treinado em todos os dias dados (para mostrar os lugares aprendidos). */
    public static PlaceLearner trainAll(List<DayData> days, LearningConfig cfg) {
        PlaceLearner l = new PlaceLearner(cfg);
        for (DayData d : days) {
            feedDay(l, d);
        }
        return l;
    }

    private static Fold runFold(List<DayData> train, List<DayData> test, LearningConfig cfg, String label) {
        PlaceLearner l = trainAll(train, cfg);
        l.freeze();
        l.resetScore();
        for (DayData d : test) {
            feedDay(l, d);
        }
        return new Fold(label, train.size(), l.memory().placeCount(), l.score());
    }

    public static Result holdout(List<DayData> train, List<DayData> test, LearningConfig cfg) {
        Result r = new Result("retido: treino nos dias dados, teste nos retidos");
        StringBuilder label = new StringBuilder();
        for (DayData d : test) {
            label.append(label.length() == 0 ? "" : " + ").append(d.label);
        }
        r.add(runFold(train, test, cfg, label.toString()));
        return r;
    }

    public static Result forwardChaining(List<DayData> days, LearningConfig cfg, int minTrainDays) {
        Result r = new Result("sequencial: treina só nos dias anteriores");
        for (int i = Math.max(1, minTrainDays); i < days.size(); i++) {
            List<DayData> test = new ArrayList<>();
            test.add(days.get(i));
            r.add(runFold(days.subList(0, i), test, cfg, days.get(i).label));
        }
        return r;
    }

    public static Result leaveOneDayOut(List<DayData> days, LearningConfig cfg) {
        Result r = new Result("um dia de fora: treina nos demais (inclui dias futuros)");
        for (int i = 0; i < days.size(); i++) {
            List<DayData> train = new ArrayList<>(days);
            train.remove(i);
            List<DayData> test = new ArrayList<>();
            test.add(days.get(i));
            r.add(runFold(train, test, cfg, days.get(i).label));
        }
        return r;
    }
}
