package com.moez.sentrix;

import android.content.Context;
import android.net.ConnectivityManager;
import android.net.LinkAddress;
import android.net.LinkProperties;
import android.net.Network;
import android.net.NetworkCapabilities;
import android.net.Uri;
import android.os.Build;
import android.os.SystemClock;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.InetAddress;
import java.nio.charset.StandardCharsets;
import java.text.DateFormat;
import java.util.Date;
import java.util.Locale;

public final class DefensiveTerminalEngine {

    private DefensiveTerminalEngine() {
    }

    private static final int MAX_LOG_SIZE = 1024 * 1024;

    public static final String HELP =
            "SENTRIX DEFENSIVE COMMANDS\n\n"
                    + "help       Available commands\n"
                    + "whoami     Terminal identity\n"
                    + "sysinfo    Device information\n"
                    + "uptime     Device uptime\n"
                    + "date       Current date and time\n"
                    + "security   Device security check\n"
                    + "network    Network security report\n"
                    + "ip addr    Local IP addresses\n"
                    + "dns        DNS server information\n"
                    + "vpn        VPN status\n"
                    + "apps       Application privacy audit\n"
                    + "sha256     File fingerprint\n"
                    + "logscan    Inspect selected text logs\n"
                    + "history    Session command history\n"
                    + "clear      Clear terminal\n"
                    + "exit       Close terminal\n\n"
                    + "Only approved defensive commands are supported.";

    // =====================================
    // MAIN COMMAND ROUTER
    // =====================================

    public static String execute(
            Context context,
            String command
    ) throws Exception {

        switch (command) {

            case "help":
                return HELP;

            case "whoami":
                return "Application: Sentrix\n"
                        + "Package: " + context.getPackageName()
                        + "\nAndroid UID: " + android.os.Process.myUid()
                        + "\nAccess: Android application sandbox"
                        + "\nRoot shell: Not available";

            case "sysinfo":
                return systemInfo();

            case "uptime":
                return getUptime();

            case "date":
                return DateFormat.getDateTimeInstance()
                        .format(new Date());

            case "security":
                return inspectSecurity(context);

            case "network":
                return AdvancedSecurityEngine.inspectNetwork(context);

            case "ip addr":
                return getNetworkDetails(context, "ip");

            case "dns":
                return getNetworkDetails(context, "dns");

            case "vpn":
                return getNetworkDetails(context, "vpn");

            case "apps":
                return AdvancedSecurityEngine.auditApplications(context);

            default:
                return "Command not supported. Type help.";
        }
    }

    // =====================================
    // SUPPORTED COMMAND VALIDATION
    // =====================================

    public static boolean isSupported(String command) {

        switch (command) {

            case "help":
            case "whoami":
            case "sysinfo":
            case "uptime":
            case "date":
            case "security":
            case "network":
            case "ip addr":
            case "dns":
            case "vpn":
            case "apps":
            case "sha256":
            case "logscan":
            case "history":
            case "clear":
            case "exit":
                return true;

            default:
                return false;
        }
    }

    // =====================================
    // SYSTEM INFORMATION
    // =====================================

    private static String systemInfo() {

        return "DEVICE INFORMATION\n\n"
                + "Manufacturer: " + Build.MANUFACTURER
                + "\nBrand: " + Build.BRAND
                + "\nModel: " + Build.MODEL
                + "\nAndroid version: " + Build.VERSION.RELEASE
                + "\nAPI level: " + Build.VERSION.SDK_INT
                + "\nSecurity patch: " + Build.VERSION.SECURITY_PATCH
                + "\nArchitecture: "
                + java.util.Arrays.toString(Build.SUPPORTED_ABIS)
                + "\nCPU cores available: "
                + Runtime.getRuntime().availableProcessors();
    }

    // =====================================
    // DEVICE UPTIME
    // =====================================

    private static String getUptime() {

        long seconds =
                SystemClock.elapsedRealtime() / 1000L;

        long days = seconds / 86400;

        long hours = (seconds % 86400) / 3600;

        long minutes = (seconds % 3600) / 60;

        return String.format(
                Locale.US,
                "Device uptime: %d days, %d hours, %d minutes",
                days,
                hours,
                minutes
        );
    }

