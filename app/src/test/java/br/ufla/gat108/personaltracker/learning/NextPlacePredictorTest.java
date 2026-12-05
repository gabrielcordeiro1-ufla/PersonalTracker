package br.ufla.gat108.personaltracker.learning;

import static org.junit.Assert.*;

import org.junit.Test;

public class NextPlacePredictorTest {
    @Test public void bucketsSplitTheDayInSixHourBlocks() {
        long off = SyntheticRoutine.OFFSET_MS;
        assertEquals(0, NextPlacePredictor.bucketOf(SyntheticRoutine.dayStartMs(1, 2), off));
        assertEquals(1, NextPlacePredictor.bucketOf(SyntheticRoutine.dayStartMs(1, 8), off));
        assertEquals(2, NextPlacePredictor.bucketOf(SyntheticRoutine.dayStartMs(1, 13), off));
        assertEquals(3, NextPlacePredictor.bucketOf(SyntheticRoutine.dayStartMs(1, 23), off));
    }

    @Test public void predictsTheMostFrequentNextPlace() {
        NextPlacePredictor p = new NextPlacePredictor();
        for (int i = 0; i < 3; i++) {
            p.observe(0, 1, 1);
        }
        p.observe(0, 2, 1);
        NextPlacePredictor.Prediction r = p.predict(0, 1, 2);
        assertFalse(r.abstained);
        assertEquals(1, r.place);
        assertEquals(0.75, r.confidence, 1e-9);
        assertEquals(4, r.support);
    }

    @Test public void abstainsWithTooLittleEvidence() {
        NextPlacePredictor p = new NextPlacePredictor();
        p.observe(0, 1, 1);
        assertTrue(p.predict(0, 1, 2).abstained);
        assertTrue(p.predict(5, 1, 2).abstained);
        assertTrue(p.predict(-1, 1, 2).abstained);
    }

    @Test public void fallsBackToAllPeriodsWhenThePeriodIsEmpty() {
        NextPlacePredictor p = new NextPlacePredictor();
        p.observe(0, 1, 1);
        p.observe(0, 1, 2);
        NextPlacePredictor.Prediction r = p.predict(0, 3, 2);
        assertFalse(r.abstained);
        assertEquals(1, r.place);
    }

    @Test public void selfTransitionsAreIgnored() {
        NextPlacePredictor p = new NextPlacePredictor();
        p.observe(2, 2, 0);
        assertEquals(0, p.count(2, 2));
    }

    @Test public void clearingAPlaceRemovesRowAndColumn() {
        NextPlacePredictor p = new NextPlacePredictor();
        p.observe(0, 1, 0);
        p.observe(1, 0, 0);
        p.observe(1, 2, 0);
        p.clearPlace(1);
        assertEquals(0, p.count(0, 1));
        assertEquals(0, p.count(1, 0));
        assertEquals(0, p.count(1, 2));
    }

    @Test public void stateSizeIsConstant() {
        assertEquals(4 * 16 * 16, NextPlacePredictor.stateSize());
    }
}
