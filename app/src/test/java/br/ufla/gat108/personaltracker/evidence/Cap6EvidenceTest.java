package br.ufla.gat108.personaltracker.evidence;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import br.ufla.gat108.personaltracker.acquisition.AcquisitionCounters;
import br.ufla.gat108.personaltracker.acquisition.PeriodicAcquisitionTask;
import br.ufla.gat108.personaltracker.concurrency.CircularTrackBuffer;
import br.ufla.gat108.personaltracker.contracts.FixSource;
import br.ufla.gat108.personaltracker.domain.Fix;
import br.ufla.gat108.personaltracker.profiling.Profiler;
import br.ufla.gat108.personaltracker.profiling.RateMonotonicAnalyzer;
import br.ufla.gat108.personaltracker.profiling.TaskSpec;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicLong;

import org.junit.Test;

/**
 * Capacidade 6: tabela de tarefas com Ci medido e dispersão, tempo de resposta calculado e conclusão
 * de escalonabilidade; e ensaio de prazo sob carga concorrente.
 * Reproduz com ./gradlew cleanTest test; a saída é app/build/evidence/cap6_escalonabilidade.md.
 */
public class Cap6EvidenceTest {

    private static final long MS = 1_000_000L;

    // ---------------- Parte 1: Ci medido no aparelho (registro de 30 minutos) ----------------

    static final class DeviceMeasure {
        Profiler.Stats ci;           // tempo do ciclo
        Profiler.Stats interval;     // intervalo entre ciclos (jitter)
        RateMonotonicAnalyzer.Result analysis;
    }

