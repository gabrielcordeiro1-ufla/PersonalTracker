package br.ufla.gat108.personaltracker.fleet;

import java.util.List;
import java.util.Locale;

/** Texto das telas da frota. Java puro, testável. */
public final class FleetReport {
    private FleetReport() {
    }

    public static String formatSync(FleetNode.SyncResult r) {
        return String.format(Locale.US, "Sincronização: deslocamento do relógio %d ms (hub - este nó), "
                + "ida e volta %d ms, melhor de %d rodadas.", r.offsetMs, r.roundTripMs, r.rounds);
    }

    public static String formatAlerts(List<FusedAlert> alerts) {
        if (alerts.isEmpty()) {
            return "(nenhum alerta)";
        }
        StringBuilder sb = new StringBuilder();
        for (FusedAlert a : alerts) {
            sb.append("- ").append(a).append(String.format(Locale.US, ", %d observação(ões)%n", a.observations));
        }
        return sb.toString();
    }

    /** Mostra a fusão sem e com a correção de relógio, lado a lado: é a prova do ganho da sincronização. */
    public static String formatBeforeAfter(FleetNode node, long windowMs, int cellTolerance) {
        List<FusedAlert> before = node.fuse(windowMs, cellTolerance, false);
        List<FusedAlert> after = node.fuse(windowMs, cellTolerance, true);
        return "SEM correção de relógio:\n" + formatAlerts(before)
                + "COM correção de relógio:\n" + formatAlerts(after);
    }
}
