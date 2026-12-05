package br.ufla.gat108.personaltracker.evidence;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import br.ufla.gat108.personaltracker.domain.Event;
import br.ufla.gat108.personaltracker.fleet.FleetNode;
import br.ufla.gat108.personaltracker.fleet.FusedAlert;
import br.ufla.gat108.personaltracker.fleet.PairingKey;
import br.ufla.gat108.personaltracker.fleet.SecureCodec;
import br.ufla.gat108.personaltracker.persistence.EncryptedEventRepository;
import br.ufla.gat108.personaltracker.persistence.EncryptedEventRow;
import br.ufla.gat108.personaltracker.persistence.InMemoryRecordStore;
import br.ufla.gat108.personaltracker.security.AesGcmVault;
import br.ufla.gat108.personaltracker.thermal.ThermalController;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.security.SecureRandom;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.function.LongSupplier;

import javax.crypto.AEADBadTagException;

import org.junit.Test;

/**
 * Capacidade 9: registro cifrado e decifrado, IV variável, adulteração detectada, curva
 * temperatura x período e tabela da frota (deriva medida e evento fundido, antes e depois).
 * Reproduz com ./gradlew cleanTest test; a saída é app/build/evidence/cap9_evidencias.md.
 */
public class Cap9EvidenceTest {

