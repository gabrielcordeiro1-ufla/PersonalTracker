package br.ufla.gat108.personaltracker.evidence;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import br.ufla.gat108.personaltracker.agent.AgentContext;
import br.ufla.gat108.personaltracker.agent.AgentLoop;
import br.ufla.gat108.personaltracker.agent.AgentState;
import br.ufla.gat108.personaltracker.agent.AgentStats;
import br.ufla.gat108.personaltracker.agent.AgentTools;
import br.ufla.gat108.personaltracker.agent.ContextBuilder;
import br.ufla.gat108.personaltracker.agent.Decision;
import br.ufla.gat108.personaltracker.agent.SimulatedModelEngine;
import br.ufla.gat108.personaltracker.domain.Fix;
import br.ufla.gat108.personaltracker.fault.FaultInjector;
import br.ufla.gat108.personaltracker.fault.FaultSpec;
import br.ufla.gat108.personaltracker.profiling.Profiler;
import br.ufla.gat108.personaltracker.replay.AgentReplay;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;

import org.junit.Test;

/**
 * Capacidade 8: catálogo de ferramentas com esquema, taxa de saída inválida sobre mais de cem
 * decisões, recuo seguro, abstenção e o sistema seguindo com o modelo removido em execução.
 * Reproduz com ./gradlew cleanTest test; a saída é app/build/evidence/cap8_agente.md.
 *
 * ATENÇÃO: o "modelo" aqui é o SimulatedModelEngine, uma simulação com semente fixa. Os números de
 * saída inválida validam o validador e o recuo seguro, não o desempenho de um modelo real.
 */
public class Cap8EvidenceTest {

    private static final long SEED = 20261019L;

    private static final FaultSpec[] VARIANTS = {
            FaultSpec.none(),
            FaultSpec.none().withJumps(1, 40.0),
            FaultSpec.none().withJumps(1, 25.0),
            FaultSpec.none().withJumps(1, 15.0),
            FaultSpec.none().withPositionNoise(4.0),
            FaultSpec.none().withPositionNoise(8.0),
            FaultSpec.none().withLoss(0.3).withJumps(1, 40.0)
    };

    /** Um contexto por (janela real x variante de falha), com o limiar padrão. */
    private static List<AgentContext> contexts() throws IOException {
        List<AgentContext> list = new ArrayList<>();
        long trial = 0;
        for (List<Fix> window : Cap2Data.allRealWindows()) {
            for (FaultSpec spec : VARIANTS) {
                List<Fix> degraded = new FaultInjector(SEED + trial++).inject(window, spec).getFixes();
                long now = degraded.get(degraded.size() - 1).getTimestamp() + 1000L;
                list.add(ContextBuilder.build(degraded, now, AgentState.DEFAULT_THRESHOLD, AgentState.DEFAULT_PERIOD_MS));
            }
        }
        return list;
    }

    private static String ms(long nanos) {
        return String.format(Locale.US, "%.3f", nanos / 1e6);
    }

