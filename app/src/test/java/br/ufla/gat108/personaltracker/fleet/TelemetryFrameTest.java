package br.ufla.gat108.personaltracker.fleet;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

import br.ufla.gat108.personaltracker.domain.Event;

import java.util.List;

import org.junit.Test;

public class TelemetryFrameTest {

    @Test
    public void quantizaAPosicaoEmMilesimosDeGrau() {
        TelemetryFrame f = TelemetryFrame.of("A", 3, 5000, Event.Type.GROSS_ERROR, 4000, -21.2257, -44.9782, -1500);

        assertEquals(-21226, f.latE3);
        assertEquals(-44978, f.lonE3);
        assertEquals(2500, f.correctedTimeMs());      // 4000 + (-1500)
    }

    @Test
    public void serializaEInterpretaDeVolta() {
        TelemetryFrame f = TelemetryFrame.of("no-1", 7, 123456, Event.Type.STOP, 120000, 10.5, 20.25, 800);

        String line = f.serialize();
        TelemetryFrame back = TelemetryFrame.parse(line);

        assertEquals("v1|no-1|7|123456|STOP|120000|10500|20250|800", line);
        assertEquals(line, back.serialize());
        assertEquals("no-1", back.nodeId);
        assertEquals(Event.Type.STOP, back.type);
    }

    @Test
    public void naoSerializaCoordenadaExata() {
        String line = TelemetryFrame.of("A", 0, 0, Event.Type.STOP, 0, -21.225512, -44.978231, 0).serialize();
        assertTrue(!line.contains("21.2255") && !line.contains("44.9782"));
    }

    @Test
    public void recusaQuadrosMalformados() {
        String[] bad = {
                null, "", "lixo", "v2|A|1|1|STOP|1|1|1|0",                      // versão
                "v1|A|1|1|STOP|1|1|1",                                          // campos a menos
                "v1|A|1|1|STOP|1|1|1|0|9",                                      // campos a mais
                "v1|A|x|1|STOP|1|1|1|0",                                        // número inválido
                "v1|A|1|1|VOAR|1|1|1|0",                                        // tipo desconhecido
                "v1||1|1|STOP|1|1|1|0", "v1|nó com espaço|1|1|STOP|1|1|1|0",   // nó inválido
                "v1|AAAAAAAAAAAAAAAAA|1|1|STOP|1|1|1|0",                        // nó grande demais
                "v1|A|-1|1|STOP|1|1|1|0", "v1|A|1|-1|STOP|1|1|1|0", "v1|A|1|1|STOP|-1|1|1|0",
                "v1|A|1|1|STOP|1|90001|1|0", "v1|A|1|1|STOP|1|1|180001|0",      // célula fora da faixa
                "v1|A|1|1|STOP|1|1|1|999999999"                                 // deslocamento absurdo
        };
        for (String s : bad) {
            assertThrows("deveria recusar: " + s, InvalidFrameException.class, () -> TelemetryFrame.parse(s));
        }
    }

    @Test
    public void parseAllIgnoraLinhasEmBrancoERecusaTudoSeUmaForRuim() {
        String ok = "v1|A|1|1|STOP|1|1|1|0\n\nv1|B|2|2|GROSS_ERROR|2|2|2|5\n";
        List<TelemetryFrame> frames = TelemetryFrame.parseAll(ok);
        assertEquals(2, frames.size());
        assertEquals(ok.replace("\n\n", "\n"), TelemetryFrame.serializeAll(frames));

        assertThrows(InvalidFrameException.class, () -> TelemetryFrame.parseAll(ok + "lixo\n"));
        assertEquals(0, TelemetryFrame.parseAll("").size());
    }
}
