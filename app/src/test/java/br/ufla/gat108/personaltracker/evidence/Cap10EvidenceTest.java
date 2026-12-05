package br.ufla.gat108.personaltracker.evidence;

import static org.junit.Assert.*;

import br.ufla.gat108.personaltracker.agent.AgentContext;
import br.ufla.gat108.personaltracker.agent.ContextBuilder;
import br.ufla.gat108.personaltracker.agent.InferenceEngine;
import br.ufla.gat108.personaltracker.agent.RuleEngine;
import br.ufla.gat108.personaltracker.agent.SimulatedModelEngine;
import br.ufla.gat108.personaltracker.domain.Fix;
import br.ufla.gat108.personaltracker.io.GpsLoggerCsvReader;
import br.ufla.gat108.personaltracker.learning.DayData;
import br.ufla.gat108.personaltracker.learning.LearningConfig;
import br.ufla.gat108.personaltracker.learning.LearningRunner;
import br.ufla.gat108.personaltracker.validation.AmdahlExperiment;
import br.ufla.gat108.personaltracker.validation.BlindProtocol;
import br.ufla.gat108.personaltracker.validation.BlindTrial;
import br.ufla.gat108.personaltracker.validation.EngineScore;
import br.ufla.gat108.personaltracker.validation.NoActionEngine;
import org.junit.Test;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileWriter;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.atomic.AtomicIntegerArray;

/**
 * Capacidade 10: ensaio cego (agente com modelo x agente só com regras), experimento de Amdahl
 * e classificação TRL (a tabela TRL está em docs/TRL.md).
 *
 * Reproduz com ./gradlew cleanTest test. Os dados retidos são os dias mais recentes da pasta
 * dados_gpslogger/ (a mesma regra da capacidade 7); sem a pasta, o ensaio roda nas caminhadas de
 * desenvolvimento e a evidência sai marcada como NÃO CEGA.
 * Variáveis opcionais: CAP7_DATA, CAP7_HELDOUT, CAP10_OUT, CAP10_FREEZE.
 *
 * ATENÇÃO: o "modelo" é o SimulatedModelEngine. Ele embrulha o RuleEngine, então o ensaio mede o
 * arcabouço (validador, recuo, métricas), não um modelo real.
 */
public class Cap10EvidenceTest {

    /** Fixada antes de ver qualquer resultado; não ajustar depois. */
    private static final long BLIND_SEED = 20261203L;
    private static final int REPETITIONS = 5;
    /** Os dias retidos têm poucos fixes: passo de 15 dá 50% de sobreposição entre janelas vizinhas. */
    private static final int HELD_OUT_STRIDE = 15;

    private static List<List<Fix>> developmentWindows() throws Exception {
        float speedAccuracy = Cap2Data.estimatedSpeedAccuracy();
        List<List<Fix>> windows = new ArrayList<>();
        for (String walk : Cap2Data.WALKS) {
            windows.addAll(GpsLoggerCsvReader.windows(Cap2Data.load(walk, speedAccuracy), 30, HELD_OUT_STRIDE));
        }
        return windows;
    }

    private static final class Source {
        List<List<Fix>> windows = new ArrayList<>();
        boolean blind;
        String description;
    }

