package br.ufla.gat108.personaltracker.agent;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import br.ufla.gat108.personaltracker.domain.Fix;
import br.ufla.gat108.personaltracker.fault.FaultInjector;
import br.ufla.gat108.personaltracker.fault.FaultSpec;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

import org.junit.Test;

public class ContextBuilderTest {

    @Test
    public void janelaLimpaNaoTemRemocoesEOContextoTemOsCampos() throws IOException {
        List<Fix> w = new ArrayList<>(WalkData.window("walk1.csv"));
        long now = w.get(w.size() - 1).getTimestamp() + 2000;

        AgentContext c = ContextBuilder.build(w, now, 3.5, 1000);

        assertEquals(30, c.windowSize);
        assertEquals(0, c.removedCount);
        assertTrue(c.maxNormalizedResidual > 0.0 && c.maxNormalizedResidual < 3.5);
        assertTrue(c.meanAccuracyMeters > 0.0);
        assertTrue(c.meanSpeedMps > 0.0);
        assertEquals(2.0, c.secondsSinceLastFix, 1e-9);
        assertEquals(3.5, c.detectorThreshold, 1e-12);
        assertEquals(1000, c.samplingPeriodMs);
    }

    @Test
    public void saltoInjetadoApareceNoContextoComoZAltoERemocao() throws IOException {
        List<Fix> clean = new ArrayList<>(WalkData.window("walk2.csv"));
        List<Fix> bad = new FaultInjector(20261019L).inject(clean, FaultSpec.none().withJumps(1, 40.0)).getFixes();

        AgentContext c = ContextBuilder.build(bad, bad.get(bad.size() - 1).getTimestamp(), 3.5, 1000);

        assertTrue("z = " + c.maxNormalizedResidual, c.maxNormalizedResidual > 3.5 * RuleEngine.CORROBORATION_FACTOR);
        assertTrue(c.removedCount >= 1);
    }

    @Test
    public void janelaVaziaOuCurtaNaoCalculaResiduo() {
        AgentContext empty = ContextBuilder.build(new ArrayList<Fix>(), 1000L, 3.5, 1000);
        assertEquals(0, empty.windowSize);
        assertEquals(ContextBuilder.NO_FIX_SECONDS, empty.secondsSinceLastFix, 1e-9);
        assertEquals(0.0, empty.maxNormalizedResidual, 1e-12);

        List<Fix> two = new ArrayList<>();
        two.add(new Fix(0L, -21.2, -44.9, 1f, 3f, 0.1f, 0f));
        two.add(new Fix(1000L, -21.2, -44.9, 1f, 3f, 0.1f, 0f));
        AgentContext c = ContextBuilder.build(two, 1000L, 3.5, 1000);
        assertEquals(2, c.windowSize);
        assertEquals(0, c.removedCount);
        assertEquals(0.0, c.normalizedChiSquare, 1e-12);
    }

    @Test
    public void contextoSaiEmJsonComTodosOsCampos() {
        AgentContext c = new AgentContext(30, 9.0, 0.8, 1, 5.0, 1.4, 1.0, 3.5, 1000);
        String json = c.toJson();
        assertTrue(json.startsWith("{\"janela\":30,\"z_max\":9.00"));
        assertTrue(json.contains("\"limiar\":3.50"));
        assertTrue(json.endsWith("\"periodo_ms\":1000}"));
    }
}
