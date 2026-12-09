package com.moez.sentrix;

import java.net.IDN;
import java.net.URI;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Pattern;

public final class LinkRiskAnalyzer {

    private LinkRiskAnalyzer() {
    }

    private static final int MAX_LENGTH = 4096;

    // =====================================
    // KNOWN URL SHORTENING SERVICES
    // =====================================

    private static final Set<String> SHORTENERS =
            new HashSet<>(Arrays.asList(
                    "bit.ly",
                    "tinyurl.com",
                    "t.co",
                    "cutt.ly",
                    "shorturl.at",
                    "is.gd",
                    "rb.gy",
                    "ow.ly"
            ));

    // =====================================
    // SUSPICIOUS DOMAIN KEYWORDS
    // =====================================

    private static final Pattern SUSPICIOUS_WORDS =
            Pattern.compile(
                    "(^|[.\\-])"
                            + "(verify|verification|login|"
                            + "secure|account|update|"
                            + "wallet|reward|claim)"
                            + "([.\\-]|$)"
            );

    // =====================================
    // ANALYSIS RESULT
    // =====================================

    public static final class Result {

        public final boolean valid;
        public final int score;

        public final String riskLevel;
        public final String protocol;
        public final String domain;
        public final String recommendation;

        public final List<String> indicators;

        private Result(
                boolean valid,
                int score,
                String riskLevel,
                String protocol,
                String domain,
                String recommendation,
                List<String> indicators
        ) {

            this.valid = valid;
            this.score = score;
            this.riskLevel = riskLevel;
            this.protocol = protocol;
            this.domain = domain;
            this.recommendation = recommendation;

            this.indicators = Collections.unmodifiableList(
                    new ArrayList<>(indicators)
            );
        }
    }

    // =====================================
    // ANALYZE URL
    // =====================================

