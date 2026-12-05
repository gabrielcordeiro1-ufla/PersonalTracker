package br.ufla.gat108.personaltracker.agent;

import br.ufla.gat108.personaltracker.domain.Fix;
import br.ufla.gat108.personaltracker.reconciliation.GrossErrorDetector;
import br.ufla.gat108.personaltracker.reconciliation.KinematicReconciler;

import java.util.List;

/** Monta o contexto do agente a partir de uma janela de fixes, usando o detector e o reconciliador. */
public final class ContextBuilder {

    /** Silêncio atribuído a uma janela vazia. */
    static final double NO_FIX_SECONDS = 1e9;

    private ContextBuilder() {
    }

    public static AgentContext build(List<Fix> window, long nowMillis, double threshold, int samplingPeriodMs) {
        int n = window.size();
        double maxZ = 0.0;
        double chi = 0.0;
        int removed = 0;
        if (n >= 4) {
            maxZ = new GrossErrorDetector(threshold, GrossErrorDetector.DEFAULT_MAX_REMOVALS, 1.0, 1.0)
                    .maxNormalizedResidual(window);
            KinematicReconciler.Result r = new KinematicReconciler(1.0, 1.0, threshold,
                    GrossErrorDetector.DEFAULT_MAX_REMOVALS).reconcile(window, true);
            removed = r.getRemovedIndices().size();
            chi = r.getNormalizedChiSquare();
        }
        double accuracy = 0.0;
        double speed = 0.0;
        for (Fix f : window) {
            accuracy += f.getAccuracy();
            speed += f.getVelocity();
        }
        if (n > 0) {
            accuracy /= n;
            speed /= n;
        }
        double silence = n == 0 ? NO_FIX_SECONDS
                : Math.max(0.0, (nowMillis - window.get(n - 1).getTimestamp()) / 1000.0);
        return new AgentContext(n, maxZ, chi, removed, accuracy, speed, silence, threshold, samplingPeriodMs);
    }
}
