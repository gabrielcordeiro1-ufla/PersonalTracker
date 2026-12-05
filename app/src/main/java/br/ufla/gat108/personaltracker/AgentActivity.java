package br.ufla.gat108.personaltracker;

import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;

import androidx.activity.EdgeToEdge;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import br.ufla.gat108.personaltracker.acquisition.FixFactory;
import br.ufla.gat108.personaltracker.agent.AgentLoop;
import br.ufla.gat108.personaltracker.agent.AgentState;
import br.ufla.gat108.personaltracker.agent.AgentStats;
import br.ufla.gat108.personaltracker.agent.InferenceEngine;
import br.ufla.gat108.personaltracker.agent.SimulatedModelEngine;
import br.ufla.gat108.personaltracker.databinding.ActivityAgentBinding;
import br.ufla.gat108.personaltracker.domain.Fix;
import br.ufla.gat108.personaltracker.fault.FaultSpec;
import br.ufla.gat108.personaltracker.io.GpsLoggerCsvReader;
import br.ufla.gat108.personaltracker.replay.AgentReplay;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Tela do agente: reproduz o trajeto gravado com 3 saltos de 40 m injetados (semente fixa) e mostra,
 * janela a janela, o que o agente percebeu, qual motor decidiu e a chamada de ferramenta em JSON.
 * Os botões mostram: só com regras; com um modelo SIMULADO (que erra o formato de vez em quando e
 * cai no recuo seguro); e com o modelo REMOVIDO em execução, com o sistema seguindo.
 */
public class AgentActivity extends AppCompatActivity {

    private static final long SEED = 20261019L;
    private static final int WINDOW = 30;
    private static final long STEP_MS = 700L;
    private static final int REMOVE_AT_WINDOW = 4;

    private ActivityAgentBinding binding;
    private final ExecutorService executor = Executors.newSingleThreadExecutor();
    private final Handler ui = new Handler(Looper.getMainLooper());

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        binding = ActivityAgentBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());
        ViewCompat.setOnApplyWindowInsetsListener(binding.getRoot(), (v, insets) -> {
            Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom);
            return insets;
        });

        binding.runRulesButton.setOnClickListener(v -> run("só RuleEngine (sem modelo)", null, 0));
        binding.runModelButton.setOnClickListener(v ->
                run("modelo SIMULADO com 25% de saídas malformadas", new SimulatedModelEngine(SEED, 0.25, 0), 0));
        binding.removeModelButton.setOnClickListener(v ->
                run("modelo SIMULADO, REMOVIDO na janela " + REMOVE_AT_WINDOW, new SimulatedModelEngine(SEED, 0.0, 0),
                        REMOVE_AT_WINDOW));
    }

    @Override
    protected void onDestroy() {
        executor.shutdownNow();
        ui.removeCallbacksAndMessages(null);
        super.onDestroy();
    }

    private void run(String label, InferenceEngine model, int removeAtWindow) {
        setButtonsEnabled(false);
        binding.agentText.setText(getString(R.string.replay_running));
        executor.execute(() -> {
            AgentLoop agent = null;
            try {
                List<Fix> track = loadTrack();
                agent = new AgentLoop(model, new AgentState(), 500, System::currentTimeMillis);
                AgentReplay.Report report = new AgentReplay().run(track, FaultSpec.none().withJumps(3, 40.0),
                        SEED, WINDOW, agent, removeAtWindow);
                showLines(format(report, label, agent.state()));
            } catch (IOException | RuntimeException e) {
                ui.post(() -> {
                    binding.agentText.setText("Erro no ensaio: " + e);
                    setButtonsEnabled(true);
                });
            } finally {
                if (agent != null) {
                    agent.close();
                }
            }
        });
    }

    private List<Fix> loadTrack() throws IOException {
        try (InputStream in = getResources().openRawResource(R.raw.walk_demo);
             Reader reader = new InputStreamReader(in, StandardCharsets.UTF_8)) {
            return GpsLoggerCsvReader.read(reader, FixFactory.DEFAULT_SPEED_ACCURACY).getFixes();
        }
    }

    private static List<String> format(AgentReplay.Report r, String label, AgentState state) {
        List<String> lines = new ArrayList<>();
        lines.add(String.format(Locale.US, "Agente: %s | semente %d", label, r.seed));
        lines.add("Saltos injetados nos fixes: " + (r.injected.isEmpty() ? "-" : r.injected.toString()));
        lines.add("");
        for (AgentReplay.Step s : r.steps) {
            if (s.modelRemovedHere) {
                lines.add(">>> MODELO REMOVIDO EM EXECUÇÃO: o sistema segue pelo RuleEngine <<<");
            }
            lines.add(String.format(Locale.US, "Janela %d | z máx %.1f | qui²/gl %.2f | removidos %d | acurácia %.0f m",
                    s.window, s.context.maxNormalizedResidual, s.context.normalizedChiSquare,
                    s.context.removedCount, s.context.meanAccuracyMeters));
            lines.add("  decidiu: " + s.decision.engine + (s.decision.abstained ? "  (ABSTENÇÃO)" : ""));
            lines.add("  chamada: " + s.decision.callJson);
            if (s.decision.fallbackReason != null) {
                lines.add("  recuo seguro: " + s.decision.fallbackReason);
            }
        }
        AgentStats.Snapshot st = r.stats;
        lines.add("");
        lines.add(String.format(Locale.US,
                "Resumo: %d decisões | motor chamado %d vezes | saídas inválidas %d | recuos %d | abstenções %d | erros %d",
                st.decisions, st.primaryAttempts, st.invalidOutputs, st.fallbacks, st.abstentions, st.errors));
        lines.add(String.format(Locale.US, "Limiar do detector agora: %.1f | alertas: %d",
                state.getThreshold(), state.getAlerts()));
        return lines;
    }

    private void showLines(List<String> lines) {
        StringBuilder shown = new StringBuilder();
        for (int i = 0; i < lines.size(); i++) {
            final String line = lines.get(i);
            final boolean last = i == lines.size() - 1;
            ui.postDelayed(() -> {
                if (shown.length() > 0) {
                    shown.append('\n');
                }
                shown.append(line);
                binding.agentText.setText(shown.toString());
                if (last) {
                    setButtonsEnabled(true);
                }
            }, (long) i * STEP_MS / 4);
        }
    }

    private void setButtonsEnabled(boolean enabled) {
        binding.runRulesButton.setEnabled(enabled);
        binding.runModelButton.setEnabled(enabled);
        binding.removeModelButton.setEnabled(enabled);
    }
}
