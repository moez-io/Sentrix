package com.moez.sentrix;

import android.animation.ValueAnimator;
import android.annotation.SuppressLint;
import android.os.Build;
import android.view.MotionEvent;
import android.view.View;
import android.view.animation.DecelerateInterpolator;
import android.view.animation.OvershootInterpolator;

public final class QuickActionMotion {

    private QuickActionMotion() {
    }

    // =====================================
    // CONNECT DASHBOARD BUTTONS
    // =====================================

    public static void attachTo(View root) {

        int[] buttonIds = {

                R.id.startScanButton,
                R.id.messageScanButton,
                R.id.linkScanButton,
                R.id.apkScanButton,
                R.id.encryptButton,
                R.id.liveProtectionButton,
                R.id.searchButton,
                R.id.notificationButton
        };

        for (int id : buttonIds) {

            View button = root.findViewById(id);

            if (button != null) {

                attach(button);
            }
        }
    }

    // =====================================
    // CHECK SYSTEM ANIMATION SETTINGS
    // =====================================

    private static boolean motionEnabled() {

        return Build.VERSION.SDK_INT < 26

                || ValueAnimator.areAnimatorsEnabled();
    }

    // =====================================
    // BUTTON TOUCH ANIMATION
    // =====================================

    @SuppressLint("ClickableViewAccessibility")
    public static void attach(View button) {

        button.setOnTouchListener((view, event) -> {

            if (!motionEnabled()) {

                reset(view);

                return false;
            }

            switch (event.getActionMasked()) {

                case MotionEvent.ACTION_DOWN:

                    animatePress(view);

                    break;

                case MotionEvent.ACTION_UP:

                    animateRelease(view);

                    break;

                case MotionEvent.ACTION_CANCEL:

                    animateRelease(view);

                    break;

                case MotionEvent.ACTION_MOVE:

                    boolean outside =

                            event.getX() < 0

                                    || event.getY() < 0

                                    || event.getX() > view.getWidth()

                                    || event.getY() > view.getHeight();

                    if (outside) {

                        animateRelease(view);
                    }

                    break;
            }

            // Let Android handle the existing click action.

            return false;
        });
    }

    // =====================================
    // BUTTON PRESS EFFECT
    // =====================================

    private static void animatePress(View view) {

        view.animate().cancel();

        view.animate()

                .scaleX(0.94f)

                .scaleY(0.94f)

                .alpha(0.88f)

                .setStartDelay(0)

                .setDuration(100)

                .setInterpolator(
                        new DecelerateInterpolator()
                )

                .start();
    }

    // =====================================
    // BUTTON RELEASE BOUNCE
    // =====================================

    private static void animateRelease(View view) {

        view.animate().cancel();

        view.animate()

                .scaleX(1f)

                .scaleY(1f)

                .alpha(1f)

                .setStartDelay(0)

                .setDuration(260)

                .setInterpolator(
                        new OvershootInterpolator(1.8f)
                )

                .start();
    }

    // =====================================
    // RESET BUTTON
    // =====================================

    private static void reset(View view) {

        view.animate().cancel();

        view.setScaleX(1f);

        view.setScaleY(1f);

        view.setAlpha(1f);
    }
}
