package br.ufla.gat108.personaltracker.agent;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertThrows;

import org.junit.Test;

public class OutputValidatorTest {

    private final ToolRegistry registry = AgentTools.registry(new AgentState());
    private final OutputValidator validator = new OutputValidator();

    @Test
    public void aceitaJsonPuro() throws Exception {
        ToolCall c = validator.validate("{\"tool\":\"ajustar_limiar\",\"args\":{\"valor\":4.0}}", registry);
        assertEquals("ajustar_limiar", c.name);
        assertEquals(4.0, (Double) c.args().get("valor"), 1e-12);
    }

    @Test
    public void extraiOJsonDeTextoSoltoEDeBlocoDeCodigo() throws Exception {
        String raw = "Claro! Segue:\n```json\n{\"tool\":\"nenhuma_acao\",\"args\":{}}\n```\nEspero ter ajudado.";
        assertEquals("nenhuma_acao", validator.validate(raw, registry).name);
    }

    @Test
    public void argsPodeFicarForaQuandoAFerramentaNaoTemArgumentos() throws Exception {
        assertEquals("nenhuma_acao", validator.validate("{\"tool\":\"nenhuma_acao\"}", registry).name);
    }

    @Test
    public void recusaSaidasInvalidasComMotivo() {
        String[] bad = {
                null, "", "   ", "só texto, sem chaves",
                "{\"tool\":\"ajustar_limiar\",\"args\":{\"valor\":4.0",              // truncado
                "{\"tool\":\"reiniciar_aparelho\",\"args\":{}}",                      // ferramenta desconhecida
                "{\"tool\":\"ajustar_limiar\",\"args\":{\"valor\":99}}",              // fora da faixa
                "{\"tool\":\"ajustar_limiar\",\"args\":{\"valor\":\"alto\"}}",        // tipo errado
                "{\"tool\":\"emitir_alerta\",\"args\":{\"tipo\":\"ERRO_GROSSEIRO\"}}",// argumento ausente
                "{\"tool\":42,\"args\":{}}",                                          // tool não é texto
                "{\"args\":{}}",                                                      // sem tool
                "{\"tool\":\"nenhuma_acao\",\"args\":[1]}",                           // args não é objeto
                "{\"tool\":\"nenhuma_acao\",\"args\":{},\"raciocinio\":\"x\"}",       // campo não previsto
                "[1,2,3]", "{\"tool\":\"nenhuma_acao\",\"args\":{}} {\"x\"}"          // não objeto / lixo
        };
        for (String s : bad) {
            assertThrows("deveria recusar: " + s, InvalidToolCallException.class, () -> validator.validate(s, registry));
        }
    }
}
