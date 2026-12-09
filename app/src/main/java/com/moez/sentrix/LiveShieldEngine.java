package com.moez.sentrix;

import android.app.KeyguardManager;
import android.content.Context;
import android.net.ConnectivityManager;
import android.net.Network;
import android.net.NetworkCapabilities;
import android.os.Build;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.TimeZone;

public final class LiveShieldEngine {

    private LiveShieldEngine() {
    }

    private static final long DAY_MS =
            24L * 60 * 60 * 1000;

    private static final int PATCH_WARNING_DAYS = 180;

    // =====================================
    // SECURITY ALERT MODEL
    // =====================================

    public static final class SecurityAlert {

        public final String title;
        public final String description;
        public final String severity;

        public SecurityAlert(
                String title,
                String description,
                String severity
        ) {
            this.title = title;
            this.description = description;
            this.severity = severity;
        }
    }

    // =====================================
    // LIVE SECURITY RESULT
    // =====================================

    public static final class SecuritySnapshot {

        public final String deviceLock;
        public final String androidVersion;
        public final String securityPatch;
        public final long patchAgeDays;

        public final String networkType;
        public final String internetStatus;
        public final String vpnStatus;
        public final String overallStatus;

        public final long checkedAt;

        public final List<SecurityAlert> alerts;

        private SecuritySnapshot(
                String deviceLock,
                String androidVersion,
                String securityPatch,
                long patchAgeDays,
                String networkType,
                String internetStatus,
                String vpnStatus,
                String overallStatus,
                long checkedAt,
                List<SecurityAlert> alerts
        ) {
            this.deviceLock = deviceLock;
            this.androidVersion = androidVersion;
            this.securityPatch = securityPatch;
            this.patchAgeDays = patchAgeDays;
            this.networkType = networkType;
            this.internetStatus = internetStatus;
            this.vpnStatus = vpnStatus;
            this.overallStatus = overallStatus;
            this.checkedAt = checkedAt;

            this.alerts = Collections.unmodifiableList(
                    new ArrayList<>(alerts)
            );
        }
    }

    // =====================================
    // RUN SECURITY MONITORING CHECK
    // =====================================

