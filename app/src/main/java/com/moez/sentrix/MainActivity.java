package com.moez.sentrix;

import android.animation.ValueAnimator;
import android.content.Context;
import android.content.Intent;
import android.content.res.ColorStateList;
import android.os.Build;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.HapticFeedbackConstants;
import android.view.View;
import android.view.ViewGroup;
import android.view.animation.DecelerateInterpolator;
import android.view.animation.OvershootInterpolator;
import android.view.inputmethod.InputMethodManager;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import androidx.activity.OnBackPressedCallback;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.core.view.WindowInsetsControllerCompat;

import java.util.Locale;

public class MainActivity extends AppCompatActivity {

    // =====================================
    // NAVIGATION CONSTANTS
    // =====================================

    private static final int HOME = 0;
    private static final int TOOLS = 1;
    private static final int ACTIVITY = 2;
    private static final int MISSIONS = 3;
    private static final int PROFILE = 4;

    private int currentTab = HOME;

    // =====================================
    // MAIN COMPONENTS
    // =====================================

    private LinearLayout root;

    private ScrollView homeScroll;
    private ScrollView sectionScroll;

    private ImageView dashboardOrbit;
    private ImageView dashboardShield;

    private TextView sectionTitle;
    private TextView sectionSubtitle;

    private LinearLayout toolList;
    private LinearLayout sectionPanel;

    private EditText toolSearch;
    private TextView noResults;

    private ImageView sectionIcon;

    private TextView sectionPanelTitle;
    private TextView sectionPanelDescription;

    private TextView themeToggleButton;

    // =====================================
    // NAVIGATION COMPONENTS
    // =====================================

    private final View[] navButtons = new View[5];

    private final ImageView[] navIcons =
            new ImageView[5];

    private final TextView[] navTexts =
            new TextView[5];

    private final View[] navIndicators =
            new View[5];

    // Automatically initialized according
    // to the number of available tools.

    private TextView[] toolItems;

    // =====================================
    // ANIMATION COMPONENTS
    // =====================================

    private DashboardMotion dashboardMotion;

    private boolean activityStarted = false;

    private boolean animationsRunning = false;

    private OnBackPressedCallback backCallback;

    // =====================================
    // ACTIVITY CREATION
    // =====================================

    @Override
    protected void onCreate(Bundle savedInstanceState) {

        super.onCreate(savedInstanceState);

        WindowCompat.setDecorFitsSystemWindows(
                getWindow(), false
        );

        setContentView(R.layout.activity_main);

        initializeViews();

        configureSystemBars();

        createSectionScreen();

        initializeNavigation();

        initializeDashboardActions();

        initializeThemeSwitch();

        QuickActionMotion.attachTo(root);

        initializeSearch();

        SearchMotion.attach(toolSearch);

        configureBackNavigation();

        int initialTab = HOME;

        if (savedInstanceState != null) {

            initialTab = savedInstanceState.getInt(
                    "currentTab", HOME
            );

            toolSearch.setText(
                    savedInstanceState.getString(
                            "searchQuery", ""
                    )
            );
        }

        showTab(initialTab);
    }

    // =====================================
    // INITIALIZE VIEWS
    // =====================================

    private void initializeViews() {

        root = findViewById(R.id.main);

        homeScroll = findViewById(
                R.id.homeScroll
        );

        dashboardOrbit = findViewById(
                R.id.dashboardOrbit
        );

        dashboardShield = findViewById(
                R.id.dashboardShield
        );

        themeToggleButton = findViewById(
                R.id.themeToggleButton
        );

        dashboardMotion = new DashboardMotion(
                dashboardOrbit,
                dashboardShield
        );

        root.setFocusableInTouchMode(true);

        root.requestFocus();
    }

    // =====================================
    // DARK / WHITE MODE
    // =====================================

    private void initializeThemeSwitch() {

        updateThemeButton();

        themeToggleButton.setOnClickListener(view -> {

            performTouchFeedback(view);

            SentrixApplication.toggleTheme(
                    MainActivity.this
            );
        });
    }

