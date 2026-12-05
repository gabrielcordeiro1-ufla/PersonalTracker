package br.ufla.gat108.personaltracker.fleet;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertThrows;

import java.security.GeneralSecurityException;
import java.util.Base64;

import org.junit.Test;

public class PairingAndCodecTest {

    @Test
    public void mesmaSenhaDaMesmaChaveESenhaDiferenteNao() throws Exception {
        SecureCodec a = new SecureCodec(PairingKey.fromPassphrase("senha-combinada-1"));
        SecureCodec b = new SecureCodec(PairingKey.fromPassphrase("senha-combinada-1"));
        SecureCodec other = new SecureCodec(PairingKey.fromPassphrase("outra-senha-123"));

        String encoded = a.encode("v1|A|1|1|STOP|1|1|1|0");

        assertEquals("v1|A|1|1|STOP|1|1|1|0", b.decode(encoded));
        assertThrows(GeneralSecurityException.class, () -> other.decode(encoded));
    }

    @Test
    public void senhaCurtaEhRecusada() {
        assertThrows(IllegalArgumentException.class, () -> PairingKey.fromPassphrase("curta"));
        assertThrows(IllegalArgumentException.class, () -> PairingKey.fromPassphrase(null));
    }

    @Test
    public void ocorpoNaoTrafegaEmClaroEMudaACadaEnvio() throws Exception {
        SecureCodec c = new SecureCodec(PairingKey.fromPassphrase("senha-combinada-1"));
        String plain = "v1|no-1|7|123456|GROSS_ERROR|120000|10500|20250|800";

        String e1 = c.encode(plain);
        String e2 = c.encode(plain);

        assertFalse(e1.equals(e2));                                              // IV variável
        assertFalse(new String(Base64.getDecoder().decode(e1), java.nio.charset.StandardCharsets.ISO_8859_1)
                .contains("GROSS_ERROR"));
    }

    @Test
    public void corpoAdulteradoOuQueNaoEBase64EhRecusado() throws Exception {
        SecureCodec c = new SecureCodec(PairingKey.fromPassphrase("senha-combinada-1"));
        byte[] blob = Base64.getDecoder().decode(c.encode("dado"));
        blob[blob.length - 1] ^= 1;

        assertThrows(GeneralSecurityException.class, () -> c.decode(Base64.getEncoder().encodeToString(blob)));
        assertThrows(IllegalArgumentException.class, () -> c.decode("isto não é base64 !!"));
    }
}
