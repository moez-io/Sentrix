package com.moez.sentrix;

import android.content.Context;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.net.ConnectivityManager;
import android.net.LinkAddress;
import android.net.LinkProperties;
import android.net.Network;
import android.net.NetworkCapabilities;
import android.net.ProxyInfo;
import android.net.RouteInfo;
import android.net.Uri;
import android.os.Build;

import java.io.IOException;
import java.io.InputStream;
import java.net.InetAddress;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

public final class AdvancedSecurityEngine {

    private AdvancedSecurityEngine() {
    }

    public static final long MAX_HASH_SIZE =
            200L * 1024 * 1024;

    // =====================================
    // NETWORK SECURITY ANALYZER
    // =====================================

    public static String inspectNetwork(Context context) {

        ConnectivityManager manager =
                (ConnectivityManager) context.getSystemService(
                        Context.CONNECTIVITY_SERVICE
                );

        if (manager == null) {
            return "Network service unavailable.";
        }

        Network network = manager.getActiveNetwork();

        if (network == null) {
            return "NETWORK OFFLINE\n\nNo active network connection.";
        }

        NetworkCapabilities capabilities =
                manager.getNetworkCapabilities(network);

        LinkProperties properties =
                manager.getLinkProperties(network);

        StringBuilder report = new StringBuilder();

        report.append("NETWORK SECURITY REPORT\n\n");

        if (capabilities == null) {

            report.append("Connection details unavailable.\n");

        } else {

            List<String> transports = new ArrayList<>();

            if (capabilities.hasTransport(
                    NetworkCapabilities.TRANSPORT_WIFI)) {
                transports.add("Wi-Fi");
            }

            if (capabilities.hasTransport(
                    NetworkCapabilities.TRANSPORT_CELLULAR)) {
                transports.add("Mobile data");
            }

            if (capabilities.hasTransport(
                    NetworkCapabilities.TRANSPORT_ETHERNET)) {
                transports.add("Ethernet");
            }

            boolean vpn = capabilities.hasTransport(
                    NetworkCapabilities.TRANSPORT_VPN
            );

            if (vpn) {
                transports.add("VPN");
            }

            boolean validated = capabilities.hasCapability(
                    NetworkCapabilities.NET_CAPABILITY_VALIDATED
            );

            boolean captivePortal = capabilities.hasCapability(
                    NetworkCapabilities.NET_CAPABILITY_CAPTIVE_PORTAL
            );

            boolean metered = !capabilities.hasCapability(
                    NetworkCapabilities.NET_CAPABILITY_NOT_METERED
            );

            report.append("Connection: ")
                    .append(transports.isEmpty()
                            ? "Other"
                            : transports.toString())
                    .append("\n");

            report.append("Internet: ")
                    .append(validated
                            ? "Validated"
                            : "Not validated")
                    .append("\n");

            report.append("VPN: ")
                    .append(vpn
                            ? "Detected on active network"
                            : "Not detected")
                    .append("\n");

            report.append("Metered connection: ")
                    .append(metered ? "Yes" : "No")
                    .append("\n");

            report.append("Captive portal: ")
                    .append(captivePortal
                            ? "Detected"
                            : "Not detected")
                    .append("\n");

            report.append("Estimated download: ")
                    .append(
                            capabilities.getLinkDownstreamBandwidthKbps()
                    )
                    .append(" Kbps\n");

            report.append("Estimated upload: ")
                    .append(
                            capabilities.getLinkUpstreamBandwidthKbps()
                    )
                    .append(" Kbps\n");

            report.append("\nSECURITY OBSERVATIONS\n");

            if (captivePortal) {
                report.append(
                        "- Verify the network before entering sensitive information.\n"
                );
            }

            if (!validated) {
                report.append(
                        "- Android could not validate internet access.\n"
                );
            }

            if (!vpn) {
                report.append(
                        "- No VPN detected on the active network. This is not automatically a threat.\n"
                );
            }

            if (validated && !captivePortal) {
                report.append(
                        "- Internet access is validated. This does not prove the network is safe.\n"
                );
            }
        }

        if (properties != null) {

            report.append("\nNETWORK INTERFACE\n");

            report.append("Interface: ")
                    .append(properties.getInterfaceName())
                    .append("\n");

            report.append("\nLOCAL IP ADDRESSES\n");

            for (LinkAddress address :
                    properties.getLinkAddresses()) {

                report.append(address.toString())
                        .append("\n");
            }

            if (properties.getLinkAddresses().isEmpty()) {
                report.append("Unavailable\n");
            }

            report.append("\nDNS SERVERS\n");

            for (InetAddress dns :
                    properties.getDnsServers()) {

                report.append(dns.getHostAddress())
                        .append("\n");
            }

            if (properties.getDnsServers().isEmpty()) {
                report.append("Unavailable\n");
            }

            report.append("\nDEFAULT GATEWAYS\n");

            boolean gatewayFound = false;

            for (RouteInfo route : properties.getRoutes()) {

                if (route.isDefaultRoute()
                        && route.getGateway() != null) {

                    report.append(
                            route.getGateway().getHostAddress()
                    ).append("\n");

                    gatewayFound = true;
                }
            }

            if (!gatewayFound) {
                report.append("Not exposed\n");
            }

            if (Build.VERSION.SDK_INT >= 28) {

                report.append("\nPRIVATE DNS\n");

                report.append(
                        properties.isPrivateDnsActive()
                                ? "Active\n"
                                : "Not active on this connection\n"
                );

                String server =
                        properties.getPrivateDnsServerName();

                if (server != null) {

                    report.append("Provider: ")
                            .append(server)
                            .append("\n");
                }
            }

            ProxyInfo proxy = properties.getHttpProxy();

            report.append("\nHTTP PROXY\n");

            if (proxy == null) {

                report.append("Not configured\n");

            } else {

                report.append(proxy.toString())
                        .append("\n");

                report.append(
                        "Verify that the configured proxy is trusted.\n"
                );
            }
        } else {

            report.append(
                    "\nIP and DNS details unavailable.\n"
            );
        }

        report.append(
                "\nNote: Bandwidth values are Android estimates, not measured speed tests."
        );

        return report.toString();
    }

