package br.ufla.gat108.personaltracker.security;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.util.Arrays;
import java.util.HashSet;
import java.util.Set;

import javax.crypto.AEADBadTagException;

import org.junit.Test;

public class AesGcmVaultTest {

    private static byte[] key(int fill) {
        byte[] k = new byte[32];
        Arrays.fill(k, (byte) fill);
        return k;
    }

    private static byte[] hex(String s) {
        byte[] b = new byte[s.length() / 2];
        for (int i = 0; i < b.length; i++) {
            b[i] = (byte) Integer.parseInt(s.substring(2 * i, 2 * i + 2), 16);
        }
        return b;
    }

    @Test
    public void cifraEDecifraDeVolta() throws Exception {
        AesGcmVault v = AesGcmVault.fromBytes(key(7));
        for (String text : new String[]{"", "a", "latitude -21.2255, longitude -44.9782", "ação ✓"}) {
            byte[] plain = text.getBytes(StandardCharsets.UTF_8);
            assertTrue(Arrays.equals(plain, v.decrypt(v.encrypt(plain))));
        }
    }

    @Test
    public void tamanhoDoBlobEIvMaisTextoMaisTag() throws Exception {
        byte[] blob = AesGcmVault.fromBytes(key(1)).encrypt(new byte[40]);
        assertEquals(1 + 12 + 40 + 16, blob.length);
        assertEquals(12, blob[0]);
    }

    @Test
    public void ivVariaACadaCifragemEOTextoCifradoTambem() throws Exception {
        AesGcmVault v = AesGcmVault.fromBytes(key(2));
        byte[] plain = "mesmo texto".getBytes(StandardCharsets.UTF_8);
        Set<String> ivs = new HashSet<>();
        Set<String> blobs = new HashSet<>();
        int n = 2000;
        for (int i = 0; i < n; i++) {
            byte[] blob = v.encrypt(plain);
            ivs.add(Arrays.toString(Arrays.copyOfRange(blob, 1, 13)));
            blobs.add(Arrays.toString(blob));
        }
        assertEquals(n, ivs.size());     // nenhum IV repetido
        assertEquals(n, blobs.size());   // nenhum texto cifrado repetido para o mesmo texto claro
    }

    @Test
    public void qualquerAlteracaoDoBlobFazADecifragemFalhar() throws Exception {
        AesGcmVault v = AesGcmVault.fromBytes(key(3));
        byte[] blob = v.encrypt("dado sensível".getBytes(StandardCharsets.UTF_8));
        int[] positions = {1, 5, 13, 14, blob.length - 20, blob.length - 1};   // IV, texto cifrado e tag
        for (int pos : positions) {
            byte[] bad = blob.clone();
            bad[pos] ^= 0x01;
            GeneralSecurityException e = assertThrows(GeneralSecurityException.class, () -> v.decrypt(bad));
            assertTrue("posição " + pos + ": " + e, e instanceof AEADBadTagException);
        }
        byte[] truncated = Arrays.copyOf(blob, blob.length - 1);
        assertThrows(GeneralSecurityException.class, () -> v.decrypt(truncated));
    }

    @Test
    public void chaveErradaNaoDecifra() throws Exception {
        byte[] blob = AesGcmVault.fromBytes(key(4)).encrypt(new byte[]{1, 2, 3});
        assertThrows(AEADBadTagException.class, () -> AesGcmVault.fromBytes(key(5)).decrypt(blob));
    }

    @Test
    public void aadPrecisaSerOMesmoNasDuasPontas() throws Exception {
        AesGcmVault v = AesGcmVault.fromBytes(key(6));
        byte[] plain = {9, 9, 9};
        byte[] blob = v.encrypt(plain, "evento|lat".getBytes(StandardCharsets.UTF_8));

        assertTrue(Arrays.equals(plain, v.decrypt(blob, "evento|lat".getBytes(StandardCharsets.UTF_8))));
        assertThrows(AEADBadTagException.class, () -> v.decrypt(blob, "evento|lon".getBytes(StandardCharsets.UTF_8)));
        assertThrows(AEADBadTagException.class, () -> v.decrypt(blob));
    }

    @Test
    public void vetoresDeTesteDoNistParaAesGcm() throws Exception {
        AesGcmVault v = AesGcmVault.fromBytes(new byte[16]);   // chave de 128 bits, toda zero

        // Caso de teste 1: texto claro vazio, IV de 12 bytes zero. Tag = 58e2fccefa7e3061367f1d57a4e7455a
        byte[] iv = new byte[12];
        byte[] tag1 = hex("58e2fccefa7e3061367f1d57a4e7455a");
        byte[] blob1 = concat(new byte[]{12}, iv, tag1);
        assertEquals(0, v.decrypt(blob1).length);

        // Caso de teste 2: 16 bytes zero. Cifrado = 0388dace60b6a392f328c2b971b2fe78
        // Tag = ab6e47d42cec13bdf53a67b21257bddf
        byte[] blob2 = concat(new byte[]{12}, iv, hex("0388dace60b6a392f328c2b971b2fe78"),
                hex("ab6e47d42cec13bdf53a67b21257bddf"));
        assertTrue(Arrays.equals(new byte[16], v.decrypt(blob2)));
    }

    @Test
    public void blobInvalidoEChaveInvalidaLancamExcecao() {
        AesGcmVault v = AesGcmVault.fromBytes(key(8));
        assertThrows(GeneralSecurityException.class, () -> v.decrypt(null));
        assertThrows(GeneralSecurityException.class, () -> v.decrypt(new byte[0]));
        assertThrows(GeneralSecurityException.class, () -> v.decrypt(new byte[]{0, 1, 2}));        // IV de tamanho zero
        assertThrows(GeneralSecurityException.class, () -> v.decrypt(new byte[]{12, 1, 2, 3}));    // curto demais
        assertThrows(IllegalArgumentException.class, () -> AesGcmVault.fromBytes(new byte[20]));
        assertThrows(IllegalArgumentException.class, () -> AesGcmVault.fromBytes(null));
        assertThrows(IllegalArgumentException.class, () -> new AesGcmVault(null));
        AesGcmVault.fromBytes(new byte[16]);
        AesGcmVault.fromBytes(new byte[32]);
    }

    @Test
    public void ocultaOTextoClaro() throws Exception {
        byte[] plain = "latitude=-21.2255".getBytes(StandardCharsets.UTF_8);
        byte[] blob = AesGcmVault.fromBytes(key(9)).encrypt(plain);
        assertFalse(new String(blob, StandardCharsets.ISO_8859_1).contains("latitude"));
    }

    private static byte[] concat(byte[]... parts) {
        int n = 0;
        for (byte[] p : parts) {
            n += p.length;
        }
        byte[] out = new byte[n];
        int off = 0;
        for (byte[] p : parts) {
            System.arraycopy(p, 0, out, off, p.length);
            off += p.length;
        }
        return out;
    }
}
