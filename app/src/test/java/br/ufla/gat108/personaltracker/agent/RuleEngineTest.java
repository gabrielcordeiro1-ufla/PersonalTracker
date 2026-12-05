package br.ufla.gat108.personaltracker.agent;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class RuleEngineTest {

    private final RuleEngine engine = new RuleEngine();
    private final ToolRegistry registry = AgentTools.registry(new AgentState());
    private final OutputValidator validator = new OutputValidator();

    /** Contexto limpo e saudável; os testes alteram só o que importa. */
    private static AgentContext ctx(int window, double z, double chi, int removed, double acc, double silence, double threshold) {
        return new AgentContext(window, z, chi, removed, acc, 1.4, silence, threshold, 1000);
    }

    private ToolCall decide(AgentContext c) throws Exception {
        return validator.validate(engine.infer(c), registry);
    }

    @Test
    public void janelaCurtaSilencioOuAcuraciaRuimLevamAAbstencao() throws Exception {
        assertEquals(AgentTools.ABSTAIN, decide(ctx(5, 0, 0, 0, 5, 1, 3.5)).name);
        assertEquals(AgentTools.ABSTAIN, decide(ctx(30, 0, 0, 0, 5, 20, 3.5)).name);
        assertEquals(AgentTools.ABSTAIN, decide(ctx(30, 0, 0, 0, 80, 1, 3.5)).name);
        assertEquals(AgentTools.ABSTAIN, decide(ctx(0, 0, 0, 0, 0, ContextBuilder.NO_FIX_SECONDS, 3.5)).name);
    }

    @Test
    public void ruidoAcimaDoDeclaradoSobeOLimiar() throws Exception {
        ToolCall c = decide(ctx(30, 3.9, 3.0, 2, 5, 1, 3.5));
        assertEquals(AgentTools.THRESHOLD, c.name);
        assertEquals(4.0, (Double) c.args().get("valor"), 1e-12);
    }

    @Test
    public void ruidoComLimiarJaNoMaximoAbstemSe() throws Exception {
        assertEquals(AgentTools.ABSTAIN, decide(ctx(30, 3.9, 3.0, 2, 5, 1, 6.0)).name);
    }

    @Test
    public void erroGrosseiroComEvidenciaForteGeraAlerta() throws Exception {
        ToolCall c = decide(ctx(30, 9.0, 0.8, 1, 5, 1, 3.5));
        assertEquals(AgentTools.ALERT, c.name);
        assertEquals("ERRO_GROSSEIRO", c.args().get("tipo"));
        assertTrue(((String) c.args().get("motivo")).contains("9.0"));
    }

    @Test
    public void erroGrosseiroComEvidenciaFracaAbstemSe() throws Exception {
        // z = 4,0 passou do limiar 3,5, mas não de 1,3 x 3,5 = 4,55
        ToolCall c = decide(ctx(30, 4.0, 0.8, 1, 5, 1, 3.5));
        assertEquals(AgentTools.ABSTAIN, c.name);
        assertTrue(((String) c.args().get("motivo")).contains("evidência fraca"));
    }

    @Test
    public void acuraciaMediaRuimGeraAlertaDeAcuraciaDegradada() throws Exception {
        ToolCall c = decide(ctx(30, 1.0, 0.5, 0, 30, 1, 3.5));
        assertEquals(AgentTools.ALERT, c.name);
        assertEquals("ACURACIA_DEGRADADA", c.args().get("tipo"));
    }

    @Test
    public void tudoNormalNaoFazNada() throws Exception {
        assertEquals(AgentTools.NOOP, decide(ctx(30, 1.0, 0.5, 0, 5, 1, 3.5)).name);
    }

    @Test
    public void asRegrasTemPrioridadeNaOrdemDeclarada() throws Exception {
        // janela curta vence erro grosseiro
        assertEquals(AgentTools.ABSTAIN, decide(ctx(5, 9.0, 0.8, 1, 5, 1, 3.5)).name);
    }

    @Test
    public void todaSaidaDoRuleEngineEhValidaParaOValidador() throws Exception {
        for (int w : new int[]{0, 5, 30}) {
            for (double z : new double[]{0, 4, 9}) {
                for (int rem : new int[]{0, 1, 3}) {
                    for (double chi : new double[]{0.5, 3}) {
                        for (double acc : new double[]{5, 30, 80}) {
                            decide(ctx(w, z, chi, rem, acc, 1, 3.5));   // não pode lançar
                        }
                    }
                }
            }
        }
    }
}
