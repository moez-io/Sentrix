package com.moez.sentrix;

import android.animation.ObjectAnimator;
import android.animation.PropertyValuesHolder;
import android.animation.ValueAnimator;
import android.app.KeyguardManager;
import android.os.Build;
import android.os.Bundle;
import android.view.View;
import android.view.HapticFeedbackConstants;
import android.view.animation.AccelerateDecelerateInterpolator;
import android.widget.ImageView;
import android.widget.ProgressBar;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.core.view.WindowInsetsControllerCompat;

public class DeviceScanActivity extends AppCompatActivity {

    private View root;

    private ImageView deviceGraphic;

    private TextView scanLabel;
    private TextView scanTitle;
    private TextView scanStatus;
    private TextView scanButton;

    private TextView lockValue;
    private TextView patchValue;
    private TextView androidValue;

    private ProgressBar scanProgress;

    private ObjectAnimator pulseAnimator;

    private boolean assessed = false;

    // =====================================
    // ACTIVITY INITIALIZATION
    // =====================================

    @Override
    protected void onCreate(Bundle savedInstanceState) {

        super.onCreate(savedInstanceState);

        WindowCompat.setDecorFitsSystemWindows(
                getWindow(), false
        );

        setContentView(R.layout.activity_device_scan);

        initializeViews();

        configureSystemBars();

        initializeButtons();

        if (savedInstanceState != null
                && savedInstanceState.getBoolean("assessed")) {

            runAssessment(false);
        }
    }

    // =====================================
    // INITIALIZE COMPONENTS
    // =====================================

    private void initializeViews() {

        root = findViewById(
                R.id.deviceScanRoot
        );

        deviceGraphic = findViewById(
                R.id.deviceScanGraphic
        );

        scanLabel = findViewById(
                R.id.deviceScanLabel
        );

        scanTitle = findViewById(
                R.id.deviceScanTitle
        );

        scanStatus = findViewById(
                R.id.deviceScanStatus
        );

        scanButton = findViewById(
                R.id.deviceScanButton
        );

        scanProgress = findViewById(
                R.id.deviceScanProgress
        );

        lockValue = findViewById(
                R.id.deviceLockValue
        );

        patchValue = findViewById(
                R.id.devicePatchValue
        );

        androidValue = findViewById(
                R.id.deviceAndroidValue
        );

        root.setFocusableInTouchMode(true);

        root.requestFocus();
    }

    // =====================================
    // DARK / WHITE MODE SYSTEM BARS
    // =====================================

    private void configureSystemBars() {

        boolean lightMode =
                !SentrixApplication.isDarkMode(this);

        WindowInsetsControllerCompat controller =
                WindowCompat.getInsetsController(
                        getWindow(),
                        root
                );

        controller.setAppearanceLightStatusBars(
                lightMode
        );

        controller.setAppearanceLightNavigationBars(
                lightMode
        );

        final int left = root.getPaddingLeft();

        final int top = root.getPaddingTop();

        final int right = root.getPaddingRight();

        final int bottom = root.getPaddingBottom();

        ViewCompat.setOnApplyWindowInsetsListener(

                root,

                (view, windowInsets) -> {

                    Insets insets =
                            windowInsets.getInsets(

                                    WindowInsetsCompat.Type.systemBars()

                                            | WindowInsetsCompat.Type.displayCutout()
                            );

                    view.setPadding(

                            left + insets.left,

                            top + insets.top,

                            right + insets.right,

                            bottom + insets.bottom
                    );

                    return windowInsets;
                }
        );

        ViewCompat.requestApplyInsets(root);
    }

    // =====================================
    // BUTTON ACTIONS
    // =====================================

    private void initializeButtons() {

        findViewById(R.id.deviceBackButton)

                .setOnClickListener(view -> finish());

        scanButton.setOnClickListener(view -> {

            view.performHapticFeedback(

                    HapticFeedbackConstants.VIRTUAL_KEY
            );

            runAssessment(true);
        });
    }

    // =====================================
    // ACTUAL DEVICE SECURITY ASSESSMENT
    // =====================================

