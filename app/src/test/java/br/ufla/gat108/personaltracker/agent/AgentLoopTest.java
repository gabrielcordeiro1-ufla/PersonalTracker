package br.ufla.gat108.personaltracker.agent;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

import br.ufla.gat108.personaltracker.domain.Fix;
import br.ufla.gat108.personaltracker.domain.Track;

import org.junit.Test;

public class AgentLoopTest {

    /** Erro grosseiro bem corroborado: o RuleEngine alerta. */
    private static final AgentContext STRONG = new AgentContext(30, 9.0, 0.8, 1, 5, 1.4, 1, 3.5, 1000);
    /** Nada de errado. */
    private static final AgentContext CALM = new AgentContext(30, 1.0, 0.5, 0, 5, 1.4, 1, 3.5, 1000);

    /** Motor de teste com resposta fixa. */
    private static InferenceEngine fixed(String name, String output) {
        return new InferenceEngine() {
            @Override public String name() { return name; }
            @Override public String infer(AgentContext c) { return output; }
        };
    }

    private static AgentLoop loop(InferenceEngine primary, long budgetMs) {
        return new AgentLoop(primary, new AgentState(), budgetMs, System::currentTimeMillis);
    }

    @Test
    public void semMotorPrincipalDecidePeloRuleEngine() {
        AgentLoop agent = loop(null, 200);

        Decision d = agent.step(STRONG);

        assertEquals("regras", d.engine);
        assertEquals(AgentTools.ALERT, d.tool);
        assertFalse(d.error);
        assertEquals(0, agent.stats().snapshot().primaryAttempts);
        assertEquals(1, agent.state().getAlerts());
        agent.close();
    }

    @Test
    public void motorPrincipalValidoEUsadoEAFerramentaExecuta() {
        AgentLoop agent = loop(fixed("modelo", "Resposta: {\"tool\":\"ajustar_limiar\",\"args\":{\"valor\":4.5}}"), 500);

        Decision d = agent.step(CALM);

        assertEquals("modelo", d.engine);
        assertEquals(AgentTools.THRESHOLD, d.tool);
        assertEquals(null, d.fallbackReason);
        assertEquals(4.5, agent.state().getThreshold(), 1e-12);     // a camada 1 foi reconfigurada
        agent.close();
    }

    @Test
    public void saidaInvalidaDoModeloCaiNoRecuoSeguro() {
        AgentLoop agent = loop(fixed("modelo", "{\"tool\":\"ajustar_limiar\",\"args\":{\"valor\":99}}"), 500);

        Decision d = agent.step(STRONG);

        assertEquals("regras", d.engine);
        assertTrue(d.fallbackReason.contains("saída inválida"));
        AgentStats.Snapshot s = agent.stats().snapshot();
        assertEquals(1, s.invalidOutputs);
        assertEquals(1, s.fallbacks);
        assertEquals(1.0, s.invalidRate(), 1e-12);
        assertEquals(4.0 * 0 + 3.5, agent.state().getThreshold(), 1e-12);   // o valor inválido NÃO foi aplicado
        agent.close();
    }

    @Test
    public void excecaoDoMotorCaiNoRecuoSeguro() {
        InferenceEngine broken = new InferenceEngine() {
            @Override public String name() { return "modelo"; }
            @Override public String infer(AgentContext c) throws Exception { throw new IllegalStateException("falha nativa"); }
        };
        AgentLoop agent = loop(broken, 500);

        Decision d = agent.step(STRONG);

        assertEquals("regras", d.engine);
        assertTrue(d.fallbackReason.contains("falha nativa"));
        assertEquals(1, agent.stats().snapshot().engineErrors);
        assertFalse(d.error);
        agent.close();
    }

    @Test
    public void estouroDoOrcamentoDeLatenciaCaiNoRecuoEDepoisOMotorFicaOcupado() {
        // motor que ignora interrupção, como uma chamada nativa: Future.cancel não o para
        InferenceEngine slow = new InferenceEngine() {
            @Override public String name() { return "modelo"; }
            @Override public String infer(AgentContext c) {
                long end = System.nanoTime() + 600_000_000L;
                while (System.nanoTime() < end) {
                    // ocupado
                }
                return "{\"tool\":\"nenhuma_acao\",\"args\":{}}";
            }
        };
        AgentLoop agent = loop(slow, 50);

        Decision first = agent.step(STRONG);
        Decision second = agent.step(STRONG);   // o motor ainda está ocupado com a chamada anterior

        assertEquals("regras", first.engine);
        assertTrue(first.fallbackReason.contains("orçamento de latência"));
        assertEquals("regras", second.engine);
        assertTrue(second.fallbackReason.contains("ocupado"));
        AgentStats.Snapshot s = agent.stats().snapshot();
        assertEquals(1, s.timeouts);
        assertEquals(1, s.busy);
        assertEquals(2, s.fallbacks);
        agent.close();
    }

