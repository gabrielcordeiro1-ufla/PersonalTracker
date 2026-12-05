package br.ufla.gat108.personaltracker.validation;

import static org.junit.Assert.*;

import br.ufla.gat108.personaltracker.agent.SimulatedModelEngine;
import br.ufla.gat108.personaltracker.domain.Fix;
import br.ufla.gat108.personaltracker.io.GpsLoggerCsvReader;
import org.junit.Test;

import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

public class BlindProtocolTest {

    private static List<List<Fix>> windows() throws Exception {
        List<List<Fix>> out = new ArrayList<>();
        for (String name : new String[]{"walk1.csv", "walk2.csv", "walk3.csv"}) {
            InputStream in = BlindProtocolTest.class.getResourceAsStream("/data/" + name);
            try (Reader r = new InputStreamReader(in, StandardCharsets.UTF_8)) {
                out.addAll(GpsLoggerCsvReader.windows(GpsLoggerCsvReader.read(r, 0.114f).getFixes(), 30, 30));
            }
        }
        return out;
    }

    private static BlindProtocol.Candidate rules() {
        return new BlindProtocol.Candidate() {
            public String description() { return "só regras"; }
            public br.ufla.gat108.personaltracker.agent.InferenceEngine newEngine() { return null; }
        };
    }

    private static BlindProtocol.Candidate simulated() {
        return new BlindProtocol.Candidate() {
            public String description() { return "modelo (simulado)"; }
            public br.ufla.gat108.personaltracker.agent.InferenceEngine newEngine() {
                return new SimulatedModelEngine(7L, 0.20, 0);
            }
        };
    }

    private static BlindProtocol.Candidate control() {
        return new BlindProtocol.Candidate() {
            public String description() { return "controle"; }
            public br.ufla.gat108.personaltracker.agent.InferenceEngine newEngine() { return new NoActionEngine(); }
        };
    }

    @Test
    public void montaUmEnsaioPorJanelaEFalha() throws Exception {
        List<List<Fix>> w = windows();
        List<BlindTrial> trials = new BlindProtocol(1L).buildTrials(w);
        assertEquals(w.size() * BlindProtocol.FAULTS.length, trials.size());
        int clean = 0;
        for (BlindTrial t : trials) {
            if (t.truth() == Truth.LIMPO) {
                clean++;
            }
        }
        assertEquals(w.size(), clean);
    }

    @Test
    public void mesmaSementeMesmaOrdemSementeDiferenteOutra() throws Exception {
        List<List<Fix>> w = windows();
        List<BlindTrial> a = new BlindProtocol(5L).buildTrials(w);
        List<BlindTrial> b = new BlindProtocol(5L).buildTrials(w);
        List<BlindTrial> c = new BlindProtocol(6L).buildTrials(w);
        for (int i = 0; i < a.size(); i++) {
            assertEquals(a.get(i).origin, b.get(i).origin);
            assertEquals(a.get(i).context.toJson(), b.get(i).context.toJson());
        }
        boolean differs = false;
        for (int i = 0; i < a.size(); i++) {
            differs |= !a.get(i).origin.equals(c.get(i).origin);
        }
        assertTrue(differs);
    }

    @Test
    public void ordemEmbaralhadaNaoEstaNaOrdemDeConstrucao() throws Exception {
        List<BlindTrial> trials = new BlindProtocol(9L).buildTrials(windows());
        boolean inOrder = true;
        for (int i = 0; i < trials.size(); i++) {
            inOrder &= trials.get(i).id == i;
        }
        assertFalse("ensaios não foram embaralhados", inOrder);
    }

    @Test
    public void rotulosAnonimosSaoPermutacao() throws Exception {
        BlindProtocol p = new BlindProtocol(3L);
        BlindProtocol.Outcome o = p.run(p.buildTrials(windows()), Arrays.asList(rules(), simulated(), control()));
        Set<String> labels = new HashSet<>(o.blindLabels);
        assertEquals(new HashSet<>(Arrays.asList("A", "B", "C")), labels);
        for (int i = 0; i < 3; i++) {
            assertEquals(o.blindLabels.get(i), o.scores.get(i).label);
        }
    }

    @Test
    public void controleNegativoEPiorQueORuleEngineNoRecall() throws Exception {
        BlindProtocol p = new BlindProtocol(11L);
        BlindProtocol.Outcome o = p.run(p.buildTrials(windows()), Arrays.asList(rules(), control()));
        EngineScore r = o.scores.get(0);
        EngineScore c = o.scores.get(1);
        assertEquals(0.0, c.jumpRecall(), 0.0);
        assertEquals(0.0, c.falseAlarmRate(), 0.0);
        assertEquals(0, c.abstained);
        assertTrue("recall das regras " + r.jumpRecall(), r.jumpRecall() > 0.5);
        assertTrue(r.errors == 0 && c.errors == 0);
    }

    @Test
    public void saidaInvalidaSoExisteComMotorPrincipal() throws Exception {
        BlindProtocol p = new BlindProtocol(13L);
        BlindProtocol.Outcome o = p.run(p.buildTrials(windows()), Arrays.asList(rules(), simulated()));
        assertTrue(Double.isNaN(o.scores.get(0).invalidRate));
        double inv = o.scores.get(1).invalidRate;
        assertTrue("taxa " + inv, inv > 0.05 && inv < 0.40);
    }

    @Test
    public void modeloSimuladoDecideComoORuleEngineQuandoValido() throws Exception {
        // por construção o simulado só embrulha o RuleEngine e recua para ele: o ganho tem de ser nulo
        BlindProtocol p = new BlindProtocol(17L);
        BlindProtocol.Outcome o = p.run(p.buildTrials(windows()), Arrays.asList(rules(), simulated()));
        EngineScore r = o.scores.get(0);
        EngineScore s = o.scores.get(1);
        assertEquals(r.correct, s.correct);
        assertEquals(r.decided, s.decided);
        assertEquals(r.abstained, s.abstained);
    }
}
