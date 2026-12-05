package br.ufla.gat108.personaltracker.learning;

import static org.junit.Assert.*;

import br.ufla.gat108.personaltracker.domain.Fix;
import org.junit.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

public class PlaceLearnerTest {
    private static final LearningConfig CFG = new LearningConfig();

    private static List<DayData> typicalDays(int n, long seed) {
        SyntheticRoutine r = new SyntheticRoutine(seed);
        List<List<Fix>> files = new ArrayList<>();
        for (int i = 0; i < n; i++) {
            files.add(r.typicalDay(SyntheticRoutine.BASE_DAY + i));
        }
        return DayData.group(files, CFG.utcOffsetMs);
    }

    @Test public void learnsThePlacesAndTheTransitions() {
        List<DayData> days = typicalDays(5, 10);
        PlaceLearner l = LearningEvaluator.trainAll(days, CFG);
        assertEquals(3, l.memory().placeCount());
        for (int i = 0; i < 3; i++) {
            assertTrue(l.memory().isRecurrent(i));
            assertEquals(5, l.memory().days(i));
        }
        assertEquals(5, l.predictor().count(0, 1));   // casa -> trabalho
        assertEquals(5, l.predictor().count(1, 2));   // trabalho -> mercado
        assertEquals(5, l.predictor().count(2, 0));   // mercado -> casa
    }

    @Test public void homeIsVisitedTwiceADay() {
        PlaceLearner l = LearningEvaluator.trainAll(typicalDays(4, 11), CFG);
        assertEquals(8, l.memory().visits(0));
        assertEquals(4, l.memory().visits(1));
    }

    @Test public void heldOutDaysArePredictedPerfectlyAndBeatTheBaseline() {
        List<DayData> days = typicalDays(7, 12);
        LearningEvaluator.Result r = LearningEvaluator.holdout(days.subList(0, 5), days.subList(5, 7), CFG);
        Score s = r.total;
        assertEquals(6, s.transitions);
        assertEquals(0, s.unknownOrigin);
        assertEquals(6, s.predicted);
        assertEquals(6, s.correct);
        assertEquals(1.0, s.accuracyWhenPredicting(), 1e-9);
        assertEquals(1.0, s.coverage(), 1e-9);
        assertTrue("o modelo deveria superar a base", s.accuracyOverall() > s.baselineAccuracy());
    }

    @Test public void frozenModelDoesNotLearnNewPlaces() {
        List<DayData> days = typicalDays(4, 13);
        PlaceLearner l = LearningEvaluator.trainAll(days, CFG);
        int before = l.memory().placeCount();
        int visits = l.memory().visits(0);
        l.freeze();
        SyntheticRoutine r = new SyntheticRoutine(99);
        List<Fix> newDay = r.day(SyntheticRoutine.BASE_DAY + 10, 8, new int[]{0, 3, 0}, new int[]{10, 15, 10});
        for (Fix f : newDay) {
            l.onFix(f);
        }
        l.endDay();
        assertEquals(before, l.memory().placeCount());
        assertEquals(visits, l.memory().visits(0));
    }

    @Test public void unknownPlaceInTheHeldOutDayIsCounted() {
        List<DayData> train = typicalDays(5, 14);
        SyntheticRoutine r = new SyntheticRoutine(15);
        List<List<Fix>> files = new ArrayList<>();
        files.add(r.day(SyntheticRoutine.BASE_DAY + 9, 8, new int[]{0, 3, 0}, new int[]{10, 15, 10}));
        List<DayData> test = DayData.group(files, CFG.utcOffsetMs);
        Score s = LearningEvaluator.holdout(train, test, CFG).total;
        assertEquals(2, s.transitions);
        assertEquals(1, s.unknownDestination);   // casa -> academia (desconhecida)
        assertEquals(1, s.unknownOrigin);        // academia -> casa: origem desconhecida
        assertEquals(1, s.predicted);
        assertEquals(0, s.correct);
    }

    @Test public void abstainsWhileEvidenceIsThin() {
        List<DayData> days = typicalDays(2, 16);
        LearningEvaluator.Result r = LearningEvaluator.holdout(days.subList(0, 1), days.subList(1, 2), CFG);
        assertEquals(0, r.total.predicted);
        assertEquals(3, r.total.abstained);
    }

    @Test public void progressiveScoreNeverUsesTheAnswer() {
        PlaceLearner l = new PlaceLearner(CFG);
        LearningEvaluator.feedDay(l, typicalDays(1, 17).get(0));
        Score s = l.score();
        assertEquals(0, s.predicted);   // o modelo vazio não pode prever
    }

    @Test public void nothingLinksAcrossDays() {
        PlaceLearner l = new PlaceLearner(CFG);
        for (DayData d : typicalDays(3, 18)) {
            LearningEvaluator.feedDay(l, d);
        }
        // casa (fim do dia 1) -> casa (início do dia 2) nunca vira transição
        assertEquals(9, l.score().transitions);
    }