    static DeviceMeasure measureDevice() throws IOException {
        Profiler profiler = new Profiler();
        InputStream in = Cap6EvidenceTest.class.getResourceAsStream("/data/acquisition_30min.csv");
        try (BufferedReader reader = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8))) {
            reader.readLine();   // cabeçalho
            String line;
            boolean first = true;
            while ((line = reader.readLine()) != null) {
                String[] f = line.split(",");
                double intervalMs = Double.parseDouble(f[2]);
                long cycleMicros = Long.parseLong(f[3]);
                profiler.record("aquisicao", cycleMicros * 1000L);
                if (!first) {                                   // o primeiro ciclo não tem anterior
                    profiler.record("intervalo", Math.round(intervalMs * 1e6));
                }
                first = false;
            }
        }
        DeviceMeasure m = new DeviceMeasure();
        m.ci = profiler.stats("aquisicao");
        m.interval = profiler.stats("intervalo");
        // Ci de projeto = máximo medido (conservador); B = 0: o bloqueio é lido na tela Desempenho
        m.analysis = new RateMonotonicAnalyzer().analyze(java.util.Collections.singletonList(
                TaskSpec.implicitDeadline("aquisicao", 1000 * MS, m.ci.maxNanos, 0L)));
        return m;
    }

    // ---------------- Parte 2: prazo sob carga concorrente (JVM) ----------------

    static final class LoadResult {
        int burners;
        int cycles;
        long misses;
        Profiler.Stats response;
        long maxLockHoldNanos;
        long burnerIterations;
    }

    /** Fonte falsa: um fix por ciclo. */
    private static final class OnePerCycleSource implements FixSource {
        private boolean served;
        private long t;

        @Override
        public Fix acquire() {
            if (served) {
                served = false;
                return null;
            }
            served = true;
            t += 1000;
            return new Fix(t, -21.2255, -44.9782, 1.4f, 3.5f, 0.2f, 90f);
        }
    }

    static LoadResult runLoad(int burnerThreads, int cycles, long periodMs) throws Exception {
        long periodNanos = periodMs * MS;
        CircularTrackBuffer buffer = new CircularTrackBuffer(1024);
        PeriodicAcquisitionTask task = new PeriodicAcquisitionTask(new OnePerCycleSource(), buffer,
                new AcquisitionCounters(), null, System::nanoTime, System::currentTimeMillis);
        Profiler profiler = new Profiler();
        AtomicLong misses = new AtomicLong();
        AtomicLong burnerIterations = new AtomicLong();
        AtomicBoolean stop = new AtomicBoolean(false);

        List<Thread> burners = new ArrayList<>();
        for (int i = 0; i < burnerThreads; i++) {
            Thread t = new Thread(() -> {
                double x = 0.5;
                long n = 0;
                while (!stop.get()) {
                    for (int k = 0; k < 10_000; k++) {
                        x = Math.sin(x) + Math.cos(x) * 1.0000001;
                    }
                    n++;
                    if (x == 42.0) {
                        System.out.print("");   // impede o compilador de descartar o laço
                    }
                }
                burnerIterations.addAndGet(n);
            }, "carga-" + i);
            t.setDaemon(true);
            burners.add(t);
            t.start();
        }

        ScheduledExecutorService executor = Executors.newSingleThreadScheduledExecutor(r -> new Thread(r, "tarefa-periodica"));
        final long start = System.nanoTime();
        final long[] k = {0};
        Runnable probe = () -> {
            long expectedRelease = start + (k[0] + 1) * periodNanos;
            k[0]++;
            task.run();
            long response = System.nanoTime() - expectedRelease;   // liberação prevista até o fim da execução
            profiler.record("resposta", Math.max(0L, response));
            if (response > periodNanos) {                          // prazo = período
                misses.incrementAndGet();
            }
        };
        try {
            executor.scheduleAtFixedRate(probe, periodMs, periodMs, TimeUnit.MILLISECONDS);
            Thread.sleep(periodMs * (cycles + 1));
        } finally {
            executor.shutdownNow();
            stop.set(true);
            for (Thread t : burners) {
                t.join(5000);
            }
        }

        LoadResult r = new LoadResult();
        r.burners = burnerThreads;
        r.cycles = (int) profiler.stats("resposta").count;
        r.misses = misses.get();
        r.response = profiler.stats("resposta");
        r.maxLockHoldNanos = buffer.maxLockHoldNanos();
        r.burnerIterations = burnerIterations.get();
        return r;
    }

    private static String us(double nanos) {
        return String.format(Locale.US, "%.0f", nanos / 1e3);
    }

    @Test
    public void tabelaDeTarefasEPrazoSobCarga() throws Exception {
        DeviceMeasure device = measureDevice();
        int cores = Runtime.getRuntime().availableProcessors();
        runLoad(0, 20, 100);   // aquecimento (compilação JIT), descartado
        LoadResult idle = runLoad(0, 30, 100);
        LoadResult loaded = runLoad(Math.max(2, cores), 60, 100);

        StringBuilder md = new StringBuilder();
        md.append("# Evidência da capacidade 6: instrumentação e escalonabilidade\n\n");

        md.append("## 1. Tabela de tarefas (Ci medido no aparelho, registro de 30 minutos com a tela bloqueada)\n\n");
        md.append("Política: prioridade fixa, Rate Monotonic. Ci de projeto = máximo medido. Prazo = período.\n\n");
        md.append("| Tarefa | Período T (ms) | Prazo D (ms) | Prioridade | Ci mediana (µs) | Ci p95 (µs) | Ci p99 (µs) | Ci máx (µs) | Desvio de Ci (µs) | Bloqueio B (µs) | Resposta R calculada (µs) | Cumpre o prazo |\n");
        md.append("|---|---|---|---|---|---|---|---|---|---|---|---|\n");
        RateMonotonicAnalyzer.Row row = device.analysis.rows.get(0);
        md.append(String.format(Locale.US, "| %s | %.0f | %.0f | %d | %s | %s | %s | %s | %s | %s | %s | %s |%n",
                row.name, row.periodNanos / 1e6, row.deadlineNanos / 1e6, row.priority,
                us(device.ci.p50Nanos), us(device.ci.p95Nanos), us(device.ci.p99Nanos), us(device.ci.maxNanos),
                us(device.ci.stdNanos), us(row.blockingNanos), us(row.responseNanos),
                row.meetsDeadline ? "sim" : "NÃO"));
        md.append(String.format(Locale.US,
                "%nAmostras: %d ciclos. Jitter do período (intervalo entre ciclos): mín %.1f ms, mediana %.1f ms, máx %.1f ms, desvio %.2f ms.%n",
                device.ci.count, device.interval.minNanos / 1e6, device.interval.p50Nanos / 1e6,
                device.interval.maxNanos / 1e6, device.interval.stdNanos / 1e6));
        md.append("\n**Conclusão:** " + device.analysis.conclusion + "\n\n");
        md.append("Observação: B (bloqueio pelo lock do buffer) e as demais tarefas (tela, e as da AV2) são lidos na tela \"Desempenho\" do aplicativo; nesta tabela, que usa só o registro de aquisição, B = 0.\n\n");

        md.append("## 2. Prazo sob carga concorrente (JVM, tarefa de 100 ms, prazo = período)\n\n");
        md.append(String.format(Locale.US, "Processadores disponíveis: %d. A tarefa é a mesma `PeriodicAcquisitionTask`, escrevendo no `CircularTrackBuffer`. Resposta = fim da execução menos a liberação prevista.%n%n", cores));
        md.append("| Situação | Threads de carga | Ciclos | Resposta mediana (µs) | Resposta p99 (µs) | Resposta máx (µs) | Prazos perdidos | Bloqueio máx. no lock (µs) |\n|---|---|---|---|---|---|---|---|\n");
        for (Object[] c : new Object[][]{{"sem carga", idle}, {"com carga", loaded}}) {
            LoadResult r = (LoadResult) c[1];
            md.append(String.format(Locale.US, "| %s | %d | %d | %s | %s | %s | %d | %s |%n", c[0], r.burners, r.cycles,
                    us(r.response.p50Nanos), us(r.response.p99Nanos), us(r.response.maxNanos), r.misses,
                    us(r.maxLockHoldNanos)));
        }
        md.append("\nEste ensaio roda numa JVM de uso geral, sem garantia de tempo real: vale como evidência de que, sob carga, a tarefa cumpre o prazo com folga, não como prova de tempo real rígido.\n");

        Path dir = Paths.get(System.getProperty("user.dir"), "build", "evidence");
        Files.createDirectories(dir);
        Files.write(dir.resolve("cap6_escalonabilidade.md"), md.toString().getBytes(StandardCharsets.UTF_8));
        System.out.println(md);

        // critérios
        assertEquals(2019, device.ci.count);
        assertTrue("Ci máximo " + device.ci.maxNanos, device.ci.maxNanos < 5 * MS);
        assertTrue(device.analysis.schedulable);
        assertTrue("jitter máximo " + device.interval.maxNanos, device.interval.maxNanos < 1010 * MS);
        assertTrue(loaded.burnerIterations > 0);
        assertEquals("prazos perdidos sem carga", 0L, idle.misses);
        assertEquals("prazos perdidos com carga (resposta máx " + loaded.response.maxNanos + " ns)", 0L, loaded.misses);
        assertTrue(loaded.maxLockHoldNanos > 0L);
    }
}