    // =====================================
    // SENSITIVE PERMISSION INDICATORS
    // =====================================

    private static String permissionCategory(String name) {

        switch (name) {

            case "android.permission.CAMERA":
                return "Camera";

            case "android.permission.RECORD_AUDIO":
                return "Microphone";

            case "android.permission.ACCESS_FINE_LOCATION":
            case "android.permission.ACCESS_COARSE_LOCATION":
            case "android.permission.ACCESS_BACKGROUND_LOCATION":
                return "Location";

            case "android.permission.READ_CONTACTS":
            case "android.permission.WRITE_CONTACTS":
                return "Contacts";

            case "android.permission.READ_SMS":
            case "android.permission.RECEIVE_SMS":
            case "android.permission.SEND_SMS":
                return "SMS";

            case "android.permission.READ_CALL_LOG":
            case "android.permission.WRITE_CALL_LOG":
            case "android.permission.CALL_PHONE":
                return "Phone and call information";

            case "android.permission.READ_MEDIA_IMAGES":
            case "android.permission.READ_MEDIA_VIDEO":
            case "android.permission.READ_MEDIA_AUDIO":
            case "android.permission.READ_EXTERNAL_STORAGE":
                return "Media and storage";

            case "android.permission.SYSTEM_ALERT_WINDOW":
                return "Screen overlay (special access)";

            case "android.permission.REQUEST_INSTALL_PACKAGES":
                return "Package installation (special access)";

            case "android.permission.MANAGE_EXTERNAL_STORAGE":
                return "All files (special access)";

            default:
                return null;
        }
    }

    // =====================================
    // INSTALLED APP AUDITOR
    // =====================================

    private static final class AppAudit {

        String name;
        String packageName;
        String details;

        int grantedCount;
        int requestedCount;
    }

