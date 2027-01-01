package com.bithextransit.data.network;

import com.bithextransit.domain.model.EtaDetail;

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

public class EtaService {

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

    public interface Callback {
        void onSuccess(List<BusEtaEntry> entries);
        void onError(Exception e);
    }

    public static class BusEtaEntry {
        public String routeCode;
        public Integer routeType;   
        public String direction;
        public String originationName;
        public String destinationName;
        public String order;
        public String errorText;
        public List<EtaDetail> details;
    }

    public static void fetchBusEta(final int stationCode, final File logDir, final Callback callback) {
        if (android.os.Build.VERSION.SDK_INT < 16) {
            log(logDir, "ETA skipped: API " + android.os.Build.VERSION.SDK_INT + " has no TLS 1.2");
            if (callback != null) {
                callback.onError(new Exception("این دستگاه از اتصال به سرور پشتیبانی نمیکند"));
            }
            return;
        }
new Thread(new Runnable() {
            @Override
            public void run() {
                long t0 = System.currentTimeMillis();
                try {
                    log(logDir, "ETA request station=" + stationCode + " base=" + BASE);

                    JSONObject body = new JSONObject();
                    body.put("BusStopCode", String.valueOf(stationCode));
                    RequestBody reqBody = RequestBody.create(JSON_TYPE, body.toString());
                    Request request = new Request.Builder()
                            .url(BASE + "BusStopETA")
                            .post(reqBody)
                            .addHeader("Accept", "application/json")
                            .addHeader("User-Agent", "okhttp/3.12.13")
                            .build();

                    Response response = getClient().newCall(request).execute();
                    int code = response.code();
                    long elapsed = System.currentTimeMillis() - t0;
                    log(logDir, "HTTP " + code + " in " + elapsed + "ms");

                    if (!response.isSuccessful()) {
                        if (response.body() != null) {
                            String err = response.body().string();
                            log(logDir, "err body: " + (err.length() > 200 ? err.substring(0, 200) : err));
                        }
                        callback.onError(new Exception("HTTP " + code));
                        return;
                    }

                    if (response.body() == null) {
                        callback.onError(new Exception("Empty body"));
                        return;
                    }
                    String json = response.body().string();
                    log(logDir, "response len=" + json.length()
                            + " preview=" + (json.length() > 250 ? json.substring(0, 250) : json));

                    JSONArray arr = null;
                    String trimmed = json.trim();
                    if (trimmed.startsWith("[")) {
                        arr = new JSONArray(trimmed);
                    } else if (trimmed.startsWith("{")) {
                        JSONObject obj = new JSONObject(trimmed);
                        arr = obj.optJSONArray("Data");
                        if (arr == null) arr = obj.optJSONArray("data");
                    }

                    List<BusEtaEntry> entries = new ArrayList<BusEtaEntry>();
                    if (arr != null) {
                        for (int i = 0; i < arr.length(); i++) {
                            JSONObject o = arr.getJSONObject(i);
                            BusEtaEntry e = new BusEtaEntry();
                            e.routeCode = o.optString("RouteCode", null);
                            e.routeType = o.has("RouteType") && !o.isNull("RouteType") ? o.optInt("RouteType", -1) : null;
                            e.direction = o.optString("Direction", null);
                            e.originationName = o.optString("OriginationName", null);
                            e.destinationName = o.optString("DestinationName", null);
                            e.order = o.optString("Order", null);
                            e.errorText = o.optString("ErrorText", null);

                            JSONArray det = o.optJSONArray("Details");
                            if (det != null) {
                                e.details = new ArrayList<EtaDetail>();
                                for (int j = 0; j < det.length(); j++) {
                                    JSONObject d = det.getJSONObject(j);
                                    EtaDetail ed = new EtaDetail();
                                    ed.setEta(d.optString("ETA", null));
                                    ed.setEtaValue(d.optInt("ETAValue", -1));
                                    ed.setEtaValueText(d.optString("ETAValueText", null));
                                    ed.setNickName(d.optString("NickName", null));
                                    e.details.add(ed);
                                }
                            }
                            entries.add(e);
                        }
                    }

                    log(logDir, "parsed " + entries.size() + " entries");
                    callback.onSuccess(entries);
                } catch (Exception ex) {
                    log(logDir, "EXCEPTION " + ex.getClass().getSimpleName() + ": " + ex.getMessage());
                    callback.onError(ex);
                }
            }
        }, "eta-fetch").start();
    }

    private static void log(File logDir, String msg) {
        try {
            File f = new File(logDir, "eta_diag.txt");
            FileWriter w = new FileWriter(f, true);
            w.write(new SimpleDateFormat("HH:mm:ss", Locale.US).format(new Date()) + " " + msg + "\n");
            w.close();
        } catch (Exception ignored) {
        }
    }

    



    public static int fetchBusEtaSync(int stationCode, String routeCode, File logDir) {
        try {
            JSONObject body = new JSONObject();
            body.put("BusStopCode", String.valueOf(stationCode));
            RequestBody reqBody = RequestBody.create(JSON_TYPE, body.toString());
            Request request = new Request.Builder()
                    .url(BASE + "BusStopETA")
                    .post(reqBody)
                    .addHeader("Accept", "application/json")
                    .addHeader("User-Agent", "okhttp/3.12.13")
                    .build();

            Response response = getClient().newCall(request).execute();
            if (!response.isSuccessful() || response.body() == null) {
                log(logDir, "ETA sync: HTTP " + response.code());
                return -1;
            }
            String json = response.body().string();
            JSONArray arr = null;
            String trimmed = json.trim();
            if (trimmed.startsWith("[")) arr = new JSONArray(trimmed);
            else if (trimmed.startsWith("{")) {
                JSONObject o = new JSONObject(trimmed);
                arr = o.optJSONArray("Data");
            }
            if (arr == null) return -1;

            for (int i = 0; i < arr.length(); i++) {
                JSONObject o = arr.getJSONObject(i);
                String rc = o.optString("RouteCode", null);
                if (rc == null || !rc.equals(routeCode)) continue;
                JSONArray det = o.optJSONArray("Details");
                if (det != null && det.length() > 0) {
                    JSONObject d = det.getJSONObject(0);
                    int val = d.optInt("ETAValue", -1);
                    if (val >= 0) {
                        log(logDir, "ETA sync: route=" + rc + " value=" + val + " min");
                        return val * 60;
                    }
                }
            }
            return -1;
        } catch (Throwable t) {
            log(logDir, "ETA sync EXCEPTION: " + t.getMessage());
            return -1;
        }
    }
}
