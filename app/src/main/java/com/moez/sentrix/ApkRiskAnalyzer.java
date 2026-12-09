package com.moez.sentrix;

import android.content.Context;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.os.Build;

import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

public final class ApkRiskAnalyzer {

    private ApkRiskAnalyzer() {
    }

    private static final long MAX_FILE_SIZE =
            200L * 1024 * 1024;

    // =====================================
    // ANALYSIS RESULT
    // =====================================

    public static final class Result {

        public final String appName;
        public final String packageName;
        public final String versionName;

        public final long versionCode;
        public final long fileSize;

        public final int targetSdk;
        public final int score;
        public final int permissionCount;

        public final String sha256;
        public final String riskLevel;
        public final String recommendation;

        public final List<String> permissions;
        public final List<String> indicators;

        private Result(
                String appName,
                String packageName,
                String versionName,
                long versionCode,
                long fileSize,
                int targetSdk,
                int score,
                String sha256,
                String riskLevel,
                String recommendation,
                List<String> permissions,
                List<String> indicators
        ) {

            this.appName = appName;
            this.packageName = packageName;
            this.versionName = versionName;

            this.versionCode = versionCode;
            this.fileSize = fileSize;

            this.targetSdk = targetSdk;
            this.score = score;
            this.sha256 = sha256;

            this.riskLevel = riskLevel;
            this.recommendation = recommendation;

            this.permissionCount =
                    permissions.size();

            this.permissions =
                    Collections.unmodifiableList(
                            new ArrayList<>(permissions)
                    );

            this.indicators =
                    Collections.unmodifiableList(
                            new ArrayList<>(indicators)
                    );
        }
    }

    // =====================================
    // ANALYZE APK FILE
    // =====================================

    @SuppressWarnings("deprecation")
    public static Result analyze(
            Context context,
            File apkFile
    ) throws IOException {

        // Validate selected file.

        if (apkFile == null
                || !apkFile.isFile()
                || !apkFile.canRead()) {

            throw new IOException(
                    "APK file is unavailable."
            );
        }

        long fileSize = apkFile.length();

        if (fileSize <= 0) {

            throw new IOException(
                    "Selected file is empty."
            );
        }

        if (fileSize > MAX_FILE_SIZE) {

            throw new IOException(
                    "APK exceeds the 200 MB scan limit."
            );
        }

        PackageManager packageManager =
                context.getPackageManager();

        // Read APK information without installing.

        PackageInfo packageInfo;

        try {

            packageInfo =
                    packageManager.getPackageArchiveInfo(

                            apkFile.getAbsolutePath(),

                            PackageManager.GET_PERMISSIONS
                    );

        } catch (RuntimeException exception) {

            throw new IOException(
                    "Unable to read APK information.",
                    exception
            );
        }

        if (packageInfo == null
                || packageInfo.applicationInfo == null) {

            throw new IOException(
                    "Invalid or unsupported APK file."
            );
        }

        ApplicationInfo appInfo =
                packageInfo.applicationInfo;

        appInfo.sourceDir =
                apkFile.getAbsolutePath();

        appInfo.publicSourceDir =
                apkFile.getAbsolutePath();

        // =================================
        // APPLICATION INFORMATION
        // =================================

        String packageName =
                packageInfo.packageName;

        String appName = packageName;

        try {

            CharSequence label =
                    packageManager.getApplicationLabel(
                            appInfo
                    );

            if (label != null
                    && label.length() > 0) {

                appName = label.toString();
            }

        } catch (RuntimeException ignored) {
        }

        String versionName =
                packageInfo.versionName == null
                        ? "Unknown"
                        : packageInfo.versionName;

        long versionCode;

        if (Build.VERSION.SDK_INT >= 28) {

            versionCode =
                    packageInfo.getLongVersionCode();

        } else {

            versionCode =
                    packageInfo.versionCode;
        }

        int targetSdk =
                appInfo.targetSdkVersion;

        // =================================
        // EXTRACT REQUESTED PERMISSIONS
        // =================================

        Set<String> uniquePermissions =
                new LinkedHashSet<>();

        if (packageInfo.requestedPermissions != null) {

            for (String permission :
                    packageInfo.requestedPermissions) {

                if (permission != null) {

                    uniquePermissions.add(permission);
                }
            }
        }

        List<String> permissions =
                new ArrayList<>(uniquePermissions);

        List<String> indicators =
                new ArrayList<>();

        int score = 0;

        // =================================
        // PERMISSION RISK ANALYSIS
        // =================================

        for (String permission : permissions) {

            score += analyzePermission(
                    permission,
                    indicators
            );
        }

        // =================================
        // DEBUGGABLE APPLICATION CHECK
        // =================================

        if ((appInfo.flags
                & ApplicationInfo.FLAG_DEBUGGABLE) != 0) {

            score += 10;

            indicators.add(
                    "Application is marked as debuggable."
            );
        }

        // Maximum risk score.

        score = Math.min(score, 100);

        // =================================
        // SHA-256 APK FINGERPRINT
        // =================================

        String sha256 = calculateSha256(apkFile);

        // =================================
        // RISK CLASSIFICATION
        // =================================

        String riskLevel;
        String recommendation;

        if (score >= 60) {

            riskLevel = "HIGH RISK";

            recommendation =
                    "Multiple or powerful sensitive "
                            + "capabilities were detected. "
                            + "Verify the source and purpose "
                            + "of this application before installing.";

        } else if (score >= 30) {

            riskLevel = "SUSPICIOUS";

            recommendation =
                    "Review the requested permissions "
                            + "and verify that they match "
                            + "the application's intended purpose.";

        } else {

            riskLevel = "LOW INDICATED RISK";

            recommendation =
                    "Few weighted risk indicators "
                            + "were detected. This does not "
                            + "guarantee application safety.";
        }

        if (indicators.isEmpty()) {

            indicators.add(
                    "No matching permission risk "
                            + "indicators were detected."
            );
        }

        return new Result(

                appName,

                packageName,

                versionName,

                versionCode,

                fileSize,

                targetSdk,

                score,

                sha256,

                riskLevel,

                recommendation,

                permissions,

                indicators
        );
    }

