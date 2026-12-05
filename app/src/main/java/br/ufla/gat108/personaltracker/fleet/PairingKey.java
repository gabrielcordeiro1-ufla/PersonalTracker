package br.ufla.gat108.personaltracker.fleet;

import br.ufla.gat108.personaltracker.security.AesGcmVault;

import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;

import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.PBEKeySpec;

/**
 * Chave de pareamento da frota: derivada de uma senha combinada entre os aparelhos (PBKDF2 com
 * HMAC-SHA256, 100 mil iterações, sal fixo do projeto). Quem não souber a senha não lê nem forja
 * os quadros. Senha fraca permite ataque de dicionário offline contra um tráfego capturado.
 */
public final class PairingKey {

    static final int ITERATIONS = 100_000;
    private static final byte[] SALT = "PersonalTracker-frota-v1".getBytes(StandardCharsets.UTF_8);

    private PairingKey() {
    }

    public static AesGcmVault fromPassphrase(String passphrase) throws GeneralSecurityException {
        if (passphrase == null || passphrase.length() < 8) {
            throw new IllegalArgumentException("A senha de pareamento deve ter pelo menos 8 caracteres.");
        }
        SecretKeyFactory factory = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256");
        byte[] key = factory.generateSecret(new PBEKeySpec(passphrase.toCharArray(), SALT, ITERATIONS, 256)).getEncoded();
        return AesGcmVault.fromBytes(key);
    }
}
