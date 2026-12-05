package br.ufla.gat108.personaltracker.thermal;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;

/**
 * Liga o ThermalController ao período pedido: a cada leitura de temperatura calcula o período
 * efetivo e só avisa quando ele muda. Guarda até 50 linhas de histórico para a tela.
 * Java puro (sem Android): a leitura da bateria fica no serviço.
 */
public final class ThermalMonitor {

    /** Mudança de período causada por uma leitura. */
    public static final class Change {
        public final double temperatureC;
        public final ThermalController.Level level;
        public final int previousPeriodMs;
        public final int newPeriodMs;   // 0 = pausado

        Change(double temperatureC, ThermalController.Level level, int previousPeriodMs, int newPeriodMs) {
            this.temperatureC = temperatureC;
            this.level = level;
            this.previousPeriodMs = previousPeriodMs;
            this.newPeriodMs = newPeriodMs;
        }
    }

    private static final int MAX_LOG = 50;

    private ThermalController controller = new ThermalController();
    private final List<String> log = new ArrayList<>();
    private double temperatureC = Double.NaN;
    private int effectivePeriodMs;

    public ThermalMonitor(int requestedMs) {
        this.effectivePeriodMs = requestedMs;
    }

    /** Nova sessão: nível NORMAL, histórico vazio. */
    public synchronized void reset(int requestedMs) {
        controller = new ThermalController();
        log.clear();
        temperatureC = Double.NaN;
        effectivePeriodMs = requestedMs;
    }

    /** Devolve a mudança de período, ou null se o período efetivo continua o mesmo. */
    public synchronized Change onTemperature(double tempC, int requestedMs, long nowMs) {
        ThermalController.Level level = controller.update(tempC);
        int next = ThermalController.effectivePeriodMs(requestedMs, level);
        temperatureC = tempC;
        if (next == effectivePeriodMs) {
            return null;
        }
        int previous = effectivePeriodMs;
        effectivePeriodMs = next;
        String clock = new SimpleDateFormat("HH:mm:ss", Locale.US).format(new Date(nowMs));
        log.add(String.format(Locale.US, "%s  %.1f °C -> nível %s, período %s", clock, tempC, level,
                next == 0 ? "PAUSADO" : next + " ms"));
        if (log.size() > MAX_LOG) {
            log.remove(0);
        }
        return new Change(tempC, level, previous, next);
    }

    public synchronized double temperatureC() { return temperatureC; }

    public synchronized ThermalController.Level level() { return controller.level(); }

    public synchronized int effectivePeriodMs() { return effectivePeriodMs; }

    public synchronized List<String> log() { return new ArrayList<>(log); }
}
