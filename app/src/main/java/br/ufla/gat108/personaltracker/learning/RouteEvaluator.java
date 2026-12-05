package br.ufla.gat108.personaltracker.learning;

import br.ufla.gat108.personaltracker.domain.Fix;

import java.util.ArrayList;
import java.util.List;

/** Validação da rota em dados retidos: treina, congela, e só então pontua cada dia retido. */
public final class RouteEvaluator {
    private RouteEvaluator() {
    }

    public static final class DayResult {
        public final String label;
        public final RouteScore score;

        DayResult(String label, RouteScore score) {
            this.label = label;
            this.score = score;
        }
    }

    public static final class Result {
        public final RouteConfig config;
        public final int trainDays;
        public final int contexts;
        public final List<DayResult> days = new ArrayList<>();
        public final RouteScore total = new RouteScore();

        Result(RouteConfig config, int trainDays, int contexts) {
            this.config = config;
            this.trainDays = trainDays;
            this.contexts = contexts;
        }
    }

    static void feed(RouteLearner l, DayData d) {
        for (List<Fix> seg : d.segments) {
            for (Fix f : seg) {
                l.onFix(f);
            }
            l.endSegment();
        }
    }

    public static RouteLearner train(List<DayData> train, RouteConfig cfg) {
        RouteLearner l = new RouteLearner(cfg);
        for (DayData d : train) {
            feed(l, d);
        }
        return l;
    }

    public static Result holdout(List<DayData> train, List<DayData> test, RouteConfig cfg) {
        RouteLearner l = train(train, cfg);
        l.freeze();
        Result r = new Result(cfg, train.size(), l.table().usedContexts());
        for (DayData d : test) {
            l.resetScore();
            feed(l, d);
            RouteScore s = l.score();
            r.days.add(new DayResult(d.label, s));
            r.total.add(s);
        }
        return r;
    }

    public static Result leaveOneDayOut(List<DayData> days, RouteConfig cfg) {
        Result r = new Result(cfg, days.size() - 1, 0);
        for (int i = 0; i < days.size(); i++) {
            List<DayData> train = new ArrayList<>(days);
            train.remove(i);
            List<DayData> one = new ArrayList<>();
            one.add(days.get(i));
            Result f = holdout(train, one, cfg);
            r.days.addAll(f.days);
            r.total.add(f.total);
        }
        return r;
    }
}
