package br.ufla.gat108.personaltracker.agent;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

import java.util.List;
import java.util.Map;

import org.junit.Test;

public class MiniJsonTest {

    @SuppressWarnings("unchecked")
    @Test
    public void leObjetoAninhadoComTodosOsTipos() {
        Object v = MiniJson.parse(" {\"a\": 1.5, \"b\": [1, 2, \"x\"], \"c\": {\"d\": true, \"e\": null}, \"f\": \"oi\"} ");

        Map<String, Object> m = (Map<String, Object>) v;
        assertEquals(1.5, (Double) m.get("a"), 1e-12);
        assertEquals(3, ((List<Object>) m.get("b")).size());
        assertEquals(Boolean.TRUE, ((Map<String, Object>) m.get("c")).get("d"));
        assertTrue(((Map<String, Object>) m.get("c")).containsKey("e"));
        assertEquals("oi", m.get("f"));
    }

    @SuppressWarnings("unchecked")
    @Test
    public void leEscapesEUnicode() {
        Map<String, Object> m = (Map<String, Object>) MiniJson.parse("{\"t\":\"a\\\"b\\\\c\\n\\u00e7\"}");
        assertEquals("a\"b\\c\nç", m.get("t"));
    }

    @Test
    public void numerosNegativosEExponencial() {
        assertEquals(-2.5e3, (Double) MiniJson.parse("-2.5e3"), 1e-9);
    }

    @Test
    public void recusaJsonMalformado() {
        String[] bad = {"", "{", "{\"a\"}", "{\"a\":}", "{\"a\":1,}", "[1,2", "{\"a\":\"x}", "{a:1}", "{\"a\":1} x",
                "{\"a\":tru}", "{\"a\":1e}", "{\"a\":\"\\q\"}", "nada", "{\"a\":\"\\u12\"}"};
        for (String s : bad) {
            assertThrows("deveria recusar: " + s, IllegalArgumentException.class, () -> MiniJson.parse(s));
        }
        assertThrows(IllegalArgumentException.class, () -> MiniJson.parse(null));
    }

    @Test
    public void recusaAninhamentoExcessivo() {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < 50; i++) {
            sb.append('[');
        }
        String deep = sb.toString();
        assertThrows(IllegalArgumentException.class, () -> MiniJson.parse(deep));
    }

    @Test
    public void escritaDeTextoENumeroVoltaAoQueEra() {
        assertEquals("\"a\\\"b\\n\"", MiniJson.quote("a\"b\n"));
        assertEquals("4", MiniJson.number(4.0));
        assertEquals("4.5", MiniJson.number(4.5));
        assertEquals("a\"b\n", MiniJson.parse(MiniJson.quote("a\"b\n")));
    }
}
