package br.ufla.gat108.personaltracker.agent;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

import java.util.LinkedHashMap;
import java.util.Map;

import org.junit.Test;

public class ToolRegistryTest {

    private static Map<String, Object> args(Object... kv) {
        Map<String, Object> m = new LinkedHashMap<>();
        for (int i = 0; i < kv.length; i += 2) {
            m.put((String) kv[i], kv[i + 1]);
        }
        return m;
    }

    private final AgentState state = new AgentState();
    private final ToolRegistry registry = AgentTools.registry(state);

    @Test
    public void catalogoTemAsCincoFerramentasComEsquema() {
        assertEquals(5, registry.catalog().size());
        String text = registry.describe();
        assertTrue(text.contains("emitir_alerta"));
        assertTrue(text.contains("ERRO_GROSSEIRO"));
        assertTrue(text.contains("ajustar_limiar"));
        assertTrue(text.contains("[2.5, 6]"));
        assertTrue(text.contains("declarar_evidencia_insuficiente"));
        assertTrue(text.contains("nenhuma_acao"));
    }

    @Test
    public void aceitaChamadasValidasENormalizaTipos() throws Exception {
        ToolCall c = registry.validate("ajustar_periodo_amostragem", args("ms", 2000.0));
        assertEquals(Integer.valueOf(2000), c.args().get("ms"));          // número vira inteiro
        assertEquals("{\"tool\":\"ajustar_periodo_amostragem\",\"args\":{\"ms\":2000}}", c.toJson());
        registry.validate("nenhuma_acao", args());
        registry.validate("emitir_alerta", args("tipo", "ACURACIA_DEGRADADA", "motivo", "x"));
    }

    @Test
    public void recusaFerramentaDesconhecida() {
        assertThrows(InvalidToolCallException.class, () -> registry.validate("reiniciar_aparelho", args()));
    }

    @Test
    public void recusaArgumentoAusenteOuAMais() {
        assertThrows(InvalidToolCallException.class, () -> registry.validate("emitir_alerta", args("tipo", "ERRO_GROSSEIRO")));
        assertThrows(InvalidToolCallException.class, () -> registry.validate("nenhuma_acao", args("x", 1.0)));
        assertThrows(InvalidToolCallException.class, () -> registry.validate("ajustar_limiar", args("valor", null)));
    }

    @Test
    public void recusaTipoErrado() {
        assertThrows(InvalidToolCallException.class, () -> registry.validate("ajustar_limiar", args("valor", "alto")));
        assertThrows(InvalidToolCallException.class, () -> registry.validate("emitir_alerta", args("tipo", 3.0, "motivo", "x")));
        assertThrows(InvalidToolCallException.class, () -> registry.validate("emitir_alerta", args("tipo", "ERRO_GROSSEIRO", "motivo", 5.0)));
    }

    @Test
    public void recusaForaDaFaixaEEnumInvalidoETextoGrande() {
        assertThrows(InvalidToolCallException.class, () -> registry.validate("ajustar_limiar", args("valor", 99.0)));
        assertThrows(InvalidToolCallException.class, () -> registry.validate("ajustar_limiar", args("valor", 2.0)));
        assertThrows(InvalidToolCallException.class, () -> registry.validate("ajustar_periodo_amostragem", args("ms", 100.0)));
        assertThrows(InvalidToolCallException.class, () -> registry.validate("ajustar_periodo_amostragem", args("ms", 1000.5)));
        assertThrows(InvalidToolCallException.class, () -> registry.validate("emitir_alerta", args("tipo", "OUTRO", "motivo", "x")));
        StringBuilder big = new StringBuilder();
        for (int i = 0; i < 121; i++) {
            big.append('x');
        }
        assertThrows(InvalidToolCallException.class,
                () -> registry.validate("declarar_evidencia_insuficiente", args("motivo", big.toString())));
        assertThrows(InvalidToolCallException.class,
                () -> registry.validate("declarar_evidencia_insuficiente", args("motivo", "")));
    }

    @Test
    public void executarChamaOTratadorEReconfiguraAEstado() throws Exception {
        registry.execute(registry.validate("ajustar_limiar", args("valor", 4.5)));
        registry.execute(registry.validate("ajustar_periodo_amostragem", args("ms", 2000.0)));
        registry.execute(registry.validate("emitir_alerta", args("tipo", "ERRO_GROSSEIRO", "motivo", "z = 9")));
        registry.execute(registry.validate("declarar_evidencia_insuficiente", args("motivo", "pouco dado")));

        assertEquals(4.5, state.getThreshold(), 1e-12);
        assertEquals(2000, state.getSamplingPeriodMs());
        assertEquals(1, state.getAlerts());
        assertEquals(1, state.getAbstentions());
        assertEquals(4, state.recentEvents().size());
    }

    @Test
    public void naoRegistraDuasFerramentasComOMesmoNome() {
        assertThrows(IllegalArgumentException.class,
                () -> registry.register(ToolSpec.named("nenhuma_acao", "repetida"), a -> { }));
    }
}
