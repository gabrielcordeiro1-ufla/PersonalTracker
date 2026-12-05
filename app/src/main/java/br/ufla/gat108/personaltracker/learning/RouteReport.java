package br.ufla.gat108.personaltracker.learning;

import java.util.List;
import java.util.Locale;

/** Texto da previsão de rota (tela e evidência). */
public final class RouteReport {
    private RouteReport() {
    }

    private static String m(double v) {
        return Double.isNaN(v) ? "n/d" : String.format(Locale.US, "%.1f", v);
    }

    private static String pct(double v) {
        return Double.isNaN(v) ? "n/d" : String.format(Locale.US, "%.0f%%", v * 100.0);
    }

    private static String line(String label, RouteScore s, double hitM) {
        return String.format(Locale.US, "| %s | %d | %s | %d | %s | %s | %s | %s | %s | %s | %s | %s |%n",
                label, s.resolved, pct(s.abstentionRate()), s.compared(),
                m(RouteScore.median(s.modelErr)), m(RouteScore.percentile(s.modelErr, 0.9)), pct(RouteScore.hitRate(s.modelErr, hitM)),
                m(RouteScore.median(s.velocityErr)), m(RouteScore.percentile(s.velocityErr, 0.9)), pct(RouteScore.hitRate(s.velocityErr, hitM)),
                m(RouteScore.median(s.stayErr)), pct(RouteScore.hitRate(s.stayErr, hitM)));
    }

    public static String header() {
        return "| dia | previsões | abstenção | comparadas | modelo: mediana (m) | modelo: p90 (m) | modelo: acerto | velocidade const.: mediana | v.c.: p90 | v.c.: acerto | ficar parado: mediana | f.p.: acerto |\n"
                + "|---|---|---|---|---|---|---|---|---|---|---|---|\n";
    }

    public static String table(RouteEvaluator.Result r) {
        StringBuilder sb = new StringBuilder();
        sb.append(String.format(Locale.US, "Horizonte %d s, célula %.0f m, treino em %d dia(s), %d contexto(s) aprendido(s) (de %d possíveis). Acerto = erro até %.0f m.%n%n",
                r.config.horizonMs / 1000, r.config.cellM, r.trainDays, r.contexts, RouteTable.CAPACITY, r.config.hitM));
        sb.append(header());
        for (RouteEvaluator.DayResult d : r.days) {
            sb.append(line(d.label, d.score, r.config.hitM));
        }
        sb.append(line("**total**", r.total, r.config.hitM));
        return sb.toString();
    }

    /** Varredura de horizontes sobre o mesmo treino/teste. */
    public static String sweep(List<DayData> train, List<DayData> test, RouteConfig base, long[] horizonsMs) {
        StringBuilder sb = new StringBuilder();
        sb.append("| horizonte (s) | comparadas | modelo: mediana (m) | modelo: p90 (m) | velocidade const.: mediana (m) | v.c.: p90 (m) | ficar parado: mediana (m) |\n|---|---|---|---|---|---|---|\n");
        for (long h : horizonsMs) {
            RouteConfig c = base.copy();
            c.horizonMs = h;
            RouteScore s = RouteEvaluator.holdout(train, test, c).total;
            sb.append(String.format(Locale.US, "| %d | %d | %s | %s | %s | %s | %s |%n", h / 1000, s.compared(),
                    m(RouteScore.median(s.modelErr)), m(RouteScore.percentile(s.modelErr, 0.9)),
                    m(RouteScore.median(s.velocityErr)), m(RouteScore.percentile(s.velocityErr, 0.9)),
                    m(RouteScore.median(s.stayErr))));
        }
        return sb.toString();
    }
}
