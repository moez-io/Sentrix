package com.moez.sentrix;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;

public final class MessageRiskAnalyzer {

    private MessageRiskAnalyzer() {
    }

    // =====================================
    // ANALYSIS RESULT
    // =====================================

    public static final class Result {

        public final int score;
        public final String riskLevel;
        public final String recommendation;
        public final List<String> indicators;

        private Result(
                int score,
                String riskLevel,
                String recommendation,
                List<String> indicators
        ) {

            this.score = score;
            this.riskLevel = riskLevel;
            this.recommendation = recommendation;

            this.indicators = Collections.unmodifiableList(
                    new ArrayList<>(indicators)
            );
        }
    }

    // =====================================
    // SCAM DETECTION RULES
    // =====================================

    private static final Pattern SENSITIVE_INFO =
            Pattern.compile(
                    "\\b(otp|password|pin code|cvv|"
                            + "verification code|bank details|"
                            + "credit card number)\\b"
            );

    private static final Pattern PRIZE =
            Pattern.compile(
                    "\\b(lottery|jackpot|"
                            + "won a prize|cash prize|"
                            + "claim your reward|free gift|"
                            + "inaam|inam|lucky draw)\\b"
            );

    private static final Pattern URGENCY =
            Pattern.compile(
                    "\\b(urgent|immediately|"
                            + "act now|claim now|limited time|"
                            + "last chance|jaldi|foran|"
                            + "abhi karo)\\b"
            );

    private static final Pattern ACCOUNT_THREAT =
            Pattern.compile(
                    "\\b(account suspended|"
                            + "account blocked|"
                            + "account will be closed|"
                            + "account band|sim blocked|"
                            + "verify your account|"
                            + "update your account)\\b"
            );

    private static final Pattern PAYMENT =
            Pattern.compile(
                    "\\b(send money|"
                            + "advance payment|"
                            + "processing fee|"
                            + "registration fee|"
                            + "transfer money|"
                            + "paise bhejo|"
                            + "pese bhejo|"
                            + "payment required)\\b"
            );

    private static final Pattern LINK =
            Pattern.compile(
                    "(https?://|www\\.)\\S+"
            );

    private static final Pattern SHORT_LINK =
            Pattern.compile(
                    "\\b(bit\\.ly|tinyurl\\.com|"
                            + "t\\.co|cutt\\.ly|"
                            + "shorturl\\.at)/"
            );

    private static final Pattern FAKE_JOB =
            Pattern.compile(
                    "\\b(earn money daily|"
                            + "guaranteed income|"
                            + "no experience required|"
                            + "earn without investment|"
                            + "ghar bethe kamai|"
                            + "easy money)\\b"
            );

    private static final Pattern IMPERSONATION =
            Pattern.compile(
                    "\\b(bank officer|"
                            + "bank representative|"
                            + "official agent|"
                            + "government grant|"
                            + "customer support agent)\\b"
            );

    // =====================================
    // ANALYZE MESSAGE
    // =====================================

    public static Result analyze(String message) {

        List<String> indicators = new ArrayList<>();

        if (message == null || message.trim().isEmpty()) {

            return new Result(
                    0,
                    "NOT ANALYZED",
                    "Enter a message before analysis.",
                    indicators
            );
        }

        String text = message

                .toLowerCase(Locale.ROOT)

                .replaceAll("\\s+", " ")

                .trim();

        int score = 0;

        // Sensitive information

        if (SENSITIVE_INFO.matcher(text).find()) {

            score += 30;

            indicators.add(
                    "Sensitive information or "
                            + "authentication code mentioned."
            );
        }

        // Fake prizes

        if (PRIZE.matcher(text).find()) {

            score += 20;

            indicators.add(
                    "Prize, lottery or reward language detected."
            );
        }

        // Urgency and pressure

        if (URGENCY.matcher(text).find()) {

            score += 15;

            indicators.add(
                    "Urgency or psychological pressure detected."
            );
        }

        // Account-related threats

        if (ACCOUNT_THREAT.matcher(text).find()) {

            score += 25;

            indicators.add(
                    "Account restriction or verification language."
            );
        }

        // Payment requests

        if (PAYMENT.matcher(text).find()) {

            score += 25;

            indicators.add(
                    "Potential payment or money transfer request."
            );
        }

        // External links

        if (LINK.matcher(text).find()) {

            score += 5;

            indicators.add(
                    "External link detected. Verify before opening."
            );
        }

        // Shortened links

        if (SHORT_LINK.matcher(text).find()) {

            score += 15;

            indicators.add(
                    "Shortened URL may conceal its destination."
            );
        }

        // Suspicious employment offers

        if (FAKE_JOB.matcher(text).find()) {

            score += 20;

            indicators.add(
                    "Potentially suspicious income or job offer."
            );
        }

        // Possible impersonation

        if (IMPERSONATION.matcher(text).find()) {

            score += 10;

            indicators.add(
                    "Claimed official identity requires verification."
            );
        }

        score = Math.min(score, 100);

        // =================================
        // RISK CLASSIFICATION
        // =================================

        String riskLevel;
        String recommendation;

        if (score >= 60) {

            riskLevel = "HIGH RISK";

            recommendation =
                    "Do not share sensitive information "
                            + "or send money. Verify the sender "
                            + "through an official channel.";

        } else if (score >= 30) {

            riskLevel = "SUSPICIOUS";

            recommendation =
                    "Review the detected indicators "
                            + "and independently verify the message.";

        } else {

            riskLevel = "LOW INDICATED RISK";

            recommendation =
                    "Few known risk indicators were found. "
                            + "This does not guarantee message safety.";
        }

        if (indicators.isEmpty()) {

            indicators.add(
                    "No matching scam indicators were detected."
            );
        }

        return new Result(
                score,
                riskLevel,
                recommendation,
                indicators
        );
    }
}
