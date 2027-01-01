package com.bithextransit.domain.routing;

import java.util.ArrayList;
import java.util.List;

public class RoutePlan {
    public int totalSeconds;
    public int transferCount;
    public int walkMeters;
    public int waitSeconds;
    public List<Segment> segments = new ArrayList<Segment>();

    public static class Segment {
        public static final int TYPE_WALK = 0;
        public static final int TYPE_BUS = 1;

        public int type;
        public int fromStationCode, toStationCode;
        public String fromName, toName;
        public double fromLat, fromLon, toLat, toLon;
        public String routeCode, direction, vertices;
        public int seconds;
        public double meters;
        public int busStopCount;
        public String liveEta;   
        public int waitSeconds;  
    }

    public String summary() {
        int mins = totalSeconds / 60;
        StringBuilder sb = new StringBuilder();
        sb.append(persian(mins)).append(" دقیقه");
        if (transferCount > 0) sb.append(" • ").append(persian(transferCount)).append(" تعویض");
        if (walkMeters > 0) sb.append(" • ").append(persian(walkMeters)).append(" م پیاده");
        return sb.toString();
    }

    public static String persian(int n) {
        String s = String.valueOf(n);
        StringBuilder sb = new StringBuilder();
        for (char c : s.toCharArray()) {
            if (c >= '0' && c <= '9') sb.append((char)('۰' + (c - '0')));
            else sb.append(c);
        }
        return sb.toString();
    }

    public double[] getBounds() {
        if (segments == null || segments.isEmpty()) return null;
        double minLat = 90, maxLat = -90, minLon = 180, maxLon = -180;
        for (Segment seg : segments) {
            if (seg.fromLat != 0 && seg.fromLat < minLat) minLat = seg.fromLat;
            if (seg.fromLat != 0 && seg.fromLat > maxLat) maxLat = seg.fromLat;
            if (seg.fromLon != 0 && seg.fromLon < minLon) minLon = seg.fromLon;
            if (seg.fromLon != 0 && seg.fromLon > maxLon) maxLon = seg.fromLon;
            if (seg.toLat != 0 && seg.toLat < minLat) minLat = seg.toLat;
            if (seg.toLat != 0 && seg.toLat > maxLat) maxLat = seg.toLat;
            if (seg.toLon != 0 && seg.toLon < minLon) minLon = seg.toLon;
            if (seg.toLon != 0 && seg.toLon > maxLon) maxLon = seg.toLon;
        }
        if (minLat > maxLat || minLon > maxLon) return null;
        return new double[]{minLat, maxLat, minLon, maxLon};
    }

    public static class StationOnPlan {
        public int code;
        public String name;
        public double lat, lon;
        public int order;       
        public boolean isTransfer;
        public boolean isStart;
        public boolean isEnd;
        public String routeCode; 
    }

    private List<StationOnPlan> cachedStations;

    public List<StationOnPlan> getAllStations() {
        if (cachedStations != null) return cachedStations;
        List<StationOnPlan> out = new ArrayList<StationOnPlan>();
        int order = 1;
        boolean firstBus = true;
        for (int i = 0; i < segments.size(); i++) {
            Segment seg = segments.get(i);
            if (seg.type == Segment.TYPE_BUS) {
                StationOnPlan start = new StationOnPlan();
                start.code = seg.fromStationCode;
                start.name = seg.fromName;
                start.lat = seg.fromLat;
                start.lon = seg.fromLon;
                start.order = order++;
                start.routeCode = seg.routeCode;
                if (firstBus) { start.isStart = true; firstBus = false; }
                out.add(start);

                StationOnPlan end = new StationOnPlan();
                end.code = seg.toStationCode;
                end.name = seg.toName;
                end.lat = seg.toLat;
                end.lon = seg.toLon;
                end.order = order++;
                end.routeCode = seg.routeCode;
                
                if (i + 1 < segments.size()) {
                    Segment next = segments.get(i + 1);
                    if (next.type == Segment.TYPE_BUS && !seg.routeCode.equals(next.routeCode)) {
                        end.isTransfer = true;
                    }
                }
                if (i == segments.size() - 1) end.isEnd = true;
                out.add(end);
            }
        }
        cachedStations = out;
        return out;
    }
}
