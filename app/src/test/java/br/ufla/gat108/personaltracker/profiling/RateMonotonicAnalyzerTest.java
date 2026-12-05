package br.ufla.gat108.personaltracker.profiling;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import org.junit.Test;

public class RateMonotonicAnalyzerTest {

    private static final long MS = 1_000_000L;

    private static TaskSpec task(String name, long periodMs, long computationMs) {
        return TaskSpec.implicitDeadline(name, periodMs * MS, computationMs * MS, 0L);
    }

    @Test
    public void exemploClassicoDeBurnsEWellingsTemOsTemposDeRespostaConhecidos() {
        // a(T=10, C=3), b(T=15, C=3), c(T=40, C=5): R = 3, 6, 14
        RateMonotonicAnalyzer.Result r = new RateMonotonicAnalyzer().analyze(
                Arrays.asList(task("c", 40, 5), task("a", 10, 3), task("b", 15, 3)));   // fora de ordem de propósito

        assertTrue(r.schedulable);
        assertEquals("a", r.rows.get(0).name);
        assertEquals(1, r.rows.get(0).priority);
        assertEquals(3 * MS, r.rows.get(0).responseNanos);
        assertEquals(6 * MS, r.rows.get(1).responseNanos);
        assertEquals(14 * MS, r.rows.get(2).responseNanos);
        assertEquals(0.3 + 0.2 + 0.125, r.utilization, 1e-9);
        assertTrue(r.conclusion.startsWith("Conjunto ESCALONÁVEL"));
    }

    @Test
    public void utilizacaoIgualAUmNaoGaranteEscalonabilidade() {
        // (T=4, C=2) e (T=6, C=3): U = 1,0, mas o tempo de resposta da segunda passa de 6
        RateMonotonicAnalyzer.Result r = new RateMonotonicAnalyzer().analyze(
                Arrays.asList(task("a", 4, 2), task("b", 6, 3)));

        assertFalse(r.schedulable);
        assertTrue(r.rows.get(0).meetsDeadline);
        assertFalse(r.rows.get(1).meetsDeadline);
        assertTrue(r.rows.get(1).responseNanos > 6 * MS);
        assertTrue(r.conclusion.startsWith("Conjunto NÃO escalonável"));
        assertTrue(r.conclusion.contains("'b'"));
    }

    @Test
    public void bloqueioAumentaOTempoDeRespostaEPodeReprovar() {
        TaskSpec a = new TaskSpec("a", 10 * MS, 10 * MS, 3 * MS, 0L, 0L);
        TaskSpec bSemBloqueio = new TaskSpec("b", 15 * MS, 15 * MS, 3 * MS, 0L, 0L);
        TaskSpec bComBloqueio = new TaskSpec("b", 15 * MS, 15 * MS, 3 * MS, 5 * MS, 0L);

        RateMonotonicAnalyzer analyzer = new RateMonotonicAnalyzer();
        long semBloqueio = analyzer.analyze(Arrays.asList(a, bSemBloqueio)).rows.get(1).responseNanos;
        long comBloqueio = analyzer.analyze(Arrays.asList(a, bComBloqueio)).rows.get(1).responseNanos;

        assertEquals(6 * MS, semBloqueio);
        assertEquals(14 * MS, comBloqueio);   // w: 8 -> 11 -> 14 -> 14 (3 + 5 + ceil(w/10) * 3)
    }

    @Test
    public void jitterDeLiberacaoDeTarefaDeMaiorPrioridadeAumentaAInterferencia() {
        TaskSpec a = new TaskSpec("a", 10 * MS, 10 * MS, 3 * MS, 0L, 8 * MS);   // jitter de 8 ms
        TaskSpec b = new TaskSpec("b", 40 * MS, 40 * MS, 5 * MS, 0L, 0L);

        long withJitter = new RateMonotonicAnalyzer().analyze(Arrays.asList(a, b)).rows.get(1).responseNanos;
        TaskSpec aNoJitter = new TaskSpec("a", 10 * MS, 10 * MS, 3 * MS, 0L, 0L);
        long noJitter = new RateMonotonicAnalyzer().analyze(Arrays.asList(aNoJitter, b)).rows.get(1).responseNanos;

        assertTrue(withJitter > noJitter);
    }

