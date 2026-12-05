package br.ufla.gat108.personaltracker.learning;

import static org.junit.Assert.*;

import br.ufla.gat108.personaltracker.domain.GeoMath;
import org.junit.Test;

public class PlaceMemoryTest {
    private static Stay at(double east, double north, long start, long minutes) {
        return new Stay(start, start + minutes * 60_000L,
                GeoMath.latitudeFromNorth(SyntheticRoutine.LAT0, north),
                GeoMath.longitudeFromEast(SyntheticRoutine.LAT0, SyntheticRoutine.LON0, east));
    }

    @Test public void revisitReusesThePlace() {
        PlaceMemory m = new PlaceMemory(75.0);
        int a = m.learn(at(0, 0, 0, 5), 1);
        int b = m.learn(at(20, 10, 1_000_000, 5), 1);
        assertEquals(a, b);
        assertEquals(1, m.placeCount());
        assertEquals(2, m.visits(a));
        assertEquals(1, m.days(a));
        assertFalse(m.isRecurrent(a));
    }

    @Test public void twoDaysMakeItRecurrent() {
        PlaceMemory m = new PlaceMemory(75.0);
        int a = m.learn(at(0, 0, 0, 5), 1);
        m.learn(at(0, 0, 100_000_000L, 5), 2);
        assertEquals(2, m.days(a));
        assertTrue(m.isRecurrent(a));
    }

    @Test public void farPlacesAreDistinct() {
        PlaceMemory m = new PlaceMemory(75.0);
        assertTrue(m.learn(at(0, 0, 0, 5), 1) != m.learn(at(500, 0, 10, 5), 1));
        assertEquals(2, m.placeCount());
    }

    @Test public void capacityIsNeverExceededAndFrequentPlacesSurvive() {
        PlaceMemory m = new PlaceMemory(75.0);
        int home = m.learn(at(0, 0, 0, 5), 1);
        for (int i = 0; i < 5; i++) {
            m.learn(at(0, 0, i + 1, 5), 1);
        }
        for (int i = 1; i <= 60; i++) {
            m.learn(at(i * 1000.0, 0, 1000L * i, 5), 1);
            assertTrue(m.placeCount() <= PlaceMemory.CAPACITY);
        }
        assertTrue("o lugar mais visitado foi substituído", m.find(
                GeoMath.latitudeFromNorth(SyntheticRoutine.LAT0, 0),
                GeoMath.longitudeFromEast(SyntheticRoutine.LAT0, SyntheticRoutine.LON0, 0)) >= 0);
    }

    @Test public void evictionIsReportedOnce() {
        PlaceMemory m = new PlaceMemory(75.0);
        for (int i = 0; i < PlaceMemory.CAPACITY; i++) {
            m.learn(at(i * 1000.0, 0, i, 5), 1);
        }
        assertEquals(-1, m.takeEvicted());
        m.learn(at(99_000.0, 0, 99, 5), 1);
        assertTrue(m.takeEvicted() >= 0);
        assertEquals(-1, m.takeEvicted());
    }

    @Test public void mostVisitedExceptSkipsTheGivenPlace() {
        PlaceMemory m = new PlaceMemory(75.0);
        int a = m.learn(at(0, 0, 0, 5), 1);
        m.learn(at(0, 0, 1, 5), 1);
        int b = m.learn(at(1000, 0, 2, 5), 1);
        assertEquals(a, m.mostVisitedExcept(b));
        assertEquals(b, m.mostVisitedExcept(a));
    }

    @Test public void centerFollowsAMovingAverage() {
        PlaceMemory m = new PlaceMemory(75.0);
        int a = m.learn(at(0, 0, 0, 5), 1);
        m.learn(at(20, 0, 1, 5), 1);
        double east = GeoMath.eastMeters(SyntheticRoutine.LAT0, SyntheticRoutine.LON0, m.longitude(a));
        assertEquals(10.0, east, 0.5);
    }
}
