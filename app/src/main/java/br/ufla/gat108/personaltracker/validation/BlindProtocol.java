package br.ufla.gat108.personaltracker.validation;

import br.ufla.gat108.personaltracker.agent.AgentContext;
import br.ufla.gat108.personaltracker.agent.AgentLoop;
import br.ufla.gat108.personaltracker.agent.AgentState;
import br.ufla.gat108.personaltracker.agent.AgentStats;
import br.ufla.gat108.personaltracker.agent.AgentTools;
import br.ufla.gat108.personaltracker.agent.ContextBuilder;
import br.ufla.gat108.personaltracker.agent.Decision;
import br.ufla.gat108.personaltracker.agent.InferenceEngine;
import br.ufla.gat108.personaltracker.domain.Fix;
import br.ufla.gat108.personaltracker.fault.FaultInjector;
import br.ufla.gat108.personaltracker.fault.FaultSpec;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;

/**
 * Ensaio cego do agente.
 *
 * Separação ajuste/avaliação: os limiares do RuleEngine foram fixados nas capacidades 4 e 8, com
 * as caminhadas de outubro; os ensaios são montados SÓ com janelas de dias retidos, que nenhuma
 * dessas capacidades viu. Nada é ajustado depois de ver o resultado.
 *
 * Cegueira: (1) a verdade de terreno fica em BlindTrial e o motor só recebe o AgentContext;
 * (2) a ordem dos ensaios é embaralhada com a semente cega; (3) os motores são rodados com rótulos
 * anônimos (A, B, ...) atribuídos por sorteio, e a revelação é só depois da pontuação.
 *
 * O ensaio é reprodutível: mesma semente, mesmas janelas, mesmo resultado.
 */
public final class BlindProtocol {

    /** Falhas injetadas nas janelas reais: uma limpa e três saltos de tamanhos diferentes. */
    public static final FaultSpec[] FAULTS = {
            FaultSpec.none(),
            FaultSpec.none().withJumps(1, 40.0),
            FaultSpec.none().withJumps(1, 25.0),
            FaultSpec.none().withJumps(1, 15.0)
    };

    private final long blindSeed;

    public BlindProtocol(long blindSeed) {
        this.blindSeed = blindSeed;
    }

    /** Monta os ensaios (um por janela x falha) e os embaralha com a semente cega. */
    public List<BlindTrial> buildTrials(List<List<Fix>> windows) {
        List<BlindTrial> trials = new ArrayList<>();
        long counter = 0;
        int id = 0;
        for (int w = 0; w < windows.size(); w++) {
            for (int f = 0; f < FAULTS.length; f++) {
                List<Fix> degraded = new FaultInjector(blindSeed + counter++).inject(windows.get(w), FAULTS[f]).getFixes();
                if (degraded.isEmpty()) {
                    continue;
                }
                long now = degraded.get(degraded.size() - 1).getTimestamp() + 1000L;
                AgentContext ctx = ContextBuilder.build(degraded, now, AgentState.DEFAULT_THRESHOLD,
                        AgentState.DEFAULT_PERIOD_MS);
                Truth truth = f == 0 ? Truth.LIMPO : Truth.SALTO;
                trials.add(new BlindTrial(id++, ctx, truth, "janela " + w + ", " + (f == 0 ? "sem falha" : "salto de "
                        + (int) FAULTS[f].getJumpMeters() + " m")));
            }
        }
        Collections.shuffle(trials, new Random(blindSeed ^ 0x5DEECE66DL));
        return trials;
    }

    /** Um motor candidato: uma fábrica, porque cada rodada começa com agente e estado novos. */
    public interface Candidate {
        String description();

        /** null = só o RuleEngine, sem motor principal. */
        InferenceEngine newEngine();
    }

    /** Resultado do ensaio: pontuações na ordem em que os candidatos foram dados, e o sorteio dos rótulos. */
    public static final class Outcome {
        public final List<EngineScore> scores;
        public final List<String> blindLabels;      // rótulo anônimo de cada candidato
        public final List<String> descriptions;     // revelação

        Outcome(List<EngineScore> scores, List<String> blindLabels, List<String> descriptions) {
            this.scores = scores;
            this.blindLabels = blindLabels;
            this.descriptions = descriptions;
        }
    }

    public Outcome run(List<BlindTrial> trials, List<Candidate> candidates) {
        // sorteio dos rótulos anônimos
        List<String> pool = new ArrayList<>();
        for (int i = 0; i < candidates.size(); i++) {
            pool.add(String.valueOf((char) ('A' + i)));
        }
        Collections.shuffle(pool, new Random(blindSeed ^ 0xB11DL));

        List<EngineScore> scores = new ArrayList<>();
        List<String> descriptions = new ArrayList<>();
        for (int c = 0; c < candidates.size(); c++) {
            Candidate cand = candidates.get(c);
            scores.add(score(pool.get(c), trials, cand));
            descriptions.add(cand.description());
        }
        return new Outcome(scores, pool, descriptions);
    }

    private static EngineScore score(String label, List<BlindTrial> trials, Candidate cand) {
        AgentLoop loop = new AgentLoop(cand.newEngine(), new AgentState(), 500, System::currentTimeMillis);
        long[] lat = new long[trials.size()];
        int decided = 0;
        int correct = 0;
        int abstained = 0;
        int jumpTrials = 0;
        int jumpAlerted = 0;
        int cleanTrials = 0;
        int cleanAlerted = 0;
        int errors = 0;
        try {
            for (int i = 0; i < trials.size(); i++) {
                BlindTrial t = trials.get(i);
                Decision d = loop.step(t.context);       // o motor só vê o contexto
                lat[i] = d.latencyNanos;
                if (d.error) {
                    errors++;
                }
                boolean alert = d.tool.equals(AgentTools.ALERT) && d.callJson.contains("ERRO_GROSSEIRO");
                if (t.truth() == Truth.SALTO) {
                    jumpTrials++;
                    if (alert) {
                        jumpAlerted++;
                    }
                } else {
                    cleanTrials++;
                    if (alert) {
                        cleanAlerted++;
                    }
                }
                if (d.abstained) {
                    abstained++;
                    continue;
                }
                decided++;
                boolean ok = t.truth() == Truth.SALTO ? alert : d.tool.equals(AgentTools.NOOP);
                if (ok) {
                    correct++;
                }
            }
            AgentStats.Snapshot s = loop.stats().snapshot();
            return new EngineScore(label, trials.size(), decided, correct, abstained, s.invalidRate(), lat,
                    jumpTrials, jumpAlerted, cleanTrials, cleanAlerted, errors);
        } finally {
            loop.close();
        }
    }
}