    private static String hex(byte[] b, int max) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < Math.min(b.length, max); i++) {
            sb.append(String.format("%02x", b[i]));
        }
        return b.length > max ? sb + "…" : sb.toString();
    }

    private static LongSupplier skewed(long offsetMs) {
        return () -> System.currentTimeMillis() + offsetMs;
    }

    @Test
    public void evidenciasDaCapacidade9() throws Exception {
        StringBuilder md = new StringBuilder("# Evidências da capacidade 9: criptografia, malha térmica e frota\n\n");

        // ------------------------------------------------------------------ segurança
        byte[] raw = new byte[32];
        new SecureRandom().nextBytes(raw);
        AesGcmVault vault = AesGcmVault.fromBytes(raw);
        InMemoryRecordStore store = new InMemoryRecordStore();
        EncryptedEventRepository repo = new EncryptedEventRepository(vault, store);
        Event event = new Event(Event.Type.GROSS_ERROR, 1_700_000_000_000L, -21.2255, -44.9782, "salto de 47 m");
        repo.save(event);
        repo.save(event);
        EncryptedEventRow row = store.all().get(0);
        EncryptedEventRow row2 = store.all().get(1);
        Event back = repo.loadAll().get(0);

        md.append("## 1. Registro cifrado e o mesmo registro decifrado\n\n");
        md.append("Cifra: AES-256-GCM, IV aleatório de 12 bytes por cifragem, tag de 128 bits, dados associados (AAD) = tipo|instante|campo. ")
          .append("Formato do blob: `[tamanho do IV][IV][texto cifrado + tag]`.\n\n");
        md.append("| Campo | Como fica no disco | Decifrado |\n|---|---|---|\n");
        md.append(String.format(Locale.US, "| tipo | `%s` (em claro) | %s |%n", row.type, back.getType()));
        md.append(String.format(Locale.US, "| instante | `%d` (em claro) | %d |%n", row.timestamp, back.getTimestamp()));
        md.append(String.format(Locale.US, "| latitude | `%s` (%d bytes) | %.4f |%n", hex(row.latitude, 24), row.latitude.length, back.getLatitude()));
        md.append(String.format(Locale.US, "| longitude | `%s` (%d bytes) | %.4f |%n", hex(row.longitude, 24), row.longitude.length, back.getLongitude()));
        md.append(String.format(Locale.US, "| detalhe | `%s` (%d bytes) | %s |%n", hex(row.detail, 24), row.detail.length, back.getDetail()));
        md.append("\nO MESMO evento gravado uma segunda vez, com outro IV, dá outro blob:\n\n");
        md.append(String.format(Locale.US, "| | IV | latitude cifrada |%n|---|---|---|%n| 1ª gravação | `%s` | `%s` |%n| 2ª gravação | `%s` | `%s` |%n",
                hex(Arrays.copyOfRange(row.latitude, 1, 13), 12), hex(row.latitude, 24),
                hex(Arrays.copyOfRange(row2.latitude, 1, 13), 12), hex(row2.latitude, 24)));

        int n = 10_000;
        Set<String> ivs = new HashSet<>();
        byte[] plain = "dado".getBytes(StandardCharsets.UTF_8);
        for (int i = 0; i < n; i++) {
            ivs.add(hex(Arrays.copyOfRange(vault.encrypt(plain), 1, 13), 12));
        }
        md.append(String.format(Locale.US, "%n**IV variável:** %d cifragens do mesmo texto, %d IVs distintos.%n", n, ivs.size()));

        byte[] blob = vault.encrypt(plain);
        int detected = 0;
        for (int pos = 0; pos < blob.length; pos++) {
            byte[] bad = blob.clone();
            bad[pos] ^= 1;
            try {
                vault.decrypt(bad);
            } catch (AEADBadTagException e) {
                detected++;
            }
        }
        md.append(String.format(Locale.US, "**Adulteração:** alterar 1 bit em cada uma das %d posições do blob: %d decifragens recusadas.%n%n", blob.length, detected));

        // ------------------------------------------------------------------ térmica
        md.append("## 2. Curva da grandeza física contra o parâmetro que ela reconfigura\n\n");
        md.append("Temperatura do aparelho (°C) contra o período mínimo de amostragem. O agente pede 1000 ms; o período efetivo é o maior entre o pedido e o mínimo térmico. Histerese de 2 °C.\n\n");
        md.append("| Temperatura (°C) | Subindo: nível | Subindo: período efetivo (ms) | Descendo: nível | Descendo: período efetivo (ms) |\n|---|---|---|---|---|\n");
        ThermalController up = new ThermalController();
        ThermalController down = new ThermalController();
        for (int t = 30; t <= 48; t++) {
            up.update(t);
        }
        // percorre de 48 para 30 já "quente", para mostrar a histerese na descida
        down.update(48);
        ThermalController.Level[] upLevel = new ThermalController.Level[19];
        ThermalController.Level[] downLevel = new ThermalController.Level[19];
        ThermalController u = new ThermalController();
        for (int t = 30; t <= 48; t++) {
            upLevel[t - 30] = u.update(t);
        }
        for (int t = 48; t >= 30; t--) {
            downLevel[t - 30] = down.update(t);
        }
        for (int t = 30; t <= 48; t++) {
            ThermalController.Level a = upLevel[t - 30];
            ThermalController.Level d = downLevel[t - 30];
            int pa = ThermalController.effectivePeriodMs(1000, a);
            int pd = ThermalController.effectivePeriodMs(1000, d);
            md.append(String.format(Locale.US, "| %d | %s | %s | %s | %s |%n", t, a, pa == 0 ? "pausado" : pa, d, pd == 0 ? "pausado" : pd));
        }
        md.append("\nPeríodo 0 = aquisição pausada (proteção do aparelho), retomada ao esfriar abaixo de 43 °C.\n\n");

        // ------------------------------------------------------------------ frota
        md.append("## 3. Frota: deriva de relógio medida e evento fundido\n\n");
        long skewA = 12_000;
        long skewB = -8_000;
        String pass = "senha-de-evidencia-1";
        FleetNode hub = new FleetNode("H", skewed(0), new SecureCodec(PairingKey.fromPassphrase(pass)));
        FleetNode a = new FleetNode("A", skewed(skewA), new SecureCodec(PairingKey.fromPassphrase(pass)));
        FleetNode b = new FleetNode("B", skewed(skewB), new SecureCodec(PairingKey.fromPassphrase(pass)));
        try {
            int port = hub.startHub(0);
            FleetNode.SyncResult sa = a.syncWith("127.0.0.1", port, 5);
            FleetNode.SyncResult sb = b.syncWith("127.0.0.1", port, 5);

            md.append("Três nós sobre a interface de loopback, relógios propositalmente errados; troca cifrada com chave derivada de senha (PBKDF2); hub = referência.\n\n");
            md.append("| Nó | Relógio simulado (vs. verdadeiro) | Deriva real (hub − nó) | Deriva medida | Erro | Atraso ida e volta |\n|---|---|---|---|---|---|\n");
            md.append(String.format(Locale.US, "| H (hub) | 0 ms | 0 ms | 0 ms | 0 ms | - |%n"));
            md.append(String.format(Locale.US, "| A | %+d ms | %d ms | %d ms | %d ms | %d ms |%n", skewA, -skewA, sa.offsetMs, Math.abs(sa.offsetMs + skewA), sa.roundTripMs));
            md.append(String.format(Locale.US, "| B | %+d ms | %d ms | %d ms | %d ms | %d ms |%n", skewB, -skewB, sb.offsetMs, Math.abs(sb.offsetMs + skewB), sb.roundTripMs));

            long t = System.currentTimeMillis();
            hub.report(Event.Type.GROSS_ERROR, t + 40, -21.2255, -44.9782);
            a.report(Event.Type.GROSS_ERROR, t + 120 + skewA, -21.2255, -44.9782);
            b.report(Event.Type.GROSS_ERROR, t - 60 + skewB, -21.2255, -44.9782);
            a.push("127.0.0.1", port);
            b.push("127.0.0.1", port);

            List<FusedAlert> before = hub.fuse(5000, 2, false);
            List<FusedAlert> after = hub.fuse(5000, 2, true);

            md.append("\nO mesmo evento físico (erro grosseiro, em T) visto pelos três nós, cada um no seu relógio. Janela de fusão: 5 s; tolerância de posição: 2 células (~220 m).\n\n");
            md.append("**Antes** (instantes brutos de cada nó):\n\n| Alerta | Tipo | Instante (ms, relógio do nó) | Nós |\n|---|---|---|---|\n");
            for (int i = 0; i < before.size(); i++) {
                FusedAlert f = before.get(i);
                md.append(String.format(Locale.US, "| %d | %s | T%+d | %s |%n", i + 1, f.type, f.timeMs - t, f.nodes));
            }
            md.append("\n**Depois** (deriva medida aplicada):\n\n| Alerta | Tipo | Instante (ms, relógio do hub) | Nós | Confirmado |\n|---|---|---|---|---|\n");
            for (int i = 0; i < after.size(); i++) {
                FusedAlert f = after.get(i);
                md.append(String.format(Locale.US, "| %d | %s | T%+d | %s | %s |%n", i + 1, f.type, f.timeMs - t, f.nodes, f.confirmed() ? "sim, por " + f.nodes.size() + " nós" : "não"));
            }

            assertEquals(3, before.size());
            assertEquals(1, after.size());
            assertEquals(3, after.get(0).nodes.size());
            assertTrue(Math.abs(sa.offsetMs + skewA) <= 25 && Math.abs(sb.offsetMs + skewB) <= 25);
        } finally {
            hub.close();
            a.close();
            b.close();
        }

        Path dir = Paths.get(System.getProperty("user.dir"), "build", "evidence");
        Files.createDirectories(dir);
        Files.write(dir.resolve("cap9_evidencias.md"), md.toString().getBytes(StandardCharsets.UTF_8));
        System.out.println(md);

        assertEquals(n, ivs.size());
        assertEquals(blob.length, detected);
    }
}
