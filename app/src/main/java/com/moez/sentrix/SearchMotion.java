package com.moez.sentrix;

import android.animation.ValueAnimator;
import android.os.Build;
import android.view.View;
import android.view.animation.AlphaAnimation;
import android.view.animation.AnimationSet;
import android.view.animation.DecelerateInterpolator;
import android.view.animation.TranslateAnimation;
import android.widget.EditText;

public final class SearchMotion {

    private SearchMotion() {
    }

    // =====================================
    // SYSTEM ANIMATION SETTINGS
    // =====================================

    private static boolean motionEnabled() {

        return Build.VERSION.SDK_INT < 26
                || ValueAnimator.areAnimatorsEnabled();
    }

    // =====================================
    // SEARCH BAR FOCUS ANIMATION
    // =====================================

    public static void attach(EditText searchBar) {

        if (searchBar == null) {
            return;
        }

        searchBar.setOnFocusChangeListener(
                (view, hasFocus) -> {

                    view.animate().cancel();

                    if (!motionEnabled()) {

                        view.setScaleX(1f);
                        view.setScaleY(1f);
                        view.setTranslationZ(0f);

                        return;
                    }

                    float scale = hasFocus
                            ? 1.015f
                            : 1f;

                    float elevation = hasFocus
                            ? dp(view, 3)
                            : 0f;

                    view.animate()

                            .scaleX(scale)

                            .scaleY(scale)

                            .translationZ(elevation)

                            .setStartDelay(0)

                            .setDuration(220)

                            .setInterpolator(
                                    new DecelerateInterpolator()
                            )

                            .start();
                }
        );
    }

    // =====================================
    // SEARCH RESULT VISIBILITY
    // =====================================

    public static void setResultVisible(
            View result,
            boolean visible
    ) {

        if (!visible) {

            result.clearAnimation();

            result.setVisibility(View.GONE);

            return;
        }

        boolean wasVisible =
                result.getVisibility() == View.VISIBLE;

        result.setVisibility(View.VISIBLE);

        if (!wasVisible && motionEnabled()) {

            animateResult(result);
        }
    }

    // =====================================
    // SEARCH RESULT ENTRANCE
    // =====================================

    private static void animateResult(View result) {

        result.clearAnimation();

        AlphaAnimation fade =
                new AlphaAnimation(
                        0f,
                        1f
                );

        TranslateAnimation slide =
                new TranslateAnimation(

                        0f,
                        0f,
                        dp(result, 10),
                        0f
                );

        AnimationSet animation =
                new AnimationSet(true);

        animation.addAnimation(fade);

        animation.addAnimation(slide);

        animation.setDuration(230);

        animation.setInterpolator(
                new DecelerateInterpolator(1.5f)
        );

        animation.setFillAfter(false);

        result.startAnimation(animation);
    }

    // =====================================
    // DP TO PIXELS
    // =====================================

    private static float dp(View view, float value) {

        return value * view.getResources()
                .getDisplayMetrics().density;
    }
}
