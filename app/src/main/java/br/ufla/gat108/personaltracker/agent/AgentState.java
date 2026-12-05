package br.ufla.gat108.personaltracker.agent;

import java.util.ArrayList;
import java.util.List;

/** Estado que o agente reconfigura e o registro do que decidiu. Thread-safe; guarda no máximo 50 eventos recentes. */
public final class AgentState implements AgentActions {

    public static final double DEFAULT_THRESHOLD = 3.5;
    public static final int DEFAULT_PERIOD_MS = 1000;
    private static final int MAX_EVENTS = 50;

    private double threshold = DEFAULT_THRESHOLD;
    private int samplingPeriodMs = DEFAULT_PERIOD_MS;
    private long alerts;
    private long abstentions;
    private final List<String> events = new ArrayList<>();

    @Override
    public synchronized void emitAlert(String type, String reason) {
        alerts++;
        log("ALERTA " + type + ": " + reason);
    }

    @Override
    public synchronized void setThreshold(double value) {
        threshold = value;
        log("limiar do detector -> " + MiniJson.number(value));
    }

    @Override
    public synchronized void setSamplingPeriodMs(int ms) {
        samplingPeriodMs = ms;
        log("período de amostragem -> " + ms + " ms");
    }

    @Override
    public synchronized void abstain(String reason) {
        abstentions++;
        log("ABSTENÇÃO: " + reason);
    }

    public synchronized double getThreshold() { return threshold; }

    public synchronized int getSamplingPeriodMs() { return samplingPeriodMs; }

    public synchronized long getAlerts() { return alerts; }

    public synchronized long getAbstentions() { return abstentions; }

    public synchronized List<String> recentEvents() { return new ArrayList<>(events); }

    private void log(String event) {
        if (events.size() == MAX_EVENTS) {
            events.remove(0);
        }
        events.add(event);
    }
}
