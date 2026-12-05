package br.ufla.gat108.personaltracker.persistence;

import br.ufla.gat108.personaltracker.security.Vault;

import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Locale;

/** Texto da tela de segurança: o que está no disco (hexadecimal) contra o que o app lê. Java puro. */
public final class SecurityDemo {
    private SecurityDemo() {
    }

    public static String hex(byte[] b) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < b.length; i++) {
            if (i > 0 && i % 16 == 0) {
                sb.append('\n').append("             ");
            }
            sb.append(String.format(Locale.US, "%02x", b[i]));
        }
        return sb.toString();
    }

    public static String describe(List<EncryptedEventRow> rows, Vault vault) throws Exception {
        if (rows.isEmpty()) {
            return "Nenhuma linha gravada ainda.";
        }
        StringBuilder sb = new StringBuilder();
        for (EncryptedEventRow row : rows) {
            sb.append(String.format(Locale.US, "Evento %s, ts=%d%n", row.type, row.timestamp));
            sb.append("  NO DISCO (cifrado):\n");
            sb.append("    lat    : ").append(hex(row.latitude)).append(String.format(Locale.US, "  (%d bytes)%n", row.latitude.length));
            sb.append("    lon    : ").append(hex(row.longitude)).append(String.format(Locale.US, "  (%d bytes)%n", row.longitude.length));
            sb.append("    detalhe: ").append(hex(row.detail)).append(String.format(Locale.US, "  (%d bytes)%n", row.detail.length));
            double lat = ByteBuffer.wrap(vault.decrypt(row.latitude, EncryptedEventRepository.aad(row.type, row.timestamp, "lat"))).getDouble();
            double lon = ByteBuffer.wrap(vault.decrypt(row.longitude, EncryptedEventRepository.aad(row.type, row.timestamp, "lon"))).getDouble();
            String detail = new String(vault.decrypt(row.detail, EncryptedEventRepository.aad(row.type, row.timestamp, "detail")), StandardCharsets.UTF_8);
            sb.append("  LIDO PELO APP (decifrado):\n");
            sb.append(String.format(Locale.US, "    lat %.6f, lon %.6f, detalhe \"%s\"%n", lat, lon, detail));
        }
        return sb.toString();
    }

    /** Troca um byte do detalhe no "disco" e mostra que a leitura é recusada (a etiqueta GCM não fecha). */
    public static String tamperDemo(EncryptedEventRow row, Vault vault) {
        byte[] bad = row.detail.clone();
        bad[bad.length - 1] ^= 0x01;
        try {
            vault.decrypt(bad, EncryptedEventRepository.aad(row.type, row.timestamp, "detail"));
            return "ATENÇÃO: o dado adulterado foi aceito (não deveria).";
        } catch (Exception e) {
            return "Adulteração detectada: um bit do detalhe foi alterado e a leitura foi RECUSADA ("
                    + e.getClass().getSimpleName() + ").";
        }
    }
}