    private void updateThemeButton() {

        boolean darkMode =
                SentrixApplication.isDarkMode(this);

        themeToggleButton.setText(
                darkMode ? "\u2600\uFE0E" : "\u263E\uFE0E"
        );

        themeToggleButton.setContentDescription(
                darkMode
                        ? "Switch to White Mode"
                        : "Switch to Dark Mode"
        );

        themeToggleButton.setTextColor(
                getColor(R.color.primary)
        );
    }

    // =====================================
    // SYSTEM BAR SPACING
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

        final int originalLeft =
                root.getPaddingLeft();

        final int originalTop =
                root.getPaddingTop();

        final int originalRight =
                root.getPaddingRight();

        final int originalBottom =
                root.getPaddingBottom();

        ViewCompat.setOnApplyWindowInsetsListener(

                root,

                (view, windowInsets) -> {

                    Insets insets = windowInsets.getInsets(

                            WindowInsetsCompat.Type.systemBars()

                                    | WindowInsetsCompat.Type.displayCutout()

                                    | WindowInsetsCompat.Type.ime()
                    );

                    view.setPadding(

                            originalLeft + insets.left,

                            originalTop + insets.top,

                            originalRight + insets.right,

                            originalBottom + insets.bottom
                    );

                    return windowInsets;
                }
        );

