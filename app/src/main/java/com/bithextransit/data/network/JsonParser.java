package com.bithextransit.data.network;

import org.json.JSONArray;
import org.json.JSONObject;

import com.bithextransit.domain.model.EtaDetail;
import com.bithextransit.domain.model.Favorite;
import com.bithextransit.domain.model.Poi;
import com.bithextransit.domain.model.Route;
import com.bithextransit.domain.model.RouteStation;
import com.bithextransit.domain.model.StaticTime;
import com.bithextransit.domain.model.Station;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class JsonParser {

    public static List<Route> parseRoutes(JSONArray jsonArray) {
        List<Route> routes = new ArrayList<>();
        try {
            for (int i = 0; i < jsonArray.length(); i++) {
                JSONObject obj = jsonArray.getJSONObject(i);
                Route route = new Route();
                route.setRouteId(obj.optLong("routeID", 0));
                route.setRouteCode(optInteger(obj, "routeCode"));
                route.setDirection(optString(obj, "direction"));
                route.setOriginationName(optString(obj, "originationName"));
                route.setDestinationName(optString(obj, "destinationName"));
                route.setVertices(optString(obj, "vertices"));
                route.setRouteType(optInteger(obj, "routeType"));
                routes.add(route);
            }
        } catch (Exception e) {
            e.printStackTrace();
        }
        return routes;
    }

    public static List<Station> parseStations(JSONArray jsonArray) {
        List<Station> stations = new ArrayList<>();
        try {
            for (int i = 0; i < jsonArray.length(); i++) {
                JSONObject obj = jsonArray.getJSONObject(i);
                Station station = new Station();
                station.setStationCode(obj.optInt("stationCode", 0));
                station.setAddress(optString(obj, "address"));
                station.setLatitude(obj.optDouble("latitude", 0));
                station.setLongitude(obj.optDouble("longitude", 0));
                station.setStationName(optString(obj, "stationName"));
                station.setType(Station.TYPE_BUS);
                stations.add(station);
            }
        } catch (Exception e) {
            e.printStackTrace();
        }
        return stations;
    }

    public static List<RouteStation> parseRouteStations(JSONArray jsonArray) {
        List<RouteStation> list = new ArrayList<>();
        try {
            for (int i = 0; i < jsonArray.length(); i++) {
                JSONObject obj = jsonArray.getJSONObject(i);
                RouteStation rs = new RouteStation();
                rs.setId(obj.optLong("id", 0));
                rs.setRouteId(obj.optLong("routeID", 0));
                rs.setStationCode(obj.optInt("stationCode", 0));
                rs.setStationOrder(obj.optInt("stationOrder", 0));
                rs.setLastStation(obj.optInt("issLastStation", 0) == 1);
                list.add(rs);
            }
        } catch (Exception e) {
            e.printStackTrace();
        }
        return list;
    }

    public static List<StaticTime> parseStaticTimes(JSONArray jsonArray) {
        List<StaticTime> list = new ArrayList<>();
        try {
            for (int i = 0; i < jsonArray.length(); i++) {
                JSONObject obj = jsonArray.getJSONObject(i);
                StaticTime st = new StaticTime();
                st.setId(obj.optLong("id", 0));
                st.setStaticTime(optString(obj, "staticTime"));
                st.setStationCode(obj.optInt("stationCode", 0));
                st.setRouteCode(obj.optInt("routeCode", 0));
                st.setDirection(optString(obj, "direction"));
                st.setDayType(obj.optInt("dayType", 0));
                st.setOrder(obj.optInt("order", 0));
                st.setValidUntil(obj.optLong("validUntil", 0));
                list.add(st);
            }
        } catch (Exception e) {
            e.printStackTrace();
        }
        return list;
    }

    public static List<EtaDetail> parseEtaDetails(JSONArray jsonArray) {
        List<EtaDetail> list = new ArrayList<>();
        try {
            for (int i = 0; i < jsonArray.length(); i++) {
                JSONObject obj = jsonArray.getJSONObject(i);
                EtaDetail detail = new EtaDetail();
                detail.setEta(optString(obj, "ETA"));
                detail.setEtaValue(optInteger(obj, "ETAValue"));
                detail.setEtaValueText(optString(obj, "ETAValueText"));
                detail.setNickName(optString(obj, "NickName"));
                list.add(detail);
            }
        } catch (Exception e) {
            e.printStackTrace();
        }
        return list;
    }

    public static List<Favorite> parseFavorites(JSONArray jsonArray) {
        List<Favorite> list = new ArrayList<>();
        try {
            for (int i = 0; i < jsonArray.length(); i++) {
                JSONObject obj = jsonArray.getJSONObject(i);
                Favorite f = new Favorite();
                f.setServerId(optLong(obj, "ID"));
                f.setRouteCode(obj.optInt("RouteCode", 0));
                f.setStationCode(obj.optInt("StationCode", 0));
                f.setStationType(obj.optInt("StationType", 0));
                f.setNickName(optString(obj, "NickName"));
                f.setDirection(optString(obj, "Direction"));
                f.setFavorite(true);
                list.add(f);
            }
        } catch (Exception e) {
            e.printStackTrace();
        }
        return list;
    }

    public static List<Poi> parsePois(JSONArray jsonArray) {
        List<Poi> list = new ArrayList<>();
        try {
            for (int i = 0; i < jsonArray.length(); i++) {
                JSONObject obj = jsonArray.getJSONObject(i);
                Poi p = new Poi();
                p.setId(optInteger(obj, "id"));
                p.setName(optString(obj, "name"));
                p.setCategory(optString(obj, "category"));
                p.setType(optString(obj, "type"));
                p.setLatitude(optDouble(obj, "latitude"));
                p.setLongitude(optDouble(obj, "longitude"));
                list.add(p);
            }
        } catch (Exception e) {
            e.printStackTrace();
        }
        return list;
    }

    public static String optString(JSONObject obj, String key) {
        try {
            return obj.isNull(key) ? null : obj.getString(key);
        } catch (Exception e) {
            return null;
        }
    }

    public static Integer optInteger(JSONObject obj, String key) {
        try {
            return obj.isNull(key) ? null : obj.getInt(key);
        } catch (Exception e) {
            return null;
        }
    }

    public static Long optLong(JSONObject obj, String key) {
        try {
            return obj.isNull(key) ? null : obj.getLong(key);
        } catch (Exception e) {
            return null;
        }
    }

    public static Double optDouble(JSONObject obj, String key) {
        try {
            return obj.isNull(key) ? null : obj.getDouble(key);
        } catch (Exception e) {
            return null;
        }
    }

    public static JSONObject toJsonObject(Map<String, Object> map) {
        JSONObject obj = new JSONObject();
        try {
            for (Map.Entry<String, Object> entry : map.entrySet()) {
                obj.put(entry.getKey(), entry.getValue());
            }
        } catch (Exception e) {
            e.printStackTrace();
        }
        return obj;
    }
}
