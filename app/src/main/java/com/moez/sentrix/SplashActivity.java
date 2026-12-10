package com.moez.sentrix;

import android.animation.ObjectAnimator;
import android.animation.PropertyValuesHolder;
import android.animation.ValueAnimator;
import android.content.Intent;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.SpannableString;
import android.text.Spanned;
import android.text.style.ReplacementSpan;
import android.view.View;
import android.view.animation.AccelerateDecelerateInterpolator;
import android.view.animation.DecelerateInterpolator;
import android.view.animation.LinearInterpolator;
import android.view.animation.OvershootInterpolator;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;

public class SplashActivity extends AppCompatActivity {

    // =====================================
    // SPLASH COMPONENTS
    // =====================================

    private View splashRoot;

    private ImageView radarImage;
    private ImageView sentrixLogo;

    private TextView appTitle;

    private View loadingText;
    private View loadingProgress;

    // =====================================
    // ANIMATORS
    // =====================================

    private ObjectAnimator radarRotation;
    private ObjectAnimator radarPulse;

    private ValueAnimator titleAnimator;

    private final Handler handler =
            new Handler(Looper.getMainLooper());

    private boolean openingDashboard = false;

    private static final String APP_NAME = "SENTRIX";

    // =====================================
    // ACTIVITY CREATION
    // =====================================

    @Override
    protected void onCreate(Bundle savedInstanceState) {

        super.onCreate(savedInstanceState);

        WindowCompat.setDecorFitsSystemWindows(
                getWindow(), false
        );

        setContentView(R.layout.activity_splash);

        initializeViews();

        configureSystemBars();
    }

    // =====================================
    // INITIALIZE VIEWS
    // =====================================

    private void initializeViews() {

        splashRoot = findViewById(
                R.id.splashRoot
        );

        radarImage = findViewById(
                R.id.radarImage
        );

        sentrixLogo = findViewById(
                R.id.sentrixLogo
        );

        appTitle = findViewById(
                R.id.appTitle
        );

        loadingText = findOptionalView(
                "loadingText"
        );

        loadingProgress = findOptionalView(
                "loadingProgress"
        );
    }

    private View findOptionalView(String name) {

        int id = getResources().getIdentifier(
                name,
                "id",
                getPackageName()
        );

        return id == 0
                ? null
                : findViewById(id);
    }

    // =====================================
    // SYSTEM BAR CONFIGURATION
    // =====================================

