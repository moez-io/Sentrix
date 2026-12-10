package com.moez.sentrix;

import android.animation.ValueAnimator;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.os.Build;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.HapticFeedbackConstants;
import android.view.View;
import android.view.animation.DecelerateInterpolator;
import android.view.inputmethod.InputMethodManager;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;

public class MessageScanActivity extends AppCompatActivity {

    // =====================================
    // SCREEN COMPONENTS
    // =====================================

    private ScrollView root;

    private EditText messageInput;

    private TextView characterCount;

    private TextView riskScore;
    private TextView riskLevel;

    private TextView resultTitle;
    private TextView resultDescription;

    private TextView recommendationText;

    private LinearLayout resultCard;
    private LinearLayout indicatorsSection;
    private LinearLayout indicatorsList;
    private LinearLayout recommendationCard;

    private RiskMeterView riskMeter;

    private ValueAnimator scoreAnimator;

    private MessageRiskAnalyzer.Result currentResult;

    private static final int MAX_LENGTH = 10000;

    // =====================================
    // ACTIVITY CREATION
    // =====================================

    @Override
    protected void onCreate(Bundle savedInstanceState) {

        super.onCreate(savedInstanceState);

        WindowCompat.setDecorFitsSystemWindows(
                getWindow(), false
        );

        setContentView(R.layout.activity_message_scan);

        initializeViews();

        configureSystemBars();

        initializeButtons();

        initializeTextWatcher();

        resetResults();
    }

    // =====================================
    // INITIALIZE VIEWS
    // =====================================

    private void initializeViews() {

        root = findViewById(
                R.id.messageScanRoot
        );

        messageInput = findViewById(
                R.id.messageInput
        );

        characterCount = findViewById(
                R.id.messageCharacterCount
        );

        riskMeter = findViewById(
                R.id.messageRiskProgress
        );

        riskScore = findViewById(
                R.id.messageRiskScore
        );

        riskLevel = findViewById(
                R.id.messageRiskLevel
        );

        resultTitle = findViewById(
                R.id.messageResultTitle
        );

        resultDescription = findViewById(
                R.id.messageResultDescription
        );

        resultCard = findViewById(
                R.id.messageResultCard
        );

        indicatorsSection = findViewById(
                R.id.messageIndicatorsSection
        );

        indicatorsList = findViewById(
                R.id.messageIndicatorsList
        );

        recommendationCard = findViewById(
                R.id.messageRecommendationCard
        );

        recommendationText = findViewById(
                R.id.messageRecommendationText
        );
    }

    // =====================================
    // RESPONSIVE SYSTEM BAR SPACING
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

                    Insets insets = windowInsets.getInsets(

                            WindowInsetsCompat.Type.systemBars()

                                    | WindowInsetsCompat.Type.displayCutout()

                                    | WindowInsetsCompat.Type.ime()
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

    private void initializeButtons() {

        // Back button

        findViewById(R.id.messageBackButton)

                .setOnClickListener(view -> {

                    touchFeedback(view);

                    finish();
                });

        // Paste message

        findViewById(R.id.messagePasteButton)

                .setOnClickListener(view -> {

                    touchFeedback(view);

                    pasteMessage();
                });

        // Clear message

        findViewById(R.id.messageClearButton)

                .setOnClickListener(view -> {

                    touchFeedback(view);

                    clearMessage();
                });

        // Analyze message

        findViewById(R.id.analyzeMessageButton)

                .setOnClickListener(view -> {

                    touchFeedback(view);

                    analyzeMessage();
                });

        // Connect existing touch animations

        QuickActionMotion.attach(
                findViewById(R.id.messagePasteButton)
        );

        QuickActionMotion.attach(
                findViewById(R.id.messageClearButton)
        );

        QuickActionMotion.attach(
                findViewById(R.id.analyzeMessageButton)
        );
    }

    // =====================================
    // LIVE CHARACTER COUNTER
    // =====================================

    private void initializeTextWatcher() {

        messageInput.addTextChangedListener(

                new TextWatcher() {

                    @Override
                    public void beforeTextChanged(

                            CharSequence s,

                            int start,

                            int count,

                            int after

                    ) {}

                    @Override
                    public void onTextChanged(

                            CharSequence s,

                            int start,

                            int before,

                            int count

                    ) {

                        characterCount.setText(

                                s.length()
                                        + " / "
                                        + MAX_LENGTH
                        );

                        // Remove previous results when
                        // message content changes.

                        if (currentResult != null) {

                            resetResults();
                        }
                    }

                    @Override
                    public void afterTextChanged(
                            Editable s
                    ) {}
                }
        );
    }

    // =====================================
    // CLIPBOARD PASTE FUNCTION
    // =====================================

    private void pasteMessage() {

        ClipboardManager clipboard =
                (ClipboardManager) getSystemService(
                        Context.CLIPBOARD_SERVICE
                );

        if (clipboard == null
                || !clipboard.hasPrimaryClip()) {

            showToast("Clipboard is empty.");

            return;
        }

        ClipData clip = clipboard.getPrimaryClip();

        if (clip == null
                || clip.getItemCount() == 0) {

            showToast("No message found in clipboard.");

            return;
        }

        CharSequence copiedText =
                clip.getItemAt(0).getText();

        if (copiedText == null
                || copiedText.toString().trim().isEmpty()) {

            showToast("Copy a text message first.");

            return;
        }

        messageInput.setText(
                copiedText.toString()
        );

        messageInput.setSelection(
                messageInput.length()
        );

        if (copiedText.length() > MAX_LENGTH) {

            showToast(
                    "Message limited to 10000 characters."
            );

        } else {

            showToast("Message pasted.");
        }
    }

    // =====================================
    // CLEAR MESSAGE
    // =====================================

    private void clearMessage() {

        messageInput.setText("");

        resetResults();

        characterCount.setText("0 / 10000");

        hideKeyboard();

        root.smoothScrollTo(0, 0);
    }

    // =====================================
    // ACTUAL MESSAGE ANALYSIS
    // =====================================

    private void analyzeMessage() {

        String message = messageInput.getText()

                .toString()

                .trim();

        // Input validation

        if (message.isEmpty()) {

            messageInput.setError(
                    "Enter a message first."
            );

            messageInput.requestFocus();

            return;
        }

        messageInput.setError(null);

        hideKeyboard();

        // Connect actual detection engine

        currentResult =
                MessageRiskAnalyzer.analyze(message);

        displayResults(currentResult);
    }

    // =====================================
    // DISPLAY ANALYSIS RESULTS
    // =====================================

    private void displayResults(
            MessageRiskAnalyzer.Result result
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
                    "Multiple suspicious patterns detected."
            );

        } else if (result.score >= 30) {

            resultTitle.setText(
                    "Suspicious message"
            );

            resultDescription.setText(
                    "Verify the sender before responding."
            );

        } else {

            resultTitle.setText(
                    "Few risk indicators"
            );

            resultDescription.setText(
                    "A low score does not guarantee safety."
            );
        }

