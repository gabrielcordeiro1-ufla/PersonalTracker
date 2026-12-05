package br.ufla.gat108.personaltracker.fleet;

import static org.junit.Assert.*;
import org.junit.Test;

public class HostPortTest {
    @Test public void parsesEmulatorAddress() {
        HostPort h = HostPort.parse(" 10.0.2.2:9000 ");
        assertEquals("10.0.2.2", h.host);
        assertEquals(9000, h.port);
        assertTrue(h.isLocal());
    }
    @Test public void publicAddressIsNotLocal() {
        assertFalse(HostPort.parse("8.8.8.8:80").isLocal());
    }
    @Test public void rejectsBadInput() {
        assertThrows(IllegalArgumentException.class, () -> HostPort.parse(null));
        assertThrows(IllegalArgumentException.class, () -> HostPort.parse("10.0.2.2"));
        assertThrows(IllegalArgumentException.class, () -> HostPort.parse("10.0.2.2:"));
        assertThrows(IllegalArgumentException.class, () -> HostPort.parse(":9000"));
        assertThrows(IllegalArgumentException.class, () -> HostPort.parse("10.0.2.2:abc"));
        assertThrows(IllegalArgumentException.class, () -> HostPort.parse("10.0.2.2:0"));
        assertThrows(IllegalArgumentException.class, () -> HostPort.parse("10.0.2.2:70000"));
    }
}