    @Test public void aStaySplitByAGpsGapCountsOnce() {
        SyntheticRoutine r = new SyntheticRoutine(19);
        long t0 = SyntheticRoutine.dayStartMs(SyntheticRoutine.BASE_DAY, 9);
        List<Fix> fixes = new ArrayList<>(r.stationary(0, 0, t0, 300));
        fixes.addAll(r.stationary(0, 0, t0 + 300_000L + 90_000L, 300));   // 90 s sem sinal
        fixes.addAll(r.stationary(800, 0, t0 + 800_000L, 300));
        PlaceLearner l = new PlaceLearner(CFG);
        for (Fix f : fixes) {
            l.onFix(f);
        }
        l.endDay();
        assertEquals(2, l.memory().placeCount());
        assertEquals(1, l.memory().visits(0));
        assertEquals(1, l.predictor().count(0, 1));
    }

    @Test public void memoryStaysConstantOverManyDaysAndPlaces() {
        PlaceLearner l = new PlaceLearner(CFG);
        Random rnd = new Random(7);
        SyntheticRoutine r = new SyntheticRoutine(20);
        for (int d = 0; d < 120; d++) {
            int a = rnd.nextInt(5);
            int b = (a + 1 + rnd.nextInt(4)) % 5;
            List<Fix> day = r.day(SyntheticRoutine.BASE_DAY + d, 8, new int[]{a, b}, new int[]{4, 4});
            for (Fix f : day) {
                l.onFix(f);
            }
            l.endDay();
            assertTrue(l.memory().placeCount() <= PlaceMemory.CAPACITY);
        }
        assertEquals(1024, NextPlacePredictor.stateSize());
    }

    @Test public void forwardChainingGetsBetterAsDataArrives() {
        List<DayData> days = typicalDays(8, 21);
        LearningEvaluator.Result r = LearningEvaluator.forwardChaining(days, CFG, 1);
        assertEquals(7, r.folds.size());
        assertEquals(0, r.folds.get(0).score.predicted);                       // 1 dia: abstém-se
        LearningEvaluator.Fold last = r.folds.get(r.folds.size() - 1);
        assertEquals(3, last.score.predicted);
        assertEquals(3, last.score.correct);
    }

    @Test public void leaveOneDayOutHasOneFoldPerDayAndNeverTrainsOnTheTestDay() {
        List<DayData> days = typicalDays(4, 22);
        LearningEvaluator.Result r = LearningEvaluator.leaveOneDayOut(days, CFG);
        assertEquals(4, r.folds.size());
        for (LearningEvaluator.Fold f : r.folds) {
            assertEquals(3, f.trainDays);
            assertEquals(3, f.score.predicted);
            assertEquals(3, f.score.correct);
        }
    }

    @Test public void daysAreGroupedAndSortedByLocalDate() {
        SyntheticRoutine r = new SyntheticRoutine(23);
        List<List<Fix>> files = new ArrayList<>();
        files.add(r.typicalDay(SyntheticRoutine.BASE_DAY + 2));
        files.add(r.typicalDay(SyntheticRoutine.BASE_DAY));
        files.add(new ArrayList<Fix>());
        files.add(r.day(SyntheticRoutine.BASE_DAY, 18, new int[]{0}, new int[]{3}));
        List<DayData> days = DayData.group(files, CFG.utcOffsetMs);
        assertEquals(2, days.size());
        assertTrue(days.get(0).dayIndex < days.get(1).dayIndex);
        assertEquals(2, days.get(0).segments.size());
        assertTrue(days.get(0).segments.get(0).get(0).getTimestamp() < days.get(0).segments.get(1).get(0).getTimestamp());
    }

    @Test public void reportListsPlacesWithoutCoordinates() {
        PlaceLearner l = LearningEvaluator.trainAll(typicalDays(3, 24), CFG);
        String text = LearningReport.places(l) + LearningReport.transitions(l);
        assertTrue(text, text.contains("| L1 |"));
        assertTrue(text, text.contains("sim"));
        assertFalse(text, text.contains("-21.0"));
        assertFalse(text, text.contains("-44.0"));
    }

    @Test public void reportFoldTableShowsTheScheme() {
        List<DayData> days = typicalDays(6, 25);
        String text = LearningReport.folds(LearningEvaluator.holdout(days.subList(0, 4), days.subList(4, 6), CFG));
        assertTrue(text, text.contains("Esquema: retido"));
        assertTrue(text, text.contains("100%"));
        assertTrue(text, text.contains("**total**"));
    }

    @Test public void runnerHeldOutRuleIsThirtyPercentWithOneDayAtLeast() {
        assertEquals(1, LearningRunner.defaultHeldOut(2));
        assertEquals(1, LearningRunner.defaultHeldOut(3));
        assertEquals(2, LearningRunner.defaultHeldOut(7));
        assertEquals(3, LearningRunner.defaultHeldOut(10));
    }

    @Test public void runnerReportsOnSyntheticDataAndFlagsTooFewDays() {
        SyntheticRoutine r = new SyntheticRoutine(30);
        List<List<Fix>> files = new ArrayList<>();
        for (int i = 0; i < 6; i++) {
            files.add(r.typicalDay(SyntheticRoutine.BASE_DAY + i));
        }
        String text = LearningRunner.report(files, 0, CFG, -1, "2026-12-02");
        assertTrue(text, text.contains("2026-12-02"));
        assertTrue(text, text.contains("RETIDO"));
        assertTrue(text, text.contains("100%"));
        List<List<Fix>> one = new ArrayList<>();
        one.add(r.typicalDay(SyntheticRoutine.BASE_DAY));
        assertTrue(LearningRunner.report(one, 0, CFG, -1, null).contains("pelo menos 2"));
    }
}
