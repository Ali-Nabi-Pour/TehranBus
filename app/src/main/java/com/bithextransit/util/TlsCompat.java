package com.bithextransit.util;

import android.os.Build;

import java.security.KeyStore;

import javax.net.ssl.SSLContext;
import javax.net.ssl.SSLSocketFactory;
import javax.net.ssl.TrustManager;
import javax.net.ssl.TrustManagerFactory;
import javax.net.ssl.X509TrustManager;

public final class TlsCompat {
    private static SSLSocketFactory cachedFactory;
    private static X509TrustManager cachedTrustManager;
    private static boolean tried = false;

    private TlsCompat() {}

    public static synchronized SSLSocketFactory getSocketFactory() {
        ensureInit();
        return cachedFactory;
    }

    public static synchronized X509TrustManager getTrustManager() {
        ensureInit();
        return cachedTrustManager;
    }

    private static void ensureInit() {
        if (tried) return;
        tried = true;
        if (Build.VERSION.SDK_INT < 16) return;
        try {
            TrustManager[] tms = defaultTrustManagers();
            SSLContext ctx = SSLContext.getInstance("TLSv1.2");
            ctx.init(null, tms, null);
            cachedFactory = ctx.getSocketFactory();
            cachedTrustManager = pickX509(tms);
        } catch (Throwable ignored) {}
    }

    private static TrustManager[] defaultTrustManagers() {
        try {
            TrustManagerFactory tmf = TrustManagerFactory.getInstance(
                    TrustManagerFactory.getDefaultAlgorithm());
            tmf.init((KeyStore) null);
            return tmf.getTrustManagers();
        } catch (Throwable t) {
            return null;
        }
    }

    private static X509TrustManager pickX509(TrustManager[] tms) {
        if (tms == null) return null;
        for (TrustManager tm : tms) {
            if (tm instanceof X509TrustManager) return (X509TrustManager) tm;
        }
        return null;
    }

    public static boolean isAvailable() {
        return getSocketFactory() != null;
    }
}
