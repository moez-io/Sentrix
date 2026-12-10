package com.moez.sentrix;

import android.animation.ValueAnimator;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.database.Cursor;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.OpenableColumns;
import android.view.View;
import android.view.animation.DecelerateInterpolator;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class ApkScanActivity extends AppCompatActivity {

    private static final long MAX_FILE_SIZE =
            200L * 1024 * 1024;

    // SCREEN COMPONENTS

    private ScrollView root;

    private TextView fileTitle;
    private TextView fileName;
    private TextView fileSize;

    private TextView selectButton;
    private TextView analyzeButton;

    private TextView scanningStatus;

    private TextView riskScore;
    private TextView riskLevel;
    private TextView resultTitle;
    private TextView resultDescription;

    private TextView togglePermissionsButton;
    private TextView sha256Value;

    private LinearLayout scanningPanel;
    private LinearLayout resultCard;
    private LinearLayout detailsCard;

    private LinearLayout indicatorsSection;
    private LinearLayout indicatorsList;

    private LinearLayout permissionsSection;
    private LinearLayout permissionsList;

    private LinearLayout fingerprintCard;
    private LinearLayout recommendationCard;

    private RiskMeterView riskMeter;

    private Uri selectedApk;

    private boolean scanning = false;

    private ApkRiskAnalyzer.Result currentResult;

    private ValueAnimator scoreAnimator;

    private final ExecutorService executor =
            Executors.newSingleThreadExecutor();

    private ActivityResultLauncher<String[]> filePicker;

    // =====================================
    // ACTIVITY CREATION
    // =====================================

    @Override
    protected void onCreate(Bundle savedInstanceState) {

        super.onCreate(savedInstanceState);

        WindowCompat.setDecorFitsSystemWindows(
                getWindow(), false
        );

        setContentView(R.layout.activity_apk_scan);

        initializeViews();

        configureSystemBars();

        initializeFilePicker();

        initializeButtons();

        resetResults();

        updateButtons();
    }

    // =====================================
    // INITIALIZE VIEWS
    // =====================================

    private void initializeViews() {

        root = findViewById(R.id.apkScanRoot);

        fileTitle = findViewById(R.id.apkFileTitle);
        fileName = findViewById(R.id.apkFileName);
        fileSize = findViewById(R.id.apkFileSize);

        selectButton = findViewById(
                R.id.selectApkButton
        );

        analyzeButton = findViewById(
                R.id.analyzeApkButton
        );

        scanningStatus = findViewById(
                R.id.apkScanningStatus
        );

        scanningPanel = findViewById(
                R.id.apkScanningPanel
        );

        resultCard = findViewById(
                R.id.apkResultCard
        );

        riskMeter = findViewById(
                R.id.apkRiskProgress
        );

        riskScore = findViewById(
                R.id.apkRiskScore
        );

        riskLevel = findViewById(
                R.id.apkRiskLevel
        );

        resultTitle = findViewById(
                R.id.apkResultTitle
        );

        resultDescription = findViewById(
                R.id.apkResultDescription
        );

        detailsCard = findViewById(
                R.id.apkDetailsCard
        );

        indicatorsSection = findViewById(
                R.id.apkIndicatorsSection
        );

        indicatorsList = findViewById(
                R.id.apkIndicatorsList
        );

        permissionsSection = findViewById(
                R.id.apkPermissionsSection
        );

        permissionsList = findViewById(
                R.id.apkPermissionsList
        );

        togglePermissionsButton = findViewById(
                R.id.apkTogglePermissionsButton
        );

        fingerprintCard = findViewById(
                R.id.apkFingerprintCard
        );

        sha256Value = findViewById(
                R.id.apkSha256Value
        );

        recommendationCard = findViewById(
                R.id.apkRecommendationCard
        );
    }

    // =====================================
    // SYSTEM BAR SPACING
    // =====================================

    private void configureSystemBars() {

        boolean lightMode =
                !SentrixApplication.isDarkMode(this);

        WindowCompat.getInsetsController(
                getWindow(), root
        ).setAppearanceLightStatusBars(lightMode);

        WindowCompat.getInsetsController(
                getWindow(), root
        ).setAppearanceLightNavigationBars(lightMode);

        ViewCompat.setOnApplyWindowInsetsListener(

                root,

                (view, windowInsets) -> {

                    Insets insets =
                            windowInsets.getInsets(

                                    WindowInsetsCompat.Type.systemBars()

                                            | WindowInsetsCompat.Type.displayCutout()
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

    // =====================================
    // ANDROID FILE PICKER
    // =====================================

    private void initializeFilePicker() {

        filePicker = registerForActivityResult(

                new ActivityResultContracts.OpenDocument(),

                uri -> {

                    if (uri == null) {

                        return;
                    }

                    selectedApk = uri;

                    resetResults();

                    fileTitle.setText(
                            "APK file selected"
                    );

                    fileName.setText(
                            "Ready for inspection"
                    );

                    fileSize.setText(
                            "File details will be checked during analysis."
                    );

                    selectButton.setText(
                            "Change file"
                    );

                    updateButtons();
                }
        );
    }

    // =====================================
    // BUTTON ACTIONS
    // =====================================

    private void initializeButtons() {

        findViewById(R.id.apkBackButton)
                .setOnClickListener(view -> finish());

        selectButton.setOnClickListener(view -> {

            if (!scanning) {

                openFilePicker();
            }
        });

        analyzeButton.setOnClickListener(view -> {

            startApkScan();
        });

        togglePermissionsButton.setOnClickListener(
                view -> togglePermissions()
        );

        findViewById(R.id.apkCopyHashButton)
                .setOnClickListener(view -> {

                    copyFingerprint();
                });
    }

    private void openFilePicker() {

        try {

            filePicker.launch(
                    new String[]{"*/*"}
            );

        } catch (RuntimeException exception) {

            showToast(
                    "Unable to open file browser."
            );
        }
    }

    // =====================================
    // START BACKGROUND APK SCAN
    // =====================================

    private void startApkScan() {

        if (scanning) {

            return;
        }

        if (selectedApk == null) {

            showToast("Select an APK file first.");

            return;
        }

        resetResults();

        scanning = true;

        updateButtons();

        scanningPanel.setVisibility(View.VISIBLE);

        scanningStatus.setText(
                "Preparing selected APK..."
        );

        riskLevel.setText("SCANNING");

        resultTitle.setText(
                "Inspecting application"
        );

        resultDescription.setText(
                "Reading application information securely."
        );

        final Uri scanUri = selectedApk;

        executor.execute(() -> {

            File temporaryApk = null;

            try {

                // Read selected file name.

                String originalName =
                        getDisplayName(scanUri);

                // Copy APK into private cache.

                temporaryApk = File.createTempFile(

                        "sentrix_scan_",

                        ".apk",

                        getCacheDir()
                );

                updateScanStatus(
                        "Reading APK file..."
                );

                copyApkToCache(
                        scanUri,
                        temporaryApk
                );

                final long actualSize =
                        temporaryApk.length();

                runOnUiThread(() -> {

                    if (isFinishing()
                            || isDestroyed()) {

                        return;
                    }

                    fileName.setText(originalName);

                    fileSize.setText(
                            formatFileSize(actualSize)
                    );
                });

                // Run actual APK detection engine.

                updateScanStatus(
                        "Inspecting permissions and generating fingerprint..."
                );

                ApkRiskAnalyzer.Result result =
                        ApkRiskAnalyzer.analyze(

                                getApplicationContext(),

                                temporaryApk
                        );

                runOnUiThread(() -> {

                    if (isFinishing()
                            || isDestroyed()) {

                        return;
                    }

                    scanning = false;

                    scanningPanel.setVisibility(
                            View.GONE
                    );

                    currentResult = result;

                    updateButtons();

                    displayResults(result);
                });

            } catch (Exception exception) {

                String errorMessage =
                        exception.getMessage();

                if (errorMessage == null
                        || errorMessage.trim().isEmpty()) {

                    errorMessage =
                            "Unable to analyze selected APK.";
                }

                final String message = errorMessage;

                runOnUiThread(() -> {

                    if (isFinishing()
                            || isDestroyed()) {

                        return;
                    }

                    displayScanError(message);
                });

            } finally {

                // Remove temporary APK after scanning.

                if (temporaryApk != null
                        && temporaryApk.exists()) {

                    temporaryApk.delete();
                }
            }
        });
    }

    // =====================================
    // READ FILE DISPLAY NAME
    // =====================================

    private String getDisplayName(Uri uri) {

        String name = "Selected APK";

        try (Cursor cursor =
                     getContentResolver().query(

                             uri,

                             new String[]{
                                     OpenableColumns.DISPLAY_NAME
                             },

                             null,

                             null,

                             null
                     )) {

            if (cursor != null
                    && cursor.moveToFirst()) {

                int column =
                        cursor.getColumnIndex(
                                OpenableColumns.DISPLAY_NAME
                        );

                if (column >= 0) {

                    String value =
                            cursor.getString(column);

                    if (value != null
                            && !value.trim().isEmpty()) {

                        name = value
                                .replaceAll(
                                        "[\\p{Cntrl}\\p{Cf}]",
                                        ""
                                );

                        if (name.length() > 200) {

                            name = name.substring(0, 200);
                        }
                    }
                }
            }

        } catch (RuntimeException ignored) {
        }

        return name;
    }

    // =====================================
    // COPY APK TO PRIVATE CACHE
    // =====================================

    private void copyApkToCache(
            Uri uri,
            File destination
    ) throws IOException {

        try (
                InputStream input =
                        getContentResolver()
                                .openInputStream(uri);

                FileOutputStream output =
                        new FileOutputStream(destination)
        ) {

            if (input == null) {

                throw new IOException(
                        "Unable to read selected file."
                );
            }

            byte[] buffer = new byte[16384];

            long totalBytes = 0;

            int bytesRead;

            while ((bytesRead =
                    input.read(buffer)) != -1) {

                if (Thread.currentThread()
                        .isInterrupted()) {

                    throw new IOException(
                            "Scan cancelled."
                    );
                }

                totalBytes += bytesRead;

                if (totalBytes > MAX_FILE_SIZE) {

                    throw new IOException(
                            "APK exceeds the 200 MiB scan limit."
                    );
                }

                output.write(
                        buffer,
                        0,
                        bytesRead
                );
            }

            if (totalBytes == 0) {

                throw new IOException(
                        "Selected file is empty."
                );
            }

            output.flush();
        }
    }

    // =====================================
    // UPDATE BACKGROUND SCAN STATUS
    // =====================================

    private void updateScanStatus(String message) {

        runOnUiThread(() -> {

            if (!isFinishing()
                    && !isDestroyed()
                    && scanning) {

                scanningStatus.setText(message);
            }
        });
    }

    // =====================================
    // DISPLAY ANALYSIS RESULTS
    // =====================================

    private void displayResults(
            ApkRiskAnalyzer.Result result
    ) {

        int color = getRiskColor(result.score);

        riskLevel.setText(result.riskLevel);

        riskLevel.setTextColor(color);

        riskScore.setTextColor(color);

        resultTitle.setTextColor(color);

        if (result.score >= 60) {

            resultTitle.setText(
                    "High risk indicators"
            );

            resultDescription.setText(
                    "Powerful or multiple sensitive capabilities detected."
            );

        } else if (result.score >= 30) {

            resultTitle.setText(
                    "Review recommended"
            );

            resultDescription.setText(
                    "Inspect the requested permissions carefully."
            );

        } else {

            resultTitle.setText(
                    "Few risk indicators"
            );

            resultDescription.setText(
                    "A low score does not guarantee APK safety."
            );
        }

        // ANIMATED RISK SCORE

        riskMeter.setScore(result.score, true);

        animateScore(result.score);

        // APPLICATION DETAILS

        setText(

                R.id.apkAppName,

                result.appName
        );

        setText(

                R.id.apkPackageName,

                result.packageName
        );

        setText(

                R.id.apkVersionValue,

                result.versionName
        );

        setText(

                R.id.apkVersionCodeValue,

                String.valueOf(result.versionCode)
        );

        setText(

                R.id.apkTargetSdkValue,

                String.valueOf(result.targetSdk)
        );

        setText(

                R.id.apkPermissionCount,

                String.valueOf(result.permissionCount)
        );

        fileTitle.setText(
                "APK analysis completed"
        );

        fileSize.setText(
                formatFileSize(result.fileSize)
        );

        detailsCard.setVisibility(View.VISIBLE);

        // DETECTED INDICATORS

        showIndicators(result);

        // REQUESTED PERMISSIONS

        showPermissions(result);

        // SHA-256 FINGERPRINT

        sha256Value.setText(result.sha256);

        fingerprintCard.setVisibility(
                View.VISIBLE
        );

        // SECURITY RECOMMENDATION

        setText(

                R.id.apkRecommendationText,

                result.recommendation
        );

        recommendationCard.setVisibility(
                View.VISIBLE
        );

        animateAppearance(detailsCard, 0);

        animateAppearance(indicatorsSection, 80);

        animateAppearance(permissionsSection, 160);

        animateAppearance(fingerprintCard, 240);

        animateAppearance(recommendationCard, 320);

        root.post(() -> {

            if (!isFinishing()
                    && currentResult == result) {

                root.smoothScrollTo(

                        0,

                        Math.max(
                                0,
                                resultCard.getTop() - dp(12)
                        )
                );
            }
        });
    }

    // =====================================
    // DETECTED RISK INDICATORS
    // =====================================

    private void showIndicators(
            ApkRiskAnalyzer.Result result
    ) {

        indicatorsList.removeAllViews();

        indicatorsSection.setVisibility(
                View.VISIBLE
        );

        for (String indicator :
                result.indicators) {

            TextView item = new TextView(this);

            item.setText(indicator);

            item.setTextSize(14);

            item.setTextColor(
                    getColor(R.color.text_primary)
            );

            item.setBackgroundResource(
                    R.drawable.bg_card
            );

            item.setPadding(

                    dp(16),

                    dp(14),

                    dp(16),

                    dp(14)
            );

            item.setLineSpacing(dp(3), 1f);

            LinearLayout.LayoutParams params =
                    new LinearLayout.LayoutParams(

                            LinearLayout.LayoutParams.MATCH_PARENT,

                            LinearLayout.LayoutParams.WRAP_CONTENT
                    );

            params.bottomMargin = dp(8);

            indicatorsList.addView(
                    item,
                    params
            );
        }
    }

    // =====================================
    // REQUESTED PERMISSIONS REPORT
    // =====================================

    private void showPermissions(
            ApkRiskAnalyzer.Result result
    ) {

        permissionsList.removeAllViews();

        permissionsSection.setVisibility(
                View.VISIBLE
        );

        permissionsList.setVisibility(
                View.GONE
        );

        togglePermissionsButton.setText(

                "Show all permissions ("
                        + result.permissionCount
                        + ")"
        );

        if (result.permissions.isEmpty()) {

            addPermissionItem(
                    "No requested permissions."
            );

            return;
        }

        for (String permission :
                result.permissions) {

            addPermissionItem(permission);
        }
    }

    private void addPermissionItem(
            String permission
    ) {

        TextView item = new TextView(this);

        item.setText(permission);

        item.setTextSize(12);

        item.setTextColor(
                getColor(R.color.text_secondary)
        );

        item.setBackgroundResource(
                R.drawable.bg_search
        );

        item.setPadding(

                dp(12),

                dp(12),

                dp(12),

                dp(12)
        );

        item.setTextIsSelectable(true);

        LinearLayout.LayoutParams params =
                new LinearLayout.LayoutParams(

                        LinearLayout.LayoutParams.MATCH_PARENT,

                        LinearLayout.LayoutParams.WRAP_CONTENT
                );

        params.bottomMargin = dp(6);

        permissionsList.addView(
                item,
                params
        );
    }

    // =====================================
    // EXPAND / COLLAPSE PERMISSIONS
    // =====================================

    private void togglePermissions() {

        if (currentResult == null) {

            return;
        }

        if (permissionsList.getVisibility()
                == View.VISIBLE) {

            permissionsList.setVisibility(
                    View.GONE
            );

            togglePermissionsButton.setText(

                    "Show all permissions ("
                            + currentResult.permissionCount
                            + ")"
            );

        } else {

            permissionsList.setVisibility(
                    View.VISIBLE
            );

            togglePermissionsButton.setText(
                    "Hide permissions"
            );

            animateAppearance(
                    permissionsList,
                    0
            );
        }
    }

    // =====================================
    // COPY SHA-256 FINGERPRINT
    // =====================================

    private void copyFingerprint() {

        if (currentResult == null) {

            showToast(
                    "Analyze an APK first."
            );

            return;
        }

        ClipboardManager clipboard =
                (ClipboardManager) getSystemService(
                        Context.CLIPBOARD_SERVICE
                );

        if (clipboard == null) {

            showToast(
                    "Clipboard unavailable."
            );

            return;
        }

        ClipData clip = ClipData.newPlainText(

                "APK SHA-256",

                currentResult.sha256
        );

        clipboard.setPrimaryClip(clip);

        showToast("Fingerprint copied.");
    }

    // =====================================
    // ANIMATED SCORE COUNTER
    // =====================================

    private void animateScore(int targetScore) {

        stopScoreAnimation();

        if (!motionEnabled()) {

            riskScore.setText(
                    String.valueOf(targetScore)
            );

            return;
        }

        scoreAnimator = ValueAnimator.ofInt(

                0,

                targetScore
        );

        scoreAnimator.setDuration(850);

        scoreAnimator.setInterpolator(
                new DecelerateInterpolator(1.8f)
        );

        scoreAnimator.addUpdateListener(animation -> {

            int value =
                    (int) animation.getAnimatedValue();

            riskScore.setText(
                    String.valueOf(value)
            );
        });

        scoreAnimator.start();
    }

    private void stopScoreAnimation() {

        if (scoreAnimator != null) {

            scoreAnimator.cancel();

            scoreAnimator = null;
        }
    }

    // =====================================
    // CARD ENTRANCE ANIMATION
    // =====================================

    private void animateAppearance(
            View view,
            long delay
    ) {

        resetAnimation(view);

        if (!motionEnabled()) {

            return;
        }

        view.setAlpha(0f);

        view.setTranslationY(dp(14));

        view.animate()

                .alpha(1f)

                .translationY(0f)

                .setStartDelay(delay)

                .setDuration(350)

                .setInterpolator(
                        new DecelerateInterpolator()
                )

                .start();
    }

    private void resetAnimation(View view) {

        view.animate().cancel();

        view.setAlpha(1f);

        view.setTranslationY(0f);
    }

    // =====================================
    // ERROR HANDLING
    // =====================================

    private void displayScanError(String message) {

        resetResults();

        scanning = false;

        updateButtons();

        riskLevel.setText("SCAN FAILED");

        riskLevel.setTextColor(
                getColor(R.color.danger)
        );

        resultTitle.setText(
                "Unable to inspect APK"
        );

        resultTitle.setTextColor(
                getColor(R.color.danger)
        );

        resultDescription.setText(message);

        showToast("APK analysis failed.");
    }

    // =====================================
    // RESET PREVIOUS RESULTS
    // =====================================

    private void resetResults() {

        currentResult = null;

        stopScoreAnimation();

        riskMeter.reset();

        riskScore.setText("--");

        riskScore.setTextColor(
                getColor(R.color.text_primary)
        );

        riskLevel.setText("AWAITING ANALYSIS");

        riskLevel.setTextColor(
                getColor(R.color.primary)
        );

        resultTitle.setText(
                "Ready to inspect"
        );

        resultTitle.setTextColor(
                getColor(R.color.text_primary)
        );

        resultDescription.setText(

                selectedApk == null

                        ? "Select an APK to begin."

                        : "Press Analyze APK to begin."
        );

        scanningPanel.setVisibility(View.GONE);

        resetAnimation(detailsCard);
        resetAnimation(indicatorsSection);
        resetAnimation(permissionsSection);
        resetAnimation(permissionsList);
        resetAnimation(fingerprintCard);
        resetAnimation(recommendationCard);

        detailsCard.setVisibility(View.GONE);

        indicatorsSection.setVisibility(View.GONE);

        permissionsSection.setVisibility(View.GONE);

        permissionsList.setVisibility(View.GONE);

        fingerprintCard.setVisibility(View.GONE);

        recommendationCard.setVisibility(View.GONE);

        indicatorsList.removeAllViews();

        permissionsList.removeAllViews();

        sha256Value.setText("Not generated");

        togglePermissionsButton.setText(
                "Show all permissions"
        );
    }

    // =====================================
    // ENABLE / DISABLE BUTTONS
    // =====================================

    private void updateButtons() {

        selectButton.setEnabled(!scanning);

        selectButton.setAlpha(
                scanning ? 0.5f : 1f
        );

        boolean canAnalyze =
                selectedApk != null && !scanning;

        analyzeButton.setEnabled(canAnalyze);

        analyzeButton.setAlpha(
                canAnalyze ? 1f : 0.5f
        );

        analyzeButton.setText(

                scanning

                        ? "Analyzing APK..."

                        : "Analyze APK"
        );
    }

    // =====================================
    // HELPER METHODS
    // =====================================

    private void setText(
            int viewId,
            String value
    ) {

        TextView view = findViewById(viewId);

        view.setText(value);
    }

    private int getRiskColor(int score) {

        if (score >= 60) {

            return getColor(R.color.danger);

        } else if (score >= 30) {

            return getColor(R.color.warning);

        } else {

            return getColor(R.color.success);
        }
    }

    private boolean motionEnabled() {

        return Build.VERSION.SDK_INT < 26

                || ValueAnimator.areAnimatorsEnabled();
    }

    private String formatFileSize(long bytes) {

        if (bytes >= 1024L * 1024L) {

            return String.format(

                    Locale.US,

                    "%.2f MiB",

                    bytes / (1024.0 * 1024.0)
            );
        }

        if (bytes >= 1024L) {

            return String.format(

                    Locale.US,

                    "%.2f KiB",

                    bytes / 1024.0
            );
        }

        return bytes + " bytes";
    }

    private int dp(float value) {

        return Math.round(

                value * getResources()
                        .getDisplayMetrics().density
        );
    }

    private void showToast(String message) {

        Toast.makeText(

                this,

                message,

                Toast.LENGTH_SHORT

        ).show();
    }

    // =====================================
    // ACTIVITY LIFECYCLE
    // =====================================

    @Override
    protected void onStop() {

        stopScoreAnimation();

        if (currentResult != null) {

            riskScore.setText(
                    String.valueOf(currentResult.score)
            );

            riskMeter.setScore(

                    currentResult.score,

                    false
            );
        }

        resetAnimation(detailsCard);
        resetAnimation(indicatorsSection);
        resetAnimation(permissionsSection);
        resetAnimation(permissionsList);
        resetAnimation(fingerprintCard);
        resetAnimation(recommendationCard);

        super.onStop();
    }

    @Override
    protected void onDestroy() {

        stopScoreAnimation();

        executor.shutdownNow();

        super.onDestroy();
    }
}