        ViewCompat.requestApplyInsets(root);
    }

    // =====================================
    // CHECK ANIMATION PREFERENCE
    // =====================================

    private boolean motionEnabled() {

        return Build.VERSION.SDK_INT < 26

                || ValueAnimator.areAnimatorsEnabled();
    }

    // =====================================
    // CREATE TAB CONTENT
    // =====================================

    private void createSectionScreen() {

        sectionScroll = (ScrollView)
                getLayoutInflater().inflate(

                        R.layout.layout_tab_content,

                        root,

                        false
                );

        sectionScroll.setLayoutParams(

                new LinearLayout.LayoutParams(

                        ViewGroup.LayoutParams.MATCH_PARENT,

                        0,

                        1f
                )
        );

        root.addView(sectionScroll, 1);

        sectionScroll.setVisibility(View.GONE);

        sectionTitle = sectionScroll.findViewById(
                R.id.sectionTitle
        );

        sectionSubtitle = sectionScroll.findViewById(
                R.id.sectionSubtitle
        );

        toolSearch = sectionScroll.findViewById(
                R.id.toolSearch
        );

        toolList = sectionScroll.findViewById(
                R.id.toolList
        );

        noResults = sectionScroll.findViewById(
                R.id.noResults
        );

        sectionPanel = sectionScroll.findViewById(
                R.id.sectionPanel
        );

        sectionIcon = sectionScroll.findViewById(
                R.id.sectionIcon
        );

        sectionPanelTitle = sectionScroll.findViewById(
                R.id.sectionPanelTitle
        );

        sectionPanelDescription =
                sectionScroll.findViewById(
                        R.id.sectionPanelDescription
                );

        // ALL AVAILABLE SECURITY TOOLS

        int[] toolIds = {

                R.id.toolDevice,

                R.id.toolMessage,

                R.id.toolLink,

                R.id.toolApk,

                R.id.toolEncryption,

                R.id.toolProtection,

                R.id.toolAdvancedSecurity,

                R.id.toolTerminal
        };

        // Automatic array size.

        toolItems = new TextView[toolIds.length];

        for (int i = 0; i < toolIds.length; i++) {

            toolItems[i] =
                    sectionScroll.findViewById(
                            toolIds[i]
                    );

            TextView item = toolItems[i];

            item.setFocusable(true);

            item.setClickable(true);

            item.setOnClickListener(view -> {

                performTouchFeedback(view);

                showToolInformation(
                        item.getText().toString()
                );
            });
        }
    }

    // =====================================
    // INITIALIZE BOTTOM NAVIGATION
    // =====================================

    private void initializeNavigation() {

        int[] buttonIds = {

                R.id.navHome,

                R.id.navTools,

                R.id.navActivity,

                R.id.navMissions,

                R.id.navProfile
        };

        int[] iconIds = {

                R.id.navHomeIcon,

                R.id.navToolsIcon,

                R.id.navActivityIcon,

                R.id.navMissionsIcon,

                R.id.navProfileIcon
        };

        int[] textIds = {

                R.id.navHomeText,

                R.id.navToolsText,

                R.id.navActivityText,

                R.id.navMissionsText,

                R.id.navProfileText
        };

        int[] indicatorIds = {

                R.id.navHomeIndicator,

                R.id.navToolsIndicator,

                R.id.navActivityIndicator,

                R.id.navMissionsIndicator,

                R.id.navProfileIndicator
        };

        for (int i = 0; i < 5; i++) {

            navButtons[i] =
                    findViewById(buttonIds[i]);

            navIcons[i] =
                    findViewById(iconIds[i]);

            navTexts[i] =
                    findViewById(textIds[i]);

            navIndicators[i] =
                    findViewById(indicatorIds[i]);

            final int selectedTab = i;

            navButtons[i].setOnClickListener(view -> {

                performTouchFeedback(view);

                if (selectedTab == TOOLS) {

                    toolSearch.setText("");
                }

                showTab(selectedTab);
            });
        }
    }

    // =====================================
    // NAVIGATION APPEARANCE
    // =====================================

    private void updateNavigationState() {

        int primaryColor =
                getColor(R.color.primary);

        int secondaryColor =
                getColor(R.color.text_secondary);

        for (int i = 0; i < 5; i++) {

            boolean selected =
                    i == currentTab;

            boolean wasSelected =
                    navButtons[i].isSelected();

            int color = selected

                    ? primaryColor

                    : secondaryColor;

            // Reset previous animations.

            navIcons[i].animate().cancel();

            navTexts[i].animate().cancel();

            navIndicators[i].animate().cancel();

            navIcons[i].setScaleX(1f);

            navIcons[i].setScaleY(1f);

            navIcons[i].setTranslationY(0f);

            navTexts[i].setAlpha(1f);

            navTexts[i].setTranslationY(0f);

            navIndicators[i].setScaleX(1f);

            navIndicators[i].setAlpha(1f);

            // Selected tab appearance.

            navButtons[i].setSelected(selected);

            navIcons[i].setImageTintList(

                    ColorStateList.valueOf(color)
            );

            navTexts[i].setTextColor(color);

            navIcons[i].setBackgroundResource(

                    selected

                            ? R.drawable.bg_nav_active

                            : 0
            );

            if (selected) {

                navIndicators[i].setVisibility(
                        View.VISIBLE
                );

                if (!wasSelected && motionEnabled()) {

                    animateNavigationIcon(i);

                    animateNavigationText(i);

                    animateNavigationIndicator(i);
                }

            } else {

                navIndicators[i].setVisibility(
                        View.INVISIBLE
                );
            }
        }
    }

    // =====================================
    // NAVIGATION ICON ANIMATION
    // =====================================

    private void animateNavigationIcon(int index) {

        ImageView icon = navIcons[index];

        icon.setScaleX(0.72f);

        icon.setScaleY(0.72f);

        icon.setTranslationY(dp(3));

        icon.animate()

                .scaleX(1f)

                .scaleY(1f)

                .translationY(0f)

                .setStartDelay(0)

                .setDuration(350)

                .setInterpolator(
                        new OvershootInterpolator(1.8f)
                )

                .start();
    }

    // =====================================
    // NAVIGATION TEXT ANIMATION
    // =====================================

    private void animateNavigationText(int index) {

        TextView text = navTexts[index];

        text.setAlpha(0.45f);

        text.setTranslationY(dp(4));

        text.animate()

                .alpha(1f)

                .translationY(0f)

                .setStartDelay(0)

                .setDuration(250)

                .setInterpolator(
                        new DecelerateInterpolator()
                )

                .start();
    }

    // =====================================
    // NAVIGATION INDICATOR ANIMATION
    // =====================================

    private void animateNavigationIndicator(int index) {

        View indicator = navIndicators[index];

        indicator.setScaleX(0f);

        indicator.setAlpha(0f);

        indicator.animate()

                .scaleX(1f)

                .alpha(1f)

                .setStartDelay(70)

                .setDuration(280)

                .setInterpolator(
                        new DecelerateInterpolator()
                )

                .start();
    }

    // =====================================
    // SWITCH BETWEEN SCREENS
    // =====================================

    private void showTab(int tab) {

        if (tab < HOME || tab > PROFILE) {

            tab = HOME;
        }

        hideKeyboard();

        int previousTab = currentTab;

        currentTab = tab;

        updateNavigationState();

        backCallback.setEnabled(tab != HOME);

        // HOME SCREEN

        if (tab == HOME) {

            sectionScroll.animate().cancel();

            sectionScroll.setVisibility(View.GONE);

            homeScroll.setVisibility(View.VISIBLE);

            ScreenMotion.play(
                    homeScroll,
                    previousTab,
                    tab
            );

            DashboardEntrance.play(homeScroll);

            startDashboardAnimations();

            updateThemeButton();

            return;
        }

        stopDashboardAnimations();

        homeScroll.animate().cancel();

        DashboardEntrance.clear(homeScroll);

        homeScroll.setVisibility(View.GONE);

        sectionScroll.setVisibility(View.VISIBLE);

        toolSearch.setVisibility(View.GONE);

        toolList.setVisibility(View.GONE);

        noResults.setVisibility(View.GONE);

        sectionPanel.setVisibility(View.VISIBLE);

        switch (tab) {

            // SECURITY TOOLS

            case TOOLS:

                sectionTitle.setText(
                        "Security Tools"
                );

                sectionSubtitle.setText(
                        "Explore your digital defense toolkit."
                );

                toolSearch.setVisibility(
                        View.VISIBLE
                );

                toolList.setVisibility(
                        View.VISIBLE
                );

                sectionPanel.setVisibility(
                        View.GONE
                );

                filterTools(
                        toolSearch.getText().toString()
                );

                break;

            // SECURITY ACTIVITY

            case ACTIVITY:

                configureSection(

                        "Security Activity",

                        "Review your scans and security events.",

                        R.drawable.ic_nav_activity,

                        "No activity recorded",

                        "Your scan history and security alerts "
                                + "will appear here when "
                                + "security history is connected."
                );

                break;

            // CYBER MISSIONS

            case MISSIONS:

                configureSection(

                        "Cyber Missions",

                        "Develop practical defensive security skills.",

                        R.drawable.ic_nav_missions,

                        "Mission Center",

                        "Interactive defensive challenges "
                                + "will be available here."
                );

                break;

            // PROFILE

            case PROFILE:

                configureSection(

                        "Your Profile",

                        "Manage your Sentrix experience.",

                        R.drawable.ic_nav_profile,

                        "Local access",

                        "Account management and preferences "
                                + "will be connected later."
                );

                break;
        }

        sectionScroll.scrollTo(0, 0);

        ScreenMotion.play(
                sectionScroll,
                previousTab,
                tab
        );
    }

    // =====================================
    // CONFIGURE SECONDARY SECTIONS
    // =====================================

    private void configureSection(

            String title,

            String subtitle,

            int icon,

            String panelTitle,

            String description
    ) {

        sectionTitle.setText(title);

        sectionSubtitle.setText(subtitle);

        sectionIcon.setImageResource(icon);

        sectionPanelTitle.setText(panelTitle);

        sectionPanelDescription.setText(description);
    }

    // =====================================
    // DASHBOARD ACTIONS
    // =====================================

    private void initializeDashboardActions() {

        // SEARCH BUTTON

        findViewById(R.id.searchButton)

                .setOnClickListener(view -> {

                    performTouchFeedback(view);

                    openTools("");

                    toolSearch.requestFocus();

                    toolSearch.post(() -> {

                        if (currentTab == TOOLS
                                && toolSearch.hasFocus()) {

                            InputMethodManager keyboard =
                                    (InputMethodManager)
                                            getSystemService(
                                                    Context.INPUT_METHOD_SERVICE
                                            );

                            if (keyboard != null) {

                                keyboard.showSoftInput(

                                        toolSearch,

                                        InputMethodManager.SHOW_IMPLICIT
                                );
                            }
                        }
                    });
                });

        // DEVICE SCANNER

        findViewById(R.id.startScanButton)

                .setOnClickListener(view -> {

                    performTouchFeedback(view);

                    openActivity(
                            DeviceScanActivity.class
                    );
                });

        // MESSAGE SCANNER

        findViewById(R.id.messageScanButton)

                .setOnClickListener(view -> {

                    performTouchFeedback(view);

                    openActivity(
                            MessageScanActivity.class
                    );
                });

        // LINK SCANNER

        findViewById(R.id.linkScanButton)

                .setOnClickListener(view -> {

                    performTouchFeedback(view);

                    openActivity(
                            LinkScanActivity.class
                    );
                });

        // APK SCANNER

        findViewById(R.id.apkScanButton)

                .setOnClickListener(view -> {

                    performTouchFeedback(view);

                    openActivity(
                            ApkScanActivity.class
                    );
                });

        // SECURE VAULT

        findViewById(R.id.encryptButton)

                .setOnClickListener(view -> {

                    performTouchFeedback(view);

                    openActivity(
                            VaultActivity.class
                    );
                });

        // LIVE SHIELD

        findViewById(R.id.liveProtectionButton)

                .setOnClickListener(view -> {

                    performTouchFeedback(view);

                    openActivity(
                            LiveShieldActivity.class
                    );
                });

        // NOTIFICATIONS

        findViewById(R.id.notificationButton)

                .setOnClickListener(view -> {

                    performTouchFeedback(view);

                    showTab(ACTIVITY);
                });
    }

    // =====================================
    // OPEN ACTIVITY HELPER
    // =====================================

    private void openActivity(
            Class<? extends android.app.Activity> activityClass
    ) {

        Intent intent = new Intent(

                MainActivity.this,

                activityClass
        );

        startActivity(intent);
    }

    // =====================================
    // OPEN SECURITY TOOLS
    // =====================================

    private void openTools(String query) {

        showTab(TOOLS);

        toolSearch.setText(query);

        toolSearch.setSelection(query.length());

        filterTools(query);
    }

    // =====================================
    // SEARCH FUNCTIONALITY
    // =====================================

    private void initializeSearch() {

        toolSearch.addTextChangedListener(

                new TextWatcher() {

                    @Override
                    public void beforeTextChanged(

                            CharSequence s,

                            int start,

                            int count,

                            int after

                    ) {
                    }

                    @Override
                    public void onTextChanged(

                            CharSequence s,

                            int start,

                            int before,

                            int count

                    ) {

                        filterTools(s.toString());
                    }

                    @Override
                    public void afterTextChanged(

                            Editable s

                    ) {
                    }
                }
        );
    }

    // =====================================
    // SEARCH FILTER
    // =====================================

    private void filterTools(String query) {

        String searchText = query

                .trim()

                .toLowerCase(Locale.ROOT);

        int matches = 0;

        for (TextView tool : toolItems) {

            String name = tool.getText()

                    .toString()

                    .toLowerCase(Locale.ROOT);

            boolean visible =
                    name.contains(searchText);

            SearchMotion.setResultVisible(

                    tool,

                    visible
            );

            if (visible) {

                matches++;
            }
        }

        // DEVICE AND APP SECURITY CATEGORY

        View categoryDevice =
                sectionScroll.findViewById(
                        R.id.categoryDevice
                );

        boolean deviceVisible =

                toolMatches(R.id.toolDevice, searchText)

                        || toolMatches(R.id.toolApk, searchText);

        categoryDevice.setVisibility(

                deviceVisible

                        ? View.VISIBLE

                        : View.GONE
        );

        // SCAM AND PHISHING CATEGORY

        View categoryThreat =
                sectionScroll.findViewById(
                        R.id.categoryThreat
                );

        boolean threatVisible =

                toolMatches(R.id.toolMessage, searchText)

                        || toolMatches(R.id.toolLink, searchText);

        categoryThreat.setVisibility(

                threatVisible

                        ? View.VISIBLE

                        : View.GONE
        );

        // PRIVACY AND PROTECTION CATEGORY

        View categoryPrivacy =
                sectionScroll.findViewById(
                        R.id.categoryPrivacy
                );

        boolean privacyVisible =

                toolMatches(R.id.toolEncryption, searchText)

                        || toolMatches(R.id.toolProtection, searchText)

                        || toolMatches(R.id.toolAdvancedSecurity, searchText)

                        || toolMatches(R.id.toolTerminal, searchText);

        categoryPrivacy.setVisibility(

                privacyVisible

                        ? View.VISIBLE

                        : View.GONE
        );

        // EMPTY SEARCH RESULTS

        SearchMotion.setResultVisible(

                noResults,

                currentTab == TOOLS && matches == 0
        );
    }

    private boolean toolMatches(
            int id,
            String query
    ) {

        TextView tool =
                sectionScroll.findViewById(id);

        return tool != null

                && tool.getText()

                .toString()

                .toLowerCase(Locale.ROOT)

                .contains(query);
    }

    // =====================================
    // SECURITY TOOL NAVIGATION
    // =====================================

    private void showToolInformation(String toolName) {

        switch (toolName) {

            case "Device Security Scan":

                openActivity(
                        DeviceScanActivity.class
                );

                break;

            case "Message and Scam Scanner":

                openActivity(
                        MessageScanActivity.class
                );

                break;

            case "Link and Phishing Scanner":

                openActivity(
                        LinkScanActivity.class
                );

                break;

            case "APK Security Analysis":

                openActivity(
                        ApkScanActivity.class
                );

                break;

            case "File Encryption and Vault":

                openActivity(
                        VaultActivity.class
                );

                break;

            case "Live Shield Protection":

                openActivity(
                        LiveShieldActivity.class
                );

                break;

            case "Network Shield and Advanced Security Tools":

                openActivity(
                        AdvancedSecurityActivity.class
                );

                break;

            // DEFENSIVE TERMINAL

            case "Defensive Terminal":

                openActivity(
                        DefensiveTerminalActivity.class
                );

                break;

            default:

                new AlertDialog.Builder(this)

                        .setTitle(toolName)

                        .setMessage(
                                "This security module is currently under development."
                        )

                        .setPositiveButton(
                                "OK",
                                null
                        )

                        .show();

                break;
        }
    }

    // =====================================
    // DASHBOARD ANIMATIONS
    // =====================================

    private void startDashboardAnimations() {

        if (!activityStarted

                || currentTab != HOME

                || animationsRunning

                || !motionEnabled()) {

            return;
        }

        dashboardMotion.start();

        animationsRunning = true;
    }

    private void stopDashboardAnimations() {

        if (dashboardMotion != null) {

            dashboardMotion.stop();
        }

        animationsRunning = false;
    }

    // =====================================
    // HAPTIC FEEDBACK
    // =====================================

    private void performTouchFeedback(View view) {

        view.performHapticFeedback(

                HapticFeedbackConstants.VIRTUAL_KEY
        );
    }

    // =====================================
    // BACK NAVIGATION
    // =====================================

    private void configureBackNavigation() {

        backCallback = new OnBackPressedCallback(false) {

            @Override
            public void handleOnBackPressed() {

                showTab(HOME);
            }
        };

        getOnBackPressedDispatcher()

                .addCallback(this, backCallback);
    }

    // =====================================
    // HIDE KEYBOARD
    // =====================================

    private void hideKeyboard() {

        View focusedView = getCurrentFocus();

        if (focusedView != null) {

            InputMethodManager keyboard =

                    (InputMethodManager)
                            getSystemService(
                                    Context.INPUT_METHOD_SERVICE
                            );

            if (keyboard != null) {

                keyboard.hideSoftInputFromWindow(

                        focusedView.getWindowToken(),

                        0
                );
            }

            focusedView.clearFocus();
        }

        root.requestFocus();
    }

    // =====================================
    // CONVERT DP TO PIXELS
    // =====================================

    private float dp(float value) {

        return value * getResources()

                .getDisplayMetrics().density;
    }

    // =====================================
    // ACTIVITY LIFECYCLE
    // =====================================

    @Override
    protected void onStart() {

        super.onStart();

        activityStarted = true;

        updateThemeButton();

        startDashboardAnimations();
    }

    @Override
    protected void onStop() {

        activityStarted = false;

        stopDashboardAnimations();

        super.onStop();
    }

    @Override
    protected void onSaveInstanceState(
            Bundle outState
    ) {

        outState.putInt(

                "currentTab",

                currentTab
        );

        outState.putString(

                "searchQuery",

                toolSearch.getText().toString()
        );

        super.onSaveInstanceState(outState);
    }
}
