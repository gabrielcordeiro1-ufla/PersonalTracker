package br.ufla.gat108.personaltracker.learning;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Pontuação da previsão de posição. Os erros ficam em listas só na AVALIAÇÃO (o modelo em si tem
 * memória fixa). Comparação justa: modelo e bases só contam nas amostras em que o modelo previu e a
 * base de velocidade tinha histórico.
 */
public final class RouteScore {
    public int resolved;     // previsões cujo instante-alvo chegou
    public int abstained;    // o modelo não previu (contexto desconhecido ou pouca evidência)
    public final List<Double> modelErr = new ArrayList<>();
    public final List<Double> velocityErr = new ArrayList<>();
    public final List<Double> stayErr = new ArrayList<>();

    public int compared() {
        return modelErr.size();
    }

    public double abstentionRate() {
        return resolved == 0 ? Double.NaN : abstained / (double) resolved;
    }

    public static double median(List<Double> v) {
        return percentile(v, 0.5);
    }

    public static double percentile(List<Double> v, double p) {
        if (v.isEmpty()) {
            return Double.NaN;
        }
        List<Double> s = new ArrayList<>(v);
        Collections.sort(s);
        return s.get((int) Math.round(p * (s.size() - 1)));
    }

    public static double hitRate(List<Double> v, double limitM) {
        if (v.isEmpty()) {
            return Double.NaN;
        }
        int n = 0;
        for (double e : v) {
            if (e <= limitM) {
                n++;
            }
        }
        return n / (double) v.size();
    }

    public void add(RouteScore o) {
        resolved += o.resolved;
        abstained += o.abstained;
        modelErr.addAll(o.modelErr);
        velocityErr.addAll(o.velocityErr);
        stayErr.addAll(o.stayErr);
    }
}
