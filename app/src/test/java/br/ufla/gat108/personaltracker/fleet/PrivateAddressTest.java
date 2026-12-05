package br.ufla.gat108.personaltracker.fleet;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class PrivateAddressTest {

    @Test
    public void aceitaSoARedeLocal() {
        String[] ok = {"127.0.0.1", "127.5.5.5", "10.0.2.2", "10.255.255.255", "172.16.0.1", "172.31.255.255",
                "192.168.0.10", "192.168.43.1", "169.254.1.1", "localhost", "::1"};
        for (String h : ok) {
            assertTrue(h, PrivateAddress.isAllowed(h));
        }
    }

    @Test
    public void recusaEnderecosPublicosENomesDeHost() {
        String[] bad = {"8.8.8.8", "1.1.1.1", "172.15.0.1", "172.32.0.1", "192.169.0.1", "11.0.0.1", "example.com",
                "meuservidor.local", "", "256.1.1.1", "10.0.0", "10.0.0.0.1", "10.a.0.1", "10..0.1", "0.0.0.0",
                "2001:db8::1", "168.192.0.1", null};
        for (String h : bad) {
            assertFalse(String.valueOf(h), PrivateAddress.isAllowed(h));
        }
    }
}