    private static Source loadHeldOut() throws Exception {
        Source s = new Source();
        String dir = System.getenv("CAP7_DATA") != null ? System.getenv("CAP7_DATA") : "../dados_gpslogger";
        File[] csvs = new File(dir).listFiles((d, name) -> name.toLowerCase().endsWith(".csv"));
        if (csvs != null && csvs.length > 0) {
            Arrays.sort(csvs);
            List<List<Fix>> files = new ArrayList<>();
            for (File f : csvs) {
                try (Reader r = new InputStreamReader(new FileInputStream(f), StandardCharsets.UTF_8)) {
                    files.add(GpsLoggerCsvReader.read(r, 0.114f).getFixes());
                } catch (IllegalArgumentException | java.io.IOException e) {
                    // formato diferente: ignorado, como na capacidade 7
                }
            }
            List<DayData> days = DayData.group(files, new LearningConfig().utcOffsetMs);
            if (days.size() >= 2) {
                int held = LearningRunner.defaultHeldOut(days.size());
                String env = System.getenv("CAP7_HELDOUT");
                if (env != null && !env.trim().isEmpty()) {
                    held = Math.max(1, Math.min(Integer.parseInt(env.trim()), days.size() - 1));
                }
                StringBuilder names = new StringBuilder();
                for (DayData d : days.subList(days.size() - held, days.size())) {
                    for (List<Fix> seg : d.segments) {
                        s.windows.addAll(GpsLoggerCsvReader.windows(seg, 30, HELD_OUT_STRIDE));
                    }
                    names.append(names.length() == 0 ? "" : ", ").append(d.label);
                }
                if (!s.windows.isEmpty()) {
                    s.blind = true;
                    s.description = "dias retidos " + names + " (de " + days.size() + " dias em " + dir + ")";
                    return s;
                }
            }
        }
        s.windows = developmentWindows();
        s.blind = false;
        s.description = "caminhadas de desenvolvimento (walk1-3), sem pasta dados_gpslogger/";
        return s;
    }

    private static BlindProtocol.Candidate candidate(final String description, final InferenceFactory f) {
        return new BlindProtocol.Candidate() {
            public String description() { return description; }
            public InferenceEngine newEngine() { return f.create(); }
        };
    }

    private interface InferenceFactory {
        InferenceEngine create();
    }