    private void configureSystemBars() {

        boolean lightMode =
                !SentrixApplication.isDarkMode(this);

        WindowCompat.getInsetsController(
                getWindow(), splashRoot
        ).setAppearanceLightStatusBars(lightMode);

        WindowCompat.getInsetsController(
                getWindow(), splashRoot
        ).setAppearanceLightNavigationBars(lightMode);

        int left = splashRoot.getPaddingLeft();
        int top = splashRoot.getPaddingTop();
        int right = splashRoot.getPaddingRight();
        int bottom = splashRoot.getPaddingBottom();

        ViewCompat.setOnApplyWindowInsetsListener(

                splashRoot,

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

        ViewCompat.requestApplyInsets(splashRoot);
    }

    // =====================================
    // SYSTEM ANIMATION PREFERENCE
    // =====================================

    private boolean motionEnabled() {

        return Build.VERSION.SDK_INT < 26

                || ValueAnimator.areAnimatorsEnabled();
    }

    // =====================================
    // START SPLASH ANIMATION
    // =====================================

    private void startSplashAnimations() {

        stopAnimations();

        splashRoot.setAlpha(1f);

        radarImage.setAlpha(1f);
        radarImage.setRotation(0f);
        radarImage.setScaleX(1f);
        radarImage.setScaleY(1f);

        sentrixLogo.setAlpha(1f);
        sentrixLogo.setScaleX(1f);
        sentrixLogo.setScaleY(1f);

        appTitle.setAlpha(1f);
        appTitle.setTranslationY(0f);
        appTitle.setScaleX(1f);
        appTitle.setScaleY(1f);
        appTitle.setText(APP_NAME);

        if (loadingProgress != null) {

            loadingProgress.setAlpha(1f);
        }

        if (loadingText != null) {

            loadingText.setAlpha(1f);
        }

        // Respect disabled system animations.

        if (!motionEnabled()) {

            handler.postDelayed(
                    this::openDashboard,
                    350
            );

            return;
        }

        animateRadar();

        animateLogo();

        animateTitle();

        animateLoading();

        handler.postDelayed(
                this::finishSplashAnimation,
                2700
        );
    }

    // =====================================
    // ROTATING RADAR ANIMATION
    // =====================================

    private void animateRadar() {

        radarImage.setAlpha(0f);

        radarImage.animate()

                .alpha(1f)

                .setDuration(500)

                .setStartDelay(0)

                .start();

        radarRotation = ObjectAnimator.ofFloat(

                radarImage,

                "rotation",

                0f,

                360f
        );

        radarRotation.setDuration(3800);

        radarRotation.setRepeatCount(
                ValueAnimator.INFINITE
        );

        radarRotation.setInterpolator(
                new LinearInterpolator()
        );

        radarRotation.start();

        // Radar breathing effect.

        radarPulse =
                ObjectAnimator.ofPropertyValuesHolder(

                        radarImage,

                        PropertyValuesHolder.ofFloat(
                                "scaleX",
                                0.94f,
                                1.02f
                        ),

                        PropertyValuesHolder.ofFloat(
                                "scaleY",
                                0.94f,
                                1.02f
                        )
                );

        radarPulse.setDuration(1250);

        radarPulse.setRepeatCount(
                ValueAnimator.INFINITE
        );

        radarPulse.setRepeatMode(
                ValueAnimator.REVERSE
        );

        radarPulse.setInterpolator(
                new AccelerateDecelerateInterpolator()
        );

        radarPulse.start();
    }

    // =====================================
    // CINEMATIC LOGO POP-UP
    // =====================================

    private void animateLogo() {

        sentrixLogo.setAlpha(0f);

        sentrixLogo.setScaleX(0.45f);

        sentrixLogo.setScaleY(0.45f);

        sentrixLogo.animate()

                .alpha(1f)

                .scaleX(1f)

                .scaleY(1f)

                .setStartDelay(200)

                .setDuration(900)

                .setInterpolator(
                        new OvershootInterpolator(1.1f)
                )

                .start();
    }

    // =====================================
    // LETTER-BY-LETTER POP-UP ANIMATION
    // =====================================

    private void animateTitle() {

        appTitle.setAlpha(1f);

        appTitle.setTranslationY(0f);

        SpannableString title =
                new SpannableString(APP_NAME);

        PopLetterSpan[] letters =
                new PopLetterSpan[APP_NAME.length()];

        float spacing = Math.max(
                0f,
                appTitle.getLetterSpacing()
                        * appTitle.getTextSize()
        );

        for (int i = 0; i < APP_NAME.length(); i++) {

            float gap = i == APP_NAME.length() - 1
                    ? 0f
                    : spacing;

            letters[i] = new PopLetterSpan(gap);

            title.setSpan(

                    letters[i],

                    i,

                    i + 1,

                    Spanned.SPAN_EXCLUSIVE_EXCLUSIVE
            );
        }

        appTitle.setText(title);

        final long letterDelay = 180;

        final long letterDuration = 340;

        long totalDuration =
                (APP_NAME.length() - 1)
                        * letterDelay
                        + letterDuration;

        titleAnimator = ValueAnimator.ofFloat(

                0f,

                totalDuration
        );

        titleAnimator.setStartDelay(500);

        titleAnimator.setDuration(totalDuration);

        titleAnimator.setInterpolator(
                new LinearInterpolator()
        );

        titleAnimator.addUpdateListener(animation -> {

            float elapsed =
                    (float) animation.getAnimatedValue();

            for (int i = 0; i < letters.length; i++) {

                float progress =
                        (elapsed - i * letterDelay)
                                / letterDuration;

                letters[i].progress = Math.max(

                        0f,

                        Math.min(1f, progress)
                );
            }

            appTitle.invalidate();
        });

        titleAnimator.start();
    }

    // =====================================
    // INDIVIDUAL LETTER POP EFFECT
    // =====================================

    private static class PopLetterSpan
            extends ReplacementSpan {

        private float progress = 0f;

        private final float spacing;

        private final OvershootInterpolator bounce =
                new OvershootInterpolator(1.8f);

        PopLetterSpan(float spacing) {

            this.spacing = spacing;
        }

        @Override
        public int getSize(

                Paint paint,

                CharSequence text,

                int start,

                int end,

                Paint.FontMetricsInt fm

        ) {

            if (fm != null) {

                paint.getFontMetricsInt(fm);
            }

            return (int) Math.ceil(

                    paint.measureText(
                            text,
                            start,
                            end
                    ) + spacing
            );
        }

        @Override
        public void draw(

                Canvas canvas,

                CharSequence text,

                int start,

                int end,

                float x,

                int top,

                int y,

                int bottom,

                Paint paint

        ) {

            if (progress <= 0f) {

                return;
            }

            int originalAlpha = paint.getAlpha();

            float width = paint.measureText(

                    text,

                    start,

                    end
            );

            float scale = 0.35f

                    + 0.65f
                    * bounce.getInterpolation(progress);

            float opacity = Math.min(

                    1f,

                    progress * 2.5f
            );

            float offsetY =

                    paint.getTextSize()
                            * 0.30f
                            * (1f - progress);

            paint.setAlpha(

                    Math.round(originalAlpha * opacity)
            );

            canvas.save();

            canvas.translate(

                    x + width / 2f,

                    y + offsetY
            );

            canvas.scale(scale, scale);

            canvas.drawText(

                    text,

                    start,

                    end,

                    -width / 2f,

                    0f,

                    paint
            );

            canvas.restore();

            paint.setAlpha(originalAlpha);
        }
    }

    // =====================================
    // LOADING ANIMATION
    // =====================================

    private void animateLoading() {

        if (loadingProgress != null) {

            loadingProgress.setVisibility(View.VISIBLE);

            loadingProgress.setAlpha(0f);

            loadingProgress.animate()

                    .alpha(1f)

                    .setStartDelay(1900)

                    .setDuration(400)

                    .start();
        }

        if (loadingText != null) {

            loadingText.setAlpha(0f);

            loadingText.animate()

                    .alpha(1f)

                    .setStartDelay(2000)

                    .setDuration(400)

                    .start();
        }
    }

    // =====================================
    // SPLASH EXIT ANIMATION
    // =====================================

    private void finishSplashAnimation() {

        splashRoot.animate()

                .alpha(0f)

                .setStartDelay(0)

                .setDuration(300)

                .setInterpolator(
                        new DecelerateInterpolator()
                )

                .start();

        handler.postDelayed(
                this::openDashboard,
                300
        );
    }

    // =====================================
    // OPEN MAIN DASHBOARD
    // =====================================

    private void openDashboard() {

        if (openingDashboard

                || isFinishing()

                || isDestroyed()) {

            return;
        }

        openingDashboard = true;

        Intent intent = new Intent(

                SplashActivity.this,

                MainActivity.class
        );

        startActivity(intent);

        finish();
    }

    // =====================================
    // STOP ALL ANIMATIONS
    // =====================================

    private void stopAnimations() {

        handler.removeCallbacksAndMessages(null);

        if (radarRotation != null) {

            radarRotation.cancel();

            radarRotation = null;
        }

        if (radarPulse != null) {

            radarPulse.cancel();

            radarPulse = null;
        }

        if (titleAnimator != null) {

            titleAnimator.cancel();

            titleAnimator = null;
        }

        radarImage.animate().cancel();

        sentrixLogo.animate().cancel();

        appTitle.animate().cancel();

        splashRoot.animate().cancel();

        if (loadingProgress != null) {

            loadingProgress.animate().cancel();
        }

        if (loadingText != null) {

            loadingText.animate().cancel();
        }
    }

    // =====================================
    // ACTIVITY LIFECYCLE
    // =====================================

    @Override
    protected void onStart() {

        super.onStart();

        if (!openingDashboard) {

            startSplashAnimations();
        }
    }

    @Override
    protected void onStop() {

        stopAnimations();

        super.onStop();
    }
}
