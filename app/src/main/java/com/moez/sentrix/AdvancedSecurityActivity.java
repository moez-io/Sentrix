package com.moez.sentrix;

import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.provider.Settings;
import android.view.View;
import android.view.inputmethod.InputMethodManager;
import android.widget.EditText;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class AdvancedSecurityActivity
        extends AppCompatActivity {

    private ScrollView root;

    private TextView networkButton;
    private TextView auditButton;
    private TextView hashButton;
    private TextView passwordButton;
    private TextView progressText;
    private TextView resultTitle;
    private TextView resultText;
    private TextView copyHashButton;

    private EditText passwordInput;

    private View progressPanel;
    private View resultCard;

    private String latestHash;

    private boolean busy = false;
    private boolean pickerOpen = false;

    private final ExecutorService executor =
            Executors.newSingleThreadExecutor();

    // =====================================
    // ANDROID FILE PICKER
    // =====================================

    private final ActivityResultLauncher<String[]>
            filePicker = registerForActivityResult(

            new ActivityResultContracts.OpenDocument(),

            uri -> {

                pickerOpen = false;

                if (uri != null) {

                    generateHash(uri);

                } else {

                    setBusy(false, "");
                }
            }
    );

    // =====================================
    // INITIALIZATION
    // =====================================

    @Override
    protected void onCreate(Bundle savedInstanceState) {

        super.onCreate(savedInstanceState);

        setContentView(
                R.layout.activity_advanced_security
        );

        initializeViews();
        configureInsets();
        configureActions();
    }

    private void initializeViews() {

        root = findViewById(
                R.id.advancedSecurityRoot
        );

        networkButton = findViewById(
                R.id.networkAnalyzeButton
        );

        auditButton = findViewById(
                R.id.appAuditButton
        );

        hashButton = findViewById(
                R.id.hashFileButton
        );

        passwordButton = findViewById(
                R.id.passwordAnalyzeButton
        );

        passwordInput = findViewById(
                R.id.passwordAnalyzerInput
        );

        progressPanel = findViewById(
                R.id.advancedProgressPanel
        );

        progressText = findViewById(
                R.id.advancedProgressText
        );

        resultCard = findViewById(
                R.id.advancedResultCard
        );

        resultTitle = findViewById(
                R.id.advancedResultTitle
        );

        resultText = findViewById(
                R.id.advancedResultText
        );

        copyHashButton = findViewById(
                R.id.copyHashButton
        );
    }

    private void configureInsets() {

        ViewCompat.setOnApplyWindowInsetsListener(

                root,

                (view, windowInsets) -> {

                    Insets insets =
                            windowInsets.getInsets(

                                    WindowInsetsCompat
                                            .Type.systemBars()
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
    // BUTTON ACTIONS
    // =====================================

    private void configureActions() {

        findViewById(R.id.advancedBackButton)
                .setOnClickListener(
                        view -> finish()
                );

        networkButton.setOnClickListener(
                view -> analyzeNetwork()
        );

        auditButton.setOnClickListener(
                view -> auditApplications()
        );

        hashButton.setOnClickListener(
                view -> openFilePicker()
        );

        passwordButton.setOnClickListener(
                view -> analyzePassword()
        );

        copyHashButton.setOnClickListener(
                view -> copyHash()
        );

        findViewById(R.id.clearAdvancedResultButton)
                .setOnClickListener(
                        view -> clearResult()
                );

        findViewById(R.id.appSettingsButton)
                .setOnClickListener(
                        view -> openApplicationSettings()
                );
    }

    // =====================================
    // NETWORK ANALYSIS
    // =====================================

    private void analyzeNetwork() {

        Context context = getApplicationContext();

        runTask(

                "Analyzing network connection...",

                "Network security report",

                () -> AdvancedSecurityEngine.inspectNetwork(
                        context
                ),

                false
        );
    }

    // =====================================
    // APPLICATION AUDIT
    // =====================================

    private void auditApplications() {

        Context context = getApplicationContext();

        runTask(

                "Inspecting application permissions...",

                "Application privacy report",

                () -> AdvancedSecurityEngine.auditApplications(
                        context
                ),

                false
        );
    }

    // =====================================
    // OPEN FILE PICKER
    // =====================================

    private void openFilePicker() {

        if (busy || pickerOpen) {
            return;
        }

        try {

            pickerOpen = true;

            setBusy(
                    true,
                    "Select a file..."
            );

            filePicker.launch(
                    new String[]{"*/*"}
            );

        } catch (RuntimeException exception) {

            pickerOpen = false;

            setBusy(false, "");

            showMessage(
                    "Unable to open file picker."
            );
        }
    }

    // =====================================
    // GENERATE FILE HASH
    // =====================================

    private void generateHash(Uri uri) {

        Context context = getApplicationContext();

        runTask(

                "Calculating SHA-256 fingerprint...",

                "File integrity report",

                () -> AdvancedSecurityEngine.calculateSHA256(
                        context,
                        uri
                ),

                true
        );
    }

    // =====================================
    // PASSWORD ANALYSIS
    // =====================================

    private void analyzePassword() {

        if (busy || pickerOpen) {
            return;
        }

        if (passwordInput.length() == 0) {

            passwordInput.setError(
                    "Enter a sample password."
            );

            return;
        }

        String report =
                AdvancedSecurityEngine.analyzePassword(
                        passwordInput.getText()
                );

        // Do not retain the entered password
        // after completing the assessment.

        passwordInput.getText().clear();

        passwordInput.clearFocus();

        hideKeyboard();

        showResult(
                "Password strength report",
                report,
                false
        );
    }

    private void hideKeyboard() {

        InputMethodManager manager =
                (InputMethodManager) getSystemService(
                        Context.INPUT_METHOD_SERVICE
                );

        if (manager != null) {

            manager.hideSoftInputFromWindow(
                    passwordInput.getWindowToken(),
                    0
            );
        }
    }

    // =====================================
    // OPEN ANDROID APPLICATION SETTINGS
    // =====================================

    private void openApplicationSettings() {

        try {

            startActivity(
                    new Intent(
                            Settings.ACTION_APPLICATION_SETTINGS
                    )
            );

        } catch (RuntimeException exception) {

            showMessage(
                    "Application settings unavailable."
            );
        }
    }

    // =====================================
    // BACKGROUND PROCESSING
    // =====================================

    private void runTask(

            String status,

            String title,

            Callable<String> operation,

            boolean hashResult
    ) {

        if (busy && !"File integrity report".equals(title)) {
            return;
        }

        clearResult();

        setBusy(true, status);

        executor.execute(() -> {

            try {

                String result = operation.call();

                runOnUiThread(() -> {

                    if (isDestroyed() || isFinishing()) {
                        return;
                    }

                    setBusy(false, "");

                    showResult(
                            title,
                            result,
                            hashResult
                    );
                });

            } catch (Exception exception) {

                runOnUiThread(() -> {

                    if (isDestroyed() || isFinishing()) {
                        return;
                    }

                    setBusy(false, "");

                    String message =
                            "Unable to complete this security operation.";

                    if (hashResult) {

                        message =
                                "Unable to read the selected file, "
                                        + "or the file exceeds the 200 MiB limit.";
                    }

                    new AlertDialog.Builder(this)

                            .setTitle(
                                    "Analysis unsuccessful"
                            )

                            .setMessage(message)

                            .setPositiveButton(
                                    "OK",
                                    null
                            )

                            .show();
                });
            }
        });
    }

    // =====================================
    // DISPLAY ACTUAL RESULTS
    // =====================================

    private void showResult(

            String title,

            String result,

            boolean hashResult
    ) {

        latestHash = null;

        resultTitle.setText(title);

        if (hashResult) {

            latestHash = result;

            resultText.setText(

                    "ALGORITHM: SHA-256\n\n"

                            + result

                            + "\n\nCompare this fingerprint "
                            + "with a trusted reference hash "
                            + "to verify file integrity."
            );

            copyHashButton.setVisibility(
                    View.VISIBLE
            );

        } else {

            resultText.setText(result);

            copyHashButton.setVisibility(
                    View.GONE
            );
        }

        resultCard.setVisibility(
                View.VISIBLE
        );

        root.post(() ->

                root.smoothScrollTo(
                        0,
                        resultCard.getTop()
                )
        );
    }

    // =====================================
    // COPY HASH
    // =====================================

    private void copyHash() {

        if (latestHash == null) {
            return;
        }

        ClipboardManager clipboard =
                (ClipboardManager) getSystemService(
                        Context.CLIPBOARD_SERVICE
                );

        if (clipboard != null) {

            clipboard.setPrimaryClip(

                    ClipData.newPlainText(

                            "SHA-256",

                            latestHash
                    )
            );

            showMessage(
                    "SHA-256 fingerprint copied."
            );
        }
    }

    private void clearResult() {

        latestHash = null;

        resultText.setText("");

        resultCard.setVisibility(
                View.GONE
        );

        copyHashButton.setVisibility(
                View.GONE
        );
    }

    // =====================================
    // LOADING STATE
    // =====================================

    private void setBusy(
            boolean value,
            String message
    ) {

        busy = value;

        progressPanel.setVisibility(

                value
                        ? View.VISIBLE
                        : View.GONE
        );

        progressText.setText(message);

        networkButton.setEnabled(!value);
        auditButton.setEnabled(!value);
        hashButton.setEnabled(!value);
        passwordButton.setEnabled(!value);

        networkButton.setAlpha(
                value ? 0.5f : 1f
        );

        auditButton.setAlpha(
                value ? 0.5f : 1f
        );

        hashButton.setAlpha(
                value ? 0.5f : 1f
        );

        passwordButton.setAlpha(
                value ? 0.5f : 1f
        );

        if (value) {

            root.post(() ->

                    root.smoothScrollTo(
                            0,
                            progressPanel.getTop()
                    )
            );
        }
    }

    private void showMessage(String message) {

        Toast.makeText(
                this,
                message,
                Toast.LENGTH_SHORT
        ).show();
    }

    @Override
    protected void onDestroy() {

        if (passwordInput != null
                && passwordInput.getText() != null) {

            passwordInput.getText().clear();
        }

        executor.shutdownNow();

        super.onDestroy();
    }
}
