package br.ufla.gat108.personaltracker.persistence;

import br.ufla.gat108.personaltracker.domain.Event;
import br.ufla.gat108.personaltracker.security.Vault;

import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

/**
 * Guarda eventos com os campos sensíveis (latitude, longitude e detalhe) cifrados individualmente
 * pelo Vault. Tipo e instante ficam em claro, para ordenar e listar sem decifrar (ver o modelo de
 * ameaça). Cada campo é cifrado com um AAD que amarra o blob ao tipo, ao instante e ao nome do
 * campo: trocar blobs de linha ou de coluna faz a decifragem falhar.
 */
public final class EncryptedEventRepository {

    private final Vault vault;
    private final RecordStore store;

    public EncryptedEventRepository(Vault vault, RecordStore store) {
        this.vault = vault;
        this.store = store;
    }

    public void save(Event event) throws Exception {
        String type = event.getType().name();
        long ts = event.getTimestamp();
        store.insert(new EncryptedEventRow(type, ts,
                vault.encrypt(doubleBytes(event.getLatitude()), aad(type, ts, "lat")),
                vault.encrypt(doubleBytes(event.getLongitude()), aad(type, ts, "lon")),
                vault.encrypt(event.getDetail().getBytes(StandardCharsets.UTF_8), aad(type, ts, "detail"))));
    }

    /** Todos os eventos, decifrados. Falha com exceção se algum blob foi adulterado ou trocado. */
    public List<Event> loadAll() throws Exception {
        List<Event> events = new ArrayList<>();
        for (EncryptedEventRow row : store.all()) {
            double lat = toDouble(vault.decrypt(row.latitude, aad(row.type, row.timestamp, "lat")));
            double lon = toDouble(vault.decrypt(row.longitude, aad(row.type, row.timestamp, "lon")));
            String detail = new String(vault.decrypt(row.detail, aad(row.type, row.timestamp, "detail")),
                    StandardCharsets.UTF_8);
            events.add(new Event(Event.Type.valueOf(row.type), row.timestamp, lat, lon, detail));
        }
        return events;
    }

    public int count() {
        return store.count();
    }

    static byte[] aad(String type, long ts, String column) {
        return (type + "|" + ts + "|" + column).getBytes(StandardCharsets.UTF_8);
    }

    private static byte[] doubleBytes(double v) {
        return ByteBuffer.allocate(8).putDouble(v).array();
    }

    private static double toDouble(byte[] b) {
        if (b.length != 8) {
            throw new IllegalStateException("Campo numérico com tamanho inesperado.");
        }
        return ByteBuffer.wrap(b).getDouble();
    }
}
