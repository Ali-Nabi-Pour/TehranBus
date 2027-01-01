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

public class StaticTimeService {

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
        void onSuccess(TimetableResult result);
        void onError(Exception e);
    }

    public static class TimetableResult {
        public List<String> normal = new ArrayList<String>();
        public List<String> halfHoliday = new ArrayList<String>();
        public List<String> holiday = new ArrayList<String>();
        public int currentDayType = 0;
        public long validUntil = 0;
        public String usedDirection = null;
        public boolean isEmpty() {
            return normal.isEmpty() && halfHoliday.isEmpty() && holiday.isEmpty();
        }
    }

    


    public static void fetchBusTimetable(final int stationCode, final int routeCode,
                                         final String dbDirection, final File logDir,
                                         final Callback callback) {
        if (android.os.Build.VERSION.SDK_INT < 16) {
            if (callback != null) {
                callback.onError(new Exception("این دستگاه از اتصال به سرور پشتیبانی نمیکند"));
            }
            return;
        }

        new Thread(new Runnable() {
            @Override
            public void run() {
                
                List<String> tries = new ArrayList<String>();
                if (dbDirection != null && !dbDirection.isEmpty()) tries.add(dbDirection);
                if (!tries.contains("B")) tries.add("B");
                if (!tries.contains("R")) tries.add("R");
                if (!tries.contains("66")) tries.add("66");
                if (!tries.contains("82")) tries.add("82");
                tries.add(null);  

                for (int i = 0; i < tries.size(); i++) {
                    String dir = tries.get(i);
                    try {
                        TimetableResult r = tryFetch(stationCode, routeCode, dir, logDir);
                        if (r != null && !r.isEmpty()) {
                            r.usedDirection = dir;
                            log(logDir, "Timetable SUCCESS dir=" + dir
                                    + " normal=" + r.normal.size()
                                    + " halfHoliday=" + r.halfHoliday.size()
                                    + " holiday=" + r.holiday.size());
                            callback.onSuccess(r);
                            return;
                        }
                        log(logDir, "Timetable empty for dir=" + dir + ", try next");
                    } catch (Exception e) {
                        log(logDir, "Timetable err dir=" + dir + ": " + e.getMessage());
                    }
                }
                log(logDir, "Timetable: all attempts empty/error for station="
                        + stationCode + " route=" + routeCode);
                callback.onSuccess(new TimetableResult());  
            }
        }).start();
    }

    private static TimetableResult tryFetch(int stationCode, int routeCode,
                                             String direction, File logDir) throws Exception {
        JSONObject route = new JSONObject();
        route.put("RouteCode", routeCode);
        if (direction != null) route.put("Direction", direction);
        JSONObject body = new JSONObject();
        body.put("StationCode", stationCode);
        body.put("Route", route);

        RequestBody reqBody = RequestBody.create(JSON_TYPE, body.toString());
        Request request = new Request.Builder()
                .url(BASE + "BusStationStaticTimeTable")
                .post(reqBody)
                .addHeader("Accept", "application/json")
                .addHeader("User-Agent", "okhttp/3.12.13")
                .build();

        Response response = getClient().newCall(request).execute();
        if (!response.isSuccessful() || response.body() == null) {
            throw new Exception("HTTP " + response.code());
        }
        String json = response.body().string();
        log(logDir, "Timetable raw dir=" + direction + " len=" + json.length());

        JSONObject root = new JSONObject(json);
        TimetableResult r = new TimetableResult();
        r.validUntil = root.optLong("ValidUntil", 0);
        r.currentDayType = root.optInt("CurrentDayType", 0);
        r.normal = parseTimes(root.optJSONArray("Normal"));
        r.halfHoliday = parseTimes(root.optJSONArray("HalfHoliday"));
        r.holiday = parseTimes(root.optJSONArray("Holiday"));
        return r;
    }

    private static List<String> parseTimes(JSONArray arr) {
        List<String> list = new ArrayList<String>();
        if (arr == null) return list;
        for (int i = 0; i < arr.length(); i++) {
            try {
                Object item = arr.get(i);
                if (item instanceof String) {
                    list.add((String) item);
                } else if (item instanceof JSONObject) {
                    JSONObject o = (JSONObject) item;
                    String t = o.optString("StaticTime", o.optString("Time", null));
                    if (t != null && !t.isEmpty()) list.add(t);
                }
            } catch (Exception ignored) {}
        }
        return list;
    }

    private static void log(File logDir, String msg) {
        try {
            File f = new File(logDir, "static_diag.txt");
            FileWriter w = new FileWriter(f, true);
            w.write(new SimpleDateFormat("HH:mm:ss", Locale.US).format(new Date()) + " " + msg + "\n");
            w.close();
        } catch (Exception ignored) {}
    }
}
