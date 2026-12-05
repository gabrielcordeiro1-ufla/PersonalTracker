package br.ufla.gat108.personaltracker;

import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;

import androidx.activity.EdgeToEdge;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import br.ufla.gat108.personaltracker.acquisition.AcquisitionCounters;
import br.ufla.gat108.personaltracker.databinding.ActivityPerformanceBinding;
import br.ufla.gat108.personaltracker.profiling.Profiler;
import br.ufla.gat108.personaltracker.profiling.RateMonotonicAnalyzer;
import br.ufla.gat108.personaltracker.profiling.TaskSpec;
import br.ufla.gat108.personaltracker.service.AcquisitionRuntime;
import br.ufla.gat108.personaltracker.thermal.ThermalMonitor;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Painel de desempenho: a tabela de tarefas com período, prazo, prioridade, Ci medido (mediana,
 * percentis, máximo e desvio), bloqueio medido, tempo de resposta calculado e a conclusão de
 * escalonabilidade. Atualiza uma vez por segundo com o que o Profiler mediu na sessão em curso.
 */
public class PerformanceActivity extends AppCompatActivity {

    private static final long PERIOD_NANOS = 1_000_000_000L;
    /** Tarefas periódicas medidas, na ordem de desempate das prioridades (empate de período). */
    private static final String[] TASKS = {"aquisicao", "tela"};

    private ActivityPerformanceBinding binding;
    private final Handler ui = new Handler(Looper.getMainLooper());
    private final Runnable refresh = new Runnable() {
        @Override
        public void run() {
            render();
            ui.postDelayed(this, 1000L);
        }
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        binding = ActivityPerformanceBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());
        ViewCompat.setOnApplyWindowInsetsListener(binding.getRoot(), (v, insets) -> {
            Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom);
            return insets;
        });
    }

    @Override
    protected void onResume() {
        super.onResume();
        ui.post(refresh);
    }

    @Override
    protected void onPause() {
        ui.removeCallbacks(refresh);
        super.onPause();
    }

    private void render() {
        Profiler profiler = AcquisitionRuntime.profiler();
        long blocking = AcquisitionRuntime.buffer().maxLockHoldNanos();

        List<TaskSpec> specs = new ArrayList<>();
        for (String name : TASKS) {
            Profiler.Stats s = profiler.stats(name);
            if (s != null) {
                // Ci de projeto = máximo medido (conservador); B = maior tempo com o lock tomado
                specs.add(TaskSpec.implicitDeadline(name, PERIOD_NANOS, s.maxNanos, blocking));
            }
        }
        if (specs.isEmpty()) {
            binding.performanceText.setText("Sem medidas ainda. Inicie a aquisição na tela principal e volte aqui.");
            return;
        }

        RateMonotonicAnalyzer.Result result = new RateMonotonicAnalyzer().analyze(specs);
        StringBuilder sb = new StringBuilder();
        sb.append(String.format(Locale.US, "%-10s %5s %3s | %5s %5s %5s %5s %5s | %5s %6s  %s%n",
                "tarefa", "T(ms)", "pri", "med", "p95", "p99", "max", "desv", "B", "R", "prazo"));
        sb.append("(tempos em microssegundos)\n");
        for (RateMonotonicAnalyzer.Row row : result.rows) {
            Profiler.Stats s = profiler.stats(row.name);
            sb.append(String.format(Locale.US, "%-10s %5.0f %3d | %5d %5d %5d %5d %5.0f | %5d %6d  %s%n",
                    row.name, row.periodNanos / 1e6, row.priority,
                    s.p50Nanos / 1000L, s.p95Nanos / 1000L, s.p99Nanos / 1000L, s.maxNanos / 1000L,
                    s.stdNanos / 1e3, row.blockingNanos / 1000L, row.responseNanos / 1000L,
                    row.meetsDeadline ? "ok" : "PERDE"));
        }
        sb.append('\n').append(result.conclusion).append("\n\n");

        AcquisitionCounters.Snapshot c = AcquisitionRuntime.counters().snapshot();
        sb.append(String.format(Locale.US, "Ciclos medidos: %d%n", c.cycles));
        sb.append(String.format(Locale.US, "Jitter do período: mín %.1f ms, máx %.1f ms%n", c.minIntervalMs, c.maxIntervalMs));
        ThermalMonitor th = AcquisitionRuntime.thermal();
        sb.append("\nMalha térmica (lida a cada 10 s)\n");
        sb.append(Double.isNaN(th.temperatureC()) ? "Temperatura: sem leitura ainda\n"
                : String.format(Locale.US, "Temperatura: %.1f °C | nível %s%n", th.temperatureC(), th.level()));
        sb.append(String.format(Locale.US, "Período pedido: %d ms | efetivo: %s%n",
                AcquisitionRuntime.requestedPeriodMs(), th.effectivePeriodMs() == 0 ? "PAUSADO" : th.effectivePeriodMs() + " ms"));
        for (String line : th.log()) {
            sb.append("  ").append(line).append('\n');
        }
        sb.append("\nCi de projeto = máximo medido. B = maior tempo que o lock do buffer ficou tomado. "
                + "R = tempo de resposta calculado (prioridade fixa, Rate Monotonic).");
        binding.performanceText.setText(sb.toString());
    }
}