    // =====================================
    // PERMISSION DETECTION RULES
    // =====================================

    private static int analyzePermission(
            String permission,
            List<String> indicators
    ) {

        switch (permission) {

            // SMS PERMISSIONS

            case "android.permission.SEND_SMS":

                indicators.add(
                        "Requests permission to send SMS."
                );

                return 30;

            case "android.permission.READ_SMS":

                indicators.add(
                        "Requests access to SMS messages."
                );

                return 25;

            case "android.permission.RECEIVE_SMS":

                indicators.add(
                        "Requests permission to receive SMS."
                );

                return 15;

            // CALL PERMISSIONS

            case "android.permission.READ_CALL_LOG":

                indicators.add(
                        "Requests access to call history."
                );

                return 20;

            case "android.permission.WRITE_CALL_LOG":

                indicators.add(
                        "Requests permission to modify call logs."
                );

                return 20;

            case "android.permission.CALL_PHONE":

                indicators.add(
                        "Requests permission to initiate calls."
                );

                return 15;

            // PERSONAL DATA

            case "android.permission.READ_CONTACTS":

                indicators.add(
                        "Requests access to private contacts."
                );

                return 10;

            case "android.permission.WRITE_CONTACTS":

                indicators.add(
                        "Requests permission to modify contacts."
                );

                return 10;

            // MICROPHONE AND CAMERA

            case "android.permission.RECORD_AUDIO":

                indicators.add(
                        "Requests microphone access."
                );

                return 10;

            case "android.permission.CAMERA":

                indicators.add(
                        "Requests camera access."
                );

                return 10;

            // LOCATION

            case "android.permission.ACCESS_FINE_LOCATION":

                indicators.add(
                        "Requests precise location access."
                );

                return 10;

            case "android.permission.ACCESS_COARSE_LOCATION":

                indicators.add(
                        "Requests approximate location access."
                );

                return 5;

            case "android.permission.ACCESS_BACKGROUND_LOCATION":

                indicators.add(
                        "Requests location access in the background."
                );

                return 20;

            // DISPLAY OVER OTHER APPS

            case "android.permission.SYSTEM_ALERT_WINDOW":

                indicators.add(
                        "Requests permission to display "
                                + "content over other applications."
                );

                return 25;

            // APK INSTALLATION

            case "android.permission.REQUEST_INSTALL_PACKAGES":

                indicators.add(
                        "Requests ability to initiate "
                                + "installation of other applications."
                );

                return 25;

            // FILE ACCESS

            case "android.permission.MANAGE_EXTERNAL_STORAGE":

                indicators.add(
                        "Requests broad shared storage access."
                );

                return 20;

            // APPLICATION VISIBILITY

            case "android.permission.QUERY_ALL_PACKAGES":

                indicators.add(
                        "Requests broad visibility "
                                + "of installed applications."
                );

                return 10;

            // DEVICE RESTART

            case "android.permission.RECEIVE_BOOT_COMPLETED":

                indicators.add(
                        "Requests notification when "
                                + "the device finishes booting."
                );

                return 5;

            default:

                return 0;
        }
    }

    // =====================================
    // SHA-256 FINGERPRINT GENERATOR
    // =====================================

    private static String calculateSha256(
            File file
    ) throws IOException {

        try {

            MessageDigest digest =
                    MessageDigest.getInstance("SHA-256");

            byte[] buffer =
                    new byte[8192];

            long totalBytes = 0;

            try (FileInputStream stream =
                         new FileInputStream(file)) {

                int bytesRead;

                while ((bytesRead =
                        stream.read(buffer)) != -1) {

                    totalBytes += bytesRead;

                    if (totalBytes > MAX_FILE_SIZE) {

                        throw new IOException(
                                "APK exceeds the scan limit."
                        );
                    }

                    digest.update(
                            buffer,
                            0,
                            bytesRead
                    );
                }
            }

            byte[] hash = digest.digest();

            StringBuilder result =
                    new StringBuilder(64);

            char[] hex =
                    "0123456789abcdef".toCharArray();

            for (byte value : hash) {

                int number = value & 0xFF;

                result.append(hex[number >>> 4]);

                result.append(hex[number & 0x0F]);
            }

            return result.toString();

        } catch (NoSuchAlgorithmException exception) {

            throw new IOException(
                    "Unable to generate SHA-256 fingerprint.",
                    exception
            );
        }
    }
}
