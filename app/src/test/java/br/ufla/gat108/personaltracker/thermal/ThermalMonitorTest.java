package br.ufla.gat108.personaltracker.thermal;

import static org.junit.Assert.*;
import org.junit.Test;

public class ThermalMonitorTest {
    @Test public void unchangedPeriodReturnsNull() {
        ThermalMonitor m = new ThermalMonitor(1000);
        assertTrue(m.onTemperature(30.0, 1000, 0L) == null);
        assertEquals(1000, m.effectivePeriodMs());
    }
    @Test public void hotRaisesPeriodAndLogs() {
        ThermalMonitor m = new ThermalMonitor(1000);
        ThermalMonitor.Change c = m.onTemperature(43.0, 1000, 0L);
        assertNotNull(c);
        assertEquals(5000, c.newPeriodMs);
        assertEquals(1000, c.previousPeriodMs);
        assertEquals(1, m.log().size());
    }
    @Test public void criticalPauses() {
        ThermalMonitor m = new ThermalMonitor(1000);
        assertEquals(0, m.onTemperature(46.0, 1000, 0L).newPeriodMs);
        assertTrue(m.level().isPaused());
    }
    @Test public void hysteresisAvoidsFlapping() {
        ThermalMonitor m = new ThermalMonitor(1000);
        m.onTemperature(38.5, 1000, 0L);
        assertTrue(m.onTemperature(37.5, 1000, 1L) == null);   // ainda dentro da histerese
        assertEquals(1000, m.onTemperature(35.5, 1000, 2L).newPeriodMs);
    }
    @Test public void requestedPeriodAboveLevelWins() {
        ThermalMonitor m = new ThermalMonitor(3000);
        assertTrue(m.onTemperature(39.0, 3000, 0L) == null);   // máx(3000, 2000) = 3000
    }
    @Test public void resetClearsState() {
        ThermalMonitor m = new ThermalMonitor(1000);
        m.onTemperature(46.0, 1000, 0L);
        m.reset(1000);
        assertEquals(1000, m.effectivePeriodMs());
        assertEquals(0, m.log().size());
        assertEquals(ThermalController.Level.NORMAL, m.level());
    }
    @Test public void logIsCappedAt50() {
        ThermalMonitor m = new ThermalMonitor(1000);
        for (int i = 0; i < 80; i++) {
            m.onTemperature(i % 2 == 0 ? 46.0 : 30.0, 1000, i);
        }
        assertTrue(m.log().size() <= 50);
    }
    @Test public void nanRejected() {
        ThermalMonitor m = new ThermalMonitor(1000);
        assertThrows(IllegalArgumentException.class, () -> m.onTemperature(Double.NaN, 1000, 0L));
    }
}
