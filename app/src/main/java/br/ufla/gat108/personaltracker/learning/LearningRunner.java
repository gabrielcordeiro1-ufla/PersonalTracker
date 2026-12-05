package br.ufla.gat108.personaltracker.learning;

import br.ufla.gat108.personaltracker.domain.Fix;

import java.util.List;
import java.util.Locale;

/** Roda o aprendizado sobre arquivos do GPSLogger já lidos e monta o relatório (tela e evidência). Java puro. */
public final class LearningRunner {
    private LearningRunner() {
    }

    /** Dias retidos pela regra da proposta: 30% dos mais recentes, mínimo 1 e sempre sobrar 1 para treino. */
    public static int defaultHeldOut(int days) {
        return Math.max(1, Math.min(days - 1, (int) Math.round(days * 0.3)));
    }

    /**
     * @param files      um trecho de fixes por arquivo
     * @param heldOut    quantos dias mais recentes ficam retidos (ou -1 para a regra de 30%)
     * @param freezeText data de congelamento a registrar (null = "[PREENCHER]")
     */
    public static String report(List<List<Fix>> files, int unreadable, LearningConfig cfg, int heldOut, String freezeText) {
        List<DayData> days = DayData.group(files, cfg.utcOffsetMs);
        StringBuilder md = new StringBuilder();
        md.append("# Evidência da capacidade 7: aprendizado online e predição\n\n");
        md.append("Data de congelamento da separação treino/validação: ")
                .append(freezeText == null ? "[PREENCHER]" : freezeText).append("\n\n");
        if (days.size() < 2) {
            md.append(String.format(Locale.US, "Dias distintos legíveis: %d. São necessários pelo menos 2 (um para treino, um retido).%n", days.size()));
            return md.toString();
        }
        int held = heldOut < 0 ? defaultHeldOut(days.size()) : Math.max(1, Math.min(heldOut, days.size() - 1));
        List<DayData> train = days.subList(0, days.size() - held);
        List<DayData> test = days.subList(days.size() - held, days.size());

        md.append(String.format(Locale.US, "Arquivos lidos: %d (ilegíveis: %d). Dias distintos: %d. Treino: %d dia(s). Retidos: %d dia(s) mais recentes.%n%n",
                files.size(), unreadable, days.size(), train.size(), test.size()));
        md.append(String.format(Locale.US, "Parâmetros: raio de parada %.0f m, permanência mínima %d s, raio de lugar %.0f m, abstenção abaixo de %d observações.%n%n",
                cfg.stayRadiusM, cfg.minDwellMs / 1000, cfg.assignRadiusM, cfg.minObservations));

        md.append("## Dias\n\n| dia | papel | fixes GPS | trechos |\n|---|---|---|---|\n");
        for (DayData d : train) {
            md.append(String.format(Locale.US, "| %s | treino | %d | %d |%n", d.label, d.fixCount(), d.segments.size()));
        }
        for (DayData d : test) {
            md.append(String.format(Locale.US, "| %s | RETIDO | %d | %d |%n", d.label, d.fixCount(), d.segments.size()));
        }

        PlaceLearner trained = LearningEvaluator.trainAll(train, cfg);
        md.append("\n## Lugares aprendidos no treino (sem coordenadas)\n\n").append(LearningReport.places(trained));
        md.append("\n## Transições aprendidas\n\n").append(LearningReport.transitions(trained));
        md.append("\n## Predição em dados retidos (modelo congelado)\n\n")
                .append(LearningReport.folds(LearningEvaluator.holdout(train, test, cfg)));
        md.append("\n## Validação sequencial (treina só no passado)\n\n")
                .append(LearningReport.folds(LearningEvaluator.forwardChaining(days, cfg, 1)));
        md.append("\n## Um dia de fora (aproveita pouco dado; usa dias futuros no treino)\n\n")
                .append(LearningReport.folds(LearningEvaluator.leaveOneDayOut(days, cfg)));
        md.append("\n## Rota recorrente: previsão da posição em dados retidos (modelo congelado)\n\n")
                .append("O que se prevê: onde o aparelho estará daqui a 30 s. Comparação com duas bases físicas, nas mesmas amostras.\n\n")
                .append(RouteReport.table(RouteEvaluator.holdout(train, test, new RouteConfig())));
        md.append("\n### Sensibilidade ao horizonte (dias retidos juntos)\n\n")
                .append(RouteReport.sweep(train, test, new RouteConfig(), new long[]{20_000L, 30_000L, 45_000L}));
        md.append("\nMemória do modelo de lugares: 16 lugares x 4 períodos x 16 x 16 contadores. Memória do modelo de rota: 1024 contextos x 3 destinos. Ambas fixas, independentes do volume de dados.\n");
        return md.toString();
    }
}