    // =====================================
    // DEVICE SECURITY
    // =====================================

    private static String inspectSecurity(Context context) {

        LiveShieldEngine.SecuritySnapshot snapshot =
                LiveShieldEngine.inspect(context);

        StringBuilder result =
                new StringBuilder();

        result.append("DEVICE SECURITY REPORT\n\n");

        result.append("Screen lock: ")
                .append(snapshot.deviceLock)
                .append("\n");

        result.append("Android: ")
                .append(snapshot.androidVersion)
                .append("\n");

        result.append("Security patch: ")
                .append(snapshot.securityPatch)
                .append("\n");

        result.append("Patch age: ")
                .append(snapshot.patchAgeDays >= 0
                        ? snapshot.patchAgeDays + " days"
                        : "Unavailable")
                .append("\n");

        result.append("Network: ")
                .append(snapshot.networkType)
                .append("\n");

        result.append("VPN: ")
                .append(snapshot.vpnStatus)
                .append("\n");

        result.append("Status: ")
                .append(snapshot.overallStatus)
                .append("\n");

        result.append("\nSECURITY ALERTS\n");

        if (snapshot.alerts.isEmpty()) {

            result.append(
                    "No alerts from supported checks.\n"
            );

        } else {

            for (LiveShieldEngine.SecurityAlert alert :
                    snapshot.alerts) {

                result.append("\n[")
                        .append(alert.severity)
                        .append("] ")
                        .append(alert.title)
                        .append("\n")
                        .append(alert.description)
                        .append("\n");
            }
        }

        return result.toString();
    }

    // =====================================
    // IP, DNS AND VPN INFORMATION
    // =====================================

    private static String getNetworkDetails(
            Context context,
            String type
    ) {

        ConnectivityManager manager =
                (ConnectivityManager) context.getSystemService(
                        Context.CONNECTIVITY_SERVICE
                );

        if (manager == null) {

            return "Connectivity service unavailable.";
        }

        Network network =
                manager.getActiveNetwork();

        if (network == null) {

            return "No active network connection.";
        }

        // VPN STATUS

        if ("vpn".equals(type)) {

            NetworkCapabilities capabilities =
                    manager.getNetworkCapabilities(network);

            if (capabilities == null) {

                return "VPN status unavailable.";
            }

            boolean vpn = capabilities.hasTransport(
                    NetworkCapabilities.TRANSPORT_VPN
            );

            return vpn

                    ? "VPN detected on the active network."

                    : "No VPN detected on the active network.\n"
                      + "This does not automatically indicate a threat.";
        }

        LinkProperties properties =
                manager.getLinkProperties(network);

        if (properties == null) {

            return "Network properties unavailable.";
        }

        StringBuilder result =
                new StringBuilder();

        // LOCAL IP ADDRESSES

        if ("ip".equals(type)) {

            result.append("LOCAL NETWORK ADDRESSES\n\n");

            result.append("Interface: ")
                    .append(properties.getInterfaceName())
                    .append("\n\n");

            for (LinkAddress address :
                    properties.getLinkAddresses()) {

                result.append(address.toString())
                        .append("\n");
            }

            if (properties.getLinkAddresses().isEmpty()) {

                result.append("No addresses exposed.\n");
            }

            result.append(
                    "\nThese are local addresses, not public IP."
            );

        } else {

            // DNS SERVER INFORMATION

            result.append("DNS CONFIGURATION\n\n");

            for (InetAddress address :
                    properties.getDnsServers()) {

                result.append(address.getHostAddress())
                        .append("\n");
            }

            if (properties.getDnsServers().isEmpty()) {

                result.append("No DNS servers exposed.\n");
            }

            // PRIVATE DNS

            if (Build.VERSION.SDK_INT >= 28) {

                result.append("\nPrivate DNS: ")
                        .append(properties.isPrivateDnsActive()
                                ? "Active"
                                : "Not active");

                String server =
                        properties.getPrivateDnsServerName();

                if (server != null) {

                    result.append("\nProvider: ")
                            .append(server);
                }
            }
        }

        return result.toString();
    }

