package br.ufla.gat108.personaltracker.persistence;

import static org.junit.Assert.*;
import br.ufla.gat108.personaltracker.domain.Event;
import br.ufla.gat108.personaltracker.security.AesGcmVault;
import org.junit.Test;

public class SecurityDemoTest {
    private static AesGcmVault vault() { return AesGcmVault.fromBytes(new byte[32]); }

    @Test public void describeShowsCipherAndPlain() throws Exception {
        InMemoryRecordStore store = new InMemoryRecordStore();
        AesGcmVault v = vault();
        new EncryptedEventRepository(v, store).save(new Event(Event.Type.STOP, 1_700_000_000_000L, -21.2, -44.9, "parada"));
        String text = SecurityDemo.describe(store.all(), v);
        assertTrue(text, text.contains("NO DISCO"));
        assertTrue(text, text.contains("-21.200000"));
        assertTrue(text, text.contains("parada"));
        assertTrue(text, text.contains("37 bytes"));   // 1 + 12 (IV) + 8 (double) + 16 (tag)
        assertFalse(text, text.contains("-21.2000,"));
    }
    @Test public void emptyStore() throws Exception {
        assertEquals("Nenhuma linha gravada ainda.", SecurityDemo.describe(new InMemoryRecordStore().all(), vault()));
    }
    @Test public void tamperIsDetected() throws Exception {
        InMemoryRecordStore store = new InMemoryRecordStore();
        AesGcmVault v = vault();
        new EncryptedEventRepository(v, store).save(new Event(Event.Type.STOP, 1_700_000_000_000L, -21.2, -44.9, "parada"));
        String msg = SecurityDemo.tamperDemo(store.all().get(0), v);
        assertTrue(msg, msg.startsWith("Adulteração detectada"));
    }
}
