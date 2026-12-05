package br.ufla.gat108.personaltracker.fleet;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.TreeSet;

/**
 * Fusão por janela temporal (sem tolerância bizantina): observações do mesmo tipo, dentro de
 * 'windowMs' da primeira do grupo e a no máximo 'cellTolerance' células (milésimos de grau) de
 * distância dela, viram um alerta só. Pressupõe os instantes já no mesmo relógio (o do hub).
 * Não há defesa contra nó malicioso: um nó pode forjar observações (ver o modelo de ameaça).
 */
public final class EventFusion {

    private EventFusion() {
    }

    public static List<FusedAlert> fuse(List<ObservedEvent> events, long windowMs, int cellTolerance) {
        if (windowMs < 0 || cellTolerance < 0) {
            throw new IllegalArgumentException("Janela e tolerância não podem ser negativas.");
        }
        List<ObservedEvent> sorted = new ArrayList<>(events);
        Collections.sort(sorted, new Comparator<ObservedEvent>() {
            @Override
            public int compare(ObservedEvent a, ObservedEvent b) {
                int c = Long.compare(a.timeMs, b.timeMs);
                return c != 0 ? c : a.nodeId.compareTo(b.nodeId);
            }
        });

        List<List<ObservedEvent>> groups = new ArrayList<>();
        for (ObservedEvent e : sorted) {
            List<ObservedEvent> target = null;
            for (List<ObservedEvent> g : groups) {
                ObservedEvent first = g.get(0);
                if (first.type == e.type && e.timeMs - first.timeMs <= windowMs
                        && Math.abs(e.latE3 - first.latE3) <= cellTolerance
                        && Math.abs(e.lonE3 - first.lonE3) <= cellTolerance) {
                    target = g;
                    break;
                }
            }
            if (target == null) {
                target = new ArrayList<>();
                groups.add(target);
            }
            target.add(e);
        }

        List<FusedAlert> alerts = new ArrayList<>();
        for (List<ObservedEvent> g : groups) {
            TreeSet<String> nodes = new TreeSet<>();
            for (ObservedEvent e : g) {
                nodes.add(e.nodeId);
            }
            ObservedEvent first = g.get(0);
            long median = g.get(g.size() / 2).timeMs;            // g já está em ordem de tempo
            alerts.add(new FusedAlert(first.type, median, new ArrayList<>(nodes), g.size(), first.latE3, first.lonE3));
        }
        return alerts;
    }
}
