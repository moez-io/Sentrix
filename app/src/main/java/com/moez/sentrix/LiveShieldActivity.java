package com.moez.sentrix;

import android.Manifest;
import android.animation.ObjectAnimator;
import android.animation.ValueAnimator;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.view.View;
import android.view.animation.LinearInterpolator;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.app.NotificationManagerCompat;
import androidx.core.content.ContextCompat;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import java.text.DateFormat;
import java.util.Date;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class LiveShieldActivity extends AppCompatActivity {

    private View root;
    private ImageView radar;
    private ImageView sweep;
    private ImageView shield;

    private TextView status;
    private TextView description;
    private TextView toggleButton;
    private TextView refreshButton;
    private TextView lastChecked;

    private TextView checkCount;
    private TextView alertCount;
    private TextView overallStatus;

    private TextView lockValue;
    private TextView androidValue;
    private TextView patchValue;
    private TextView patchAge;
    private TextView networkValue;
    private TextView internetValue;
    private TextView vpnValue;

    private View emptyAlerts;
    private TextView emptyAlertTitle;
    private TextView emptyAlertDescription;

    private LinearLayout alertList;

    private ObjectAnimator radarAnimator;

    private final Handler handler =
            new Handler(Looper.getMainLooper());

    private final ExecutorService executor =
            Executors.newSingleThreadExecutor();

    private boolean manualChecking = false;
    private boolean starting = false;
    private long startRequestedAt = 0;

    private int manualChecks = 0;

    private LiveShieldEngine.SecuritySnapshot manualSnapshot;
    private LiveShieldEngine.SecuritySnapshot displayedSnapshot;

    private final ActivityResultLauncher<String>
            notificationPermission =
            registerForActivityResult(
                    new ActivityResultContracts.RequestPermission(),
                    granted -> {

                        if (granted) {

                            startMonitoring();

                        } else {

                            showMessage(
                                    "Enable notifications to use background monitoring. Manual checks remain available."
                            );
                        }
                    }
            );

    private final Runnable updateScreen =
            new Runnable() {

                @Override
                public void run() {

                    renderState();

                    handler.postDelayed(
                            this,
                            1000L
                    );
                }
            };

    @Override
    protected void onCreate(Bundle savedInstanceState) {

        super.onCreate(savedInstanceState);

        setContentView(
                R.layout.activity_live_shield
        );

        initializeViews();
        configureInsets();
        configureActions();
    }

    private void initializeViews() {

        root = findViewById(R.id.liveShieldRoot);

        radar = findViewById(R.id.liveShieldRadar);
        sweep = findViewById(R.id.liveShieldSweep);
        shield = findViewById(R.id.liveShieldGraphic);

        status = findViewById(R.id.liveShieldStatus);
        description = findViewById(R.id.liveShieldDescription);
        toggleButton = findViewById(R.id.liveShieldToggleButton);
        refreshButton = findViewById(R.id.liveShieldRefreshButton);
        lastChecked = findViewById(R.id.liveShieldLastChecked);

        checkCount = findViewById(R.id.liveShieldCheckCount);
        alertCount = findViewById(R.id.liveShieldAlertCount);
        overallStatus = findViewById(R.id.liveShieldOverallStatus);

        lockValue = findViewById(R.id.liveShieldLockValue);
        androidValue = findViewById(R.id.liveShieldAndroidValue);

        patchValue = findViewById(R.id.liveShieldPatchValue);
        patchAge = findViewById(R.id.liveShieldPatchAge);

        networkValue = findViewById(R.id.liveShieldNetworkValue);
        internetValue = findViewById(R.id.liveShieldInternetValue);
        vpnValue = findViewById(R.id.liveShieldVpnValue);

        emptyAlerts = findViewById(R.id.liveShieldEmptyAlerts);

        emptyAlertTitle =
                findViewById(R.id.liveShieldEmptyAlertTitle);

        emptyAlertDescription =
                findViewById(R.id.liveShieldEmptyAlertDescription);

        alertList =
                findViewById(R.id.liveShieldAlertList);
    }

    private void configureInsets() {

        ViewCompat.setOnApplyWindowInsetsListener(
                root,
                (view, windowInsets) -> {

                    Insets insets = windowInsets.getInsets(
                            WindowInsetsCompat.Type.systemBars()
                    );

                    view.setPadding(
                            insets.left,
                            insets.top,
                            insets.right,
                            insets.bottom
                    );

                    return windowInsets;
                }
        );

        ViewCompat.requestApplyInsets(root);
    }

    private void configureActions() {

        findViewById(R.id.liveShieldBackButton)
                .setOnClickListener(view -> finish());

        toggleButton.setOnClickListener(view -> {

            if (LiveShieldService.getState().running) {

                stopMonitoring();

            } else if (!starting) {

                requestMonitoring();
            }
        });

        refreshButton.setOnClickListener(
                view -> runManualCheck()
        );
    }

    private void requestMonitoring() {

        if (Build.VERSION.SDK_INT >= 33
                && ContextCompat.checkSelfPermission(
                this,
                Manifest.permission.POST_NOTIFICATIONS
        ) != PackageManager.PERMISSION_GRANTED) {

            notificationPermission.launch(
                    Manifest.permission.POST_NOTIFICATIONS
            );

            return;
        }

        startMonitoring();
    }

    private void startMonitoring() {

        if (!NotificationManagerCompat.from(this)
                .areNotificationsEnabled()) {

            showMessage(
                    "Enable Sentrix notifications in Android settings first."
            );

            return;
        }

        if (Build.VERSION.SDK_INT >= 26) {

            NotificationManager manager =
                    getSystemService(
                            NotificationManager.class
                    );

            NotificationChannel channel =
                    manager == null ? null
                            : manager.getNotificationChannel(
                            "sentrix_live_monitor"
                    );

            if (channel != null
                    && channel.getImportance()
                    == NotificationManager.IMPORTANCE_NONE) {

                showMessage(
                        "Enable the Live Shield Monitoring notification channel."
                );

                return;
            }
        }

        try {

            Intent intent = new Intent(
                    this,
                    LiveShieldService.class
            );

            intent.setAction(
                    LiveShieldService.ACTION_START
            );

            starting = true;
            startRequestedAt =
                    SystemClock.elapsedRealtime();

            ContextCompat.startForegroundService(
                    this,
                    intent
            );

            renderState();

        } catch (RuntimeException exception) {

            starting = false;

            showMessage(
                    "Unable to start Live Shield monitoring."
            );

            renderState();
        }
    }

    private void stopMonitoring() {

        starting = false;

        stopService(new Intent(
                this,
                LiveShieldService.class
        ));
    }

    private void runManualCheck() {

        if (manualChecking || starting) {
            return;
        }

        if (LiveShieldService.getState().running) {

            try {

                Intent intent = new Intent(
                        this,
                        LiveShieldService.class
                );

                intent.setAction(
                        LiveShieldService.ACTION_CHECK
                );

                startService(intent);

                showMessage(
                        "Security check requested."
                );

            } catch (RuntimeException exception) {

                showMessage(
                        "Unable to request security check."
                );
            }

            return;
        }

        manualChecking = true;

        renderState();

        executor.execute(() -> {

            try {

                LiveShieldEngine.SecuritySnapshot result =
                        LiveShieldEngine.inspect(
                                getApplicationContext()
                        );

                runOnUiThread(() -> {

                    if (isDestroyed() || isFinishing()) {
                        return;
                    }

                    manualChecking = false;
                    manualChecks++;
                    manualSnapshot = result;

                    renderState();
                });

            } catch (Exception exception) {

                runOnUiThread(() -> {

                    if (isDestroyed() || isFinishing()) {
                        return;
                    }

                    manualChecking = false;

                    showMessage(
                            "Security check failed."
                    );

                    renderState();
                });
            }
        });
    }

    private void renderState() {

        LiveShieldService.State current =
                LiveShieldService.getState();

        if (current.running) {
            starting = false;
        }

        if (starting
                && SystemClock.elapsedRealtime()
                - startRequestedAt > 8000L) {

            starting = false;

            showMessage(
                    "Monitoring did not start. Check notification settings."
            );
        }

        if (current.running) {

            status.setText(
                    current.error == null
                            ? "Monitoring active"
                            : "Monitoring needs attention"
            );

            status.setTextColor(
                    color(current.error == null
                            ? R.color.success
                            : R.color.warning)
            );

            description.setText(
                    current.error == null
                            ? "Automatic security checks approximately every 60 seconds."
                            : current.error
            );

            toggleButton.setText(
                    "Stop monitoring"
            );

            toggleButton.setBackgroundResource(
                    R.drawable.bg_secondary_button
            );

            toggleButton.setTextColor(
                    color(R.color.primary)
            );

            startRadar();

        } else {

            status.setText(
                    starting
                            ? "Starting monitoring..."
                            : "Monitoring inactive"
            );

            status.setTextColor(
                    color(R.color.text_secondary)
            );

            description.setText(
                    current.error != null && !starting
                            ? current.error
                            : "Start automatic monitoring or run a manual check."
            );

            toggleButton.setText(
                    starting
                            ? "Starting..."
                            : "Start monitoring"
            );

            toggleButton.setBackgroundResource(
                    R.drawable.bg_primary_button
            );

            toggleButton.setTextColor(
                    color(R.color.background)
            );

            stopRadar();
        }

        toggleButton.setEnabled(!starting);

        refreshButton.setEnabled(
                !manualChecking && !starting
        );

        refreshButton.setText(
                manualChecking
                        ? "Checking..."
                        : "Run security check"
        );

        int completedChecks =
                current.checkCount + manualChecks;

        checkCount.setText(
                String.valueOf(completedChecks)
        );

        LiveShieldEngine.SecuritySnapshot latest =
                current.snapshot;

        if (manualSnapshot != null
                && (latest == null
                || manualSnapshot.checkedAt
                > latest.checkedAt)) {

            latest = manualSnapshot;
        }

        if (latest != null
                && latest != displayedSnapshot) {

            displayedSnapshot = latest;

            displaySnapshot(latest);
        }
    }

    private void displaySnapshot(
            LiveShieldEngine.SecuritySnapshot result
    ) {

        lockValue.setText(result.deviceLock);

        lockValue.setTextColor(
                color(
                        "Enabled".equals(result.deviceLock)
                                ? R.color.success
                                : "Disabled".equals(result.deviceLock)
                                  ? R.color.danger
                                  : R.color.text_secondary
                )
        );

        androidValue.setText(result.androidVersion);

        patchValue.setText(result.securityPatch);

        patchAge.setText(
                result.patchAgeDays >= 0
                        ? result.patchAgeDays + " days old"
                        : "Age unavailable"
        );

        patchAge.setTextColor(
                color(
                        result.patchAgeDays >= 180
                                ? R.color.warning
                                : R.color.text_secondary
                )
        );

        networkValue.setText(result.networkType);
        internetValue.setText(result.internetStatus);
        vpnValue.setText(result.vpnStatus);

        alertCount.setText(
                String.valueOf(result.alerts.size())
        );

        overallStatus.setText(result.overallStatus);

        int overallColor;

        switch (result.overallStatus) {

            case "Action required":
                overallColor = R.color.danger;
                break;

            case "Attention needed":
                overallColor = R.color.warning;
                break;

            case "No issues detected":
                overallColor = R.color.success;
                break;

            default:
                overallColor = R.color.text_secondary;
                break;
        }

        overallStatus.setTextColor(
                color(overallColor)
        );

        lastChecked.setText(
                "Last checked: "
                        + DateFormat.getDateTimeInstance()
                        .format(new Date(result.checkedAt))
        );

        displayAlerts(result);
    }

    private void displayAlerts(
            LiveShieldEngine.SecuritySnapshot result
    ) {

        alertList.removeAllViews();

        if (result.alerts.isEmpty()) {

            emptyAlerts.setVisibility(View.VISIBLE);
            alertList.setVisibility(View.GONE);

            emptyAlertTitle.setText(
                    "No issues detected"
            );

            emptyAlertDescription.setText(
                    "No alerts were found in the supported security checks."
            );

            return;
        }

        emptyAlerts.setVisibility(View.GONE);
        alertList.setVisibility(View.VISIBLE);

        for (LiveShieldEngine.SecurityAlert alert
                : result.alerts) {

            addAlertCard(alert);
        }
    }

    private void addAlertCard(
            LiveShieldEngine.SecurityAlert alert
    ) {

        LinearLayout card =
                new LinearLayout(this);

        card.setOrientation(
                LinearLayout.VERTICAL
        );

        card.setBackgroundResource(
                R.drawable.bg_card
        );

        card.setPadding(
                dp(14), dp(14), dp(14), dp(14)
        );

        LinearLayout.LayoutParams params =
                new LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT,
                        LinearLayout.LayoutParams.WRAP_CONTENT
                );

        params.bottomMargin = dp(10);

        int severityColor;

        switch (alert.severity) {

            case "HIGH":
                severityColor = R.color.danger;
                break;

            case "MEDIUM":
                severityColor = R.color.warning;
                break;

            default:
                severityColor = R.color.info;
                break;
        }

        TextView severity = createText(
                alert.severity,
                11,
                severityColor
        );

        TextView title = createText(
                alert.title,
                16,
                R.color.text_primary
        );

        title.setTypeface(
                title.getTypeface(),
                android.graphics.Typeface.BOLD
        );

        title.setPadding(
                0, dp(6), 0, 0
        );

        TextView details = createText(
                alert.description,
                13,
                R.color.text_secondary
        );

        details.setPadding(
                0, dp(6), 0, 0
        );

        card.addView(severity);
        card.addView(title);
        card.addView(details);

        alertList.addView(card, params);
    }

    private void startRadar() {

        radar.setAlpha(1f);

        sweep.setVisibility(View.VISIBLE);

        shield.clearColorFilter();

        if (radarAnimator != null
                && radarAnimator.isRunning()) {

            return;
        }

        radarAnimator = ObjectAnimator.ofFloat(
                sweep,
                View.ROTATION,
                0f,
                360f
        );

        radarAnimator.setDuration(3000L);

        radarAnimator.setRepeatCount(
                ValueAnimator.INFINITE
        );

        radarAnimator.setInterpolator(
                new LinearInterpolator()
        );

        radarAnimator.start();
    }

    private void stopRadar() {

        if (radarAnimator != null) {

            radarAnimator.cancel();
            radarAnimator = null;
        }

        sweep.setRotation(0f);

        sweep.setVisibility(View.INVISIBLE);

        radar.setAlpha(0.5f);

        shield.setColorFilter(
                color(R.color.text_muted)
        );
    }

    private TextView createText(
            String value,
            int size,
            int colorResource
    ) {

        TextView text = new TextView(this);

        text.setText(value);
        text.setTextSize(size);
        text.setTextColor(color(colorResource));

        return text;
    }

    private int color(int resource) {

        return ContextCompat.getColor(
                this,
                resource
        );
    }

    private int dp(int value) {

        return Math.round(
                value * getResources()
                        .getDisplayMetrics().density
        );
    }

    private void showMessage(String message) {

        Toast.makeText(
                this,
                message,
                Toast.LENGTH_LONG
        ).show();
    }

    @Override
    protected void onStart() {

        super.onStart();

        handler.removeCallbacks(updateScreen);

        handler.post(updateScreen);
    }

    @Override
    protected void onStop() {

        handler.removeCallbacks(updateScreen);

        stopRadar();

        super.onStop();
    }

    @Override
    protected void onDestroy() {

        handler.removeCallbacksAndMessages(null);

        stopRadar();

        executor.shutdownNow();

        super.onDestroy();
    }
}
