package br.ufla.gat108.personaltracker.persistence;

/** Uma linha como fica no disco: tipo e instante em claro; posição e detalhe cifrados. Imutável. */
public final class EncryptedEventRow {
    public final String type;
    public final long timestamp;
    public final byte[] latitude;
    public final byte[] longitude;
    public final byte[] detail;

    public EncryptedEventRow(String type, long timestamp, byte[] latitude, byte[] longitude, byte[] detail) {
        this.type = type;
        this.timestamp = timestamp;
        this.latitude = latitude.clone();
        this.longitude = longitude.clone();
        this.detail = detail.clone();
    }
}
