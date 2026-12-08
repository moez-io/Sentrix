package com.moez.sentrix;

import android.animation.ValueAnimator;
import android.os.Build;
import android.view.View;
import android.view.ViewGroup;
import android.view.animation.AlphaAnimation;
import android.view.animation.Animation;
import android.view.animation.AnimationSet;
import android.view.animation.DecelerateInterpolator;
import android.view.animation.ScaleAnimation;
import android.view.animation.TranslateAnimation;
import android.widget.ScrollView;
import android.widget.Space;

public final class DashboardEntrance {

    // Animation configuration

    private static final long ITEM_DELAY = 65;

    private static final long DURATION = 380;

    private static final long MAX_DELAY = 520;

    private DashboardEntrance() {
    }

    // =====================================
    // SYSTEM ANIMATION SETTINGS
    // =====================================

    private static boolean motionEnabled() {

        return Build.VERSION.SDK_INT < 26
                || ValueAnimator.areAnimatorsEnabled();
    }

    // =====================================
    // START SEQUENTIAL ANIMATION
    // =====================================

    public static void play(ScrollView scrollView) {

        if (scrollView == null
                || scrollView.getChildCount() == 0) {

            return;
        }

        if (!(scrollView.getChildAt(0)
                instanceof ViewGroup)) {

            return;
        }

        ViewGroup content =
                (ViewGroup) scrollView.getChildAt(0);

        clear(scrollView);

        if (!motionEnabled()) {

            return;
        }

        int animationIndex = 0;

        for (int i = 0;
             i < content.getChildCount();
             i++) {

            View child = content.getChildAt(i);

            // Skip hidden elements and empty spaces.

            if (child.getVisibility() != View.VISIBLE
                    || child instanceof Space) {

                continue;
            }

            long delay = Math.min(

                    animationIndex * ITEM_DELAY,

                    MAX_DELAY
            );

            animateItem(child, delay);

            animationIndex++;
        }
    }

    // =====================================
    // INDIVIDUAL COMPONENT ANIMATION
    // =====================================

    private static void animateItem(
            View view,
            long delay
    ) {

        float density = view.getResources()
                .getDisplayMetrics().density;

        // Fade-in animation

        AlphaAnimation fade =
                new AlphaAnimation(

                        0f,

                        1f
                );

        // Slide-up animation

        TranslateAnimation slide =
                new TranslateAnimation(

                        0f,

                        0f,

                        16f * density,

                        0f
                );

        // Subtle pop-up scaling

        ScaleAnimation scale =
                new ScaleAnimation(

                        0.96f,

                        1f,

                        0.96f,

                        1f,

                        Animation.RELATIVE_TO_SELF,

                        0.5f,

                        Animation.RELATIVE_TO_SELF,

                        0.5f
                );

        // Combine animations

        AnimationSet animation =
                new AnimationSet(true);

        animation.addAnimation(fade);

        animation.addAnimation(slide);

        animation.addAnimation(scale);

        animation.setDuration(DURATION);

        animation.setStartOffset(delay);

        animation.setInterpolator(
                new DecelerateInterpolator(1.8f)
        );

        animation.setFillBefore(true);

        animation.setFillAfter(false);

        view.startAnimation(animation);
    }

    // =====================================
    // CLEAR DASHBOARD ENTRANCE ANIMATIONS
    // =====================================

    public static void clear(ScrollView scrollView) {

        if (scrollView == null
                || scrollView.getChildCount() == 0) {

            return;
        }

        if (!(scrollView.getChildAt(0)
                instanceof ViewGroup)) {

            return;
        }

        ViewGroup content =
                (ViewGroup) scrollView.getChildAt(0);

        for (int i = 0;
             i < content.getChildCount();
             i++) {

            content.getChildAt(i).clearAnimation();
        }
    }
}
