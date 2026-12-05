package br.ufla.gat108.personaltracker.validation;

import static org.junit.Assert.*;

import org.junit.Test;

import java.util.concurrent.atomic.AtomicInteger;

public class AmdahlExperimentTest {

    /** Carga de espera: paraleliza em qualquer máquina; a parte serial é um sono no merge. */
    private static AmdahlExperiment.Workload sleepWork(final int items, final int itemMs, final int serialMs,
                                                       final AtomicInteger counter) {
        return new AmdahlExperiment.Workload() {
            public int size() { return items; }
            public void process(int i) {
                try { Thread.sleep(itemMs); } catch (InterruptedException e) { Thread.currentThread().interrupt(); }
                counter.incrementAndGet();
            }
            public void merge() {
                try { Thread.sleep(serialMs); } catch (InterruptedException e) { Thread.currentThread().interrupt(); }
            }
        };
    }

    @Test
    public void karpFlattDaFormula() {
        assertEquals(0.0, AmdahlExperiment.karpFlatt(4.0, 4), 1e-12);      // speedup ideal: nada serial
        assertEquals(1.0, AmdahlExperiment.karpFlatt(1.0, 4), 1e-12);      // sem ganho: tudo serial
        assertEquals(0.2, AmdahlExperiment.karpFlatt(2.5, 4), 1e-12);      // f = 0,8 em p = 4
    }

    @Test
    public void estimaFracaoParalelizavelDeUmaCargaConhecida() {
        AtomicInteger counter = new AtomicInteger();
        // 8 x 20 ms paralelizáveis (160 ms) + 40 ms seriais: f verdadeiro = 160/200 = 0,8
        AmdahlExperiment.Result r = new AmdahlExperiment(5).run(sleepWork(8, 20, 40, counter), new int[]{1, 2, 4}, 4);
        assertEquals(3, r.configs.size());
        for (AmdahlExperiment.Config c : r.configs) {
            assertEquals(5, c.seconds.length);
        }
        assertEquals(1.0, r.configs.get(0).meanSpeedup, 0.05);
        assertTrue(Double.isNaN(r.configs.get(0).parallelFraction));
        AmdahlExperiment.Config p4 = r.configs.get(2);
        assertTrue("speedup p=4: " + p4.meanSpeedup, p4.meanSpeedup > 1.8 && p4.meanSpeedup < 3.6);
        assertEquals(0.8, p4.parallelFraction, 0.2);
        assertTrue(counter.get() >= 8 * 5 * 3);    // todos os itens foram processados em todas as repetições
        assertTrue(r.markdown().contains("Fração paralelizável"));
    }

    @Test
    public void todosOsItensSaoProcessadosUmaVezPorExecucao() {
        final int[] seen = new int[10];
        AmdahlExperiment.Workload w = new AmdahlExperiment.Workload() {
            public int size() { return 10; }
            public void process(int i) { synchronized (seen) { seen[i]++; } }
            public void merge() { }
        };
        AmdahlExperiment.runOnce(w, 3);
        for (int v : seen) {
            assertEquals(1, v);
        }
    }

    @Test
    public void exigeAoMenosDuasRepeticoes() {
        try {
            new AmdahlExperiment(1);
            assertTrue("devia recusar 1 repetição", false);
        } catch (IllegalArgumentException expected) {
            // esperado: sem repetição não há dispersão
        }
    }
}
