package com.moez.sentrix;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.os.Build;
import android.util.AttributeSet;
import android.view.View;
import android.view.animation.DecelerateInterpolator;

public class RiskMeterView extends View {

    private final Paint trackPaint =
            new Paint(Paint.ANTI_ALIAS_FLAG);

    private final Paint progressPaint =
            new Paint(Paint.ANTI_ALIAS_FLAG);

    private final Paint tickPaint =
            new Paint(Paint.ANTI_ALIAS_FLAG);

    private final RectF arcBounds = new RectF();

    private float displayedScore = 0f;

    private int targetScore = 0;

    private ValueAnimator animator;

    // CONSTRUCTORS

    public RiskMeterView(Context context) {

        super(context);
        initialize();
    }

    public RiskMeterView(
            Context context,
            AttributeSet attrs
    ) {

        super(context, attrs);
        initialize();
    }

    public RiskMeterView(
            Context context,
            AttributeSet attrs,
            int defStyleAttr
    ) {

        super(context, attrs, defStyleAttr);
        initialize();
    }

    // INITIALIZE DRAWING PROPERTIES

    private void initialize() {

        trackPaint.setStyle(Paint.Style.STROKE);

        trackPaint.setStrokeWidth(dp(8));

        trackPaint.setStrokeCap(
                Paint.Cap.ROUND
        );

        trackPaint.setColor(
                getContext().getColor(R.color.border)
        );

        progressPaint.setStyle(Paint.Style.STROKE);

        progressPaint.setStrokeWidth(dp(8));

        progressPaint.setStrokeCap(
                Paint.Cap.ROUND
        );

        progressPaint.setColor(
                getContext().getColor(R.color.primary)
        );

        tickPaint.setStrokeWidth(dp(1.2f));

        tickPaint.setStrokeCap(
                Paint.Cap.ROUND
        );

        tickPaint.setColor(
                getContext().getColor(R.color.text_muted)
        );
    }

    // DRAW SEMICIRCULAR RISK METER

    @Override
    protected void onDraw(Canvas canvas) {

        super.onDraw(canvas);

        float padding = dp(10);

        float centerX = getWidth() / 2f;

        float centerY = getHeight() - padding;

        float radius = Math.min(

                getWidth() / 2f - padding,

                getHeight() - padding * 2
        );

        if (radius <= 0) {

            return;
        }

        arcBounds.set(

                centerX - radius,

                centerY - radius,

                centerX + radius,

                centerY + radius
        );

        // Background arc

        canvas.drawArc(

                arcBounds,

                180f,

                180f,

                false,

                trackPaint
        );

        // Draw meter tick marks

        for (int i = 0; i <= 20; i++) {

            double angle = Math.toRadians(
                    180 + i * 9
            );

            float outerRadius =
                    radius - dp(10);

            float innerRadius =
                    radius - dp(i % 5 == 0 ? 17 : 14);

            if (innerRadius <= 0) {

                continue;
            }

            float x1 = centerX
                    + (float) Math.cos(angle)
                    * innerRadius;

            float y1 = centerY
                    + (float) Math.sin(angle)
                    * innerRadius;

            float x2 = centerX
                    + (float) Math.cos(angle)
                    * outerRadius;

            float y2 = centerY
                    + (float) Math.sin(angle)
                    * outerRadius;

            canvas.drawLine(

                    x1, y1,

                    x2, y2,

                    tickPaint
            );
        }

        // Colored risk progress

        if (displayedScore > 0f) {

            float sweepAngle =
                    displayedScore / 100f * 180f;

            canvas.drawArc(

                    arcBounds,

                    180f,

                    sweepAngle,

                    false,

                    progressPaint
            );
        }
    }

    // RISK SCORE COLOR

    private int getRiskColor(int score) {

        if (score >= 60) {

            return getContext().getColor(
                    R.color.danger
            );

        } else if (score >= 30) {

            return getContext().getColor(
                    R.color.warning
            );

        } else {

            return getContext().getColor(
                    R.color.success
            );
        }
    }

    // UPDATE RISK SCORE

    public void setScore(int score) {

        setScore(score, true);
    }

    public void setScore(
            int score,
            boolean animated
    ) {

        targetScore = Math.max(
                0, Math.min(100, score)
        );

        if (animator != null) {

            animator.cancel();
            animator = null;
        }

        progressPaint.setColor(
                getRiskColor(targetScore)
        );

        boolean motionEnabled =
                Build.VERSION.SDK_INT < 26
                        || ValueAnimator.areAnimatorsEnabled();

        if (!animated || !motionEnabled) {

            displayedScore = targetScore;

            invalidate();

            return;
        }

        animator = ValueAnimator.ofFloat(

                displayedScore,

                targetScore
        );

        animator.setDuration(850);

        animator.setInterpolator(
                new DecelerateInterpolator(1.8f)
        );

        animator.addUpdateListener(animation -> {

            displayedScore =
                    (float) animation.getAnimatedValue();

            invalidate();
        });

        animator.start();
    }

    // RESET METER

    public void reset() {

        if (animator != null) {

            animator.cancel();
            animator = null;
        }

        displayedScore = 0f;

        targetScore = 0;

        progressPaint.setColor(
                getContext().getColor(R.color.primary)
        );

        invalidate();
    }

    // ANIMATION CLEANUP

    @Override
    protected void onDetachedFromWindow() {

        if (animator != null) {

            animator.cancel();
            animator = null;
        }

        displayedScore = targetScore;

        super.onDetachedFromWindow();
    }

    // DP CONVERSION

    private float dp(float value) {

        return value * getResources()
                .getDisplayMetrics().density;
    }
}
