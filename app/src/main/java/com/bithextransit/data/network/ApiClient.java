package com.bithextransit.data.network;

import java.io.BufferedReader;
import java.io.DataOutputStream;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.Map;

public class ApiClient {

    private static final String BASE_URL = "http://www.irantracking.com/ETAAPP/ANDROID";
    private static final int CONNECT_TIMEOUT = 15000;
    private static final int READ_TIMEOUT = 20000;

    public interface ApiCallback {
        void onSuccess(String response);
        void onError(Exception e);
    }

    public static void post(final String endpoint, final Map<String, String> headers,
                            final String jsonBody, final ApiCallback callback) {
        new Thread(new Runnable() {
            @Override
            public void run() {
                HttpURLConnection conn = null;
                try {
                    URL url = new URL(BASE_URL + "/" + endpoint);
                    conn = (HttpURLConnection) url.openConnection();
                    conn.setRequestMethod("POST");
                    conn.setConnectTimeout(CONNECT_TIMEOUT);
                    conn.setReadTimeout(READ_TIMEOUT);
                    conn.setDoOutput(true);
                    conn.setRequestProperty("Content-Type", "application/json");
                    conn.setRequestProperty("Accept", "application/json");
                    if (headers != null) {
                        for (Map.Entry<String, String> entry : headers.entrySet()) {
                            conn.setRequestProperty(entry.getKey(), entry.getValue());
                        }
                    }
                    if (jsonBody != null && !jsonBody.isEmpty()) {
                        DataOutputStream wr = new DataOutputStream(conn.getOutputStream());
                        wr.writeBytes(jsonBody);
                        wr.flush();
                        wr.close();
                    }

                    int responseCode = conn.getResponseCode();
                    BufferedReader in;
                    if (responseCode >= 400) {
                        in = new BufferedReader(new InputStreamReader(conn.getErrorStream()));
                    } else {
                        in = new BufferedReader(new InputStreamReader(conn.getInputStream()));
                    }
                    StringBuilder response = new StringBuilder();
                    String line;
                    while ((line = in.readLine()) != null) {
                        response.append(line);
                    }
                    in.close();

                    if (responseCode >= 200 && responseCode < 300) {
                        callback.onSuccess(response.toString());
                    } else {
                        callback.onError(new Exception("HTTP " + responseCode + ": " + response.toString()));
                    }
                } catch (Exception e) {
                    callback.onError(e);
                } finally {
                    if (conn != null) {
                        conn.disconnect();
                    }
                }
            }
        }).start();
    }

    public static void post(String endpoint, Map<String, String> headers, String jsonBody,
                            ApiCallback callback, boolean synchronous) {
        if (synchronous) {
            
            post(endpoint, headers, jsonBody, callback);
        } else {
            post(endpoint, headers, jsonBody, callback);
        }
    }
}
