package br.ufla.gat108.personaltracker.learning;

import static org.junit.Assert.*;

import br.ufla.gat108.personaltracker.domain.Fix;
import org.junit.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

public class RouteLearnerTest {
    private static final RouteConfig CFG = new RouteConfig();

    private static List<Fix> stairs(SyntheticRoutine r, long day, double offE, double offN) {
        return r.path(SyntheticRoutine.STAIRS, SyntheticRoutine.dayStartMs(day, 9), offE, offN);
    }

    private static void feed(RouteLearner l, List<Fix> fixes) {
        for (Fix f : fixes) {
            l.onFix(f);
        }
        l.endSegment();
    }

    private static RouteLearner trained(int walks, long seed) {
        SyntheticRoutine r = new SyntheticRoutine(seed);
        RouteLearner l = new RouteLearner(CFG);
        for (int i = 0; i < walks; i++) {
            feed(l, stairs(r, SyntheticRoutine.BASE_DAY + i, 0, 0));
        }
        return l;
    }

    @Test public void learnsTheCorridorAndBeatsConstantVelocityAtTheCorners() {
        RouteLearner l = trained(4, 1);
        l.freeze();
        l.resetScore();
        feed(l, stairs(new SyntheticRoutine(2), SyntheticRoutine.BASE_DAY + 10, 0, 0));
        RouteScore s = l.score();
        assertTrue("poucas amostras comparadas: " + s.compared(), s.compared() > 100);
        assertTrue("abstenção alta: " + s.abstentionRate(), s.abstentionRate() < 0.30);
        double mod90 = RouteScore.percentile(s.modelErr, 0.9);
        double vel90 = RouteScore.percentile(s.velocityErr, 0.9);
        assertTrue("p90 do modelo " + mod90 + " não é menor que o da velocidade constante " + vel90, mod90 < vel90);
        assertTrue("mediana do modelo alta: " + RouteScore.median(s.modelErr), RouteScore.median(s.modelErr) < 20.0);
        assertTrue(RouteScore.median(s.modelErr) < RouteScore.median(s.stayErr));
    }

    @Test public void abstainsCompletelyOnARouteItNeverSaw() {
        RouteLearner l = trained(4, 3);
        l.freeze();
        l.resetScore();
        feed(l, stairs(new SyntheticRoutine(4), SyntheticRoutine.BASE_DAY + 10, 3000, 3000));
        RouteScore s = l.score();
        assertTrue(s.resolved > 100);
        assertEquals(s.resolved, s.abstained);
        assertEquals(0, s.compared());
    }

    @Test public void frozenModelDoesNotLearn() {
        RouteLearner l = trained(3, 5);
        l.freeze();
        int before = l.table().usedContexts();
        feed(l, stairs(new SyntheticRoutine(6), SyntheticRoutine.BASE_DAY + 10, 3000, 3000));
        assertEquals(before, l.table().usedContexts());
    }

    @Test public void learningModelNeverPredictsFromTheAnswer() {
        // primeira passada: cada contexto é novo, então o modelo não pode ter previsto nada
        RouteLearner l = new RouteLearner(CFG);
        feed(l, stairs(new SyntheticRoutine(7), SyntheticRoutine.BASE_DAY, 0, 0));
        RouteScore s = l.score();
        assertTrue(s.resolved > 100);
        assertEquals(0, s.compared());
        assertEquals(s.resolved, s.abstained);
    }

    @Test public void aGapDoesNotLinkPredictionsAcrossIt() {
        SyntheticRoutine r = new SyntheticRoutine(8);
        List<Fix> walk = stairs(r, SyntheticRoutine.BASE_DAY, 0, 0);
        RouteLearner whole = new RouteLearner(CFG);
        feed(whole, walk);
        List<Fix> holed = new ArrayList<>();
        int mid = walk.size() / 2;
        for (int i = 0; i < walk.size(); i++) {
            if (i < mid || i >= mid + 30) {   // 60 s sem sinal
                holed.add(walk.get(i));
            }
        }
        RouteLearner cut = new RouteLearner(CFG);
        feed(cut, holed);
        assertTrue(cut.score().resolved < whole.score().resolved);
    }