        // Animate semicircular risk meter

        riskMeter.setScore(result.score, true);

        // Animate numerical score

        animateScore(result.score);

        // Display detected indicators

        showIndicators(result);

        // Display recommendation

        recommendationText.setText(
                result.recommendation
        );

        recommendationCard.setVisibility(
                View.VISIBLE
        );

        animateAppearance(recommendationCard, 120);

        // Bring result card into view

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
    // ANIMATED NUMERICAL SCORE
    // =====================================

    private void animateScore(int targetScore) {

        stopScoreAnimation();

        if (!motionEnabled()) {

            riskScore.setText(
                    String.valueOf(targetScore)
            );

            return;
        }

        int startScore = 0;

        try {

            startScore = Integer.parseInt(
                    riskScore.getText().toString()
            );

        } catch (NumberFormatException ignored) {
        }

        scoreAnimator = ValueAnimator.ofInt(

                startScore,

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
    // CREATE DETECTED INDICATOR CARDS
    // =====================================

    private void showIndicators(
            MessageRiskAnalyzer.Result result
    ) {

        indicatorsList.removeAllViews();

        indicatorsSection.setVisibility(
                View.VISIBLE
        );

        int index = 0;

        for (String indicator : result.indicators) {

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

            item.setLayoutParams(params);

            indicatorsList.addView(item);

            animateAppearance(

                    item,

                    Math.min(index * 70L, 420L)
            );

            index++;
        }
    }

    // =====================================
    // RESULT APPEARANCE ANIMATION
    // =====================================

    private void animateAppearance(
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

        view.setTranslationY(dp(12));

        view.animate()

                .alpha(1f)

                .translationY(0f)

                .setStartDelay(delay)

                .setDuration(320)

                .setInterpolator(
                        new DecelerateInterpolator()
                )

                .start();
    }

    // =====================================
    // RESET ANALYSIS RESULTS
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

        resultTitle.setText("Ready to analyze");

        resultTitle.setTextColor(
                getColor(R.color.text_primary)
        );

        resultDescription.setText(
                "Enter a message to begin."
        );

        resetAnimation(recommendationCard);

        indicatorsList.removeAllViews();

        indicatorsSection.setVisibility(View.GONE);

        recommendationCard.setVisibility(View.GONE);

        recommendationText.setText("");
    }

    // =====================================
    // RISK CLASSIFICATION COLORS
    // =====================================

    private int getRiskColor(int score) {

        if (score >= 60) {

            return getColor(R.color.danger);

        } else if (score >= 30) {

            return getColor(R.color.warning);

        } else {

            return getColor(R.color.success);
        }
    }

    // =====================================
    // SYSTEM ANIMATION SETTINGS
    // =====================================

    private boolean motionEnabled() {

        return Build.VERSION.SDK_INT < 26

                || ValueAnimator.areAnimatorsEnabled();
    }

    // =====================================
    // TOUCH FEEDBACK
    // =====================================

    private void touchFeedback(View view) {

        view.performHapticFeedback(

                HapticFeedbackConstants.VIRTUAL_KEY
        );
    }

    // =====================================
    // HIDE KEYBOARD
    // =====================================

    private void hideKeyboard() {

        InputMethodManager keyboard =
                (InputMethodManager) getSystemService(
                        Context.INPUT_METHOD_SERVICE
                );

        if (keyboard != null) {

            keyboard.hideSoftInputFromWindow(

                    messageInput.getWindowToken(),

                    0
            );
        }

        messageInput.clearFocus();
    }

    // =====================================
    // HELPER METHODS
    // =====================================

    private void showToast(String message) {

        Toast.makeText(

                this,

                message,

                Toast.LENGTH_SHORT

        ).show();
    }

    private int dp(float value) {

        return Math.round(

                value * getResources()
                        .getDisplayMetrics().density
        );
    }

    private void resetAnimation(View view) {

        view.animate().cancel();

        view.setAlpha(1f);

        view.setTranslationY(0f);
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

        resetAnimation(recommendationCard);

        for (int i = 0;
             i < indicatorsList.getChildCount();
             i++) {

            resetAnimation(
                    indicatorsList.getChildAt(i)
            );
        }

        super.onStop();
    }
}
