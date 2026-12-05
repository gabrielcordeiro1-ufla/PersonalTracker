package br.ufla.gat108.personaltracker.fleet;

import br.ufla.gat108.personaltracker.security.Vault;

import java.nio.charset.StandardCharsets;
import java.util.Base64;

/** Corpo das mensagens da frota: texto cifrado e autenticado, em Base64. Nada trafega em claro. */
public final class SecureCodec {

    private static final byte[] AAD = "frota|v1".getBytes(StandardCharsets.UTF_8);
    private final Vault vault;

    public SecureCodec(Vault vault) {
        this.vault = vault;
    }

    public String encode(String plain) throws Exception {
        return Base64.getEncoder().encodeToString(vault.encrypt(plain.getBytes(StandardCharsets.UTF_8), AAD));
    }

    /** Lança exceção se o texto não for Base64, se for adulterado ou se a chave for outra. */
    public String decode(String encoded) throws Exception {
        byte[] blob = Base64.getDecoder().decode(encoded.trim());
        return new String(vault.decrypt(blob, AAD), StandardCharsets.UTF_8);
    }
}
