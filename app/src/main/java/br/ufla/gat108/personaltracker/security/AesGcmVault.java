package br.ufla.gat108.personaltracker.security;

import java.security.GeneralSecurityException;
import java.util.Arrays;

import javax.crypto.Cipher;
import javax.crypto.SecretKey;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;

/**
 * AES-GCM (cifra autenticada). Formato do blob: [tamanho do IV: 1 byte][IV][texto cifrado + tag de 128 bits].
 *
 * O IV é gerado pela própria cifra a cada cifragem (aleatório, 12 bytes): é isso que o Android
 * Keystore exige para chaves com cifragem aleatória obrigatória, e garante IV variável. Reusar um IV
 * com a mesma chave no GCM destrói a confidencialidade e a autenticidade, por isso o IV nunca vem de fora.
 * Decifrar falha (AEADBadTagException) se o blob, o IV, a chave ou o AAD forem alterados.
 */
public final class AesGcmVault implements Vault {

    public static final int TAG_BITS = 128;
    private static final String TRANSFORMATION = "AES/GCM/NoPadding";

    private final SecretKey key;

    /** A chave pode ser uma chave do Android Keystore (que nunca sai do hardware) ou uma chave de software. */
    public AesGcmVault(SecretKey key) {
        if (key == null) {
            throw new IllegalArgumentException("Chave nula.");
        }
        this.key = key;
    }

    /** Chave de software a partir de 16 ou 32 bytes. Só para testes e para a chave de pareamento da frota. */
    public static AesGcmVault fromBytes(byte[] raw) {
        if (raw == null || (raw.length != 16 && raw.length != 32)) {
            throw new IllegalArgumentException("A chave AES deve ter 16 ou 32 bytes.");
        }
        return new AesGcmVault(new SecretKeySpec(raw, "AES"));
    }

    @Override
    public byte[] encrypt(byte[] plain) throws GeneralSecurityException {
        return encrypt(plain, new byte[0]);
    }

    @Override
    public byte[] decrypt(byte[] blob) throws GeneralSecurityException {
        return decrypt(blob, new byte[0]);
    }

    @Override
    public byte[] encrypt(byte[] plain, byte[] aad) throws GeneralSecurityException {
        Cipher cipher = Cipher.getInstance(TRANSFORMATION);
        cipher.init(Cipher.ENCRYPT_MODE, key);          // sem parâmetros: a cifra gera o IV aleatório
        byte[] iv = cipher.getIV();
        if (iv == null || iv.length == 0 || iv.length > 255) {
            throw new GeneralSecurityException("A cifra não gerou um IV utilizável.");
        }
        if (aad != null && aad.length > 0) {
            cipher.updateAAD(aad);
        }
        byte[] ciphertext = cipher.doFinal(plain);
        byte[] blob = new byte[1 + iv.length + ciphertext.length];
        blob[0] = (byte) iv.length;
        System.arraycopy(iv, 0, blob, 1, iv.length);
        System.arraycopy(ciphertext, 0, blob, 1 + iv.length, ciphertext.length);
        return blob;
    }

    @Override
    public byte[] decrypt(byte[] blob, byte[] aad) throws GeneralSecurityException {
        if (blob == null || blob.length < 1) {
            throw new GeneralSecurityException("Blob vazio.");
        }
        int ivLength = blob[0] & 0xFF;
        if (ivLength == 0 || blob.length < 1 + ivLength + TAG_BITS / 8) {
            throw new GeneralSecurityException("Blob curto demais para conter IV e tag.");
        }
        byte[] iv = Arrays.copyOfRange(blob, 1, 1 + ivLength);
        Cipher cipher = Cipher.getInstance(TRANSFORMATION);
        cipher.init(Cipher.DECRYPT_MODE, key, new GCMParameterSpec(TAG_BITS, iv));
        if (aad != null && aad.length > 0) {
            cipher.updateAAD(aad);
        }
        return cipher.doFinal(blob, 1 + ivLength, blob.length - 1 - ivLength);
    }
}