    public static SecuritySnapshot inspect(
            Context context
    ) {

        List<SecurityAlert> alerts =
                new ArrayList<>();

        // DEVICE LOCK CHECK

        String deviceLock = "Unknown";

        KeyguardManager keyguardManager =
                (KeyguardManager) context.getSystemService(
                        Context.KEYGUARD_SERVICE
                );

        if (keyguardManager != null) {

            if (keyguardManager.isDeviceSecure()) {

                deviceLock = "Enabled";

            } else {

                deviceLock = "Disabled";

                alerts.add(new SecurityAlert(
                        "Device lock disabled",
                        "Enable a PIN, password or pattern "
                                + "to protect your device.",
                        "HIGH"
                ));
            }

        } else {

            alerts.add(new SecurityAlert(
                    "Device lock unavailable",
                    "Sentrix could not verify the screen lock.",
                    "INFO"
            ));
        }

        // ANDROID VERSION

        String androidVersion =
                Build.VERSION.RELEASE;

        // SECURITY PATCH CHECK

        String securityPatch =
                Build.VERSION.SECURITY_PATCH;

        if (securityPatch == null
                || securityPatch.trim().isEmpty()) {

            securityPatch = "Unknown";
        }

        long patchAgeDays =
                calculatePatchAge(securityPatch);

        if (patchAgeDays >= PATCH_WARNING_DAYS) {

            alerts.add(new SecurityAlert(
                    "Old security patch",
                    "Your security patch is at least "
                            + patchAgeDays
                            + " days old. Check for system updates.",
                    "MEDIUM"
            ));

        } else if (patchAgeDays < 0) {

            alerts.add(new SecurityAlert(
                    "Security patch unavailable",
                    "The security patch date could not be verified.",
                    "INFO"
            ));
        }

        // NETWORK MONITORING

        String networkType = "Unknown";
        String internetStatus = "Unknown";
        String vpnStatus = "Unknown";

        ConnectivityManager connectivityManager =
                (ConnectivityManager) context.getSystemService(
                        Context.CONNECTIVITY_SERVICE
                );

        if (connectivityManager != null) {

            try {

                Network network =
                        connectivityManager.getActiveNetwork();

                if (network == null) {

                    networkType = "Disconnected";
                    internetStatus = "Offline";
                    vpnStatus = "Unavailable";

                } else {

                    NetworkCapabilities capabilities =
                            connectivityManager
                                    .getNetworkCapabilities(network);

                    if (capabilities != null) {

                        boolean vpn =
                                capabilities.hasTransport(
                                        NetworkCapabilities.TRANSPORT_VPN
                                );

                        boolean wifi =
                                capabilities.hasTransport(
                                        NetworkCapabilities.TRANSPORT_WIFI
                                );

                        boolean cellular =
                                capabilities.hasTransport(
                                        NetworkCapabilities.TRANSPORT_CELLULAR
                                );

                        boolean ethernet =
                                capabilities.hasTransport(
                                        NetworkCapabilities.TRANSPORT_ETHERNET
                                );

                        if (vpn) {

                            networkType = "VPN";

                        } else if (wifi) {

                            networkType = "Wi-Fi";

                        } else if (cellular) {

                            networkType = "Mobile data";

                        } else if (ethernet) {

                            networkType = "Ethernet";

                        } else {

                            networkType = "Other network";
                        }

                        vpnStatus = vpn
                                ? "Active"
                                : "Not detected";

                        // INTERNET VALIDATION

                        boolean validated =
                                capabilities.hasCapability(
                                        NetworkCapabilities
                                                .NET_CAPABILITY_VALIDATED
                                );

                        boolean captivePortal =
                                capabilities.hasCapability(
                                        NetworkCapabilities
                                                .NET_CAPABILITY_CAPTIVE_PORTAL
                                );

                        if (captivePortal) {

                            internetStatus = "Sign-in required";

                            alerts.add(new SecurityAlert(
                                    "Network sign-in detected",
                                    "Verify the network before entering "
                                            + "personal or sensitive information.",
                                    "MEDIUM"
                            ));

                        } else if (validated) {

                            internetStatus = "Connected";

                        } else {

                            internetStatus = "Not validated";

                            alerts.add(new SecurityAlert(
                                    "Internet not validated",
                                    "Android could not confirm internet "
                                            + "connectivity on this network.",
                                    "INFO"
                            ));
                        }

                    } else {

                        alerts.add(new SecurityAlert(
                                "Network details unavailable",
                                "The connection may be changing.",
                                "INFO"
                        ));
                    }
                }

            } catch (SecurityException exception) {

                alerts.add(new SecurityAlert(
                        "Network access unavailable",
                        "Sentrix cannot read network information.",
                        "INFO"
                ));
            }

        } else {

            alerts.add(new SecurityAlert(
                    "Network monitoring unavailable",
                    "The Android connectivity service is unavailable.",
                    "INFO"
            ));
        }

        // OVERALL SECURITY STATUS

        String overallStatus =
                calculateOverallStatus(alerts);

        return new SecuritySnapshot(
                deviceLock,
                androidVersion,
                securityPatch,
                patchAgeDays,
                networkType,
                internetStatus,
                vpnStatus,
                overallStatus,
                System.currentTimeMillis(),
                alerts
        );
    }

    // =====================================
    // SECURITY PATCH AGE CALCULATION
    // =====================================

    private static long calculatePatchAge(
            String patchDate
    ) {

        if (patchDate == null
                || !patchDate.matches("\\d{4}-\\d{2}-\\d{2}")) {

            return -1;
        }

        try {

            SimpleDateFormat format =
                    new SimpleDateFormat(
                            "yyyy-MM-dd",
                            Locale.US
                    );

            format.setLenient(false);

            format.setTimeZone(
                    TimeZone.getTimeZone("UTC")
            );

            Date date =
                    format.parse(patchDate);

            if (date == null) {

                return -1;
            }

            long difference =
                    System.currentTimeMillis()
                            - date.getTime();

            if (difference < 0) {

                return -1;
            }

            return difference / DAY_MS;

        } catch (Exception exception) {

            return -1;
        }
    }

    // =====================================
    // SECURITY STATUS EVALUATION
    // =====================================

    private static String calculateOverallStatus(
            List<SecurityAlert> alerts
    ) {

        boolean mediumRisk = false;
        boolean informationAlert = false;

        for (SecurityAlert alert : alerts) {

            if ("HIGH".equals(alert.severity)) {

                return "Action required";
            }

            if ("MEDIUM".equals(alert.severity)) {

                mediumRisk = true;
            }

            if ("INFO".equals(alert.severity)) {

                informationAlert = true;
            }
        }

        if (mediumRisk) {

            return "Attention needed";
        }

        if (informationAlert) {

            return "Review recommended";
        }

        return "No issues detected";
    }
}
