package com.moez.sentrix;

import android.animation.ValueAnimator;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.os.Build;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.View;
import android.view.HapticFeedbackConstants;
import android.view.animation.DecelerateInterpolator;
import android.view.inputmethod.InputMethodManager;
import android.view.inputmethod.EditorInfo;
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

public class LinkScanActivity extends AppCompatActivity {

    // =====================================
    // SCREEN COMPONENTS
    // =====================================

    private ScrollView root;

    private EditText linkInput;

    private TextView characterCount;
    private TextView riskScore;
    private TextView riskLevel;
    private TextView resultTitle;
    private TextView resultDescription;

    private TextView protocolValue;
    private TextView domainValue;
    private TextView recommendationText;

    private LinearLayout resultCard;
    private LinearLayout indicatorsSection;
    private LinearLayout indicatorsList;
    private LinearLayout recommendationCard;

    private RiskMeterView riskMeter;

    private ValueAnimator scoreAnimator;

    private LinkRiskAnalyzer.Result currentResult;

    private static final int MAX_LENGTH = 4096;

    // =====================================
    // ACTIVITY CREATION
    // =====================================

    @Override
    protected void onCreate(Bundle savedInstanceState) {

        super.onCreate(savedInstanceState);

        WindowCompat.setDecorFitsSystemWindows(
                getWindow(), false
        );

        setContentView(R.layout.activity_link_scan);

        initializeViews();

        configureSystemBars();

        initializeButtons();

        initializeTextWatcher();

        resetResults();
    }

    // =====================================
    // INITIALIZE COMPONENTS
    // =====================================

