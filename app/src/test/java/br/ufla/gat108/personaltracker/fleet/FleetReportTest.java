package br.ufla.gat108.personaltracker.fleet;

import static org.junit.Assert.*;
import br.ufla.gat108.personaltracker.domain.Event;
import br.ufla.gat108.personaltracker.security.AesGcmVault;
import org.junit.Test;

public class FleetReportTest {
    @Test public void emptyAlerts() {
        assertEquals("(nenhum alerta)", FleetReport.formatAlerts(java.util.Collections.<FusedAlert>emptyList()));
    }
    @Test public void beforeAfterShowsGainFromClockCorrection() throws Exception {
        SecureCodec codec = new SecureCodec(PairingKey.fromPassphrase("senha-de-teste"));
        long[] now = {1_000_000L};
        FleetNode hub = new FleetNode("hub", () -> now[0], codec);
        FleetNode a = new FleetNode("a", () -> now[0] + 30_000L, codec);   // relógio 30 s adiantado
        int port = hub.startHub(0);
        try {
            long t = 1_000_000L;
            hub.report(Event.Type.GROSS_ERROR, t, -21.2, -44.9);
            a.report(Event.Type.GROSS_ERROR, t + 30_000L, -21.2, -44.9);
            a.syncWith("127.0.0.1", port, 3);
            a.push("127.0.0.1", port);
            String text = FleetReport.formatBeforeAfter(a, 5000L, 1);
            assertTrue(text, text.contains("SEM correção"));
            assertTrue(text, text.contains("COM correção"));
            String withPart = text.substring(text.indexOf("COM correção"));
            assertTrue(withPart, withPart.contains("CONFIRMADO"));
            String withoutPart = text.substring(0, text.indexOf("COM correção"));
            assertFalse(withoutPart, withoutPart.contains("CONFIRMADO"));
        } finally {
            hub.close();
            a.close();
        }
    }
    @Test public void syncLine() {
        FleetNode.SyncResult r = null;
        // SyncResult tem construtor package-private: este teste está no mesmo pacote
        r = new FleetNode.SyncResult(-12, 3, 5);
        assertTrue(FleetReport.formatSync(r).contains("-12 ms"));
    }
}