    // =====================================
    // SHA-256 FILE INTEGRITY
    // =====================================

    public static String hashFile(
            Context context,
            Uri uri
    ) throws Exception {

        return "FILE INTEGRITY REPORT\n\n"

                + "Algorithm: SHA-256\n\n"

                + AdvancedSecurityEngine.calculateSHA256(
                context,
                uri
        )

                + "\n\nCompare with a trusted reference hash.";
    }

    // =====================================
    // BASIC IMPORTED LOG ANALYSIS
    // =====================================

    public static String analyzeLogs(
            Context context,
            Uri uri
    ) throws IOException {

        if (uri == null) {

            throw new IOException(
                    "No log file selected."
            );
        }

        byte[] data;

        try (

                InputStream input =
                        context.getContentResolver()
                                .openInputStream(uri);

                ByteArrayOutputStream output =
                        new ByteArrayOutputStream()

        ) {

            if (input == null) {

                throw new IOException(
                        "Unable to read log file."
                );
            }

            byte[] buffer =
                    new byte[8192];

            int count;

            int total = 0;

            while ((count = input.read(buffer)) != -1) {

                if (Thread.currentThread().isInterrupted()) {

                    throw new IOException(
                            "Analysis cancelled."
                    );
                }

                total += count;

                if (total > MAX_LOG_SIZE) {

                    throw new IOException(
                            "Log exceeds the 1 MiB limit."
                    );
                }

                output.write(
                        buffer,
                        0,
                        count
                );
            }

            data = output.toByteArray();
        }

        String content =
                new String(
                        data,
                        StandardCharsets.UTF_8
                );

        if (content.indexOf('\0') >= 0) {

            throw new IOException(
                    "Select a supported plain-text log file."
            );
        }

        String[] lines =
                content.split("\\r?\\n");

        int totalLines = 0;
        int failedLogin = 0;
        int denied = 0;
        int warning = 0;
        int errors = 0;
        int suspicious = 0;
        int matchedLines = 0;

        // ANALYZE EACH LOG LINE

        for (String line : lines) {

            if (line.trim().isEmpty()) {

                continue;
            }

            totalLines++;

            String value =
                    line.toLowerCase(Locale.ROOT);

            boolean matched = false;

            // FAILED AUTHENTICATION

            if (value.contains("failed login")

                    || value.contains("failed password")

                    || value.contains("authentication failed")

                    || value.contains("login failed")) {

                failedLogin++;

                matched = true;
            }

            // ACCESS DENIED

            if (value.contains("access denied")

                    || value.contains("permission denied")

                    || value.contains("unauthorized")) {

                denied++;

                matched = true;
            }

            // WARNING INDICATORS

            if (value.contains("warning")

                    || value.contains("warn:")) {

                warning++;

                matched = true;
            }

            // ERROR INDICATORS

            if (value.contains("error")

                    || value.contains("critical")) {

                errors++;

                matched = true;
            }

            // THREAT-RELATED INDICATORS

            if (value.contains("malware")

                    || value.contains("phishing")

                    || value.contains("suspicious")

                    || value.contains("brute force")) {

                suspicious++;

                matched = true;
            }

            if (matched) {

                matchedLines++;
            }
        }

        // GENERATE FINAL LOG REPORT

        return "IMPORTED LOG ANALYSIS\n\n"

                + "Non-empty lines: " + totalLines

                + "\nLines with indicators: " + matchedLines

                + "\nFailed-login indicators: " + failedLogin

                + "\nAccess-denied indicators: " + denied

                + "\nWarning indicators: " + warning

                + "\nError indicators: " + errors

                + "\nThreat-related keywords: " + suspicious

                + "\n\nASSESSMENT\n"

                + (matchedLines > 0

                ? "Matching indicators require investigation."

                : "No configured keywords matched.")

                + "\n\nCounts may overlap. Keyword matches are not "

                + "confirmed attacks. Full event correlation belongs "

                + "to the upcoming SOC Center.";
    }
}
