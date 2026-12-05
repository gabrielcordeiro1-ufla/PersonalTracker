package br.ufla.gat108.personaltracker.security;

/** Cofre de dados em repouso: cifra e decifra com autenticação. */
public interface Vault {
    byte[] encrypt(byte[] plain) throws Exception;

    byte[] decrypt(byte[] blob) throws Exception;

    /** Com dados associados autenticados (AAD): o blob só decifra se o AAD for o mesmo. */
    byte[] encrypt(byte[] plain, byte[] aad) throws Exception;

    byte[] decrypt(byte[] blob, byte[] aad) throws Exception;
}