    public static Result analyze(String input) {

        List<String> indicators = new ArrayList<>();

        if (input == null || input.trim().isEmpty()) {

            return invalidResult(
                    "Enter a URL before analysis."
            );
        }

        String url = input.trim();

        if (url.length() > MAX_LENGTH) {

            return invalidResult(
                    "URL exceeds the supported length."
            );
        }

        // Reject whitespace and control characters.

        for (int i = 0; i < url.length(); i++) {

            char c = url.charAt(i);

            if (Character.isWhitespace(c)
                    || Character.isSpaceChar(c)
                    || Character.isISOControl(c)
                    || c == '\\') {

                return invalidResult(
                        "URL contains invalid characters."
                );
            }
        }

        try {

            // Support URLs entered without a protocol.

            boolean assumedProtocol =
                    !url.contains("://");

            if (assumedProtocol) {

                url = "https://" + url;
            }

            URI uri = new URI(url);

            String scheme = uri.getScheme();

            if (scheme == null) {

                return invalidResult(
                        "Invalid URL protocol."
                );
            }

            scheme = scheme.toLowerCase(Locale.ROOT);

            if (!scheme.equals("http")
                    && !scheme.equals("https")) {

                return invalidResult(
                        "Only HTTP and HTTPS URLs are supported."
                );
            }

            String authority = uri.getRawAuthority();

            if (authority == null || authority.isEmpty()) {

                return invalidResult(
                        "A valid website address is required."
                );
            }

            int score = 0;

            // =================================
            // CHECK MISLEADING USER INFORMATION
            // =================================

            int atPosition = authority.lastIndexOf('@');

            if (atPosition >= 0) {

                if (authority.indexOf('@') != atPosition) {

                    return invalidResult(
                            "Malformed URL authority."
                    );
                }

                score += 40;

                indicators.add(
                        "URL contains user information "
                                + "that may disguise its destination."
                );

                authority = authority.substring(
                        atPosition + 1
                );
            }

            String host;
            int port = -1;

            // =================================
            // EXTRACT HOST AND PORT
            // =================================

            if (authority.startsWith("[")) {

                // IPv6 address.

                int closingBracket =
                        authority.indexOf(']');

                if (closingBracket < 0
                        || uri.getHost() == null) {

                    return invalidResult(
                            "Invalid IPv6 address."
                    );
                }

                host = authority.substring(
                        0,
                        closingBracket + 1
                );

                String suffix = authority.substring(
                        closingBracket + 1
                );

                if (!suffix.isEmpty()) {

                    if (!suffix.startsWith(":")) {

                        return invalidResult(
                                "Invalid URL port."
                        );
                    }

                    port = parsePort(
                            suffix.substring(1)
                    );
                }

            } else {

                int colon = authority.lastIndexOf(':');

                if (colon >= 0) {

                    host = authority.substring(0, colon);

                    port = parsePort(
                            authority.substring(colon + 1)
                    );

                } else {

                    host = authority;
                }
            }

            if (host.isEmpty()) {

                return invalidResult(
                        "Website domain is missing."
                );
            }

            // =================================
            // DOMAIN NORMALIZATION
            // =================================

            String originalHost = host;

            boolean ipv6 = host.startsWith("[");

            if (!ipv6) {

                host = IDN.toASCII(
                        host,
                        IDN.USE_STD3_ASCII_RULES
                );

                host = host.toLowerCase(Locale.ROOT);

                if (host.endsWith(".")) {

                    host = host.substring(
                            0,
                            host.length() - 1
                    );
                }

                if (host.isEmpty()
                        || host.length() > 253) {

                    return invalidResult(
                            "Invalid domain name."
                    );
                }
            }

            // =================================
            // CHECK CONNECTION PROTOCOL
            // =================================

            String protocol;

            if (assumedProtocol) {

                protocol = "HTTPS assumed";

                indicators.add(
                        "No protocol was supplied. "
                                + "HTTPS is assumed but not verified."
                );

            } else if (scheme.equals("http")) {

                protocol = "HTTP";

                score += 30;

                indicators.add(
                        "HTTP does not encrypt the connection."
                );

            } else {

                protocol = "HTTPS";
            }

            // =================================
            // CHECK IP ADDRESS-BASED URL
            // =================================

            boolean numericHost =
                    host.matches("[0-9.]+");

            if (ipv6 || numericHost) {

                score += 25;

                indicators.add(
                        "URL uses an IP address or "
                                + "numeric host instead of a domain."
                );
            }

            // =================================
            // CHECK UNICODE AND PUNYCODE
            // =================================

            boolean unicodeDomain =
                    !originalHost.equals(
                            originalHost.replaceAll(
                                    "[^\\x00-\\x7F]", ""
                            )
                    );

            if (unicodeDomain
                    || host.startsWith("xn--")
                    || host.contains(".xn--")) {

                score += 20;

                indicators.add(
                        "Internationalized domain detected. "
                                + "Inspect it for lookalike characters."
                );
            }

            // =================================
            // CHECK SHORTENED LINKS
            // =================================

            for (String shortener : SHORTENERS) {

                if (host.equals(shortener)
                        || host.endsWith("." + shortener)) {

                    score += 20;

                    indicators.add(
                            "Shortened URL may conceal "
                                    + "its actual destination."
                    );

                    break;
                }
            }

            // =================================
            // CHECK SUSPICIOUS DOMAIN WORDS
            // =================================

            if (SUSPICIOUS_WORDS.matcher(host).find()) {

                score += 15;

                indicators.add(
                        "Domain contains account, login "
                                + "or verification-related keywords."
                );
            }

            // =================================
            // CHECK EXCESSIVE DOMAIN LABELS
            // =================================

            if (!ipv6 && !numericHost) {

                String[] labels = host.split("\\.");

                if (labels.length > 4) {

                    score += 10;

                    indicators.add(
                            "Unusually complex domain structure."
                    );
                }
            }

            // =================================
            // CHECK UNUSUAL PORT
            // =================================

            if (port != -1) {

                int expectedPort =
                        scheme.equals("https") ? 443 : 80;

                if (port != expectedPort) {

                    score += 10;

                    indicators.add(
                            "URL uses a non-standard port."
                    );
                }
            }

            // =================================
            // CHECK URL LENGTH
            // =================================

            if (url.length() > 200) {

                score += 10;

                indicators.add(
                        "Unusually long URL detected."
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
                        "Avoid opening this link until "
                                + "its destination has been "
                                + "independently verified.";

            } else if (score >= 30) {

                riskLevel = "SUSPICIOUS";

                recommendation =
                        "Inspect the domain carefully. "
                                + "Do not enter passwords or "
                                + "payment information.";

            } else {

                riskLevel = "LOW INDICATED RISK";

                recommendation =
                        "Few known URL risk indicators "
                                + "were detected. This does not "
                                + "guarantee website safety.";
            }

            if (indicators.isEmpty()) {

                indicators.add(
                        "No matching URL risk indicators found."
                );
            }

            return new Result(
                    true,
                    score,
                    riskLevel,
                    protocol,
                    host,
                    recommendation,
                    indicators
            );

        } catch (Exception exception) {

            return invalidResult(
                    "Invalid or unsupported URL format."
            );
        }
    }

    // =====================================
    // VALIDATE PORT
    // =====================================

    private static int parsePort(String value) {

        if (!value.matches("[0-9]{1,5}")) {

            throw new IllegalArgumentException(
                    "Invalid port"
            );
        }

        int port = Integer.parseInt(value);

        if (port < 1 || port > 65535) {

            throw new IllegalArgumentException(
                    "Port out of range"
            );
        }

        return port;
    }

    // =====================================
    // INVALID URL RESULT
    // =====================================

    private static Result invalidResult(String message) {

        List<String> indicators = new ArrayList<>();

        indicators.add(message);

        return new Result(
                false,
                -1,
                "NOT ANALYZED",
                "Unknown",
                "Unknown",
                message,
                indicators
        );
    }
}
