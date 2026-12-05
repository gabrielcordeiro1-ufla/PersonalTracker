package br.ufla.gat108.personaltracker.learning;

import br.ufla.gat108.personaltracker.domain.Fix;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.TreeMap;

/** Os trechos gravados num mesmo dia local, em ordem de horário. */
public final class DayData {
    public final String label;       // AAAA-MM-DD
    public final long dayIndex;      // dias desde 1970 no fuso local
    public final List<List<Fix>> segments = new ArrayList<>();

    private DayData(String label, long dayIndex) {
        this.label = label;
        this.dayIndex = dayIndex;
    }

    public int fixCount() {
        int n = 0;
        for (List<Fix> s : segments) {
            n += s.size();
        }
        return n;
    }

    /**
     * Agrupa arquivos (um trecho por arquivo) por dia local do primeiro fix e ordena os dias do
     * mais antigo para o mais recente. Arquivos vazios são ignorados.
     */
    public static List<DayData> group(List<List<Fix>> files, long utcOffsetMs) {
        TreeMap<Long, DayData> byDay = new TreeMap<>();
        for (List<Fix> file : files) {
            if (file.isEmpty()) {
                continue;
            }
            long day = Math.floorDiv(file.get(0).getTimestamp() + utcOffsetMs, 86_400_000L);
            DayData d = byDay.get(day);
            if (d == null) {
                d = new DayData(java.time.LocalDate.ofEpochDay(day).toString(), day);
                byDay.put(day, d);
            }
            d.segments.add(file);
        }
        for (DayData d : byDay.values()) {
            Collections.sort(d.segments, new Comparator<List<Fix>>() {
                @Override
                public int compare(List<Fix> a, List<Fix> b) {
                    return Long.compare(a.get(0).getTimestamp(), b.get(0).getTimestamp());
                }
            });
        }
        return new ArrayList<>(byDay.values());
    }
}
