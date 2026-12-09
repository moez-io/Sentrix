package com.moez.sentrix;

import android.animation.ValueAnimator;
import android.os.Build;
import android.view.View;
import android.view.animation.DecelerateInterpolator;

public final class ScreenMotion {

    private static final long DURATION = 300;

    private ScreenMotion() {
    }

    // =====================================
    // SYSTEM ANIMATION SETTINGS
    // =====================================

    private static boolean motionEnabled() {

        return Build.VERSION.SDK_INT < 26
                || ValueAnimator.areAnimatorsEnabled();
    }

    // =====================================
    // SCREEN TRANSITION
    // =====================================

    public static void play(
            View screen,
            int previousTab,
            int nextTab
    ) {

        if (screen == null) {

            return;
        }

        reset(screen);

        if (!motionEnabled()
                || previousTab == nextTab) {

            return;
        }

        float density = screen.getResources()
                .getDisplayMetrics().density;

        // Determine sliding direction.

        float direction = nextTab > previousTab
                ? 1f
                : -1f;

        float distance = 24f * density;

        // Initial animation state.

        screen.setAlpha(0.65f);

        screen.setTranslationX(
                distance * direction
        );

        // Smooth slide and fade.

        screen.animate()

                .alpha(1f)

                .translationX(0f)

                .setStartDelay(0)

                .setDuration(DURATION)

                .setInterpolator(
                        new DecelerateInterpolator(1.8f)
                )

                .start();
    }

    // =====================================
    // RESET SCREEN PROPERTIES
    // =====================================

    public static void reset(View screen) {

        if (screen == null) {

            return;
        }

        screen.animate().cancel();

        screen.setAlpha(1f);

        screen.setTranslationX(0f);

        screen.setTranslationY(0f);

        screen.setScaleX(1f);

        screen.setScaleY(1f);
    }
}