    @Test
    public void evidenciaDoAgente() throws Exception {
        List<AgentContext> contexts = contexts();
        assertTrue("decisões: " + contexts.size(), contexts.size() >= 100);

        // ---- A: só o RuleEngine ----
        Profiler profilerA = new Profiler();
        AgentLoop ruleOnly = new AgentLoop(null, new AgentState(), 500, System::currentTimeMillis);
        ruleOnly.setProfiler(profilerA);
        List<Decision> decisionsA = new ArrayList<>();
        for (AgentContext c : contexts) {
            decisionsA.add(ruleOnly.step(c));
        }
        AgentStats.Snapshot a = ruleOnly.stats().snapshot();

        // ---- B: modelo SIMULADO (20% de saídas malformadas) com recuo para o RuleEngine ----
        AgentLoop withModel = new AgentLoop(new SimulatedModelEngine(SEED, 0.20, 0), new AgentState(), 500,
                System::currentTimeMillis);
        List<Decision> decisionsB = new ArrayList<>();
        for (AgentContext c : contexts) {
            decisionsB.add(withModel.step(c));
        }
        AgentStats.Snapshot b = withModel.stats().snapshot();

        // ---- C: modelo removido em execução, num ensaio com saltos injetados ----
        AgentLoop removable = new AgentLoop(new SimulatedModelEngine(SEED, 0.0, 0), new AgentState(), 500,
                System::currentTimeMillis);
        AgentReplay.Report replay = new AgentReplay().run(ReplayEngineRecord.walk(), FaultSpec.none().withJumps(3, 40.0),
                SEED, 30, removable, 4);

        StringBuilder md = new StringBuilder();
        md.append("# Evidência da capacidade 8: agente, abstenção e modelo substituível\n\n");
        md.append("**Aviso:** o \"modelo\" é o `SimulatedModelEngine` (simulação com semente fixa e 20% de saídas malformadas). ")
          .append("Os números de saída inválida validam o validador e o recuo seguro, não o desempenho de um modelo real.\n\n");

        md.append("## 1. Catálogo de ferramentas, com o esquema\n\n```\n").append(ruleOnly.registry().describe()).append("```\n\n");

        md.append(String.format(Locale.US, "## 2. Decisões (%d contextos: %d janelas reais x %d tipos de falha, semente base %d)%n%n",
                contexts.size(), contexts.size() / VARIANTS.length, VARIANTS.length, SEED));
        md.append("| Motor principal | Decisões | Chamadas ao motor | Saídas inválidas | **Taxa de saída inválida** | Recuos para o RuleEngine | Abstenções | Alertas | Erros |\n|---|---|---|---|---|---|---|---|---|\n");
        md.append(String.format(Locale.US, "| nenhum (só RuleEngine) | %d | 0 | 0 | - | 0 | %d | %d | %d |%n",
                a.decisions, a.abstentions, ruleOnlyAlerts(a), a.errors));
        md.append(String.format(Locale.US, "| modelo (simulado) | %d | %d | %d | **%.1f%%** | %d | %d | %d | %d |%n",
                b.decisions, b.primaryAttempts, b.invalidOutputs, 100.0 * b.invalidRate(), b.fallbacks, b.abstentions,
                ruleOnlyAlerts(b), b.errors));

        md.append("\nFerramentas executadas (só RuleEngine): ").append(a.byTool).append("\n\n");
        md.append("Ferramentas executadas (modelo simulado com recuo): ").append(b.byTool).append("\n\n");

        Map<String, Integer> reasons = new TreeMap<>();
        for (Decision d : decisionsB) {
            if (d.fallbackReason != null) {
                String key = d.fallbackReason.split(":")[0] + (d.fallbackReason.startsWith("saída inválida")
                        ? ":" + d.fallbackReason.split(":")[1].trim().split(" ")[0] : "");
                reasons.merge(key, 1, Integer::sum);
            }
        }
        md.append("Motivos de recuo (modelo simulado): ").append(reasons).append("\n\n");

        Profiler.Stats lat = profilerA.stats("agente");
        md.append(String.format(Locale.US, "Latência da decisão do RuleEngine (JVM): mediana %s ms, p99 %s ms, máx %s ms (%d decisões).%n%n",
                ms(lat.p50Nanos), ms(lat.p99Nanos), ms(lat.maxNanos), lat.count));

        md.append("## 3. Log: recuo seguro e abstenção em ação\n\n```\n");
        int shownFallback = 0;
        int shownAbstain = 0;
        for (int i = 0; i < decisionsB.size() && (shownFallback < 4 || shownAbstain < 3); i++) {
            Decision d = decisionsB.get(i);
            if (d.fallbackReason != null && shownFallback < 4) {
                md.append(String.format(Locale.US, "decisão %3d | z=%.1f | %s%n", i + 1, contexts.get(i).maxNormalizedResidual, d));
                shownFallback++;
            } else if (d.abstained && shownAbstain < 3) {
                md.append(String.format(Locale.US, "decisão %3d | z=%.1f | %s%n", i + 1, contexts.get(i).maxNormalizedResidual, d));
                shownAbstain++;
            }
        }
        md.append("```\n\n");

        md.append("## 4. Modelo removido em execução (ensaio com 3 saltos de 40 m)\n\n");
        md.append("| Janela | Motor que decidiu | Ferramenta | Observação |\n|---|---|---|---|\n");
        for (AgentReplay.Step s : replay.steps) {
            md.append(String.format(Locale.US, "| %d | %s | %s | %s |%n", s.window, s.decision.engine, s.decision.tool,
                    s.modelRemovedHere ? "**o modelo foi removido antes desta decisão**" : ""));
        }
        md.append(String.format(Locale.US, "%nDecisões: %d; erros: %d; o sistema seguiu pelo RuleEngine depois da remoção.%n",
                replay.stats.decisions, replay.stats.errors));

        Path dir = Paths.get(System.getProperty("user.dir"), "build", "evidence");
        Files.createDirectories(dir);
        Files.write(dir.resolve("cap8_agente.md"), md.toString().getBytes(StandardCharsets.UTF_8));
        System.out.println(md);

        // critérios quantitativos
        assertEquals(0, a.invalidOutputs);
        assertEquals(0, a.errors);
        assertEquals(0, a.fallbacks);
        assertTrue(a.abstentions > 0);
        assertTrue(ruleOnlyAlerts(a) > 0);
        assertEquals(contexts.size(), b.decisions);
        assertEquals(0, b.errors);                                  // nunca propaga exceção
        assertEquals(b.invalidOutputs, b.fallbacks);                // toda saída inválida virou recuo seguro
        assertTrue("taxa " + b.invalidRate(), b.invalidRate() >= 0.05 && b.invalidRate() <= 0.40);
        assertTrue(replay.steps.size() >= 5);
        assertEquals(0, replay.stats.errors);
        for (AgentReplay.Step s : replay.steps) {
            if (s.window >= 4) {
                assertEquals("regras", s.decision.engine);
                assertFalse(s.decision.error);
            } else {
                assertEquals("modelo (simulado)", s.decision.engine);
            }
        }
        ruleOnly.close();
        withModel.close();
        removable.close();
    }

    private static long ruleOnlyAlerts(AgentStats.Snapshot s) {
        Long n = s.byTool.get(AgentTools.ALERT);
        return n == null ? 0L : n;
    }

    /** O trajeto gravado de demonstração (o mesmo que a tela de ensaio usa). */
    static final class ReplayEngineRecord {
        static List<Fix> walk() throws IOException {
            return Cap2Data.load("walk1.csv", 0.114f);
        }
    }
}