    @Test
    public void umaTarefaSoTemRespostaIgualAoSeuCi() {
        RateMonotonicAnalyzer.Result r = new RateMonotonicAnalyzer().analyze(
                Arrays.asList(TaskSpec.implicitDeadline("aquisicao", 1_000 * MS, 929_000L, 0L)));

        assertTrue(r.schedulable);
        assertEquals(929_000L, r.rows.get(0).responseNanos);
        assertEquals(0.000929, r.utilization, 1e-9);
    }

    @Test
    public void empateDePeriodoMantemAOrdemDaLista() {
        RateMonotonicAnalyzer.Result r = new RateMonotonicAnalyzer().analyze(
                Arrays.asList(task("primeira", 100, 10), task("segunda", 100, 10)));

        assertEquals("primeira", r.rows.get(0).name);
        assertEquals(10 * MS, r.rows.get(0).responseNanos);
        assertEquals(20 * MS, r.rows.get(1).responseNanos);   // sofre a interferência da primeira
    }

    @Test
    public void limiteDeLiuELaylandBateComOsValoresConhecidos() {
        RateMonotonicAnalyzer analyzer = new RateMonotonicAnalyzer();
        assertEquals(1.0, analyzer.analyze(Arrays.asList(task("a", 10, 1))).liuLaylandBound, 1e-9);
        assertEquals(0.8284, analyzer.analyze(Arrays.asList(task("a", 10, 1), task("b", 20, 1))).liuLaylandBound, 1e-4);
        List<TaskSpec> three = new ArrayList<>(Arrays.asList(task("a", 10, 1), task("b", 20, 1), task("c", 30, 1)));
        assertEquals(0.7798, analyzer.analyze(three).liuLaylandBound, 1e-4);
    }

    @Test
    public void escalonavelAcimaDoLimiteDeLiuELaylandEhExplicadoNaConclusao() {
        // U = 0,3 + 0,2 + 0,3 = 0,8 > 0,7798, mas o tempo de resposta cumpre: (T=10,C=3), (T=15,C=3), (T=40,C=12)
        RateMonotonicAnalyzer.Result r = new RateMonotonicAnalyzer().analyze(
                Arrays.asList(task("a", 10, 3), task("b", 15, 3), task("c", 40, 12)));

        assertTrue(r.utilization > r.liuLaylandBound);
        assertTrue(r.schedulable);
        assertTrue(r.conclusion.contains("apenas suficiente"));
    }

    @Test
    public void entradaInvalidaLancaExcecao() {
        RateMonotonicAnalyzer analyzer = new RateMonotonicAnalyzer();
        assertThrows(IllegalArgumentException.class, () -> analyzer.analyze(null));
        assertThrows(IllegalArgumentException.class, () -> analyzer.analyze(new ArrayList<TaskSpec>()));
        assertThrows(IllegalArgumentException.class, () -> TaskSpec.implicitDeadline("x", 0L, 1L, 0L));
        assertThrows(IllegalArgumentException.class, () -> TaskSpec.implicitDeadline("x", 10L, -1L, 0L));
        assertThrows(IllegalArgumentException.class, () -> new TaskSpec("x", 10L, 20L, 1L, 0L, 0L));   // prazo > período
        assertThrows(IllegalArgumentException.class, () -> TaskSpec.implicitDeadline("", 10L, 1L, 0L));
    }

    @Test
    public void formatoMostraMicrosOuMilissegundos() {
        assertEquals("929 µs", RateMonotonicAnalyzer.format(929_000L));
        assertEquals("1.500 ms", RateMonotonicAnalyzer.format(1_500_000L));
    }
}
