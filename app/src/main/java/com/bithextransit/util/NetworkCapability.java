package com.bithextransit.util;

import android.os.Build;

public final class NetworkCapability {
    private NetworkCapability() {}

    
    public static boolean canUseTls12() {
        return Build.VERSION.SDK_INT >= 16;
    }

    public static boolean canUseOnlineDownload() {
        return canUseTls12() && TlsCompat.isAvailable();
    }

    public static String getUnavailableReason() {
        if (Build.VERSION.SDK_INT < 16) {
            return "این دستگاه (اندروید " + Build.VERSION.SDK_INT + ") از TLS 1.2 پشتیبانی نمی‌کند. " +
                   "لطفاً از حالت آفلاین (کاشی‌های از پیش دانلود شده) استفاده کنید.";
        }
        if (!TlsCompat.isAvailable()) {
            return "امکان اتصال امن به سرور وجود ندارد. لطفاً از حالت آفلاین استفاده کنید.";
        }
        return null;
    }
}