    @Test public void poorAccuracyFixesAreIgnored() {
        RouteLearner l = new RouteLearner(CFG);
        for (int i = 0; i < 200; i++) {
            l.onFix(new Fix(1_000_000L + i * 2000L, -21.0, -44.0, 0f, 100f, 0.1f, 0f));
        }
        assertEquals(0, l.score().resolved);
        assertEquals(0, l.table().usedContexts());
    }

    @Test public void memoryStaysFixedOverLongRandomWalks() {
        RouteLearner l = new RouteLearner(CFG);
        Random rnd = new Random(9);
        SyntheticRoutine r = new SyntheticRoutine(10);
        for (int d = 0; d < 40; d++) {
            double[][] wp = new double[8][2];
            for (int k = 0; k < wp.length; k++) {
                wp[k][0] = rnd.nextDouble() * 6000;
                wp[k][1] = rnd.nextDouble() * 6000;
            }
            feed(l, r.path(wp, SyntheticRoutine.dayStartMs(SyntheticRoutine.BASE_DAY + d, 9), 0, 0));
            assertTrue(l.table().usedContexts() <= RouteTable.CAPACITY);
        }
    }

    @Test public void evaluatorHoldoutScoresEachDayAndNeverTrainsOnIt() {
        SyntheticRoutine r = new SyntheticRoutine(11);
        List<List<Fix>> files = new ArrayList<>();
        for (int i = 0; i < 6; i++) {
            files.add(stairs(r, SyntheticRoutine.BASE_DAY + i, 0, 0));
        }
        List<DayData> days = DayData.group(files, new LearningConfig().utcOffsetMs);
        RouteEvaluator.Result res = RouteEvaluator.holdout(days.subList(0, 4), days.subList(4, 6), CFG);
        assertEquals(2, res.days.size());
        assertEquals(4, res.trainDays);
        assertTrue(res.contexts > 0);
        assertEquals(res.days.get(0).score.compared() + res.days.get(1).score.compared(), res.total.compared());
        // o contexto aprendido só vem do treino: igual ao modelo treinado e congelado sem os dias retidos
        assertEquals(RouteEvaluator.train(days.subList(0, 4), CFG).table().usedContexts(), res.contexts);
    }

    @Test public void leaveOneDayOutHasOneResultPerDay() {
        SyntheticRoutine r = new SyntheticRoutine(12);
        List<List<Fix>> files = new ArrayList<>();
        for (int i = 0; i < 4; i++) {
            files.add(stairs(r, SyntheticRoutine.BASE_DAY + i, 0, 0));
        }
        List<DayData> days = DayData.group(files, new LearningConfig().utcOffsetMs);
        assertEquals(4, RouteEvaluator.leaveOneDayOut(days, CFG).days.size());
    }

    @Test public void scoreStatisticsAreCorrect() {
        List<Double> v = new ArrayList<>();
        for (int i = 1; i <= 10; i++) {
            v.add((double) i);
        }
        assertEquals(5.5, RouteScore.median(v), 0.6);
        assertEquals(9.0, RouteScore.percentile(v, 0.9), 0.6);
        assertEquals(0.5, RouteScore.hitRate(v, 5.0), 1e-9);
        assertTrue(Double.isNaN(RouteScore.median(new ArrayList<Double>())));
    }

    @Test public void reportShowsModelAndBaselinesAndTheSweep() {
        SyntheticRoutine r = new SyntheticRoutine(13);
        List<List<Fix>> files = new ArrayList<>();
        for (int i = 0; i < 5; i++) {
            files.add(stairs(r, SyntheticRoutine.BASE_DAY + i, 0, 0));
        }
        List<DayData> days = DayData.group(files, new LearningConfig().utcOffsetMs);
        String table = RouteReport.table(RouteEvaluator.holdout(days.subList(0, 4), days.subList(4, 5), CFG));
        assertTrue(table, table.contains("velocidade const."));
        assertTrue(table, table.contains("**total**"));
        String sweep = RouteReport.sweep(days.subList(0, 4), days.subList(4, 5), CFG, new long[]{20_000L, 30_000L, 45_000L});
        assertTrue(sweep, sweep.contains("| 30 |"));
        assertTrue(sweep, sweep.contains("| 45 |"));
    }
}
