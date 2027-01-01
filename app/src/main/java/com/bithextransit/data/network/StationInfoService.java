package com.bithextransit.data.network;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.File;
import java.io.FileWriter;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.TimeUnit;

import okhttp3.MediaType;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.RequestBody;
import okhttp3.Response;

public class StationInfoService {

    private static final String BASE = "https://application2.irantracking.com/modsapi/api/PublicTransport/";
    private static final MediaType JSON_TYPE = MediaType.parse("application/json; charset=utf-8");

    private static OkHttpClient client;

    private static synchronized OkHttpClient getClient() {
        if (client != null) return client;
        OkHttpClient.Builder b = new OkHttpClient.Builder()
                .connectTimeout(15, TimeUnit.SECONDS)
                .readTimeout(20, TimeUnit.SECONDS)
                .followRedirects(true)
                .followSslRedirects(true);

        
        
        
        try {
            okhttp3.ConnectionSpec cs = new okhttp3.ConnectionSpec.Builder(okhttp3.ConnectionSpec.MODERN_TLS)
                    .tlsVersions(okhttp3.TlsVersion.TLS_1_0,
                                 okhttp3.TlsVersion.TLS_1_1,
                                 okhttp3.TlsVersion.TLS_1_2)
                    .allEnabledCipherSuites()
                    .build();
            b.connectionSpecs(java.util.Arrays.asList(cs, okhttp3.ConnectionSpec.CLEARTEXT));
        } catch (Throwable ignored) {}

        client = b.build();
        return client;
    }

    public interface Callback<T> {
        void onSuccess(T result);
        void onError(Exception e);
    }

    public static class Feature {
        public String key;
        public String value;
    }

    public static class Poi {
        public String name;
        public String category;
        public String subCategory;
        public double lat;
        public double lon;
    }

    public static void fetchFeatures(final int stationCode, final File logDir,
                                     final Callback<List<Feature>> cb) {
        if (android.os.Build.VERSION.SDK_INT < 16) {
            if (cb != null) {
                cb.onError(new Exception("این دستگاه از اتصال به سرور پشتیبانی نمیکند"));
            }
            return;
        }

        new Thread(new Runnable() {
            @Override public void run() {
                try {
                    JSONObject body = new JSONObject();
                    body.put("BusStopCode", String.valueOf(stationCode));
                    String json = post("BusStopFeatures", body.toString(), logDir);
                    List<Feature> list = new ArrayList<Feature>();
                    JSONObject root = new JSONObject(json);
                    JSONArray arr = root.optJSONArray("Features");
                    if (arr != null) {
                        for (int i = 0; i < arr.length(); i++) {
                            JSONObject o = arr.getJSONObject(i);
                            Feature f = new Feature();
                            f.key = o.optString("Key", null);
                            f.value = o.optString("Value", null);
                            if (f.key != null && !f.key.isEmpty()) list.add(f);
                        }
                    }
                    log(logDir, "features: " + list.size() + " items");
                    cb.onSuccess(list);
                } catch (Exception e) {
                    log(logDir, "features error: " + e.getMessage());
                    cb.onError(e);
                }
            }
        }, "features-fetch").start();
    }

    public static void fetchPois(final int stationCode, final File logDir,
                                 final Callback<List<Poi>> cb) {
        if (android.os.Build.VERSION.SDK_INT < 16) {
            if (cb != null) {
                cb.onError(new Exception("این دستگاه از اتصال به سرور پشتیبانی نمیکند"));
            }
            return;
        }

        new Thread(new Runnable() {
            @Override public void run() {
                try {
                    JSONObject body = new JSONObject();
                    body.put("BusStopCode", String.valueOf(stationCode));
                    String json = post("BusStopNearPOIs", body.toString(), logDir);
                    List<Poi> list = new ArrayList<Poi>();
                    String trimmed = json.trim();
                    JSONArray arr;
                    if (trimmed.startsWith("[")) {
                        arr = new JSONArray(trimmed);
                    } else {
                        arr = new JSONObject(trimmed).optJSONArray("Data");
                    }
                    if (arr != null) {
                        for (int i = 0; i < arr.length(); i++) {
                            JSONObject o = arr.getJSONObject(i);
                            Poi p = new Poi();
                            p.name = o.optString("POIName", null);
                            p.category = o.optString("POICategory", null);
                            p.subCategory = o.optString("POISubCategory", null);
                            p.lat = o.optDouble("Latitude", 0);
                            p.lon = o.optDouble("Longitude", 0);
                            if (p.name != null && !p.name.isEmpty()) list.add(p);
                        }
                    }
                    log(logDir, "pois: " + list.size() + " items");
                    cb.onSuccess(list);
                } catch (Exception e) {
                    log(logDir, "pois error: " + e.getMessage());
                    cb.onError(e);
                }
            }
        }, "pois-fetch").start();
    }

    private static String post(String endpoint, String body, File logDir) throws Exception {
        RequestBody reqBody = RequestBody.create(JSON_TYPE, body);
        Request request = new Request.Builder()
                .url(BASE + endpoint)
                .post(reqBody)
                .addHeader("Accept", "application/json")
                .addHeader("User-Agent", "okhttp/3.12.13")
                .build();
        Response response = getClient().newCall(request).execute();
        int code = response.code();
        log(logDir, endpoint + " HTTP " + code);
        if (!response.isSuccessful() || response.body() == null) {
            throw new Exception("HTTP " + code);
        }
        String s = response.body().string();
        log(logDir, endpoint + " len=" + s.length());
        return s;
    }

    private static void log(File logDir, String msg) {
        try {
            File f = new File(logDir, "station_info_diag.txt");
            FileWriter w = new FileWriter(f, true);
            w.write(new SimpleDateFormat("HH:mm:ss", Locale.US).format(new Date()) + " " + msg + "\n");
            w.close();
        } catch (Exception ignored) {}
    }
}
