package com.moez.sentrix;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Intent;
import android.content.pm.ServiceInfo;
import android.os.Build;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;

import androidx.core.app.NotificationCompat;
import androidx.core.app.NotificationManagerCompat;

import java.util.HashSet;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class LiveShieldService extends Service {

    public static final String ACTION_START =
            "com.moez.sentrix.SHIELD_START";

    public static final String ACTION_STOP =
            "com.moez.sentrix.SHIELD_STOP";

    public static final String ACTION_CHECK =
            "com.moez.sentrix.SHIELD_CHECK";

    private static final String MONITOR_CHANNEL =
            "sentrix_live_monitor";

    private static final String ALERT_CHANNEL =
            "sentrix_security_alerts";

    private static final int MONITOR_ID = 1301;
    private static final int ALERT_ID = 1302;

    private static final long CHECK_INTERVAL = 60000L;

    private final Handler handler =
            new Handler(Looper.getMainLooper());

    private final ExecutorService executor =
            Executors.newSingleThreadExecutor();

    private final Set<String> previousAlerts =
            new HashSet<>();

    private boolean running = false;
    private boolean checking = false;
    private int checkCount = 0;

    // Current monitoring state.

    public static final class State {

        public final boolean running;
        public final int checkCount;
        public final LiveShieldEngine.SecuritySnapshot snapshot;
        public final String error;

        State(
                boolean running,
                int checkCount,
                LiveShieldEngine.SecuritySnapshot snapshot,
                String error
        ) {
            this.running = running;
            this.checkCount = checkCount;
            this.snapshot = snapshot;
            this.error = error;
        }
    }

    private static volatile State state =
            new State(false, 0, null, null);

    public static State getState() {
        return state;
    }

    private final Runnable scheduledCheck =
            this::runSecurityCheck;

    @Override
    public void onCreate() {
        super.onCreate();
        createNotificationChannels();
    }

    @Override
    public int onStartCommand(
            Intent intent,
            int flags,
            int startId
    ) {

        String action = intent == null
                ? null : intent.getAction();

        if (ACTION_STOP.equals(action)) {

            stopMonitoring();
            return START_NOT_STICKY;
        }

        if (ACTION_CHECK.equals(action)) {

            if (running) {
                runSecurityCheck();
            } else {
                stopSelf();
            }

            return START_NOT_STICKY;
        }

        if (!ACTION_START.equals(action)) {

            stopSelf();
            return START_NOT_STICKY;
        }

        if (!running) {
            startMonitoring();
        }

        return START_NOT_STICKY;
    }

    private void startMonitoring() {

        try {

            Notification notification =
                    buildMonitorNotification(
                            "Starting security checks..."
                    );

            if (Build.VERSION.SDK_INT >= 34) {

                startForeground(
                        MONITOR_ID,
                        notification,
                        ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
                );

            } else {

                startForeground(
                        MONITOR_ID,
                        notification
                );
            }

            running = true;
            checkCount = 0;

            previousAlerts.clear();

            state = new State(
                    true, 0, null, null
            );

            runSecurityCheck();

        } catch (RuntimeException exception) {

            running = false;

            state = new State(
                    false,
                    0,
                    null,
                    "Unable to start background monitoring."
            );

            stopSelf();
        }
    }

    private void runSecurityCheck() {

        if (!running || checking) {
            return;
        }

        handler.removeCallbacks(scheduledCheck);

        checking = true;

        executor.execute(() -> {

            try {

                LiveShieldEngine.SecuritySnapshot result =
                        LiveShieldEngine.inspect(
                                getApplicationContext()
                        );

                handler.post(() -> {

                    if (!running) {
                        return;
                    }

                    checking = false;
                    checkCount++;

                    state = new State(
                            true,
                            checkCount,
                            result,
                            null
                    );

                    updateNotifications(result);

                    handler.postDelayed(
                            scheduledCheck,
                            CHECK_INTERVAL
                    );
                });

            } catch (Exception exception) {

                handler.post(() -> {

                    if (!running) {
                        return;
                    }

                    checking = false;

                    state = new State(
                            true,
                            checkCount,
                            state.snapshot,
                            "Last security check failed. Retrying automatically."
                    );

                    updateMonitorNotification(
                            "Security check failed. Retrying."
                    );

                    handler.postDelayed(
                            scheduledCheck,
                            CHECK_INTERVAL
                    );
                });
            }
        });
    }

    private void createNotificationChannels() {

        if (Build.VERSION.SDK_INT >= 26) {

            NotificationManager manager =
                    getSystemService(
                            NotificationManager.class
                    );

            NotificationChannel monitor =
                    new NotificationChannel(
                            MONITOR_CHANNEL,
                            "Live Shield Monitoring",
                            NotificationManager.IMPORTANCE_LOW
                    );

            monitor.setDescription(
                    "Shows ongoing device security monitoring."
            );

            NotificationChannel alerts =
                    new NotificationChannel(
                            ALERT_CHANNEL,
                            "Sentrix Security Alerts",
                            NotificationManager.IMPORTANCE_HIGH
                    );

            alerts.setDescription(
                    "Alerts about detected security conditions."
            );

            if (manager != null) {

                manager.createNotificationChannel(monitor);
                manager.createNotificationChannel(alerts);
            }
        }
    }

    private PendingIntent openShieldIntent() {

        Intent intent = new Intent(
                this,
                LiveShieldActivity.class
        );

        intent.addFlags(
                Intent.FLAG_ACTIVITY_CLEAR_TOP
                        | Intent.FLAG_ACTIVITY_SINGLE_TOP
        );

        return PendingIntent.getActivity(
                this,
                1303,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT
                        | PendingIntent.FLAG_IMMUTABLE
        );
    }

    private PendingIntent stopShieldIntent() {

        Intent intent = new Intent(
                this,
                LiveShieldService.class
        );

        intent.setAction(ACTION_STOP);

        return PendingIntent.getService(
                this,
                1304,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT
                        | PendingIntent.FLAG_IMMUTABLE
        );
    }

    private Notification buildMonitorNotification(
            String message
    ) {

        return new NotificationCompat.Builder(
                this,
                MONITOR_CHANNEL
        )
                .setSmallIcon(R.drawable.ic_live_shield)
                .setContentTitle("Sentrix Live Shield")
                .setContentText(message)
                .setContentIntent(openShieldIntent())
                .setOngoing(true)
                .setOnlyAlertOnce(true)
                .setPriority(NotificationCompat.PRIORITY_LOW)
                .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
                .addAction(
                        R.drawable.ic_live_shield,
                        "Stop monitoring",
                        stopShieldIntent()
                )
                .build();
    }

    private void updateMonitorNotification(
            String message
    ) {

        try {

            NotificationManagerCompat.from(this)
                    .notify(
                            MONITOR_ID,
                            buildMonitorNotification(message)
                    );

        } catch (SecurityException ignored) {
        }
    }

    private void updateNotifications(
            LiveShieldEngine.SecuritySnapshot result
    ) {

        updateMonitorNotification(
                result.overallStatus
                        + " | "
                        + result.alerts.size()
                        + " alerts"
        );

        Set<String> currentAlerts = new HashSet<>();

        StringBuilder newAlerts = new StringBuilder();

        for (LiveShieldEngine.SecurityAlert alert
                : result.alerts) {

            if (!"HIGH".equals(alert.severity)
                    && !"MEDIUM".equals(alert.severity)) {

                continue;
            }

            String identifier =
                    alert.severity + ":" + alert.title;

            currentAlerts.add(identifier);

            // Avoid repeated notifications for the same
            // continuously present security condition.

            if (!previousAlerts.contains(identifier)) {

                if (newAlerts.length() > 0) {
                    newAlerts.append("\n\n");
                }

                newAlerts.append(alert.title)
                        .append("\n")
                        .append(alert.description);
            }
        }

        if (newAlerts.length() > 0
                && NotificationManagerCompat.from(this)
                .areNotificationsEnabled()) {

            Notification notification =
                    new NotificationCompat.Builder(
                            this,
                            ALERT_CHANNEL
                    )
                            .setSmallIcon(
                                    R.drawable.ic_live_shield
                            )
                            .setContentTitle(
                                    "Sentrix security alert"
                            )
                            .setContentText(
                                    "New security condition detected"
                            )
                            .setStyle(
                                    new NotificationCompat.BigTextStyle()
                                            .bigText(
                                                    newAlerts.toString()
                                            )
                            )
                            .setContentIntent(openShieldIntent())
                            .setAutoCancel(true)
                            .setPriority(
                                    NotificationCompat.PRIORITY_HIGH
                            )
                            .setVisibility(
                                    NotificationCompat.VISIBILITY_PRIVATE
                            )
                            .build();

            try {

                NotificationManagerCompat.from(this)
                        .notify(ALERT_ID, notification);

            } catch (SecurityException ignored) {
            }
        }

        previousAlerts.clear();
        previousAlerts.addAll(currentAlerts);
    }

    private void stopMonitoring() {

        running = false;

        handler.removeCallbacksAndMessages(null);

        state = new State(
                false,
                checkCount,
                state.snapshot,
                null
        );

        stopForeground(STOP_FOREGROUND_REMOVE);

        stopSelf();
    }

    @Override
    public void onDestroy() {

        running = false;

        handler.removeCallbacksAndMessages(null);

        executor.shutdownNow();

        state = new State(
                false,
                checkCount,
                state.snapshot,
                state.error
        );

        stopForeground(STOP_FOREGROUND_REMOVE);

        super.onDestroy();
    }

    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }
}
