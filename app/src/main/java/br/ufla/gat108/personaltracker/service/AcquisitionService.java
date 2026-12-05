package br.ufla.gat108.personaltracker.service;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.pm.ServiceInfo;
import android.location.LocationManager;
import android.os.BatteryManager;
import android.os.Build;
import android.os.HandlerThread;
import android.os.IBinder;
import android.os.PowerManager;
import android.os.SystemClock;

import br.ufla.gat108.personaltracker.MainActivity;
import br.ufla.gat108.personaltracker.acquisition.AcquisitionCounters;
import br.ufla.gat108.personaltracker.acquisition.CycleLogWriter;
import br.ufla.gat108.personaltracker.acquisition.PeriodicAcquisitionTask;
import br.ufla.gat108.personaltracker.concurrency.CircularTrackBuffer;
import br.ufla.gat108.personaltracker.thermal.ThermalMonitor;

import java.io.BufferedWriter;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.OutputStreamWriter;
import java.nio.charset.StandardCharsets;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

/**
 * Serviço em primeiro plano (tipo location) que mantém a aquisição viva com a tela bloqueada.
 *
 * Camada 1: callback do GPS (HandlerThread) -> fila -> tarefa periódica de 1 s (thread própria)
 * -> CircularTrackBuffer. Um wake lock parcial mantém a CPU ligada.
 *
 * Iniciar com startForegroundService (a partir da tela, visível) e parar com stopService.
 */
public class AcquisitionService extends Service {

    private static final String CHANNEL_ID = "acquisition";
    private static final int NOTIFICATION_ID = 1;
    private static final long THERMAL_CHECK_S = 10L;
    private static final long WAKE_LOCK_TIMEOUT_MS = 3L * 60L * 60L * 1000L;