    private void initializeViews() {

        root = findViewById(R.id.linkScanRoot);

        linkInput = findViewById(R.id.linkInput);

        characterCount = findViewById(
                R.id.linkCharacterCount
        );

        riskMeter = findViewById(
                R.id.linkRiskProgress
        );

        riskScore = findViewById(
                R.id.linkRiskScore
        );

        riskLevel = findViewById(
                R.id.linkRiskLevel
        );

        resultTitle = findViewById(
                R.id.linkResultTitle
        );

        resultDescription = findViewById(
                R.id.linkResultDescription
        );

        protocolValue = findViewById(
                R.id.linkProtocolValue
        );

        domainValue = findViewById(
                R.id.linkDomainValue
        );

        resultCard = findViewById(
                R.id.linkResultCard
        );

        indicatorsSection = findViewById(
                R.id.linkIndicatorsSection
        );

        indicatorsList = findViewById(
                R.id.linkIndicatorsList
        );

        recommendationCard = findViewById(
                R.id.linkRecommendationCard
        );

        recommendationText = findViewById(
                R.id.linkRecommendationText
        );

        root.getChildAt(0).requestFocus();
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
    // BUTTON FUNCTIONALITY
    // =====================================

    private void initializeButtons() {

        findViewById(R.id.linkBackButton)

                .setOnClickListener(view -> {

                    touchFeedback(view);

                    finish();
                });

        findViewById(R.id.linkPasteButton)

                .setOnClickListener(view -> {

                    touchFeedback(view);

                    pasteLink();
                });

        findViewById(R.id.linkClearButton)

                .setOnClickListener(view -> {

                    touchFeedback(view);

                    clearLink();
                });

        findViewById(R.id.analyzeLinkButton)

                .setOnClickListener(view -> {

                    touchFeedback(view);

                    analyzeLink();
                });

        // Keyboard Done button

        linkInput.setOnEditorActionListener(
                (view, actionId, event) -> {

                    if (actionId == EditorInfo.IME_ACTION_DONE) {

                        analyzeLink();

                        return true;
                    }

                    return false;
                }
        );

        // Existing touch animations

        QuickActionMotion.attach(
                findViewById(R.id.linkPasteButton)
        );

        QuickActionMotion.attach(
                findViewById(R.id.linkClearButton)
        );

        QuickActionMotion.attach(
                findViewById(R.id.analyzeLinkButton)
        );

        SearchMotion.attach(linkInput);
    }

    // =====================================
    // LIVE CHARACTER COUNTER
    // =====================================

    private void initializeTextWatcher() {

        linkInput.addTextChangedListener(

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

                        linkInput.setError(null);

                        // Remove outdated results.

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
    // CLIPBOARD PASTE
    // =====================================

    private void pasteLink() {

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

            showToast("No URL found.");

            return;
        }

        CharSequence copiedText =
                clip.getItemAt(0).getText();

        if (copiedText == null
                || copiedText.toString().trim().isEmpty()) {

            showToast("Copy a website URL first.");

            return;
        }

        String url = copiedText.toString().trim();

        // Do not analyze a truncated URL.

        if (url.length() > MAX_LENGTH) {

            showToast(
                    "URL exceeds the 4096 character limit."
            );

            return;
        }

        linkInput.setText(url);

        linkInput.setSelection(
                linkInput.length()
        );

        showToast("Link pasted.");
    }

    // =====================================
    // CLEAR URL
    // =====================================

    private void clearLink() {

        linkInput.setText("");

        linkInput.setError(null);

        resetResults();

        characterCount.setText("0 / 4096");

        hideKeyboard();

        root.smoothScrollTo(0, 0);
    }

    // =====================================
    // ACTUAL URL ANALYSIS
    // =====================================

    private void analyzeLink() {

        String url = linkInput.getText()

                .toString()

                .trim();

        if (url.isEmpty()) {

            linkInput.setError(
                    "Enter a URL first."
            );

            linkInput.requestFocus();

            return;
        }

        linkInput.setError(null);

        hideKeyboard();

        resetResults();

        // Connect existing detection engine.

        currentResult =
                LinkRiskAnalyzer.analyze(url);

        if (!currentResult.valid) {

            displayInvalidResult(currentResult);

            return;
        }

        displayResults(currentResult);
    }

    // =====================================
    // INVALID URL HANDLING
    // =====================================

    private void displayInvalidResult(
            LinkRiskAnalyzer.Result result
    ) {

        riskMeter.reset();

        riskScore.setText("--");

        riskLevel.setText("NOT ANALYZED");

        riskLevel.setTextColor(
                getColor(R.color.warning)
        );

        resultTitle.setText(
                "Invalid website URL"
        );

        resultTitle.setTextColor(
                getColor(R.color.warning)
        );

        resultDescription.setText(
                result.recommendation
        );

        protocolValue.setText("Unknown");

        domainValue.setText("Unknown");

        linkInput.setError(
                result.recommendation
        );
    }

    // =====================================
    // DISPLAY VALID ANALYSIS RESULTS
    // =====================================

    private void displayResults(
            LinkRiskAnalyzer.Result result
    ) {

        int color = getRiskColor(result.score);

        riskLevel.setText(result.riskLevel);

        riskLevel.setTextColor(color);

        riskScore.setTextColor(color);

        resultTitle.setTextColor(color);

        // Risk classification

        if (result.score >= 60) {

            resultTitle.setText(
                    "High risk indicators"
            );

            resultDescription.setText(
                    "Multiple suspicious URL patterns detected."
            );

        } else if (result.score >= 30) {

            resultTitle.setText(
                    "Suspicious link"
            );

            resultDescription.setText(
                    "Verify the destination before visiting."
            );

        } else {

            resultTitle.setText(
                    "Few risk indicators"
            );

            resultDescription.setText(
                    "A low score does not guarantee website safety."
            );
        }

        // Connection protocol

        protocolValue.setText(
                result.protocol
        );

        if ("HTTP".equals(result.protocol)) {

            protocolValue.setTextColor(
                    getColor(R.color.danger)
            );

        } else if ("HTTPS".equals(result.protocol)) {

            protocolValue.setTextColor(
                    getColor(R.color.primary)
            );

        } else {

            protocolValue.setTextColor(
                    getColor(R.color.warning)
            );
        }

        // Actual destination domain

        domainValue.setText(
                result.domain
        );

        domainValue.setTextColor(
                getColor(R.color.text_primary)
        );

        // Animated risk meter

        riskMeter.setScore(
                result.score,
                true
        );

        animateScore(result.score);

        // Security indicators

        showIndicators(result);

        // Security recommendation

        recommendationText.setText(
                result.recommendation
        );

        recommendationCard.setVisibility(
                View.VISIBLE
        );

        animateAppearance(
                recommendationCard,
                120
        );

        // Bring result into view.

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
    // NUMERICAL SCORE ANIMATION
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
    // DETECTED INDICATOR CARDS
    // =====================================

    private void showIndicators(
            LinkRiskAnalyzer.Result result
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

            item.setLineSpacing(
                    dp(3), 1f
            );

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
    // SEQUENTIAL RESULT POP-UP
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
    // RESET RESULTS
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
                "No link analyzed yet."
        );

        protocolValue.setText("Pending");

        protocolValue.setTextColor(
                getColor(R.color.text_secondary)
        );

        domainValue.setText("Pending");

        domainValue.setTextColor(
                getColor(R.color.text_secondary)
        );

        indicatorsList.removeAllViews();

        indicatorsSection.setVisibility(View.GONE);

        resetAnimation(recommendationCard);

        recommendationCard.setVisibility(View.GONE);

        recommendationText.setText("");
    }

    // =====================================
    // RISK COLORS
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
    // SYSTEM ANIMATION PREFERENCE
    // =====================================

    private boolean motionEnabled() {

        return Build.VERSION.SDK_INT < 26

                || ValueAnimator.areAnimatorsEnabled();
    }

    // =====================================
    // HAPTIC TOUCH FEEDBACK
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

                    linkInput.getWindowToken(),

                    0
            );
        }

        linkInput.clearFocus();

        root.getChildAt(0).requestFocus();
    }

    // =====================================
    // HELPER METHODS
    // =====================================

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

        if (currentResult != null
                && currentResult.valid) {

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
