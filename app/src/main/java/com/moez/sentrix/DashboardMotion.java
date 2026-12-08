package com.moez.sentrix;

import android.animation.AnimatorSet;
import android.animation.ObjectAnimator;
import android.animation.PropertyValuesHolder;
import android.animation.ValueAnimator;
import android.os.Build;
import android.view.View;
import android.view.animation.LinearInterpolator;
import android.view.animation.AccelerateDecelerateInterpolator;

public class DashboardMotion {

    private final View orbit;
    private final View shield;

    private AnimatorSet animationSet;

    public DashboardMotion(View orbit, View shield) {

        this.orbit = orbit;
        this.shield = shield;
    }

    // =====================================
    // START DASHBOARD ANIMATIONS
    // =====================================

    public void start() {

        stop();

        if (Build.VERSION.SDK_INT >= 26
                && !ValueAnimator.areAnimatorsEnabled()) {

            return;
        }

        float density = shield.getResources()
                .getDisplayMetrics().density;

        // Slow orbital rotation

        ObjectAnimator orbitRotation =
                ObjectAnimator.ofFloat(
                        orbit,
                        "rotation",
                        0f,
                        360f
                );

        orbitRotation.setDuration(18000);

        orbitRotation.setRepeatCount(
                ValueAnimator.INFINITE
        );

        orbitRotation.setInterpolator(
                new LinearInterpolator()
        );

        // Smooth orbital breathing effect

        ObjectAnimator orbitPulse =
                ObjectAnimator.ofPropertyValuesHolder(

                        orbit,

                        PropertyValuesHolder.ofFloat(
                                "scaleX", 1f, 0.96f, 1f
                        ),

                        PropertyValuesHolder.ofFloat(
                                "scaleY", 1f, 0.96f, 1f
                        ),

                        PropertyValuesHolder.ofFloat(
                                "alpha", 0.85f, 1f, 0.85f
                        )
                );

        orbitPulse.setDuration(4000);

        orbitPulse.setRepeatCount(
                ValueAnimator.INFINITE
        );

        orbitPulse.setInterpolator(
                new AccelerateDecelerateInterpolator()
        );

        // Cinematic shield floating

        ObjectAnimator shieldFloat =
                ObjectAnimator.ofFloat(

                        shield,

                        "translationY",

                        0f,

                        -4f * density,

                        4f * density,

                        0f
                );

        shieldFloat.setDuration(4400);

        shieldFloat.setRepeatCount(
                ValueAnimator.INFINITE
        );

        shieldFloat.setInterpolator(
                new AccelerateDecelerateInterpolator()
        );

        // Subtle shield scaling

        ObjectAnimator shieldPulse =
                ObjectAnimator.ofPropertyValuesHolder(

                        shield,

                        PropertyValuesHolder.ofFloat(
                                "scaleX", 1f, 1.025f, 1f
                        ),

                        PropertyValuesHolder.ofFloat(
                                "scaleY", 1f, 1.025f, 1f
                        )
                );

        shieldPulse.setDuration(4400);

        shieldPulse.setRepeatCount(
                ValueAnimator.INFINITE
        );

        shieldPulse.setInterpolator(
                new AccelerateDecelerateInterpolator()
        );

        // Run animations together

        animationSet = new AnimatorSet();

        animationSet.playTogether(

                orbitRotation,

                orbitPulse,

                shieldFloat,

                shieldPulse
        );

        animationSet.start();
    }

    // =====================================
    // STOP DASHBOARD ANIMATIONS
    // =====================================

    public void stop() {

        if (animationSet != null) {

            animationSet.cancel();

            animationSet = null;
        }

        orbit.clearAnimation();

        shield.clearAnimation();

        orbit.setRotation(0f);

        orbit.setScaleX(1f);

        orbit.setScaleY(1f);

        orbit.setAlpha(1f);

        shield.setTranslationY(0f);

        shield.setScaleX(1f);

        shield.setScaleY(1f);

        shield.setAlpha(1f);
    }
}
