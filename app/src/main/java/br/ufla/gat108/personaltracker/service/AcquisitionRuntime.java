package br.ufla.gat108.personaltracker.service;

import br.ufla.gat108.personaltracker.acquisition.AcquisitionCounters;
import br.ufla.gat108.personaltracker.concurrency.CircularTrackBuffer;
import br.ufla.gat108.personaltracker.profiling.Profiler;
import br.ufla.gat108.personaltracker.thermal.ThermalMonitor;

/**
 * Estado da aquisição compartilhado entre o serviço (escreve) e a tela (lê). É um singleton
 * simples: serviço e atividade vivem no mesmo processo. Guarda só buffer, contadores e flags,
 * nunca referências a Context.
 */
public final class AcquisitionRuntime {

    private static CircularTrackBuffer buffer = new CircularTrackBuffer();
    private static AcquisitionCounters counters = new AcquisitionCounters();
    private static Profiler profiler = new Profiler();
    private static boolean running;
    private static long startElapsedMs;
    private static String logPath = "";
    private static boolean gpsEnabled = true;
    private static volatile int requestedPeriodMs = 1000;
    private static ThermalMonitor thermal = new ThermalMonitor(1000);

    private AcquisitionRuntime() {
    }

    /** Começa uma sessão nova: buffer e contadores zerados. */
    public static synchronized void startSession(long elapsedRealtimeMs, String logFilePath) {
        buffer = new CircularTrackBuffer();
        counters = new AcquisitionCounters();
        profiler = new Profiler();
        running = true;
        startElapsedMs = elapsedRealtimeMs;
        logPath = logFilePath;
        thermal.reset(requestedPeriodMs);
    }

    public static synchronized void stopSession() {
        running = false;
    }

    public static synchronized CircularTrackBuffer buffer() { return buffer; }

    public static synchronized AcquisitionCounters counters() { return counters; }

    public static synchronized Profiler profiler() { return profiler; }

    public static synchronized boolean isRunning() { return running; }

    public static synchronized long startElapsedMs() { return startElapsedMs; }

    public static synchronized String logPath() { return logPath; }

    public static synchronized boolean isGpsEnabled() { return gpsEnabled; }

    public static synchronized void setGpsEnabled(boolean enabled) { gpsEnabled = enabled; }

    public static synchronized ThermalMonitor thermal() { return thermal; }

    /** Período pedido (pelo agente ou pela tela), em ms. O período efetivo também depende da temperatura. */
    public static int requestedPeriodMs() { return requestedPeriodMs; }

    public static void setRequestedPeriodMs(int ms) {
        if (ms < 500 || ms > 5000) {
            throw new IllegalArgumentException("Período fora de 500 a 5000 ms: " + ms);
        }
        requestedPeriodMs = ms;
    }
}