    public static String auditApplications(Context context) {

        PackageManager manager =
                context.getPackageManager();

        List<PackageInfo> packages =
                manager.getInstalledPackages(
                        PackageManager.GET_PERMISSIONS
                );

        List<AppAudit> audits = new ArrayList<>();

        int reviewedApps = 0;

        for (PackageInfo info : packages) {

            if (Thread.currentThread().isInterrupted()) {
                throw new IllegalStateException("Audit cancelled.");
            }

            reviewedApps++;

            if (info.requestedPermissions == null) {
                continue;
            }

            StringBuilder details = new StringBuilder();

            int requested = 0;
            int granted = 0;

            for (int i = 0;
                 i < info.requestedPermissions.length;
                 i++) {

                String permission =
                        info.requestedPermissions[i];

                String category =
                        permissionCategory(permission);

                if (category == null) {
                    continue;
                }

                requested++;

                boolean permissionGranted =
                        info.requestedPermissionsFlags != null

                                && i < info.requestedPermissionsFlags.length

                                && (info.requestedPermissionsFlags[i]
                                & PackageInfo.REQUESTED_PERMISSION_GRANTED) != 0;

                boolean specialAccess =
                        category.contains("(special access)");

                if (permissionGranted && !specialAccess) {
                    granted++;
                }

                details.append("  - ")
                        .append(category)
                        .append(": ");

                if (specialAccess) {

                    details.append(
                            "Declared; active access not verified"
                    );

                } else {

                    details.append(
                            permissionGranted
                                    ? "Granted"
                                    : "Not granted"
                    );
                }

                details.append("\n");
            }

            if (requested == 0) {
                continue;
            }

            AppAudit audit = new AppAudit();

            audit.packageName = info.packageName;

            audit.name = info.applicationInfo == null
                    ? info.packageName
                    : manager.getApplicationLabel(
                    info.applicationInfo
            ).toString();

            audit.name = audit.name.replaceAll(
                    "[\\p{Cntrl}\\p{Cf}]",
                    ""
            );

            audit.requestedCount = requested;
            audit.grantedCount = granted;
            audit.details = details.toString();

            audits.add(audit);
        }

        Collections.sort(
                audits,
                (first, second) -> Integer.compare(
                        second.grantedCount,
                        first.grantedCount
                )
        );

        StringBuilder report = new StringBuilder();

        report.append("APP PRIVACY AUDIT\n\n");

        report.append("Visible packages inspected: ")
                .append(reviewedApps)
                .append("\n");

        report.append("Apps with sensitive declarations: ")
                .append(audits.size())
                .append("\n\n");

        for (AppAudit audit : audits) {

            String priority;

            if (audit.grantedCount >= 5) {

                priority = "Higher review priority";

            } else if (audit.grantedCount >= 2) {

                priority = "Review recommended";

            } else {

                priority = "Fewer granted indicators";
            }

            report.append(audit.name)
                    .append("\n");

            report.append(audit.packageName)
                    .append("\n");

            report.append(priority)
                    .append("\n");

            report.append("Sensitive declarations: ")
                    .append(audit.requestedCount)
                    .append("\n");

            report.append("Granted indicators: ")
                    .append(audit.grantedCount)
                    .append("\n");

            report.append(audit.details)
                    .append("\n");
        }

        report.append(
                "Permission indicators are not evidence of malware or tracking. Review whether each permission is appropriate for the app's purpose.\n"
        );

        report.append(
                "Android package visibility restrictions may limit results."
        );

        return report.toString();
    }

    // =====================================
    // SHA-256 FILE HASH GENERATOR
    // =====================================

