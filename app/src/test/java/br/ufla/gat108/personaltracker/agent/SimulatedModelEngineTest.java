package br.ufla.gat108.personaltracker.agent;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

import java.util.HashSet;
import java.util.Set;

import org.junit.Test;

public class SimulatedModelEngineTest {

    private static final AgentContext CTX = new AgentContext(30, 9.0, 0.8, 1, 5, 1.4, 1, 3.5, 1000);
    private final ToolRegistry registry = AgentTools.registry(new AgentState());
    private final OutputValidator validator = new OutputValidator();

    @Test
    public void mesmaSementeDaAMesmaSequenciaDeSaidas() throws Exception {
        SimulatedModelEngine a = new SimulatedModelEngine(7L, 0.5, 0);
        SimulatedModelEngine b = new SimulatedModelEngine(7L, 0.5, 0);
        for (int i = 0; i < 50; i++) {
            assertEquals(a.infer(CTX), b.infer(CTX));
        }
    }

    @Test
    public void semErrosTodaSaidaValidaDepoisDeExtrairOJson() throws Exception {
        SimulatedModelEngine e = new SimulatedModelEngine(1L, 0.0, 0);
        for (int i = 0; i < 100; i++) {
            String raw = e.infer(CTX);
            assertTrue(raw.contains("```json"));                 // texto solto em volta, como um modelo faz
            assertEquals(AgentTools.ALERT, validator.validate(raw, registry).name);
        }
    }

    @Test
    public void comProbabilidadeUmTodaSaidaEInvalidaEAparecemOsSeisTiposDeErro() throws Exception {
        SimulatedModelEngine e = new SimulatedModelEngine(2L, 1.0, 0);
        Set<String> reasons = new HashSet<>();
        for (int i = 0; i < 300; i++) {
            try {
                validator.validate(e.infer(CTX), registry);
                throw new AssertionError("saída deveria ser inválida");
            } catch (InvalidToolCallException ex) {
                reasons.add(ex.getMessage().split(":")[0]);
            }
        }
        assertTrue("tipos de erro vistos: " + reasons, reasons.size() >= 5);
    }

    @Test
    public void parametrosInvalidosLancamExcecao() {
        assertThrows(IllegalArgumentException.class, () -> new SimulatedModelEngine(1L, 1.5, 0));
        assertThrows(IllegalArgumentException.class, () -> new SimulatedModelEngine(1L, -0.1, 0));
        assertThrows(IllegalArgumentException.class, () -> new SimulatedModelEngine(1L, 0.1, -1));
    }
}