    @Test
    public void alertaDoModeloSemCorroboracaoDoDetectorViraAbstencao() {
        String alert = "{\"tool\":\"emitir_alerta\",\"args\":{\"tipo\":\"ERRO_GROSSEIRO\",\"motivo\":\"acho que errou\"}}";
        AgentLoop agent = loop(fixed("modelo", alert), 500);

        Decision d = agent.step(CALM);   // z = 1,0: o detector não viu nada

        assertEquals(AgentTools.ABSTAIN, d.tool);
        assertTrue(d.abstained);
        assertEquals(0, agent.state().getAlerts());
        assertEquals(1, agent.stats().snapshot().uncorroborated);
        agent.close();
    }

    @Test
    public void alertaDoModeloComCorroboracaoEExecutado() {
        String alert = "{\"tool\":\"emitir_alerta\",\"args\":{\"tipo\":\"ERRO_GROSSEIRO\",\"motivo\":\"salto\"}}";
        AgentLoop agent = loop(fixed("modelo", alert), 500);

        Decision d = agent.step(STRONG);

        assertEquals(AgentTools.ALERT, d.tool);
        assertEquals(1, agent.state().getAlerts());
        agent.close();
    }

    @Test
    public void nuncaPropagaExcecaoMesmoComEntradaInesperada() {
        AgentLoop agent = loop(null, 200);

        Decision d = agent.step(null);   // contexto nulo: o NullPointerException fica dentro do agente

        assertTrue(d.error);
        assertEquals(1, agent.stats().snapshot().errors);
        agent.close();
    }

    @Test
    public void ruidoAcimaDoDeclaradoReconfiguraOLimiarFechandoAMalha() {
        AgentLoop agent = loop(null, 200);
        AgentContext noisy = new AgentContext(30, 3.9, 3.0, 2, 5, 1.4, 1, agent.state().getThreshold(), 1000);

        agent.step(noisy);
        assertEquals(4.0, agent.state().getThreshold(), 1e-12);

        // o próximo contexto já vem com o limiar novo: sobe mais um degrau
        agent.step(new AgentContext(30, 3.9, 3.0, 2, 5, 1.4, 1, agent.state().getThreshold(), 1000));
        assertEquals(4.5, agent.state().getThreshold(), 1e-12);
        agent.close();
    }

    @Test
    public void removerOModeloEmExecucaoMantemOSistemaFuncionando() {
        AgentLoop agent = loop(new SimulatedModelEngine(3L, 0.0, 0), 500);

        for (int i = 0; i < 5; i++) {
            assertEquals("modelo (simulado)", agent.step(STRONG).engine);
        }
        agent.setPrimary(null);                                   // o modelo é removido em execução
        for (int i = 0; i < 5; i++) {
            Decision d = agent.step(STRONG);
            assertEquals("regras", d.engine);
            assertEquals(AgentTools.ALERT, d.tool);               // mesma decisão, agora pelo RuleEngine
            assertFalse(d.error);
        }
        AgentStats.Snapshot s = agent.stats().snapshot();
        assertEquals(10, s.decisions);
        assertEquals(0, s.errors);
        assertEquals(10, s.byTool.get(AgentTools.ALERT).longValue());
        agent.close();
    }

    @Test
    public void actAnalisaAJanelaDoTrackSemLancar() throws Exception {
        AgentLoop agent = new AgentLoop(null, new AgentState(), 200, () -> 60_000L);
        Track track = new Track(100);
        for (Fix f : WalkData.walk("walk1.csv").subList(30, 70)) {
            track.addFix(f);
        }

        agent.act(track);
        agent.act(new Track(10));       // trajeto vazio: abstenção, sem exceção

        AgentStats.Snapshot s = agent.stats().snapshot();
        assertEquals(2, s.decisions);
        assertEquals(0, s.errors);
        assertEquals(1, s.abstentions);   // o vazio
        agent.close();
    }

    @Test
    public void orcamentoInvalidoLancaExcecao() {
        assertThrows(IllegalArgumentException.class, () -> new AgentLoop(null, new AgentState(), 0, System::currentTimeMillis));
    }
}