    public static String calculateSHA256(
            Context context,
            Uri uri
    ) throws IOException, GeneralSecurityException {

        if (uri == null) {
            throw new IOException("No file selected.");
        }

        MessageDigest digest =
                MessageDigest.getInstance("SHA-256");

        long total = 0;

        try (InputStream input =
                     context.getContentResolver()
                             .openInputStream(uri)) {

            if (input == null) {
                throw new IOException("Unable to read file.");
            }

            byte[] buffer = new byte[16384];

            int count;

            while ((count = input.read(buffer)) != -1) {

                if (Thread.currentThread().isInterrupted()) {
                    throw new IOException("Hashing cancelled.");
                }

                total += count;

                if (total > MAX_HASH_SIZE) {
                    throw new IOException(
                            "File exceeds the 200 MiB limit."
                    );
                }

                digest.update(buffer, 0, count);
            }
        }

        byte[] hash = digest.digest();

        StringBuilder hex = new StringBuilder(64);

        for (byte value : hash) {

            hex.append(
                    String.format(
                            Locale.US,
                            "%02x",
                            value & 0xff
                    )
            );
        }

        return hex.toString();
    }

    // =====================================
    // OFFLINE PASSWORD ANALYZER
    // =====================================

    public static String analyzePassword(CharSequence password) {

        if (password == null || password.length() == 0) {

            return "Enter a sample password first.";
        }

        int length = password.length();

        boolean lower = false;
        boolean upper = false;
        boolean digit = false;
        boolean symbol = false;

        int repeatedRun = 1;
        int longestRun = 1;

        for (int i = 0; i < length; i++) {

            char character = password.charAt(i);

            if (Character.isLowerCase(character)) {
                lower = true;
            } else if (Character.isUpperCase(character)) {
                upper = true;
            } else if (Character.isDigit(character)) {
                digit = true;
            } else if (!Character.isWhitespace(character)) {
                symbol = true;
            }

            if (i > 0 && character == password.charAt(i - 1)) {

                repeatedRun++;

                longestRun = Math.max(
                        longestRun,
                        repeatedRun
                );

            } else {

                repeatedRun = 1;
            }
        }

        int variety = (lower ? 1 : 0)
                + (upper ? 1 : 0)
                + (digit ? 1 : 0)
                + (symbol ? 1 : 0);

        boolean predictable = false;

        String[] patterns = {
                "password", "123456", "qwerty",
                "admin", "abc123", "letmein"
        };

        for (String pattern : patterns) {

            if (containsIgnoreCase(password, pattern)) {
                predictable = true;
                break;
            }
        }

        int score = Math.min(
                75,
                length * 4
        ) + Math.min(25, variety * 6);

        if (length < 12) {
            score = Math.min(score, 49);
        }

        if (predictable) {
            score = Math.min(score, 25);
        }

        if (longestRun >= 4) {
            score = Math.min(score, 40);
        }

        if (variety == 1 && length < 20) {
            score = Math.min(score, 59);
        }

        String level = score >= 80
                ? "Higher estimated strength"
                : score >= 50
                  ? "Moderate"
                  : "Weak";

        StringBuilder report = new StringBuilder();

        report.append("PASSWORD ASSESSMENT\n\n");

        report.append("Estimated score: ")
                .append(score)
                .append("/100\n");

        report.append("Assessment: ")
                .append(level)
                .append("\n\n");

        report.append("Length: ")
                .append(length)
                .append(" characters\n");

        report.append("Character categories: ")
                .append(variety)
                .append("/4\n");

        report.append("Common pattern detected: ")
                .append(predictable ? "Yes" : "No")
                .append("\n");

        report.append("Repeated character pattern: ")
                .append(longestRun >= 4 ? "Yes" : "No")
                .append("\n");

        report.append(
                "\nRECOMMENDATION\nUse a unique, long password or randomly generated passphrase. Enable multi-factor authentication where available."
        );

        report.append(
                "\n\nThis is a local heuristic, not a breached-password check or measured cracking resistance."
        );

        return report.toString();
    }

    private static boolean containsIgnoreCase(
            CharSequence value,
            String pattern
    ) {

        for (int i = 0;
             i <= value.length() - pattern.length();
             i++) {

            boolean matches = true;

            for (int j = 0; j < pattern.length(); j++) {

                if (Character.toLowerCase(value.charAt(i + j))
                        != pattern.charAt(j)) {

                    matches = false;
                    break;
                }
            }

            if (matches) {
                return true;
            }
        }

        return false;
    }
}
