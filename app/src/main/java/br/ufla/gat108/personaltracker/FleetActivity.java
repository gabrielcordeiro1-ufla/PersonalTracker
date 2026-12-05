package br.ufla.gat108.personaltracker;

import android.os.Bundle;

import androidx.activity.EdgeToEdge;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import br.ufla.gat108.personaltracker.databinding.ActivityFleetBinding;
import br.ufla.gat108.personaltracker.domain.Event;
import br.ufla.gat108.personaltracker.fleet.FleetNode;
import br.ufla.gat108.personaltracker.fleet.FleetReport;
import br.ufla.gat108.personaltracker.fleet.HostPort;
import br.ufla.gat108.personaltracker.fleet.PairingKey;
import br.ufla.gat108.personaltracker.fleet.SecureCodec;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Tela da frota: cada instância do app é um nó. Um nó vira hub (escuta na porta 8080); os outros
 * sincronizam o relógio, enviam seus eventos e recebem os dos demais. A fusão é mostrada sem e com a
 * correção de relógio. O deslocamento de relógio digitado aqui é SIMULADO (serve para demonstrar a
 * correção com emuladores, que compartilham o relógio do computador).
 *
 * Toda a rede roda fora da thread de interface. Só endereços da rede local são aceitos (ver D-45).
 */
public class FleetActivity extends AppCompatActivity {

    private static final int HUB_PORT = 8080;
    private static final double TEST_LAT = -21.2245;
    private static final double TEST_LON = -44.9777;
    private static final long WINDOW_MS = 5000L;
    private static final int CELL_TOLERANCE = 1;

    private ActivityFleetBinding binding;
    private final ExecutorService io = Executors.newSingleThreadExecutor();
    private FleetNode node;
    private final StringBuilder log = new StringBuilder();

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        binding = ActivityFleetBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());
        ViewCompat.setOnApplyWindowInsetsListener(binding.getRoot(), (v, insets) -> {
            Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom);
            return insets;
        });

        binding.createButton.setOnClickListener(v -> {
            final String id = binding.nodeIdInput.getText().toString().trim();
            final String pass = binding.passwordInput.getText().toString();
            final String offsetText = binding.offsetInput.getText().toString().trim();
            run(() -> {
                if (id.isEmpty()) {
                    throw new IllegalArgumentException("Informe o nome do nó.");
                }
                final long offset = offsetText.isEmpty() ? 0L : Long.parseLong(offsetText);
                if (node != null) {
                    node.close();
                }
                node = new FleetNode(id, () -> System.currentTimeMillis() + offset,
                        new SecureCodec(PairingKey.fromPassphrase(pass)));   // PBKDF2: lento de propósito
                return "Nó \"" + id + "\" criado. Relógio simulado: " + (offset >= 0 ? "+" : "") + offset + " ms.";
            });
        });
        binding.hubButton.setOnClickListener(v -> run(() -> {
            int port = requireNode().startHub(HUB_PORT);
            return "Hub ouvindo na porta " + port + " deste aparelho/emulador.";
        }));
        binding.reportButton.setOnClickListener(v -> run(() -> {
            FleetNode n = requireNode();
            n.report(Event.Type.GROSS_ERROR, System.currentTimeMillis() + simulatedOffset(), TEST_LAT, TEST_LON);
            return "Evento GROSS_ERROR registrado no nó " + n.nodeId() + ".";
        }));
        binding.syncButton.setOnClickListener(v -> {
            final String address = binding.hubInput.getText().toString();
            run(() -> {
                HostPort hp = HostPort.parse(address);
                if (!hp.isLocal()) {
                    throw new SecurityException("Endereço fora da rede local recusado: " + hp.host);
                }
                return FleetReport.formatSync(requireNode().syncWith(hp.host, hp.port, 5));
            });
        });
        binding.pushButton.setOnClickListener(v -> {
            final String address = binding.hubInput.getText().toString();
            run(() -> {
                HostPort hp = HostPort.parse(address);
                requireNode().push(hp.host, hp.port);
                return "Eventos enviados ao hub e recebidos em troca.";
            });
        });
        binding.fuseButton.setOnClickListener(v -> run(() ->
                FleetReport.formatBeforeAfter(requireNode(), WINDOW_MS, CELL_TOLERANCE)));
    }

    private long simulatedOffset() {
        String t = binding.offsetInput.getText().toString().trim();
        return t.isEmpty() ? 0L : Long.parseLong(t);
    }

    private FleetNode requireNode() {
        if (node == null) {
            throw new IllegalStateException("Crie o nó primeiro.");
        }
        return node;
    }

    private interface Job {
        String call() throws Exception;
    }

    private void run(Job job) {
        io.execute(() -> {
            String out;
            try {
                out = job.call();
            } catch (Exception e) {
                out = "Erro: " + e.getClass().getSimpleName() + ": " + e.getMessage();
            }
            final String line = out;
            runOnUiThread(() -> {
                log.insert(0, line + "\n\n");
                binding.fleetText.setText(log.toString());
            });
        });
    }

    @Override
    protected void onDestroy() {
        io.shutdown();
        if (node != null) {
            node.close();
        }
        super.onDestroy();
    }
}
