package br.ufla.gat108.personaltracker.fleet;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class ClockSyncTest {

    @Test
    public void exemploComDerivaDe500ms() {
        // cliente envia em 1000 e recebe em 1022; o servidor recebeu em 1510 e respondeu em 1512
        assertEquals(500L, FleetNode.estimateClockOffsetMs(1000, 1510, 1512, 1022));
        assertEquals(20L, FleetNode.roundTripMs(1000, 1510, 1512, 1022));
    }

    @Test
    public void relogiosIguaisDaoDerivaZero() {
        assertEquals(0L, FleetNode.estimateClockOffsetMs(0, 10, 12, 22));
        assertEquals(20L, FleetNode.roundTripMs(0, 10, 12, 22));
    }

    @Test
    public void servidorAtrasadoDaDerivaNegativa() {
        // servidor 3 s atrás: t1 = 0 + 10 - 3000, t2 = t1 + 2, t3 = 22
        assertEquals(-3000L, FleetNode.estimateClockOffsetMs(0, -2990, -2988, 22));
    }

    @Test
    public void caminhoAssimetricoErraNoMaximoMetadeDoAtraso() {
        // deriva verdadeira 0; ida 30 ms, volta 10 ms
        long t0 = 0;
        long t1 = 30;
        long t2 = 32;
        long t3 = 42;
        long estimated = FleetNode.estimateClockOffsetMs(t0, t1, t2, t3);
        long rtt = FleetNode.roundTripMs(t0, t1, t2, t3);
        assertEquals(10L, estimated);
        assertTrue(Math.abs(estimated) <= rtt / 2);
    }
}
