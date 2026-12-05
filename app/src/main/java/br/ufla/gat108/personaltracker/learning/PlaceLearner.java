package br.ufla.gat108.personaltracker.learning;

import br.ufla.gat108.personaltracker.domain.Fix;

/**
 * Aprendizado online de lugares recorrentes e previsão do próximo lugar, com memória constante.
 *
 * Fluxo por fix: StayDetector -> (parada concluída) -> PlaceMemory -> NextPlacePredictor.
 * Cada transição é PRIMEIRO prevista e só depois aprendida (teste-depois-treino), então a
 * pontuação nunca usa a resposta para prever. Com freeze(), o modelo para de aprender: serve para
 * medir em dados retidos, e paradas em lugares desconhecidos contam como "destino desconhecido".
 */
public final class PlaceLearner {
    private final LearningConfig cfg;
    private final StayDetector detector;
    private final PlaceMemory memory;
    private final NextPlacePredictor predictor = new NextPlacePredictor();
    private final Score score = new Score();

    private boolean frozen;
    private boolean hasPrev;
    private int prevPlace = -1;     // -1 = desconhecido (só congelado)
    private long prevEndMs;
    private long prevDay;

    public PlaceLearner(LearningConfig cfg) {
        this.cfg = cfg.copy();
        this.detector = new StayDetector(this.cfg);
        this.memory = new PlaceMemory(this.cfg.assignRadiusM);
    }

    public void onFix(Fix f) {
        Stay s = detector.onFix(f);
        if (s != null) {
            handle(s);
        }
    }

    /** Fim de um arquivo ou trecho: fecha a parada em andamento. */
    public void endSegment() {
        Stay s = detector.flush();
        if (s != null) {
            handle(s);
        }
    }

    /** Fim do dia: a próxima parada não se liga à última de hoje. */
    public void endDay() {
        endSegment();
        hasPrev = false;
        prevPlace = -1;
    }

    public void freeze() {
        endSegment();
        frozen = true;
    }

    public boolean isFrozen() {
        return frozen;
    }

    public void resetScore() {
        score.stays = 0;
        score.transitions = 0;
        score.unknownOrigin = 0;
        score.unknownDestination = 0;
        score.predicted = 0;
        score.correct = 0;
        score.abstained = 0;
        score.baselineCorrect = 0;
    }

    private void handle(Stay s) {
        long day = Math.floorDiv(s.startMs + cfg.utcOffsetMs, 86_400_000L);
        int place = frozen ? memory.find(s.latitude, s.longitude) : -2;   // -2: ainda não resolvido
        score.stays++;

        boolean linked = hasPrev && day == prevDay && s.startMs - prevEndMs <= cfg.maxTransitionGapMs
                && s.startMs >= prevEndMs;

        if (!frozen) {
            // lugar da parada (sem criar ainda, para prever sem enxergar a resposta)
            int existing = memory.find(s.latitude, s.longitude);
            if (linked && prevPlace >= 0 && existing == prevPlace) {
                // continuação da mesma parada (GPS perdido e retomado): estende, não é visita nova
                prevEndMs = s.endMs;
                return;
            }
            if (linked && prevPlace >= 0) {
                int bucket = NextPlacePredictor.bucketOf(prevEndMs, cfg.utcOffsetMs);
                scoreTransition(prevPlace, existing, bucket);
            }
            int idx = memory.learn(s, day);
            int ev = memory.takeEvicted();
            if (ev >= 0) {
                predictor.clearPlace(ev);
            }
            if (linked && prevPlace >= 0 && prevPlace != idx) {
                predictor.observe(prevPlace, idx, NextPlacePredictor.bucketOf(prevEndMs, cfg.utcOffsetMs));
            }
            place = idx;
        } else {
            if (linked && prevPlace >= 0 && place == prevPlace) {
                prevEndMs = s.endMs;
                return;
            }
            if (linked) {
                int bucket = NextPlacePredictor.bucketOf(prevEndMs, cfg.utcOffsetMs);
                scoreTransition(prevPlace, place, bucket);
            }
        }
        hasPrev = true;
        prevPlace = place;
        prevEndMs = s.endMs;
        prevDay = day;
    }

    /** from = origem (-1 se desconhecida), actual = destino (-1 se desconhecido/novo). */
    private void scoreTransition(int from, int actual, int bucket) {
        score.transitions++;
        if (from < 0) {
            score.unknownOrigin++;
            return;
        }
        if (actual < 0) {
            score.unknownDestination++;
        }
        NextPlacePredictor.Prediction p = predictor.predict(from, bucket, cfg.minObservations);
        if (p.abstained) {
            score.abstained++;
        } else {
            score.predicted++;
            if (p.place == actual) {
                score.correct++;
            }
        }
        int base = memory.mostVisitedExcept(from);
        if (base >= 0 && base == actual) {
            score.baselineCorrect++;
        }
    }

    public Score score() {
        Score copy = new Score();
        copy.add(score);
        return copy;
    }

    public PlaceMemory memory() {
        return memory;
    }

    public NextPlacePredictor predictor() {
        return predictor;
    }

    /** Previsão para o lugar atual, "agora" (para a tela). Abstém-se se não há lugar corrente. */
    public NextPlacePredictor.Prediction predictFromCurrent(long nowMs) {
        return predictor.predict(prevPlace, NextPlacePredictor.bucketOf(nowMs, cfg.utcOffsetMs), cfg.minObservations);
    }

    public int currentPlace() {
        return hasPrev ? prevPlace : -1;
    }
}
