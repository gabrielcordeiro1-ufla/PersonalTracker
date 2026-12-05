package br.ufla.gat108.personaltracker.persistence;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

import br.ufla.gat108.personaltracker.domain.Event;
import br.ufla.gat108.personaltracker.security.AesGcmVault;

import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.util.Arrays;
import java.util.List;

import org.junit.Test;

public class EncryptedEventRepositoryTest {

    private static AesGcmVault vault(int fill) {
        byte[] k = new byte[32];
        Arrays.fill(k, (byte) fill);
        return AesGcmVault.fromBytes(k);
    }

    private static final Event E1 = new Event(Event.Type.GROSS_ERROR, 5000L, -21.2255, -44.9782, "salto de 80 m");
    private static final Event E2 = new Event(Event.Type.STOP, 9000L, -21.2301, -44.9710, "parada de 3 min");

    @Test
    public void guardaEDevolveOsEventosDecifrados() throws Exception {
        InMemoryRecordStore store = new InMemoryRecordStore();
        EncryptedEventRepository repo = new EncryptedEventRepository(vault(1), store);
        repo.save(E1);
        repo.save(E2);

        List<Event> loaded = repo.loadAll();

        assertEquals(2, repo.count());
        assertEquals(Event.Type.GROSS_ERROR, loaded.get(0).getType());
        assertEquals(5000L, loaded.get(0).getTimestamp());
        assertEquals(-21.2255, loaded.get(0).getLatitude(), 0.0);
        assertEquals(-44.9782, loaded.get(0).getLongitude(), 0.0);
        assertEquals("salto de 80 m", loaded.get(0).getDetail());
        assertEquals("parada de 3 min", loaded.get(1).getDetail());
    }

    @Test
    public void noDiscoPosicaoEDetalheFicamCifradosETipoEInstanteEmClaro() throws Exception {
        InMemoryRecordStore store = new InMemoryRecordStore();
        new EncryptedEventRepository(vault(2), store).save(E1);

        EncryptedEventRow row = store.all().get(0);

        assertEquals("GROSS_ERROR", row.type);
        assertEquals(5000L, row.timestamp);
        assertFalse(new String(row.detail, StandardCharsets.ISO_8859_1).contains("salto"));
        assertEquals(1 + 12 + 8 + 16, row.latitude.length);
        assertEquals(1 + 12 + 8 + 16, row.longitude.length);
    }

    @Test
    public void omesmoEventoGravadoDuasVezesGeraBlobsDiferentes() throws Exception {
        InMemoryRecordStore store = new InMemoryRecordStore();
        EncryptedEventRepository repo = new EncryptedEventRepository(vault(3), store);
        repo.save(E1);
        repo.save(E1);

        List<EncryptedEventRow> rows = store.all();
        assertFalse(Arrays.equals(rows.get(0).latitude, rows.get(1).latitude));
        assertFalse(Arrays.equals(rows.get(0).detail, rows.get(1).detail));
    }

    @Test
    public void trocarBlobsEntreLinhasOuColunasFazADecifragemFalhar() throws Exception {
        InMemoryRecordStore store = new InMemoryRecordStore();
        EncryptedEventRepository repo = new EncryptedEventRepository(vault(4), store);
        repo.save(E1);
        repo.save(E2);
        EncryptedEventRow a = store.all().get(0);
        EncryptedEventRow b = store.all().get(1);

        // latitude de outra linha
        store.replace(0, new EncryptedEventRow(a.type, a.timestamp, b.latitude, a.longitude, a.detail));
        assertThrows(GeneralSecurityException.class, repo::loadAll);

        // latitude e longitude trocadas na mesma linha
        store.replace(0, new EncryptedEventRow(a.type, a.timestamp, a.longitude, a.latitude, a.detail));
        assertThrows(GeneralSecurityException.class, repo::loadAll);
    }

    @Test
    public void alterarOInstanteOuOTipoEmClaroTambemFalha() throws Exception {
        InMemoryRecordStore store = new InMemoryRecordStore();
        EncryptedEventRepository repo = new EncryptedEventRepository(vault(5), store);
        repo.save(E1);
        EncryptedEventRow a = store.all().get(0);

        store.replace(0, new EncryptedEventRow(a.type, a.timestamp + 1, a.latitude, a.longitude, a.detail));
        assertThrows(GeneralSecurityException.class, repo::loadAll);
    }

    @Test
    public void adulterarUmBlobFalhaEOutraChaveNaoLe() throws Exception {
        InMemoryRecordStore store = new InMemoryRecordStore();
        new EncryptedEventRepository(vault(6), store).save(E1);
        EncryptedEventRow a = store.all().get(0);

        byte[] bad = a.detail.clone();
        bad[bad.length - 1] ^= 1;
        store.replace(0, new EncryptedEventRow(a.type, a.timestamp, a.latitude, a.longitude, bad));
        assertThrows(GeneralSecurityException.class, new EncryptedEventRepository(vault(6), store)::loadAll);

        store.replace(0, a);
        assertThrows(GeneralSecurityException.class, new EncryptedEventRepository(vault(7), store)::loadAll);
        assertEquals(1, new EncryptedEventRepository(vault(6), store).loadAll().size());
    }

    @Test
    public void linhaCopiaNaoDeixaAlterarOBlobPorFora() {
        byte[] lat = {1, 2, 3};
        EncryptedEventRow row = new EncryptedEventRow("STOP", 1L, lat, lat, lat);
        lat[0] = 99;
        assertTrue(row.latitude[0] == 1);
    }
}
