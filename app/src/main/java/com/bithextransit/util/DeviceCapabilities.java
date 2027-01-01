package com.bithextransit.util;

import android.app.ActivityManager;
import android.content.Context;

public class DeviceCapabilities {

    public static long getFreeBytes(Context ctx) {
        try { return ctx.getFilesDir().getUsableSpace(); }
        catch (Throwable t) { return -1; }
    }

    public static int getFreeMB(Context ctx) {
        long b = getFreeBytes(ctx);
        return b > 0 ? (int)(b / (1024 * 1024)) : -1;
    }

    public static int getApiLevel() {
        return android.os.Build.VERSION.SDK_INT;
    }

    public static int getTotalRamMB(Context ctx) {
        try {
            ActivityManager am = (ActivityManager) ctx.getSystemService(Context.ACTIVITY_SERVICE);
            ActivityManager.MemoryInfo mi = new ActivityManager.MemoryInfo();
            am.getMemoryInfo(mi);
            return (int)(mi.totalMem / (1024 * 1024));
        } catch (Throwable t) { return -1; }
    }

    
    public static int recommendZoomMax(Context ctx) {
        int freeMB = getFreeMB(ctx);
        int api = getApiLevel();
        if (freeMB >= 0 && freeMB < 5) return 12;
        if (api < 21) return 12;  
        if (freeMB >= 0 && freeMB < 30) return 13;
        return 14;
    }

    public static String recommendDescription(Context ctx) {
        int z = recommendZoomMax(ctx);
        int freeMB = getFreeMB(ctx);
        int api = getApiLevel();
        if (freeMB >= 0 && freeMB < 5) return "فضای کم (" + freeMB + "MB) — سبک توصیه می‌شود";
        if (api < 21) return "اندروید " + api + " — TLS 1.2 ممکن است ناموفق باشد. سبک یا متوسط";
        if (freeMB >= 0 && freeMB < 30) return freeMB + "MB فضا — متوسط توصیه می‌شود";
        return "کامل — بهترین کیفیت";
    }
}