    private boolean started;
    private HandlerThread gpsThread;
    private ScheduledExecutorService executor;
    private ScheduledExecutorService thermalExecutor;
    private ScheduledFuture<?> acquisitionFuture;
    private PeriodicAcquisitionTask task;
    private boolean destroyed;
    private PowerManager.WakeLock wakeLock;
    private LocationManager locationManager;
    private GpsLocationSource source;
    private CycleLogWriter log;

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        startAcquisition();
        return START_NOT_STICKY;
    }

    private void startAcquisition() {
        if (started) {
            return;
        }
        started = true;

        // O Android exige startForeground poucos segundos depois de startForegroundService
        createChannel();
        Notification notification = buildNotification();
        if (Build.VERSION.SDK_INT >= 29) {
            startForeground(NOTIFICATION_ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION);
        } else {
            startForeground(NOTIFICATION_ID, notification);
        }

        File logFile = newLogFile();
        AcquisitionRuntime.startSession(SystemClock.elapsedRealtime(), logFile.getAbsolutePath());
        AcquisitionCounters counters = AcquisitionRuntime.counters();
        CircularTrackBuffer buffer = AcquisitionRuntime.buffer();
        source = new GpsLocationSource(counters);
        log = openLog(logFile);

        PowerManager pm = (PowerManager) getSystemService(Context.POWER_SERVICE);
        wakeLock = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "PersonalTracker:acquisition");
        wakeLock.acquire(WAKE_LOCK_TIMEOUT_MS);

        gpsThread = new HandlerThread("gps-callback");
        gpsThread.start();
        locationManager = (LocationManager) getSystemService(Context.LOCATION_SERVICE);
        try {
            AcquisitionRuntime.setGpsEnabled(locationManager.isProviderEnabled(LocationManager.GPS_PROVIDER));
            locationManager.requestLocationUpdates(LocationManager.GPS_PROVIDER,
                    AcquisitionRuntime.requestedPeriodMs(), 0f, source, gpsThread.getLooper());
        } catch (SecurityException e) {
            stopSelf();   // permissão revogada: não há o que adquirir
            return;
        }

        task = new PeriodicAcquisitionTask(
                source, buffer, counters, log, System::nanoTime, System::currentTimeMillis,
                AcquisitionRuntime.profiler());
        executor = Executors.newSingleThreadScheduledExecutor(r -> new Thread(r, "acquisition-1Hz"));
        int period = AcquisitionRuntime.requestedPeriodMs();
        synchronized (this) {
            acquisitionFuture = executor.scheduleAtFixedRate(task, period, period, TimeUnit.MILLISECONDS);
        }

        // Malha térmica: a cada 10 s lê a temperatura e reconfigura o período (ver D-43)
        thermalExecutor = Executors.newSingleThreadScheduledExecutor(r -> new Thread(r, "thermal-10s"));
        thermalExecutor.scheduleWithFixedDelay(this::checkThermal, THERMAL_CHECK_S, THERMAL_CHECK_S, TimeUnit.SECONDS);
    }

    /** Lê a temperatura da bateria (décimos de °C) e aplica o período efetivo se ele mudou. */
    private void checkThermal() {
        try {
            Intent battery = registerReceiver(null, new IntentFilter(Intent.ACTION_BATTERY_CHANGED));
            if (battery == null || !battery.hasExtra(BatteryManager.EXTRA_TEMPERATURE)) {
                return;   // sem leitura: mantém o período atual
            }
            double tempC = battery.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 0) / 10.0;
            ThermalMonitor.Change change = AcquisitionRuntime.thermal().onTemperature(
                    tempC, AcquisitionRuntime.requestedPeriodMs(), System.currentTimeMillis());
            if (change != null) {
                applyPeriod(change.newPeriodMs, change.temperatureC);
            }
        } catch (RuntimeException e) {
            // uma leitura ruim não pode matar a malha: scheduleWithFixedDelay cancela a tarefa se ela lançar
            AcquisitionRuntime.counters().recordError();
        }
    }

    /** Reagenda a aquisição com o novo período. 0 = pausa (GPS desligado até esfriar). */
    private synchronized void applyPeriod(int periodMs, double tempC) {
        if (destroyed || executor == null) {
            return;
        }
        if (acquisitionFuture != null) {
            acquisitionFuture.cancel(false);
            acquisitionFuture = null;
        }
        try {
            locationManager.removeUpdates(source);
            if (periodMs > 0) {
                locationManager.requestLocationUpdates(LocationManager.GPS_PROVIDER, periodMs, 0f,
                        source, gpsThread.getLooper());
                acquisitionFuture = executor.scheduleAtFixedRate(task, periodMs, periodMs, TimeUnit.MILLISECONDS);
            }
        } catch (SecurityException e) {
            stopSelf();
            return;
        }
        updateNotification(periodMs == 0
                ? String.format(Locale.US, "PAUSADO: aparelho a %.1f °C", tempC)
                : String.format(Locale.US, "Adquirindo a cada %d ms (%.1f °C)", periodMs, tempC));
    }

    @Override
    public void onDestroy() {
        synchronized (this) {
            destroyed = true;
        }
        if (thermalExecutor != null) {
            thermalExecutor.shutdownNow();
        }
        if (locationManager != null && source != null) {
            locationManager.removeUpdates(source);
        }
        if (executor != null) {
            executor.shutdownNow();
        }
        if (gpsThread != null) {
            gpsThread.quitSafely();
        }
        if (wakeLock != null && wakeLock.isHeld()) {
            wakeLock.release();
        }
        if (log != null) {
            try {
                log.close();
            } catch (IOException ignored) {
                // fim da sessão: nada a fazer
            }
        }
        AcquisitionRuntime.stopSession();
        super.onDestroy();
    }

    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }

    private void createChannel() {
        NotificationChannel channel = new NotificationChannel(
                CHANNEL_ID, "Aquisição de posição", NotificationManager.IMPORTANCE_LOW);
        channel.setDescription("Mantém a aquisição de GPS ativa com a tela bloqueada");
        NotificationManager nm = (NotificationManager) getSystemService(Context.NOTIFICATION_SERVICE);
        nm.createNotificationChannel(channel);
    }

    private void updateNotification(String text) {
        Intent open = new Intent(this, MainActivity.class);
        PendingIntent pending = PendingIntent.getActivity(this, 0, open, PendingIntent.FLAG_IMMUTABLE);
        Notification n = new Notification.Builder(this, CHANNEL_ID)
                .setContentTitle("PersonalTracker")
                .setContentText(text)
                .setSmallIcon(android.R.drawable.ic_menu_mylocation)
                .setContentIntent(pending)
                .setOngoing(true)
                .build();
        ((NotificationManager) getSystemService(Context.NOTIFICATION_SERVICE)).notify(NOTIFICATION_ID, n);
    }

    private Notification buildNotification() {
        Intent open = new Intent(this, MainActivity.class);
        PendingIntent pending = PendingIntent.getActivity(this, 0, open, PendingIntent.FLAG_IMMUTABLE);
        return new Notification.Builder(this, CHANNEL_ID)
                .setContentTitle("PersonalTracker")
                .setContentText("Adquirindo posição")
                .setSmallIcon(android.R.drawable.ic_menu_mylocation)
                .setContentIntent(pending)
                .setOngoing(true)
                .build();
    }

    private File newLogFile() {
        File dir = getExternalFilesDir(null);
        if (dir == null) {
            dir = getFilesDir();
        }
        String stamp = new SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(new Date());
        return new File(dir, "acquisition_" + stamp + ".csv");
    }

    private CycleLogWriter openLog(File file) {
        try {
            CycleLogWriter writer = new CycleLogWriter(new BufferedWriter(
                    new OutputStreamWriter(new FileOutputStream(file), StandardCharsets.UTF_8)));
            writer.writeHeader();
            return writer;
        } catch (IOException e) {
            AcquisitionRuntime.counters().recordLogError();
            return null;   // a aquisição segue sem registro
        }
    }
}
