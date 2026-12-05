package br.ufla.gat108.personaltracker;

import android.os.Bundle;

import androidx.activity.EdgeToEdge;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import br.ufla.gat108.personaltracker.databinding.ActivitySecurityBinding;
import br.ufla.gat108.personaltracker.domain.Event;
import br.ufla.gat108.personaltracker.persistence.EncryptedEventRepository;
import br.ufla.gat108.personaltracker.persistence.EncryptedEventRow;
import br.ufla.gat108.personaltracker.persistence.SecurityDemo;
import br.ufla.gat108.personaltracker.persistence.SqliteRecordStore;
import br.ufla.gat108.personaltracker.security.AesGcmVault;
import br.ufla.gat108.personaltracker.security.KeystoreKeys;

import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Tela de segurança: grava um evento cifrado (AES-256-GCM, chave no Android Keystore) no SQLite e mostra
 * os bytes que ficam no disco ao lado do que o app lê. Também adultera 1 bit para mostrar a detecção.
 * Keystore e SQLite rodam fora da thread de interface.
 */
public class SecurityActivity extends AppCompatActivity {

    private static final String KEY_ALIAS = "personaltracker-events";

    private ActivitySecurityBinding binding;
    private final ExecutorService io = Executors.newSingleThreadExecutor();
    private SqliteRecordStore store;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        binding = ActivitySecurityBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());
        ViewCompat.setOnApplyWindowInsetsListener(binding.getRoot(), (v, insets) -> {
            Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom);
            return insets;
        });
        store = new SqliteRecordStore(getApplicationContext());

        binding.saveButton.setOnClickListener(v -> run(() -> {
            AesGcmVault vault = KeystoreKeys.openVault(KEY_ALIAS);
            new EncryptedEventRepository(vault, store).save(new Event(
                    Event.Type.STOP, System.currentTimeMillis(), -21.2245, -44.9777, "parada de teste"));
            return "Evento gravado cifrado. Linhas no banco: " + store.count();
        }));
        binding.showButton.setOnClickListener(v -> run(() -> {
            AesGcmVault vault = KeystoreKeys.openVault(KEY_ALIAS);
            return SecurityDemo.describe(store.all(), vault);
        }));
        binding.tamperButton.setOnClickListener(v -> run(() -> {
            AesGcmVault vault = KeystoreKeys.openVault(KEY_ALIAS);
            List<EncryptedEventRow> rows = store.all();
            if (rows.isEmpty()) {
                return "Grave um evento primeiro.";
            }
            return SecurityDemo.tamperDemo(rows.get(rows.size() - 1), vault);
        }));
    }

    private interface Job {
        String call() throws Exception;
    }

    private void run(Job job) {
        binding.securityText.setText("Trabalhando…");
        io.execute(() -> {
            String out;
            try {
                out = job.call();
            } catch (Exception e) {
                out = "Erro: " + e;
            }
            final String text = out;
            runOnUiThread(() -> binding.securityText.setText(text));
        });
    }

    @Override
    protected void onDestroy() {
        io.shutdown();
        store.close();
        super.onDestroy();
    }
}
