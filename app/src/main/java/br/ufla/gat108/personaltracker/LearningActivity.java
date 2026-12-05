package br.ufla.gat108.personaltracker;

import android.os.Bundle;

import androidx.activity.EdgeToEdge;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import br.ufla.gat108.personaltracker.databinding.ActivityLearningBinding;
import br.ufla.gat108.personaltracker.domain.Fix;
import br.ufla.gat108.personaltracker.io.GpsLoggerCsvReader;
import br.ufla.gat108.personaltracker.learning.LearningConfig;
import br.ufla.gat108.personaltracker.learning.LearningRunner;

import java.io.File;
import java.io.FileInputStream;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Aprendizado de lugares e predição do próximo lugar (capacidade 7). Lê os CSVs do GPSLogger da
 * pasta de arquivos do app (.../files/gpslogger/), aprende os lugares recorrentes com memória
 * constante e mostra a predição nos dias retidos. Os CSVs não vão para o repositório: no emulador
 * entram com "adb push". A leitura e o cálculo rodam fora da thread de interface.
 */
public class LearningActivity extends AppCompatActivity {

    private ActivityLearningBinding binding;
    private final ExecutorService io = Executors.newSingleThreadExecutor();

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        binding = ActivityLearningBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());
        ViewCompat.setOnApplyWindowInsetsListener(binding.getRoot(), (v, insets) -> {
            Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom);
            return insets;
        });
        binding.learnButton.setOnClickListener(v -> runLearning());
        File dir = dataDir();
        binding.learningText.setText(getString(R.string.learning_where, dir.getAbsolutePath()));
    }

    private File dataDir() {
        File base = getExternalFilesDir(null);
        if (base == null) {
            base = getFilesDir();
        }
        File dir = new File(base, "gpslogger");
        if (!dir.exists()) {
            dir.mkdirs();
        }
        return dir;
    }

    private void runLearning() {
        binding.learnButton.setEnabled(false);
        binding.learningText.setText(R.string.learning_running);
        final File dir = dataDir();
        io.execute(() -> {
            String out;
            try {
                File[] csvs = dir.listFiles((d, name) -> name.toLowerCase().endsWith(".csv"));
                if (csvs == null || csvs.length == 0) {
                    out = getString(R.string.learning_empty, dir.getAbsolutePath());
                } else {
                    Arrays.sort(csvs);
                    List<List<Fix>> files = new ArrayList<>();
                    int unreadable = 0;
                    for (File f : csvs) {
                        try (Reader r = new InputStreamReader(new FileInputStream(f), StandardCharsets.UTF_8)) {
                            files.add(GpsLoggerCsvReader.read(r, 0.114f).getFixes());
                        } catch (IllegalArgumentException | java.io.IOException e) {
                            unreadable++;
                        }
                    }
                    out = LearningRunner.report(files, unreadable, new LearningConfig(), -1, null);
                }
            } catch (RuntimeException e) {
                out = "Erro: " + e;
            }
            final String text = out;
            runOnUiThread(() -> {
                binding.learningText.setText(text);
                binding.learnButton.setEnabled(true);
            });
        });
    }

    @Override
    protected void onDestroy() {
        io.shutdown();
        super.onDestroy();
    }
}
