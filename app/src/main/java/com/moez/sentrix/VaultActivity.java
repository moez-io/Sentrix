package com.moez.sentrix;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import java.io.File;
import java.io.IOException;
import java.io.OutputStream;
import java.text.DateFormat;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.function.Consumer;

public class VaultActivity extends AppCompatActivity {

    private static final ExecutorService EXECUTOR =
            Executors.newSingleThreadExecutor();

    private View vaultRoot;
    private View vaultBackButton;
    private View vaultProgressPanel;
    private View vaultEmptyState;

    private TextView vaultFileCount;
    private TextView vaultStorageValue;
    private TextView vaultEncryptButton;
    private TextView vaultRefreshButton;
    private TextView vaultProgressStatus;

    private LinearLayout vaultFileList;

    private int activeJobs = 0;

    private boolean pickerOpen = false;

    private String pendingExport;

    // FILE SELECTION

    private final ActivityResultLauncher<String[]>
            filePicker = registerForActivityResult(

            new ActivityResultContracts.OpenDocument(),

            uri -> {

                pickerOpen = false;

                if (uri != null) {

                    encryptSelectedFile(uri);

                } else {

                    refreshVault();
                }
            }
    );

    // EXPORT LOCATION SELECTION

    private final ActivityResultLauncher<Intent>
            exportPicker = registerForActivityResult(

            new ActivityResultContracts
                    .StartActivityForResult(),

            result -> {

                String fileName = pendingExport;

                pendingExport = null;

                pickerOpen = false;

                Intent data = result.getData();

                if (result.getResultCode()
                        == Activity.RESULT_OK

                        && data != null

                        && data.getData() != null

                        && fileName != null) {

                    exportFile(
                            fileName,
                            data.getData()
                    );

                } else {

                    refreshVault();
                }
            }
    );

    // =====================================
    // ACTIVITY INITIALIZATION
    // =====================================

    @Override
    protected void onCreate(Bundle savedInstanceState) {

        super.onCreate(savedInstanceState);

        // Prevent sensitive vault screenshots.

        getWindow().setFlags(

                WindowManager.LayoutParams.FLAG_SECURE,

                WindowManager.LayoutParams.FLAG_SECURE
        );

        setContentView(R.layout.activity_vault);

        if (savedInstanceState != null) {

            pendingExport =
                    savedInstanceState.getString(
                            "pending_export"
                    );

            pickerOpen =
                    savedInstanceState.getBoolean(
                            "picker_open"
                    );
        }

        initializeViews();

        configureSystemBars();

        configureActions();

        if (!pickerOpen) {

            refreshVault();

        } else {

            updateBusyState(
                    true,
                    "Waiting for file selection..."
            );
        }
    }

    @Override
    protected void onSaveInstanceState(Bundle outState) {

        super.onSaveInstanceState(outState);

        outState.putString(
                "pending_export",
                pendingExport
        );

        outState.putBoolean(
                "picker_open",
                pickerOpen
        );
    }

    // =====================================
    // INITIALIZE XML VIEWS
    // =====================================

    private void initializeViews() {

        vaultRoot =
                findViewById(R.id.vaultRoot);

        vaultBackButton =
                findViewById(R.id.vaultBackButton);

        vaultFileCount =
                findViewById(R.id.vaultFileCount);

        vaultStorageValue =
                findViewById(R.id.vaultStorageValue);

        vaultEncryptButton =
                findViewById(R.id.vaultEncryptButton);

        vaultRefreshButton =
                findViewById(R.id.vaultRefreshButton);

        vaultProgressPanel =
                findViewById(R.id.vaultProgressPanel);

        vaultProgressStatus =
                findViewById(R.id.vaultProgressStatus);

        vaultEmptyState =
                findViewById(R.id.vaultEmptyState);

        vaultFileList =
                findViewById(R.id.vaultFileList);
    }

    // =====================================
    // SYSTEM BAR INSETS
    // =====================================

