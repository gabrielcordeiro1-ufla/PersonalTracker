package br.ufla.gat108.personaltracker.fleet;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

import br.ufla.gat108.personaltracker.domain.Event;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.function.LongSupplier;

import org.junit.Test;

/**
 * Frota completa pela interface de loopback: hub e dois nós com os relógios deliberadamente
 * errados (+12 s e -8 s), sincronização de relógio, troca cifrada de eventos e fusão.
 */
public class FleetLoopbackTest {

    private static final String PASS = "senha-de-teste-123";
    private static final String LOCAL = "127.0.0.1";
    private static final double LAT = -21.2255;
    private static final double LON = -44.9782;

    private static LongSupplier skewed(long offsetMs) {
        return () -> System.currentTimeMillis() + offsetMs;
    }

    private static FleetNode node(String id, long skew, String pass) throws Exception {
        return new FleetNode(id, skewed(skew), new SecureCodec(PairingKey.fromPassphrase(pass)));
    }

    @Test
    public void tresNosComRelogiosErradosFundemOMesmoEventoEmUmAlertaSo() throws Exception {
        long trueSkewA = 12_000;
        long trueSkewB = -8_000;
        try (FleetNode hub = node("H", 0, PASS); FleetNode a = node("A", trueSkewA, PASS); FleetNode b = node("B", trueSkewB, PASS)) {
            int port = hub.startHub(0);

            FleetNode.SyncResult sa = a.syncWith(LOCAL, port, 5);
            FleetNode.SyncResult sb = b.syncWith(LOCAL, port, 5);

            // a deriva medida é (hub - nó): -12000 para A e +8000 para B, com erro de poucos ms
            assertTrue("A: " + sa.offsetMs, Math.abs(sa.offsetMs - (-trueSkewA)) <= 25);
            assertTrue("B: " + sb.offsetMs, Math.abs(sb.offsetMs - (-trueSkewB)) <= 25);
            assertTrue(sa.roundTripMs >= 0 && sa.roundTripMs < 200);

            // o MESMO evento físico, no instante verdadeiro T, visto por cada nó no seu relógio
            long t = System.currentTimeMillis();
            hub.report(Event.Type.GROSS_ERROR, t + 40, LAT, LON);
            a.report(Event.Type.GROSS_ERROR, t + 120 + trueSkewA, LAT, LON);
            b.report(Event.Type.GROSS_ERROR, t - 60 + trueSkewB, LAT, LON);
            a.push(LOCAL, port);
            b.push(LOCAL, port);

            List<FusedAlert> before = hub.fuse(5000, 2, false);   // instantes brutos de cada nó
            List<FusedAlert> after = hub.fuse(5000, 2, true);     // deriva medida aplicada

            assertEquals(3, before.size());
            for (FusedAlert x : before) {
                assertEquals(1, x.nodes.size());
            }
            assertEquals(1, after.size());
            FusedAlert fused = after.get(0);
            assertEquals(java.util.Arrays.asList("A", "B", "H"), fused.nodes);
            assertTrue(fused.confirmed());
            assertTrue("hora fundida fora do esperado", Math.abs(fused.timeMs - t) < 300);
        }
    }

    @Test
    public void oNoClienteTambemRecebeOsEventosDosOutros() throws Exception {
        try (FleetNode hub = node("H", 0, PASS); FleetNode a = node("A", 5_000, PASS); FleetNode b = node("B", -3_000, PASS)) {
            int port = hub.startHub(0);
            a.syncWith(LOCAL, port, 3);
            b.syncWith(LOCAL, port, 3);
            long t = System.currentTimeMillis();
            a.report(Event.Type.STOP, t + 5_000, LAT, LON);
            b.report(Event.Type.STOP, t - 3_000, LAT, LON);

            a.push(LOCAL, port);
            b.push(LOCAL, port);
            a.push(LOCAL, port);   // agora o hub já tem o quadro do B

            List<FusedAlert> seenByA = a.fuse(5000, 2, true);
            assertEquals(1, seenByA.size());
            assertEquals(java.util.Arrays.asList("A", "B"), seenByA.get(0).nodes);
        }
    }

    @Test
    public void nodeComSenhaErradaEhRecusadoEOHubNaoGuardaNada() throws Exception {
        try (FleetNode hub = node("H", 0, PASS); FleetNode intruder = node("X", 0, "outra-senha-999")) {
            int port = hub.startHub(0);
            intruder.report(Event.Type.GROSS_ERROR, System.currentTimeMillis(), LAT, LON);

            assertThrows(IOException.class, () -> intruder.push(LOCAL, port));
            assertThrows(IOException.class, () -> intruder.syncWith(LOCAL, port, 1));

            assertEquals(0, hub.observations(true).size());
        }
    }

    @Test
    public void enderecoForaDaRedeLocalEhRecusadoAntesDeQualquerConexao() throws Exception {
        try (FleetNode a = node("A", 0, PASS)) {
            assertThrows(SecurityException.class, () -> a.syncWith("8.8.8.8", 9, 1));
            assertThrows(SecurityException.class, () -> a.push("example.com", 9));
        }
    }

    @Test
    public void ohubSobreviveALixoEContinuaTrocando() throws Exception {
        try (FleetNode hub = node("H", 0, PASS); FleetNode a = node("A", 0, PASS)) {
            int port = hub.startHub(0);

            assertTrue(raw(port, "LIXO LIXO\r\n\r\n").startsWith("HTTP/1.1 4"));
            assertTrue(raw(port, "GET /outra HTTP/1.1\r\nHost: x\r\n\r\n").startsWith("HTTP/1.1 404"));
            assertTrue(raw(port, "POST /exchange HTTP/1.1\r\nContent-Length: 99999999\r\n\r\n").startsWith("HTTP/1.1 400"));
            assertTrue(raw(port, "POST /exchange HTTP/1.1\r\nContent-Length: 4\r\n\r\nabcd").startsWith("HTTP/1.1 400"));
            assertTrue(raw(port, "").length() >= 0);                      // conexão aberta e fechada sem nada

            a.report(Event.Type.STOP, System.currentTimeMillis(), LAT, LON);
            a.push(LOCAL, port);                                          // continua funcionando
            assertEquals(1, hub.observations(true).size());
        }
    }

    @Test
    public void semHubAbertoATrocaFalha() throws Exception {
        FleetNode hub = node("H", 0, PASS);
        int port = hub.startHub(0);
        hub.close();
        try (FleetNode a = node("A", 0, PASS)) {
            Thread.sleep(100);
            assertThrows(IOException.class, () -> a.syncWith(LOCAL, port, 1));
        }
    }

    /** Fala HTTP cru com o hub e devolve a primeira linha da resposta (ou texto vazio). */
    private static String raw(int port, String request) throws IOException {
        try (Socket s = new Socket(LOCAL, port)) {
            s.setSoTimeout(3000);
            OutputStream out = s.getOutputStream();
            out.write(request.getBytes(StandardCharsets.ISO_8859_1));
            out.flush();
            s.shutdownOutput();
            InputStream in = s.getInputStream();
            byte[] buf = new byte[256];
            int n = in.read(buf);
            return n < 0 ? "" : new String(buf, 0, n, StandardCharsets.ISO_8859_1);
        }
    }
}