    @Test
    public void evidenciaDoEnsaioCegoEDeAmdahl() throws Exception {
        Source src = loadHeldOut();
        BlindProtocol protocol = new BlindProtocol(BLIND_SEED);
        List<BlindTrial> trials = protocol.buildTrials(src.windows);
        assertTrue("ensaios: " + trials.size(), trials.size() >= 100);

        BlindProtocol.Outcome outcome = protocol.run(trials, Arrays.asList(
                candidate("agente só com regras (RuleEngine)", () -> null),
                candidate("agente com modelo **SIMULADO** (20% de saídas malformadas, recuo para as regras)",
                        () -> new SimulatedModelEngine(BLIND_SEED, 0.20, 0)),
                candidate("controle negativo (sempre nenhuma_acao)", NoActionEngine::new)));

        // ---------- Amdahl ----------
        final List<List<Fix>> windows = src.windows;
        final int base = windows.size();
        long probeStart = System.nanoTime();
        runPass(windows, 1, new AtomicIntegerArray(base));
        double onePass = Math.max(1e-6, (System.nanoTime() - probeStart) / 1e9);
        final int repeat = Math.max(1, (int) Math.ceil(0.4 / onePass));      // ~0,4 s com 1 fio
        final int items = base * repeat;
        final AtomicIntegerArray results = new AtomicIntegerArray(items);
        final int[] merged = new int[1];
        AmdahlExperiment.Workload work = new AmdahlExperiment.Workload() {
            final ThreadLocal<RuleEngine> engine = ThreadLocal.withInitial(RuleEngine::new);
            public int size() { return items; }
            public void process(int i) {
                List<Fix> w = windows.get(i % base);
                long now = w.get(w.size() - 1).getTimestamp() + 1000L;
                AgentContext c = ContextBuilder.build(w, now, 3.5, 1000);
                results.set(i, engine.get().infer(c).length());
            }
            public void merge() {          // parte serial: juntar os resultados
                int sum = 0;
                for (int i = 0; i < items; i++) {
                    sum += results.get(i);
                }
                merged[0] = sum;
            }
        };
        int cores = Runtime.getRuntime().availableProcessors();
        int[] threads = {1, 2, 4, 8};
        AmdahlExperiment.Result amdahl = new AmdahlExperiment(REPETITIONS).run(work, threads, cores);
        assertTrue(merged[0] > 0);

        // ---------- relatório ----------
        StringBuilder md = new StringBuilder();
        md.append("# Evidência da capacidade 10: validação cega, Amdahl e TRL\n\n");
        String freeze = System.getenv("CAP10_FREEZE");
        md.append("Data de congelamento dos limiares do agente: ").append(freeze == null ? "[PREENCHER]" : freeze).append("\n\n");
        if (!src.blind) {
            md.append("> **ESTA EXECUÇÃO NÃO É CEGA.** Sem a pasta `dados_gpslogger/` o ensaio usou as caminhadas em que os limiares foram ")
              .append("ajustados. Serve para testar o arcabouço, não como evidência de validação.\n\n");
        }
        md.append("> **Aviso:** o \"modelo\" é o `SimulatedModelEngine`, que embrulha o `RuleEngine` e erra o formato com probabilidade ")
          .append("fixa. Não é um modelo de linguagem. O ensaio valida o arcabouço (validador, recuo, métricas), não o desempenho de um modelo real.\n\n");

        md.append("## 1. Protocolo\n\n");
        md.append("- **Dados de avaliação:** ").append(src.description).append(". Janelas de 30 fixes")
          .append(" com passo " + HELD_OUT_STRIDE + " (50% de sobreposição entre vizinhas, então os ensaios não são independentes)")
          .append(": ").append(src.windows.size()).append(".\n");
        md.append("- **Separação ajuste/avaliação:** os limiares do RuleEngine foram fixados nas capacidades 4 e 8 com as caminhadas de outubro; ")
          .append("o ensaio usa só dias retidos. Nada foi ajustado depois de ver o resultado.\n");
        md.append(String.format(Locale.US, "- **Ensaios:** %d = %d janelas x 4 falhas (sem falha; salto de 40, 25 e 15 m), semente cega %d, ordem embaralhada.%n",
                trials.size(), src.windows.size(), BLIND_SEED));
        md.append("- **Verdade de terreno (só o avaliador vê):** sem falha = a decisão correta é `nenhuma_acao`; com salto = a correta é `emitir_alerta` ERRO_GROSSEIRO. ")
          .append("O motor recebe só o contexto.\n");
        md.append("- **Cegueira:** os motores foram rodados sob rótulos anônimos, sorteados: ");
        for (int i = 0; i < outcome.blindLabels.size(); i++) {
            md.append(outcome.blindLabels.get(i)).append(i + 1 < outcome.blindLabels.size() ? ", " : ".\n\n");
        }
        md.append("- **As quatro métricas, iguais para todos:** (1) acurácia entre as decisões tomadas; (2) taxa de abstenção; ")
          .append("(3) taxa de saída inválida do motor principal; (4) latência da decisão, mediana e p95 (JVM do computador, não do aparelho).\n");
        md.append("- **Limitação do rótulo:** uma janela \"sem falha\" é real e pode ter erro grosseiro natural; isso conta como falso alarme. ")
          .append("A acurácia não conta as abstenções, que aparecem na métrica 2.\n\n");

        md.append("## 2. Resultado do ensaio cego\n\n");
        List<String> blindNames = new ArrayList<>();
        for (String l : outcome.blindLabels) {
            blindNames.add("Motor " + l);
        }
        md.append("Antes da revelação:\n\n").append(EngineScore.table(outcome.scores, blindNames)).append("\n");
        md.append("Revelação:\n\n");
        for (int i = 0; i < outcome.descriptions.size(); i++) {
            md.append("- Motor ").append(outcome.blindLabels.get(i)).append(" = ").append(outcome.descriptions.get(i)).append("\n");
        }
        md.append("\nTabela final:\n\n").append(EngineScore.table(outcome.scores, outcome.descriptions)).append("\n");

        EngineScore rules = outcome.scores.get(0);
        EngineScore sim = outcome.scores.get(1);
        EngineScore control = outcome.scores.get(2);
        md.append("## 3. O modelo agregou alguma coisa?\n\n");
        md.append(String.format(Locale.US, "Com o modelo **simulado**: acurácia %s contra %s das regras, abstenção %s contra %s, recall de salto %s contra %s. ",
                EngineScore.pct(sim.accuracy()), EngineScore.pct(rules.accuracy()), EngineScore.pct(sim.abstentionRate()),
                EngineScore.pct(rules.abstentionRate()), EngineScore.pct(sim.jumpRecall()), EngineScore.pct(rules.jumpRecall())));
        md.append(String.format(Locale.US, "A saída inválida do simulado foi %s e cada uma virou recuo seguro para as regras, sem erro. ", EngineScore.pct(sim.invalidRate)));
        md.append("**Não houve ganho de decisão, e não podia haver:** o simulado decide com o próprio RuleEngine. O que o ensaio mostra é que o recuo preserva a qualidade das regras mesmo com saída malformada. ");
        md.append("A pergunta \"o modelo agregou?\" só tem resposta com um modelo real atrás da interface `InferenceEngine`, rodando este mesmo protocolo. Sem ele, a resposta honesta é: **não medido**.\n\n");
        md.append(String.format(Locale.US, "O controle negativo (sempre `nenhuma_acao`) teve recall de salto %s e falso alarme %s: o protocolo distingue um motor que não detecta nada.%n%n",
                EngineScore.pct(control.jumpRecall()), EngineScore.pct(control.falseAlarmRate())));

        md.append("## 4. Experimento de Amdahl\n\n");
        md.append("Carga: o ciclo do agente (reconciliação da janela + decisão do RuleEngine) sobre janelas independentes, repartidas em blocos entre p fios. ")
          .append("A parte serial é a montagem das tarefas e a junção dos resultados. Cada configuração roda ")
          .append(REPETITIONS).append(" vezes, depois de aquecimento.\n\n");
        md.append(amdahl.markdown()).append("\n");
        md.append("Gráfico: `cap10_speedup.svg`, na mesma pasta.\n\n");
        md.append("Leitura: f é a fração paralelizável estimada por Karp-Flatt em cada p. Quando p passa do número de núcleos, o speedup deixa de crescer e f estimado cai: ")
          .append("é o limite da máquina, não da carga. Este experimento mede o pipeline atual. Com um modelo real, o `prefill` é a fração serial dominante da inferência e deve ser medido com este mesmo arcabouço (`AmdahlExperiment.Workload`). ")
          .append("Os números dependem do computador e podem ser repetidos no aparelho.\n");

        String out = System.getenv("CAP10_OUT") != null ? System.getenv("CAP10_OUT") : "build/evidence/cap10_validacao.md";
        File outFile = new File(out);
        if (outFile.getParentFile() != null) {
            outFile.getParentFile().mkdirs();
        }
        try (FileWriter w = new FileWriter(outFile)) {
            w.write(md.toString());
        }
        try (FileWriter w = new FileWriter(new File(outFile.getParentFile(), "cap10_speedup.svg"))) {
            w.write(amdahl.svg());
        }
        System.out.println(md);

        // critérios
        assertEquals(0, rules.errors);
        assertEquals(0, sim.errors);
        assertEquals(rules.correct, sim.correct);       // o simulado não pode "ganhar" nem "perder": é o RuleEngine
        assertEquals(0.0, control.jumpRecall(), 0.0);
        assertTrue(rules.jumpRecall() > control.jumpRecall());
        assertEquals(REPETITIONS, amdahl.configs.get(1).seconds.length);
    }

    private static void runPass(List<List<Fix>> windows, int p, AtomicIntegerArray sink) {
        RuleEngine e = new RuleEngine();
        for (int i = 0; i < windows.size(); i++) {
            List<Fix> w = windows.get(i);
            long now = w.get(w.size() - 1).getTimestamp() + 1000L;
            sink.set(i, e.infer(ContextBuilder.build(w, now, 3.5, 1000)).length());
        }
    }
}