    private void configureSystemBars() {

        ViewCompat.setOnApplyWindowInsetsListener(

                vaultRoot,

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

        ViewCompat.requestApplyInsets(vaultRoot);
    }

    // =====================================
    // BUTTON ACTIONS
    // =====================================

    private void configureActions() {

        vaultBackButton.setOnClickListener(

                view -> {

                    if (isBusy()) {

                        showMessage(
                                "Please allow the current operation to complete."
                        );

                    } else {

                        finish();
                    }
                }
        );

        vaultEncryptButton.setOnClickListener(

                view -> openFilePicker()
        );

        vaultRefreshButton.setOnClickListener(

                view -> {

                    if (!isBusy()) {

                        refreshVault();
                    }
                }
        );
    }

    // =====================================
    // OPEN ANDROID FILE PICKER
    // =====================================

    private void openFilePicker() {

        if (isBusy()) {

            return;
        }

        try {

            pickerOpen = true;

            updateBusyState(
                    true,
                    "Select a file..."
            );

            filePicker.launch(
                    new String[]{"*/*"}
            );

        } catch (RuntimeException exception) {

            pickerOpen = false;

            updateBusyState(false, "");

            showMessage(
                    "Unable to open file picker."
            );
        }
    }

    // =====================================
    // ENCRYPT SELECTED FILE
    // =====================================

    private void encryptSelectedFile(Uri uri) {

        Context context =
                getApplicationContext();

        runTask(

                "Encrypting selected file...",

                () -> {

                    // Encrypt file using AES-256-GCM.

                    File encryptedFile =
                            VaultEncryptionManager.encrypt(

                                    context,

                                    uri
                            );

                    // Save encrypted filename and metadata.

                    try {

                        VaultMetadataManager.saveMetadata(

                                context,

                                encryptedFile,

                                uri
                        );

                        return "File encrypted successfully.";

                    } catch (Exception exception) {

                        // Preserve the encrypted file if only
                        // metadata creation fails.

                        return "File encrypted, but its original "
                                + "name could not be saved.";
                    }
                },

                this::showMessage,

                true
        );
    }

    // =====================================
    // VAULT FILE ENTRY
    // =====================================

    private static final class VaultEntry {

        final File file;

        final VaultMetadataManager.Metadata metadata;

        VaultEntry(

                File file,

                VaultMetadataManager.Metadata metadata
        ) {

            this.file = file;

            this.metadata = metadata;
        }
    }

    // =====================================
    // LOAD ACTUAL ENCRYPTED FILES
    // =====================================

    private void refreshVault() {

        Context context =
                getApplicationContext();

        runTask(

                "Loading secure vault...",

                () -> {

                    List<VaultEntry> entries =
                            new ArrayList<>();

                    File[] files =
                            VaultEncryptionManager
                                    .getVaultFiles(context);

                    for (File file : files) {

                        VaultMetadataManager.Metadata metadata =
                                null;

                        try {

                            metadata =
                                    VaultMetadataManager
                                            .readMetadata(

                                                    context,

                                                    file
                                            );

                        } catch (Exception ignored) {

                            // Missing or invalid metadata
                            // must not hide encrypted files.
                        }

                        entries.add(

                                new VaultEntry(

                                        file,

                                        metadata
                                )
                        );
                    }

                    return entries;
                },

                this::displayVaultFiles,

                false
        );
    }

    // =====================================
    // DISPLAY VAULT STATISTICS
    // =====================================

    private void displayVaultFiles(
            List<VaultEntry> entries
    ) {

        vaultFileList.removeAllViews();

        long totalStorage = 0;

        for (VaultEntry entry : entries) {

            totalStorage += entry.file.length();

            addFileCard(entry);
        }

        vaultFileCount.setText(

                String.valueOf(entries.size())
        );

        vaultStorageValue.setText(

                formatFileSize(totalStorage)
        );

        boolean empty = entries.isEmpty();

        vaultEmptyState.setVisibility(

                empty ? View.VISIBLE : View.GONE
        );

        vaultFileList.setVisibility(

                empty ? View.GONE : View.VISIBLE
        );
    }

    // =====================================
    // CREATE ENCRYPTED FILE CARD
    // =====================================

    private void addFileCard(VaultEntry entry) {

        LinearLayout card =
                new LinearLayout(this);

        card.setOrientation(
                LinearLayout.VERTICAL
        );

        card.setBackgroundResource(
                R.drawable.bg_card
        );

        card.setPadding(

                dp(14),

                dp(14),

                dp(14),

                dp(14)
        );

        LinearLayout.LayoutParams cardParams =
                new LinearLayout.LayoutParams(

                        LinearLayout.LayoutParams.MATCH_PARENT,

                        LinearLayout.LayoutParams.WRAP_CONTENT
                );

        cardParams.bottomMargin = dp(10);

        card.setLayoutParams(cardParams);

        // ORIGINAL FILE NAME

        String fileName =
                entry.metadata != null

                        ? entry.metadata.originalName

                        : entry.file.getName();

        TextView name =
                createText(

                        fileName,

                        16,

                        R.color.text_primary
                );

        name.setTypeface(

                name.getTypeface(),

                android.graphics.Typeface.BOLD
        );

        card.addView(name);

        // FILE SIZE

        long fileSize =
                entry.metadata != null

                        ? entry.metadata.originalSize

                        : entry.file.length();

        String fileInformation =
                formatFileSize(fileSize)
                        + "  •  Encrypted";

        TextView information =
                createText(

                        fileInformation,

                        13,

                        R.color.success
                );

        information.setPadding(
                0, dp(6), 0, 0
        );

        card.addView(information);

        // FILE TYPE AND ENCRYPTION DATE

        if (entry.metadata != null) {

            String date =
                    DateFormat.getDateTimeInstance()
                            .format(

                                    new Date(

                                            entry.metadata
                                                    .encryptionDate
                                    )
                            );

            TextView details =
                    createText(

                            entry.metadata.mimeType
                                    + "\n"
                                    + date,

                            12,

                            R.color.text_secondary
                    );

            details.setPadding(
                    0, dp(6), 0, dp(8)
            );

            card.addView(details);

        } else {

            TextView warning =
                    createText(

                            "Original file information unavailable.",

                            12,

                            R.color.warning
                    );

            card.addView(warning);
        }

        // FILE ACTIONS

        LinearLayout actions =
                new LinearLayout(this);

        actions.setOrientation(
                LinearLayout.HORIZONTAL
        );

        actions.setGravity(
                Gravity.CENTER_VERTICAL
        );

        actions.setPadding(
                0, dp(10), 0, 0
        );

        Button exportButton = createActionButton(

                "Decrypt & export",

                R.color.primary
        );

        Button deleteButton = createActionButton(

                "Delete",

                R.color.danger
        );

        LinearLayout.LayoutParams exportParams =
                new LinearLayout.LayoutParams(

                        0,

                        LinearLayout.LayoutParams.WRAP_CONTENT,

                        2
                );

        exportParams.setMarginEnd(dp(8));

        LinearLayout.LayoutParams deleteParams =
                new LinearLayout.LayoutParams(

                        0,

                        LinearLayout.LayoutParams.WRAP_CONTENT,

                        1
                );

        actions.addView(
                exportButton,
                exportParams
        );

        actions.addView(
                deleteButton,
                deleteParams
        );

        exportButton.setOnClickListener(

                view -> {

                    if (!isBusy()) {

                        confirmExport(entry);
                    }
                }
        );

        deleteButton.setOnClickListener(

                view -> {

                    if (!isBusy()) {

                        confirmDelete(entry);
                    }
                }
        );

        card.addView(actions);

        vaultFileList.addView(card);
    }

    // =====================================
    // CONFIRM FILE EXPORT
    // =====================================

    private void confirmExport(VaultEntry entry) {

        new AlertDialog.Builder(this)

                .setTitle("Export decrypted file?")

                .setMessage(

                        "The exported copy will no longer "
                                + "be protected by Sentrix vault "
                                + "encryption. The encrypted "
                                + "vault copy will remain."
                )

                .setNegativeButton(
                        "Cancel",
                        null
                )

                .setPositiveButton(

                        "Continue",

                        (dialog, which) ->
                                selectExportLocation(entry)
                )

                .show();
    }

    // =====================================
    // SELECT EXPORT DESTINATION
    // =====================================

    private void selectExportLocation(
            VaultEntry entry
    ) {

        if (isBusy()) {

            return;
        }

        String originalName =
                entry.metadata != null

                        ? entry.metadata.originalName

                        : "Recovered_" + entry.file.getName()
                        .replace(".svx", ".bin");

        String mimeType =
                entry.metadata != null

                        ? entry.metadata.mimeType

                        : "application/octet-stream";

        Intent intent =
                new Intent(Intent.ACTION_CREATE_DOCUMENT);

        intent.addCategory(
                Intent.CATEGORY_OPENABLE
        );

        intent.setType(mimeType);

        intent.putExtra(

                Intent.EXTRA_TITLE,

                originalName
        );

        pendingExport =
                entry.file.getName();

        pickerOpen = true;

        updateBusyState(
                true,
                "Select export location..."
        );

        try {

            exportPicker.launch(intent);

        } catch (RuntimeException exception) {

            pendingExport = null;

            pickerOpen = false;

            updateBusyState(false, "");

            showMessage(
                    "Unable to select export location."
            );
        }
    }

    // =====================================
    // DECRYPT AND EXPORT FILE
    // =====================================

    private void exportFile(
            String encryptedName,
            Uri destinationUri
    ) {

        Context context =
                getApplicationContext();

        runTask(

                "Decrypting and exporting file...",

                () -> {

                    if (!encryptedName.matches(

                            "vault_[A-Za-z0-9_-]+\\.svx"
                    )) {

                        throw new IOException(
                                "Invalid vault file."
                        );
                    }

                    File file = new File(

                            VaultEncryptionManager
                                    .getVaultDirectory(context),

                            encryptedName
                    );

                    byte[] decryptedData = null;

                    try {

                        // Authenticate the complete encrypted
                        // file before exporting plaintext.

                        decryptedData =
                                VaultEncryptionManager.decrypt(

                                        context,

                                        file
                                );

                        try (OutputStream output =
                                     context.getContentResolver()

                                             .openOutputStream(

                                                     destinationUri,

                                                     "wt"
                                             )) {

                            if (output == null) {

                                throw new IOException(
                                        "Unable to open export destination."
                                );
                            }

                            output.write(decryptedData);

                            output.flush();
                        }

                        return "File decrypted and exported successfully.";

                    } finally {

                        if (decryptedData != null) {

                            Arrays.fill(

                                    decryptedData,

                                    (byte) 0
                            );
                        }
                    }
                },

                this::showMessage,

                true
        );
    }

    // =====================================
    // CONFIRM FILE DELETION
    // =====================================

    private void confirmDelete(VaultEntry entry) {

        String name =
                entry.metadata != null

                        ? entry.metadata.originalName

                        : entry.file.getName();

        new AlertDialog.Builder(this)

                .setTitle("Delete encrypted file?")

                .setMessage(

                        name

                                + "\n\nThis will permanently "
                                + "remove the encrypted copy "
                                + "from your vault. Your original "
                                + "file will not be affected."
                )

                .setNegativeButton(
                        "Cancel",
                        null
                )

                .setPositiveButton(

                        "Delete",

                        (dialog, which) ->
                                deleteFile(entry)
                )

                .show();
    }

    // =====================================
    // DELETE FILE AND METADATA
    // =====================================

    private void deleteFile(VaultEntry entry) {

        Context context =
                getApplicationContext();

        runTask(

                "Deleting encrypted file...",

                () -> {

                    boolean deleted =
                            VaultEncryptionManager
                                    .deleteVaultFile(

                                            context,

                                            entry.file
                                    );

                    if (!deleted) {

                        throw new IOException(
                                "Unable to delete encrypted file."
                        );
                    }

                    try {

                        VaultMetadataManager.deleteMetadata(

                                context,

                                entry.file
                        );

                    } catch (IOException
                             | RuntimeException exception) {

                        return "File deleted. Metadata cleanup "
                                + "could not be completed.";
                    }

                    return "File deleted from vault.";
                },

                this::showMessage,

                true
        );
    }

    // =====================================
    // BACKGROUND TASK MANAGER
    // =====================================

    private <T> void runTask(

            String status,

            Callable<T> operation,

            Consumer<T> onSuccess,

            boolean refreshAfter
    ) {

        activeJobs++;

        updateBusyState(true, status);

        EXECUTOR.execute(

                () -> {

                    try {

                        T result = operation.call();

                        runOnUiThread(

                                () -> {

                                    if (isFinishing()
                                            || isDestroyed()) {

                                        return;
                                    }

                                    completeJob();

                                    onSuccess.accept(result);

                                    if (refreshAfter) {

                                        refreshVault();
                                    }
                                }
                        );

                    } catch (Exception exception) {

                        runOnUiThread(

                                () -> {

                                    if (isFinishing()
                                            || isDestroyed()) {

                                        return;
                                    }

                                    completeJob();

                                    showOperationError(
                                            status
                                    );

                                    if (refreshAfter) {

                                        refreshVault();
                                    }
                                }
                        );
                    }
                }
        );
    }

    private void completeJob() {

        activeJobs =
                Math.max(0, activeJobs - 1);

        updateBusyState(

                isBusy(),

                "Processing..."
        );
    }

    // =====================================
    // PROGRESS AND BUTTON STATES
    // =====================================

    private boolean isBusy() {

        return activeJobs > 0 || pickerOpen;
    }

    private void updateBusyState(

            boolean busy,

            String status
    ) {

        vaultProgressPanel.setVisibility(

                busy ? View.VISIBLE : View.GONE
        );

        vaultProgressStatus.setText(status);

        vaultEncryptButton.setEnabled(!busy);

        vaultRefreshButton.setEnabled(!busy);

        vaultEncryptButton.setAlpha(

                busy ? 0.5f : 1f
        );

        vaultRefreshButton.setAlpha(

                busy ? 0.5f : 1f
        );
    }

    // =====================================
    // DYNAMIC UI HELPERS
    // =====================================

    private TextView createText(

            String text,

            int size,

            int color
    ) {

        TextView textView =
                new TextView(this);

        textView.setText(text);

        textView.setTextSize(size);

        textView.setTextColor(

                ContextCompat.getColor(
                        this,
                        color
                )
        );

        return textView;
    }

    private Button createActionButton(

            String text,

            int color
    ) {

        Button button =
                new Button(this);

        button.setText(text);

        button.setTextSize(12);

        button.setAllCaps(false);

        button.setMinHeight(dp(48));

        button.setMinimumWidth(0);

        button.setMinWidth(0);

        button.setBackgroundTintList(null);

        button.setBackgroundResource(
                R.drawable.bg_secondary_button
        );

        button.setTextColor(

                ContextCompat.getColor(
                        this,
                        color
                )
        );

        button.setPadding(

                dp(8),

                dp(8),

                dp(8),

                dp(8)
        );

        return button;
    }

    // =====================================
    // FILE SIZE FORMATTER
    // =====================================

    private String formatFileSize(long bytes) {

        if (bytes < 1024) {

            return bytes + " B";
        }

        double kilobytes =
                bytes / 1024.0;

        if (kilobytes < 1024) {

            return String.format(

                    Locale.US,

                    "%.1f KiB",

                    kilobytes
            );
        }

        double megabytes =
                kilobytes / 1024.0;

        if (megabytes < 1024) {

            return String.format(

                    Locale.US,

                    "%.1f MiB",

                    megabytes
            );
        }

        return String.format(

                Locale.US,

                "%.1f GiB",

                megabytes / 1024.0
        );
    }

    private int dp(int value) {

        return Math.round(

                value * getResources()

                        .getDisplayMetrics().density
        );
    }

    // =====================================
    // USER NOTIFICATIONS
    // =====================================

    private void showMessage(String message) {

        Toast.makeText(

                this,

                message,

                Toast.LENGTH_LONG

        ).show();
    }

    private void showOperationError(String operation) {

        String message =
                "The vault operation could not be completed. "
                        + "Check file size, storage and file availability.";

        if (operation.startsWith("Decrypting")) {

            message =
                    "Export failed. The file may be corrupted, "
                            + "the encryption key may be unavailable, "
                            + "or the destination may not be writable. "
                            + "Check the destination for an incomplete file.";
        }

        new AlertDialog.Builder(this)

                .setTitle("Vault operation failed")

                .setMessage(message)

                .setPositiveButton(
                        "OK",
                        null
                )

                .show();
    }
}
