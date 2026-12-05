package br.ufla.gat108.personaltracker.learning;

import static org.junit.Assert.*;

import br.ufla.gat108.personaltracker.domain.Fix;
import br.ufla.gat108.personaltracker.domain.GeoMath;
import org.junit.Test;

import java.util.ArrayList;
import java.util.List;

public class StayDetectorTest {
    private static List<Stay> run(List<Fix> fixes) {
        StayDetector d = new StayDetector(new LearningConfig());
        List<Stay> out = new ArrayList<>();
        for (Fix f : fixes) {
            Stay s = d.onFix(f);
            if (s != null) {
                out.add(s);
            }
        }
        Stay last = d.flush();
        if (last != null) {
            out.add(last);
        }
        return out;
    }

    @Test public void fiveMinutesStillIsOneStay() {
        List<Stay> stays = run(new SyntheticRoutine(1).stationary(0, 0, 1_000_000L, 300));
        assertEquals(1, stays.size());
        assertEquals(300_000.0, stays.get(0).durationMs(), 2000.0);
    }

    @Test public void shortPauseIsNotAStay() {
        assertEquals(0, run(new SyntheticRoutine(1).stationary(0, 0, 1_000_000L, 60)).size());
    }

    @Test public void walkingProducesNoStay() {
        List<Fix> fixes = new SyntheticRoutine(2).day(SyntheticRoutine.BASE_DAY, 8, new int[]{0, 1}, new int[]{0, 0});
        assertEquals(0, run(fixes).size());
    }

    @Test public void singleSpikeDoesNotSplitTheStay() {
        SyntheticRoutine r = new SyntheticRoutine(3);
        List<Fix> fixes = r.stationary(0, 0, 1_000_000L, 300);
        int mid = fixes.size() / 2;
        Fix f = fixes.get(mid);
        fixes.set(mid, new Fix(f.getTimestamp(), GeoMath.latitudeFromNorth(f.getLatitude(), 200.0),
                f.getLongitude(), 0.5f, 8f, 0.114f, 0f));
        List<Stay> stays = run(fixes);
        assertEquals(1, stays.size());
        assertEquals(300_000.0, stays.get(0).durationMs(), 2000.0);
    }

    @Test public void twoFarFixesEndTheStay() {
        SyntheticRoutine r = new SyntheticRoutine(4);
        List<Fix> fixes = r.stationary(0, 0, 1_000_000L, 200);
        fixes.addAll(r.stationary(300, 0, 1_000_000L + 202_000L, 200));
        List<Stay> stays = run(fixes);
        assertEquals(2, stays.size());
    }

    @Test public void gapEndsTheStay() {
        SyntheticRoutine r = new SyntheticRoutine(5);
        List<Fix> fixes = r.stationary(0, 0, 1_000_000L, 200);
        fixes.addAll(r.stationary(0, 0, 1_000_000L + 400_000L, 200));
        assertEquals(2, run(fixes).size());
    }

    @Test public void poorAccuracyFixesAreIgnored() {
        List<Fix> fixes = new ArrayList<>();
        for (int i = 0; i < 200; i++) {
            fixes.add(new Fix(1_000_000L + i * 2000L, -21.0, -44.0, 0f, 100f, 0.1f, 0f));
        }
        assertEquals(0, run(fixes).size());
    }

    @Test public void centroidIsNearTheTruePlace() {
        List<Stay> stays = run(new SyntheticRoutine(6).stationary(0, 0, 1_000_000L, 600));
        double d = GeoMath.distanceMeters(SyntheticRoutine.LAT0, SyntheticRoutine.LON0,
                stays.get(0).latitude, stays.get(0).longitude);
        assertTrue("centroide a " + d + " m", d < 3.0);
    }
}
