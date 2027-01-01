package com.bithextransit.data.repository;

import android.content.Context;

import com.bithextransit.BitHexTransitApp;
import com.bithextransit.data.db.DatabaseHelper;
import com.bithextransit.data.network.ApiClient;
import com.bithextransit.data.network.JsonParser;
import com.bithextransit.domain.model.Route;
import com.bithextransit.domain.model.RouteStation;
import com.bithextransit.domain.model.StaticTime;
import com.bithextransit.domain.repository.RouteRepository;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class RouteRepositoryImpl implements RouteRepository {

    private final DatabaseHelper db;
    private final Context context;

    public RouteRepositoryImpl(Context context) {
        this.context = context;
        BitHexTransitApp app = BitHexTransitApp.getInstance();
        this.db = (app != null) ? app.getDatabaseHelper() : new DatabaseHelper(context);
    }

    public RouteRepositoryImpl(Context context, DatabaseHelper db) {
        this.context = context;
        this.db = db;
    }

    @Override
    public List<Route> getAllRoutes() {
        return db.getAllRoutes();
    }

    @Override
    public Route getRouteById(long routeId) {
        return db.getRouteById(routeId);
    }

    @Override
    public List<RouteStation> getStationsForRoute(long routeId) {
        return db.getStationsForRoute(routeId);
    }

    @Override
    public void saveRoutes(List<Route> routes) {
        for (Route route : routes) {
            db.insertRoute(route);
        }
    }

    @Override
    public void saveRouteStations(List<RouteStation> routeStations) {
        for (RouteStation rs : routeStations) {
            db.insertRouteStation(rs);
        }
    }

    @Override
    public void saveStaticTimes(List<StaticTime> staticTimes) {
        for (StaticTime st : staticTimes) {
            db.insertStaticTime(st);
        }
    }

    @Override
    public List<StaticTime> getStaticTimesForStation(int stationCode, int routeCode, String direction) {
        return db.getStaticTimesForStation(stationCode, routeCode, direction);
    }

    @Override
    public long getLastRouteSync() {
        return db.getLastUpdate();
    }

    @Override
    public void setLastRouteSync(long time) {
        db.setLastUpdate(time, String.valueOf(time));
    }

    public void syncFromServer(final long serverTime, final SyncCallback callback) {
        Map<String, Object> body = new HashMap<>();
        body.put("serverTime", serverTime);
        String json = JsonParser.toJsonObject(body).toString();

        Map<String, String> headers = new HashMap<>();
        String token = context.getSharedPreferences("bithextransit_prefs", Context.MODE_PRIVATE).getString("token", null);
        if (token != null) {
            headers.put("Authorization", token);
        }

        ApiClient.post("LastRoutesStationsUpdate", headers, json, new ApiClient.ApiCallback() {
            @Override
            public void onSuccess(String response) {
                try {
                    JSONObject obj = new JSONObject(response);
                    long newServerTime = obj.optLong("serverTime", serverTime);
                    JSONArray routesArray = obj.optJSONArray("routes");
                    JSONArray routeStationsArray = obj.optJSONArray("routeStations");

                    if (routesArray != null) {
                        saveRoutes(JsonParser.parseRoutes(routesArray));
                    }
                    if (routeStationsArray != null) {
                        saveRouteStations(JsonParser.parseRouteStations(routeStationsArray));
                    }

                    setLastRouteSync(newServerTime);

                    if (callback != null) {
                        callback.onSuccess(newServerTime);
                    }
                } catch (Exception e) {
                    if (callback != null) {
                        callback.onError(e);
                    }
                }
            }

            @Override
            public void onError(Exception e) {
                if (callback != null) {
                    callback.onError(e);
                }
            }
        });
    }

    public interface SyncCallback {
        void onSuccess(long serverTime);
        void onError(Exception e);
    }
}
