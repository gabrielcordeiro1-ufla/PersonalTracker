package br.ufla.gat108.personaltracker.security;

import android.security.keystore.KeyGenParameterSpec;
import android.security.keystore.KeyProperties;

import java.security.GeneralSecurityException;
import java.security.KeyStore;

import javax.crypto.KeyGenerator;
import javax.crypto.SecretKey;

/**
 * Chave AES-256 no Android Keystore: gerada dentro do armazenamento seguro do aparelho e usada sem
 * nunca sair dele. Só funciona no Android (API 23 ou mais; o projeto usa minSdk 26).
 */
public final class KeystoreKeys {

    private static final String PROVIDER = "AndroidKeyStore";

    private KeystoreKeys() {
    }

    /** Abre o cofre com a chave de apelido 'alias', criando a chave na primeira vez. */
    public static AesGcmVault openVault(String alias) throws GeneralSecurityException, java.io.IOException {
        KeyStore keyStore = KeyStore.getInstance(PROVIDER);
        keyStore.load(null);
        if (!keyStore.containsAlias(alias)) {
            KeyGenerator generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, PROVIDER);
            generator.init(new KeyGenParameterSpec.Builder(alias,
                    KeyProperties.PURPOSE_ENCRYPT | KeyProperties.PURPOSE_DECRYPT)
                    .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                    .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                    .setKeySize(256)
                    .build());
            generator.generateKey();
        }
        SecretKey key = (SecretKey) keyStore.getKey(alias, null);
        return new AesGcmVault(key);
    }
}