    private void runAssessment(boolean animate) {

        // SCREEN LOCK CHECK

        KeyguardManager manager =
                getSystemService(KeyguardManager.class);

        boolean known = manager != null;

        boolean secure =
                known && manager.isDeviceSecure();

        if (!known) {

            lockValue.setText("Unknown");

            lockValue.setTextColor(
                    getColor(R.color.warning)
            );

        } else if (secure) {

            lockValue.setText("Enabled");

            lockValue.setTextColor(
                    getColor(R.color.success)
            );

        } else {

            lockValue.setText("Not set");

            lockValue.setTextColor(
                    getColor(R.color.danger)
            );
        }

        // SECURITY PATCH CHECK

        String patch =
                Build.VERSION.SECURITY_PATCH;

        patchValue.setText(

                patch == null || patch.isEmpty()

                        ? "Unknown"

                        : patch
        );

        patchValue.setTextColor(
                getColor(R.color.text_primary)
        );

        // ANDROID VERSION CHECK

        androidValue.setText(

                "Android " + Build.VERSION.RELEASE
        );

        androidValue.setTextColor(
                getColor(R.color.text_primary)
        );

        // =====================================
        // DISPLAY ASSESSMENT RESULT
        // =====================================

        scanLabel.setText(
                "ASSESSMENT COMPLETE"
        );

        if (!known) {

            scanTitle.setText(
                    "Review required"
            );

            scanTitle.setTextColor(
                    getColor(R.color.warning)
            );

            scanStatus.setText(

                    "Screen lock status could not be verified."
            );

        } else if (!secure) {

            scanTitle.setText(
                    "Action recommended"
            );

            scanTitle.setTextColor(
                    getColor(R.color.danger)
            );

            scanStatus.setText(

                    "Set a secure PIN, password or pattern "
                            + "to improve your device security."
            );

        } else {

            scanTitle.setText(
                    "Device reviewed"
            );

            scanTitle.setTextColor(
                    getColor(R.color.success)
            );

            scanStatus.setText(

                    "Screen lock is enabled. Review your "
                            + "Android version and security patch below."
            );
        }

        scanProgress.setProgress(100);

        scanProgress.setVisibility(View.GONE);

        scanButton.setText("Scan again");

        assessed = true;

        if (animate) {

            animateResult(lockValue, 0);

            animateResult(patchValue, 100);

            animateResult(androidValue, 200);
        }
    }

    // =====================================
    // SYSTEM ANIMATION PREFERENCE
    // =====================================

    private boolean motionEnabled() {

        return Build.VERSION.SDK_INT < 26

                || ValueAnimator.areAnimatorsEnabled();
    }

    // =====================================
    // SCANNER BREATHING ANIMATION
    // =====================================

    private void startScannerAnimation() {

        if (!motionEnabled()) {

            return;
        }

        stopScannerAnimation();

        pulseAnimator =
                ObjectAnimator.ofPropertyValuesHolder(

                        deviceGraphic,

                        PropertyValuesHolder.ofFloat(

                                "scaleX", 1f, 1.035f
                        ),

                        PropertyValuesHolder.ofFloat(

                                "scaleY", 1f, 1.035f
                        ),

                        PropertyValuesHolder.ofFloat(

                                "alpha", 0.88f, 1f
                        )
                );

        pulseAnimator.setDuration(1800L);

        pulseAnimator.setRepeatCount(
                ValueAnimator.INFINITE
        );

        pulseAnimator.setRepeatMode(
                ValueAnimator.REVERSE
        );

        pulseAnimator.setInterpolator(

                new AccelerateDecelerateInterpolator()
        );

        pulseAnimator.start();
    }

    // =====================================
    // STOP SCANNER ANIMATION
    // =====================================

    private void stopScannerAnimation() {

        if (pulseAnimator != null) {

            pulseAnimator.cancel();

            pulseAnimator = null;
        }

        deviceGraphic.setScaleX(1f);

        deviceGraphic.setScaleY(1f);

        deviceGraphic.setAlpha(1f);
    }

    // =====================================
    // SEQUENTIAL RESULT ANIMATION
    // =====================================

    private void animateResult(
            View view,
            long delay
    ) {

        view.animate().cancel();

        view.setAlpha(1f);

        view.setTranslationY(0f);

        if (!motionEnabled()) {

            return;
        }

        view.setAlpha(0f);

        view.setTranslationY(

                8f * getResources()

                        .getDisplayMetrics().density
        );

        view.animate()

                .alpha(1f)

                .translationY(0f)

                .setStartDelay(delay)

                .setDuration(350L)

                .start();
    }

    private void resetResult(View view) {

        view.animate().cancel();

        view.setAlpha(1f);

        view.setTranslationY(0f);
    }

    // =====================================
    // ACTIVITY LIFECYCLE
    // =====================================

    @Override
    protected void onStart() {

        super.onStart();

        startScannerAnimation();
    }

    @Override
    protected void onStop() {

        stopScannerAnimation();

        resetResult(lockValue);

        resetResult(patchValue);

        resetResult(androidValue);

        super.onStop();
    }

    @Override
    protected void onSaveInstanceState(
            Bundle outState
    ) {

        outState.putBoolean(
                "assessed",
                assessed
        );

        super.onSaveInstanceState(outState);
    }
}
