package br.ufla.gat108.personaltracker.profiling;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import org.junit.Test;

public class ProfilerTest {

    @Test
    public void semAmostrasDevolveNull() {
        assertTrue(new Profiler().stats("x") == null);
        assertTrue(new Profiler().tasks().isEmpty());
    }

    @Test
    public void calculaMediaDesvioMinimoMaximoEPercentisConhecidos() {
        Profiler p = new Profiler();
        for (int i = 1; i <= 100; i++) {
            p.record("t", i * 1000L);   // 1000, 2000, ..., 100000
        }

        Profiler.Stats s = p.stats("t");

        assertEquals(100, s.count);
        assertEquals(50_500.0, s.meanNanos, 1e-6);
        assertEquals(29_011.49, s.stdNanos, 0.01);          // desvio amostral de 1..100, vezes 1000
        assertEquals(1000L, s.minNanos);
        assertEquals(100_000L, s.maxNanos);
        assertEquals(50_000L, s.p50Nanos);
        assertEquals(95_000L, s.p95Nanos);
        assertEquals(99_000L, s.p99Nanos);
    }

    @Test
    public void umaSoAmostraTemDesvioZero() {
        Profiler p = new Profiler();
        p.record("t", 500L);
        assertEquals(0.0, p.stats("t").stdNanos, 1e-12);
        assertEquals(500L, p.stats("t").p99Nanos);
    }

    @Test
    public void memoriaConstanteGuardaSoAJanelaMasContaTudo() {
        Profiler p = new Profiler();
        int total = 50_000;
        for (int i = 0; i < total; i++) {
            p.record("t", i);
        }

        Profiler.Stats s = p.stats("t");

        assertEquals(total, s.count);
        assertEquals(Profiler.WINDOW, s.windowCount);
        assertEquals(0L, s.minNanos);                       // mínimo e máximo valem para todas as amostras
        assertEquals(total - 1L, s.maxNanos);
        assertEquals((total - 1) / 2.0, s.meanNanos, 1e-6);
        assertTrue(s.p50Nanos >= total - Profiler.WINDOW);  // percentis valem para as últimas amostras
    }

    @Test
    public void tarefasSaoIndependentesEListadasEmOrdem() {
        Profiler p = new Profiler();
        p.record("b", 1L);
        p.record("a", 2L);
        p.record("a", 4L);

        assertEquals(2, p.tasks().size());
        assertEquals("a", p.tasks().get(0));
        assertEquals(3.0, p.stats("a").meanNanos, 1e-9);
        assertEquals(1.0, p.stats("b").meanNanos, 1e-9);
    }

    @Test
    public void resetApagaTudo() {
        Profiler p = new Profiler();
        p.record("t", 1L);
        p.reset();
        assertTrue(p.stats("t") == null);
    }

    @Test
    public void entradaInvalidaLancaExcecao() {
        Profiler p = new Profiler();
        assertThrows(IllegalArgumentException.class, () -> p.record(null, 1L));
        assertThrows(IllegalArgumentException.class, () -> p.record("", 1L));
        assertThrows(IllegalArgumentException.class, () -> p.record("t", -1L));
    }

    @Test
    public void gravacaoConcorrenteNaoPerdeAmostras() throws Exception {
        Profiler p = new Profiler();
        int threads = 4;
        int each = 5000;
        ExecutorService pool = Executors.newFixedThreadPool(threads);
        try {
            List<Future<?>> futures = new ArrayList<>();
            for (int t = 0; t < threads; t++) {
                futures.add(pool.submit(() -> {
                    for (int i = 0; i < each; i++) {
                        p.record("t", 100L);
                    }
                }));
            }
            for (Future<?> f : futures) {
                f.get(30, TimeUnit.SECONDS);
            }
        } finally {
            pool.shutdownNow();
        }
        assertEquals((long) threads * each, p.stats("t").count);
        assertEquals(100.0, p.stats("t").meanNanos, 1e-9);
    }
}
