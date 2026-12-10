package com.moez.sentrix;

import android.content.Context;
import android.os.Bundle;
import android.view.KeyEvent;
import android.view.View;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputMethodManager;
import android.widget.EditText;
import android.widget.ScrollView;
import android.widget.TextView;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class DefensiveTerminalActivity
        extends AppCompatActivity {

    private static final int MAX_OUTPUT = 48000;
    private static final int MAX_HISTORY = 50;

    private View root;
    private ScrollView terminalScroll;
    private TextView terminalOutput;
    private TextView terminalStatus;
    private TextView terminalExecute;
    private EditText terminalInput;

    private final StringBuilder output =
            new StringBuilder();

    private final List<String> history =
            new ArrayList<>();

    private final ExecutorService executor =
            Executors.newSingleThreadExecutor();

    private boolean busy = false;

    // FILE HASH PICKER

    private final ActivityResultLauncher<String[]>
            hashPicker = registerForActivityResult(

            new ActivityResultContracts.OpenDocument(),

            uri -> {

                if (uri == null) {

                    appendOutput("File selection cancelled.\n");
                    setBusy(false);

                    return;
                }

                Context context = getApplicationContext();

                runTask(() ->
                        DefensiveTerminalEngine.hashFile(
                                context, uri
                        )
                );
            }
    );

    // LOG FILE PICKER

    private final ActivityResultLauncher<String[]>
            logPicker = registerForActivityResult(

            new ActivityResultContracts.OpenDocument(),

            uri -> {

                if (uri == null) {

                    appendOutput("Log selection cancelled.\n");
                    setBusy(false);

                    return;
                }

                Context context = getApplicationContext();

                runTask(() ->
                        DefensiveTerminalEngine.analyzeLogs(
                                context, uri
                        )
                );
            }
    );

    @Override
    protected void onCreate(Bundle savedInstanceState) {

        super.onCreate(savedInstanceState);

        setContentView(
                R.layout.activity_defensive_terminal
        );

        initializeViews();
        configureInsets();
        configureActions();

        appendOutput(
                "================================\n"
                        + "        S E N T R I X\n"
                        + "      DEFENSIVE TERMINAL\n"
                        + "================================\n\n"
                        + "Session initialized.\n"
                        + "Local Android security interface.\n"
                        + "Type 'help' to view commands.\n\n"
        );
    }

    private void initializeViews() {

        root = findViewById(R.id.terminalRoot);

        terminalScroll =
                findViewById(R.id.terminalScroll);

        terminalOutput =
                findViewById(R.id.terminalOutput);

        terminalStatus =
                findViewById(R.id.terminalStatus);

        terminalExecute =
                findViewById(R.id.terminalExecute);

        terminalInput =
                findViewById(R.id.terminalInput);
    }

    // SYSTEM BARS AND KEYBOARD

    private void configureInsets() {

        boolean lightMode =
                !SentrixApplication.isDarkMode(this);

        androidx.core.view.WindowCompat.getInsetsController(
                getWindow(), root
        ).setAppearanceLightStatusBars(lightMode);

        androidx.core.view.WindowCompat.getInsetsController(
                getWindow(), root
        ).setAppearanceLightNavigationBars(lightMode);

        int padding = Math.round(
                14 * getResources()
                        .getDisplayMetrics().density
        );

        ViewCompat.setOnApplyWindowInsetsListener(

                root,

                (view, windowInsets) -> {

                    Insets bars =
                            windowInsets.getInsets(
                                    WindowInsetsCompat.Type.systemBars()
                            );

                    Insets keyboard =
                            windowInsets.getInsets(
                                    WindowInsetsCompat.Type.ime()
                            );

                    view.setPadding(
                            padding + bars.left,
                            padding + bars.top,
                            padding + bars.right,
                            padding + Math.max(
                                    bars.bottom,
                                    keyboard.bottom
                            )
                    );

                    return windowInsets;
                }
        );

        ViewCompat.requestApplyInsets(root);
    }

    // COMMAND ACTIONS

    private void configureActions() {

        findViewById(R.id.terminalBackButton)
                .setOnClickListener(view -> finish());

        terminalExecute.setOnClickListener(
                view -> executeInput()
        );

        terminalInput.setOnEditorActionListener(

                (view, actionId, event) -> {

                    boolean enterPressed =
                            event != null

                                    && event.getKeyCode()
                                    == KeyEvent.KEYCODE_ENTER

                                    && event.getAction()
                                    == KeyEvent.ACTION_DOWN;

                    if (actionId == EditorInfo.IME_ACTION_GO
                            || enterPressed) {

                        executeInput();

                        return true;
                    }

                    return false;
                }
        );

        bindCommand(R.id.terminalHelp, "help");
        bindCommand(R.id.terminalSecurity, "security");
        bindCommand(R.id.terminalNetwork, "network");
        bindCommand(R.id.terminalHistory, "history");
        bindCommand(R.id.terminalClear, "clear");
    }

    private void bindCommand(
            int viewId,
            String command
    ) {

        findViewById(viewId).setOnClickListener(

                view -> executeCommand(command)
        );
    }

    private void executeInput() {

        if (busy) {
            return;
        }

        String command =
                terminalInput.getText().toString();

        terminalInput.getText().clear();

        executeCommand(command);
    }

    // MAIN COMMAND EXECUTION

    private void executeCommand(String rawCommand) {

        if (busy) {
            return;
        }

        String command = rawCommand.trim()
                .toLowerCase(Locale.ROOT)
                .replaceAll("\\s+", " ");

        if (command.isEmpty()) {
            return;
        }

        hideKeyboard();

        // Do not echo or store unsupported input.

        if (!DefensiveTerminalEngine.isSupported(command)) {

            appendOutput(
                    "\nCommand not supported.\n"
                            + "Type 'help' for available commands.\n\n"
            );

            return;
        }

        if (history.size() >= MAX_HISTORY) {

            history.remove(0);
        }

        history.add(command);

        if ("clear".equals(command)) {

            output.setLength(0);

            terminalOutput.setText("");

            return;
        }

        if ("exit".equals(command)) {

            finish();

            return;
        }

        appendOutput(
                "\nsentrix@android:~$ "
                        + command + "\n\n"
        );

        switch (command) {

            case "history":

                showHistory();

                break;

            case "sha256":

                launchFilePicker(hashPicker);

                break;

            case "logscan":

                launchFilePicker(logPicker);

                break;

            default:

                Context context = getApplicationContext();

                runTask(() ->
                        DefensiveTerminalEngine.execute(
                                context, command
                        )
                );

                break;
        }
    }

    // FILE SELECTION

    private void launchFilePicker(
            ActivityResultLauncher<String[]> picker
    ) {

        try {

            setBusy(true);

            terminalStatus.setText(
                    "SELECT A FILE"
            );

            picker.launch(new String[]{"*/*"});

        } catch (RuntimeException exception) {

            setBusy(false);

            appendOutput(
                    "Unable to open file picker.\n"
            );
        }
    }

    // COMMAND HISTORY

    private void showHistory() {

        StringBuilder result =
                new StringBuilder("SESSION HISTORY\n\n");

        for (int i = 0; i < history.size(); i++) {

            result.append(i + 1)
                    .append("  ")
                    .append(history.get(i))
                    .append("\n");
        }

        appendOutput(result.toString());
    }

    // BACKGROUND COMMAND PROCESSING

    private void runTask(Callable<String> operation) {

        setBusy(true);

        executor.execute(() -> {

            try {

                String result = operation.call();

                runOnUiThread(() -> {

                    if (isDestroyed() || isFinishing()) {
                        return;
                    }

                    if (result.length() > MAX_OUTPUT / 2) {

                        appendOutput(
                                result.substring(
                                        0, MAX_OUTPUT / 2
                                )
                                        + "\n[Result truncated to limit memory use]\n"
                        );

                    } else {

                        appendOutput(result + "\n");
                    }

                    setBusy(false);
                });

            } catch (Exception exception) {

                runOnUiThread(() -> {

                    if (isDestroyed() || isFinishing()) {
                        return;
                    }

                    appendOutput(
                            "Operation failed. Check file format, "
                                    + "size, permissions or device availability.\n"
                    );

                    setBusy(false);
                });
            }
        });
    }

    // OUTPUT MANAGEMENT

    private void appendOutput(String text) {

        output.append(text);

        if (output.length() > MAX_OUTPUT) {

            output.delete(
                    0,
                    output.length() - MAX_OUTPUT
            );
        }

        terminalOutput.setText(output.toString());

        terminalScroll.post(() ->

                terminalScroll.fullScroll(View.FOCUS_DOWN)
        );
    }

    private void setBusy(boolean value) {

        busy = value;

        terminalStatus.setText(
                busy ? "PROCESSING..." : "SESSION READY"
        );

        terminalInput.setEnabled(!busy);
        terminalExecute.setEnabled(!busy);

        terminalExecute.setAlpha(
                busy ? 0.5f : 1f
        );

        int[] buttons = {
                R.id.terminalHelp,
                R.id.terminalSecurity,
                R.id.terminalNetwork,
                R.id.terminalHistory,
                R.id.terminalClear
        };

        for (int id : buttons) {

            findViewById(id).setEnabled(!busy);
        }
    }

    private void hideKeyboard() {

        InputMethodManager manager =
                (InputMethodManager) getSystemService(
                        Context.INPUT_METHOD_SERVICE
                );

        if (manager != null) {

            manager.hideSoftInputFromWindow(
                    terminalInput.getWindowToken(),
                    0
            );
        }
    }

    @Override
    protected void onDestroy() {

        executor.shutdownNow();

        history.clear();

        output.setLength(0);

        super.onDestroy();
    }
}
