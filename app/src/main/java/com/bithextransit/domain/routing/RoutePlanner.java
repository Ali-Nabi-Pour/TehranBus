package com.bithextransit.domain.routing;

import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;

import com.bithextransit.data.db.DatabaseHelper;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.PriorityQueue;
import java.util.Set;










public class RoutePlanner {

    private static final double BUS_MPS = 18_000.0 / 3600.0;
    private static final double WALK_MPS = 4800.0 / 3600.0;
    private static final int STOP_PENALTY_S = 30;
    private static final int TRANSFER_PENALTY_S = 120;
    private static final double WALK_MAX_M = 300.0;
    private static final int K_PATHS = 4;

    private final DatabaseHelper db;
    private final Map<Integer, StationInfo> stations = new HashMap<Integer, StationInfo>();
    private final Map<Long, BusEdge> busEdgesByKey = new HashMap<Long, BusEdge>();
    private final Map<Integer, List<WalkEdge>> walkAdj = new HashMap<Integer, List<WalkEdge>>();
    private final Map<Integer, List<BusEdge>> busAdj = new HashMap<Integer, List<BusEdge>>();

    public static class StationInfo {
        public int code;
        public String name;
        public double lat, lon;
    }

    public static class BusEdge {
        public int from, to;
        public String routeCode;
        public String direction;
        public double meters;
        public int seconds;      
        public String vertices;
    }

    public static class WalkEdge {
        public int from, to;
        public double meters;
        public int seconds;
    }

    public RoutePlanner(Context ctx) {
        com.bithextransit.BitHexTransitApp _app = com.bithextransit.BitHexTransitApp.getInstance();
        this.db = (_app != null && _app.getDatabaseHelper() != null)
                ? _app.getDatabaseHelper()
                : new DatabaseHelper(ctx);
        loadStations();
        loadBusEdges();
        buildWalkEdges();
    }

    private void loadStations() {
        SQLiteDatabase d = db.getReadableDatabase();
        Cursor c = d.rawQuery("SELECT station_code, station_name, latitude, longitude FROM stations", null);
        while (c.moveToNext()) {
            StationInfo s = new StationInfo();
            s.code = c.getInt(0);
            s.name = c.getString(1);
            s.lat = c.getDouble(2);
            s.lon = c.getDouble(3);
            stations.put(s.code, s);
        }
        c.close();
    }

    private void loadBusEdges() {
        SQLiteDatabase d = db.getReadableDatabase();
        
        Map<Long, String[]> routeMeta = new HashMap<Long, String[]>();
        Cursor r = d.rawQuery("SELECT route_id, route_code, direction, vertices FROM routes", null);
        while (r.moveToNext()) {
            routeMeta.put(r.getLong(0), new String[]{
                    r.getString(1), r.getString(2), r.getString(3)
            });
        }
        r.close();

        
        Cursor c = d.rawQuery(
                "SELECT route_id, station_code, station_order FROM route_stations ORDER BY route_id, station_order", null);
        long curRoute = -1;
        List<int[]> seq = new ArrayList<int[]>();
        while (true) {
            boolean has = c.moveToNext();
            long rid = has ? c.getLong(0) : -1;
            if (rid != curRoute || !has) {
                if (curRoute >= 0 && seq.size() >= 2) {
                    addBusEdgesForSequence(curRoute, seq, routeMeta);
                }
                seq = new ArrayList<int[]>();
                curRoute = rid;
            }
            if (!has) break;
            seq.add(new int[]{c.getInt(1), c.getInt(2)});
        }
        c.close();
    }

    private void addBusEdgesForSequence(long routeId, List<int[]> seq, Map<Long, String[]> meta) {
        String[] m = meta.get(routeId);
        if (m == null) return;
        String routeCode = m[0], direction = m[1], vertices = m[2];

        for (int i = 0; i < seq.size() - 1; i++) {
            int a = seq.get(i)[0], b = seq.get(i + 1)[0];
            StationInfo sa = stations.get(a), sb = stations.get(b);
            if (sa == null || sb == null) continue;
            double meters = haversine(sa.lat, sa.lon, sb.lat, sb.lon);
            int secs = (int) Math.round(meters / BUS_MPS) + STOP_PENALTY_S;
            long key = edgeKey(a, b, routeCode, direction);
            if (busEdgesByKey.containsKey(key)) continue;

            BusEdge be = new BusEdge();
            be.from = a; be.to = b;
            be.routeCode = routeCode;
            be.direction = direction;
            be.meters = meters;
            be.seconds = secs;
            be.vertices = vertices;
            busEdgesByKey.put(key, be);
            List<BusEdge> baList = busAdj.get(a);
            if (baList == null) { baList = new ArrayList<BusEdge>(); busAdj.put(a, baList); }
            baList.add(be);
        }
    }

    private void buildWalkEdges() {
        
        double cell = 0.005; 
        Map<Long, List<Integer>> grid = new HashMap<Long, List<Integer>>();
        for (StationInfo s : stations.values()) {
            int gx = (int)(s.lon / cell), gy = (int)(s.lat / cell);
            long gk = gridKey(gx, gy);
            List<Integer> gbucket = grid.get(gk);
            if (gbucket == null) { gbucket = new ArrayList<Integer>(); grid.put(gk, gbucket); }
            gbucket.add(s.code);
        }
        for (StationInfo s : stations.values()) {
            int gx = (int)(s.lon / cell), gy = (int)(s.lat / cell);
            for (int dx = -1; dx <= 1; dx++) {
                for (int dy = -1; dy <= 1; dy++) {
                    List<Integer> bucket = grid.get(gridKey(gx + dx, gy + dy));
                    if (bucket == null) continue;
                    for (Integer otherCode : bucket) {
                        if (otherCode == s.code) continue;
                        StationInfo o = stations.get(otherCode);
                        if (o == null) continue;
                        double m = haversine(s.lat, s.lon, o.lat, o.lon);
                        if (m > WALK_MAX_M) continue;
                        WalkEdge we = new WalkEdge();
                        we.from = s.code; we.to = o.code; we.meters = m;
                        we.seconds = (int) Math.round(m / WALK_MPS);
                        List<WalkEdge> wList = walkAdj.get(s.code);
                        if (wList == null) { wList = new ArrayList<WalkEdge>(); walkAdj.put(s.code, wList); }
                        wList.add(we);
                    }
                }
            }
        }
    }

    

    public List<RoutePlan> plan(int startStation, int endStation) {
        return plan(startStation, endStation, null);
    }

    public List<RoutePlan> plan(int startStation, int endStation, java.io.File logDir) {
        List<RoutePlan> results = new ArrayList<RoutePlan>();
        Set<Long> usedEdgeKeys = new HashSet<Long>();

        for (int k = 0; k < K_PATHS; k++) {
            PathResult pr = dijkstra(startStation, endStation, usedEdgeKeys);
            if (pr == null || pr.nodePath.isEmpty()) break;
            RoutePlan plan = buildPlan(pr, startStation, endStation);
            if (plan != null) {
                enrichWithLiveEta(plan, logDir);
                results.add(plan);
            }

            for (int i = 0; i < pr.nodePath.size() - 1; i++) {
                int a = pr.nodePath.get(i), b = pr.nodePath.get(i + 1);
                List<BusEdge> bal = busAdj.get(a);
                if (bal != null) {
                    for (BusEdge be : bal) {
                        if (be.to == b) {
                            usedEdgeKeys.add(edgeKey(a, b, be.routeCode, be.direction));
                            break;
                        }
                    }
                }
            }
        }
        return results;
    }

    private void enrichWithLiveEta(RoutePlan plan, java.io.File logDir) {
        if (logDir == null) return;
        for (int i = 0; i < plan.segments.size(); i++) {
            RoutePlan.Segment seg = plan.segments.get(i);
            if (seg.type != RoutePlan.Segment.TYPE_BUS) continue;
            
            if (i == 0 || plan.segments.get(i - 1).type == RoutePlan.Segment.TYPE_WALK) {
                int etaSecs = com.bithextransit.data.network.EtaService.fetchBusEtaSync(
                        seg.fromStationCode, seg.routeCode, logDir);
                if (etaSecs >= 0) {
                    seg.liveEta = String.valueOf(etaSecs / 60);
                    
                    int oldWait = seg.waitSeconds > 0 ? seg.waitSeconds : 450;
                    int delta = etaSecs - oldWait;
                    seg.waitSeconds = etaSecs;
                    plan.totalSeconds += delta;
                    plan.waitSeconds += delta;
                    diag("live ETA for segment " + i + ": " + etaSecs + "s");
                }
            }
        }
    }



    private static class PathResult {
        List<Integer> nodePath = new ArrayList<Integer>();
        int cost = Integer.MAX_VALUE;
    }

    private static class QNode implements Comparable<QNode> {
        int code; int cost;
        QNode(int c, int k) { code = c; cost = k; }
        public int compareTo(QNode o) { return cost - o.cost; }
    }

    private PathResult dijkstra(int start, int end, Set<Long> banned) {
        try {
            return dijkstraImpl(start, end, banned);
        } catch (Throwable t) {
            diag("dijkstra FAILED: " + t.getClass().getSimpleName() + ": " + t.getMessage());
            return null;
        }
    }

    private PathResult dijkstraImpl(int start, int end, Set<Long> banned) {
        
        java.util.HashMap<Integer, Integer> dist = new java.util.HashMap<Integer, Integer>(1024);
        java.util.HashMap<Integer, Integer> prev = new java.util.HashMap<Integer, Integer>(1024);
        java.util.HashMap<Integer, BusEdge> prevBus = new java.util.HashMap<Integer, BusEdge>(256);
        PriorityQueue<QNode> pq = new PriorityQueue<QNode>();
        dist.put(start, 0);
        pq.add(new QNode(start, 0));

        while (!pq.isEmpty()) {
            QNode cur = pq.poll();
            Integer d = dist.get(cur.code);
            if (d == null || cur.cost > d) continue;
            if (cur.code == end) break;

            List<WalkEdge> wal = walkAdj.get(cur.code);
            if (wal != null) {
                for (WalkEdge we : wal) {
                    int nc = cur.cost + we.seconds;
                    Integer old = dist.get(we.to);
                    if (old == null || nc < old) {
                        dist.put(we.to, nc);
                        prev.put(we.to, cur.code);
                        prevBus.remove(we.to);
                        pq.add(new QNode(we.to, nc));
                    }
                }
            }

            List<BusEdge> bal = busAdj.get(cur.code);
            if (bal != null) {
                for (BusEdge be : bal) {
                    if (banned.contains(edgeKey(be.from, be.to, be.routeCode, be.direction))) continue;
                    int extra = be.seconds;
                    BusEdge pbus = prevBus.get(cur.code);
                    if (pbus != null && pbus.routeCode != null && !pbus.routeCode.equals(be.routeCode)) {
                        extra += TRANSFER_PENALTY_S;
                    }
                    int nc = cur.cost + extra;
                    Integer old = dist.get(be.to);
                    if (old == null || nc < old) {
                        dist.put(be.to, nc);
                        prev.put(be.to, cur.code);
                        prevBus.put(be.to, be);
                        pq.add(new QNode(be.to, nc));
                    }
                }
            }
        }
        if (!dist.containsKey(end)) return null;
        PathResult pr = new PathResult();
        pr.cost = dist.get(end);
        int cur = end;
        List<Integer> rev = new ArrayList<Integer>();
        while (cur != start) {
            rev.add(cur);
            Integer p = prev.get(cur);
            if (p == null) return null;
            cur = p;
        }
        rev.add(start);
        Collections.reverse(rev);
        pr.nodePath = rev;
        return pr;
    }

    private RoutePlan buildPlan(PathResult pr, int start, int end) {
        RoutePlan plan = new RoutePlan();
        plan.totalSeconds = pr.cost;

        
        
        List<RoutePlan.Segment> segs = new ArrayList<RoutePlan.Segment>();

        int i = 0;
        while (i < pr.nodePath.size() - 1) {
            int a = pr.nodePath.get(i), b = pr.nodePath.get(i + 1);
            BusEdge be = findBusEdge(a, b);
            if (be != null) {
                
                RoutePlan.Segment seg = new RoutePlan.Segment();
                seg.type = RoutePlan.Segment.TYPE_BUS;
                seg.fromStationCode = a;
                seg.toStationCode = b;
                seg.routeCode = be.routeCode;
                seg.direction = be.direction;
                seg.seconds = be.seconds;
                seg.meters = be.meters;
                seg.vertices = be.vertices;
                StationInfo sa = stations.get(a), sb = stations.get(b);
                if (sa != null) { seg.fromName = sa.name; seg.fromLat = sa.lat; seg.fromLon = sa.lon; }
                if (sb != null) { seg.toName = sb.name; seg.toLat = sb.lat; seg.toLon = sb.lon; }

                
                int j = i + 1;
                while (j < pr.nodePath.size() - 1) {
                    int na = pr.nodePath.get(j), nb = pr.nodePath.get(j + 1);
                    BusEdge nbe = findBusEdge(na, nb);
                    if (nbe == null || !nbe.routeCode.equals(be.routeCode)
                            || !nbe.direction.equals(be.direction)) break;
                    seg.toStationCode = nb;
                    seg.seconds += nbe.seconds;
                    seg.busStopCount++;
                    seg.meters += nbe.meters;
                    StationInfo nbInfo = stations.get(nb);
                    if (nbInfo != null) { seg.toName = nbInfo.name; seg.toLat = nbInfo.lat; seg.toLon = nbInfo.lon; }
                    j++;
                }
                segs.add(seg);
                i = j;
            } else {
                WalkEdge we = findWalkEdge(a, b);
                if (we != null) {
                    RoutePlan.Segment seg = new RoutePlan.Segment();
                    seg.type = RoutePlan.Segment.TYPE_WALK;
                    seg.fromStationCode = a; seg.toStationCode = b;
                    seg.seconds = we.seconds; seg.meters = we.meters;
                    StationInfo sa = stations.get(a), sb = stations.get(b);
                    if (sa != null) { seg.fromName = sa.name; seg.fromLat = sa.lat; seg.fromLon = sa.lon; }
                    if (sb != null) { seg.toName = sb.name; seg.toLat = sb.lat; seg.toLon = sb.lon; }
                    segs.add(seg);
                    i += 1;
                } else {
                    i += 1;
                }
            }
        }

        
        boolean hasBus = false;
        for (RoutePlan.Segment s : segs) if (s.type == RoutePlan.Segment.TYPE_BUS) { hasBus = true; break; }
        if (!hasBus) return null;

        plan.segments = segs;
        for (RoutePlan.Segment s : segs) {
            if (s.type == RoutePlan.Segment.TYPE_WALK) plan.walkMeters += (int)s.meters;
        }
        plan.transferCount = Math.max(0, countBusSegments(segs) - 1);

        
        for (RoutePlan.Segment seg : segs) {
            if (seg.type == RoutePlan.Segment.TYPE_BUS) {
                seg.waitSeconds = 450; 
                plan.waitSeconds += seg.waitSeconds;
                plan.totalSeconds += seg.waitSeconds;
            }
        }

        
        for (RoutePlan.Segment seg : segs) {
            if (seg.type == RoutePlan.Segment.TYPE_BUS && seg.busStopCount == 0) {
                seg.busStopCount = countStopsInSegment(seg, pr.nodePath);
            }
        }
        return plan;
    }

    private int countBusSegments(List<RoutePlan.Segment> segs) {
        int c = 0;
        for (RoutePlan.Segment s : segs) if (s.type == RoutePlan.Segment.TYPE_BUS) c++;
        return c;
    }

    private BusEdge findBusEdge(int a, int b) {
        List<BusEdge> bal = busAdj.get(a);
                if (bal == null) bal = Collections.emptyList();
                for (BusEdge be : bal) {
            if (be.to == b) return be;
        }
        return null;
    }

    private WalkEdge findWalkEdge(int a, int b) {
        List<WalkEdge> wal3 = walkAdj.get(a);
        if (wal3 == null) wal3 = Collections.emptyList();
        for (WalkEdge we : wal3) {
            if (we.to == b) return we;
        }
        return null;
    }

    private android.content.Context ctxForDiag;
    public void setDiagContext(android.content.Context c) { this.ctxForDiag = c; }

    private void diag(String msg) {
        try {
            if (ctxForDiag == null) return;
            java.io.File f = new java.io.File(ctxForDiag.getFilesDir(), "route_diag.txt");
            java.io.FileWriter w = new java.io.FileWriter(f, true);
            w.write(new java.text.SimpleDateFormat("HH:mm:ss", java.util.Locale.US)
                    .format(new java.util.Date()) + " " + msg + "\n");
            w.close();
        } catch (Exception ignored) {}
    }

    private static long edgeKey(int a, int b, String rc, String dir) {
        return ((long)a << 32) | (b & 0xFFFFFFFFL) ^ ((rc == null ? 0 : rc.hashCode()) * 31L) ^ ((dir == null ? 0 : dir.hashCode()) * 17L);
    }

    private static long gridKey(int gx, int gy) {
        return ((long)gx << 32) | (gy & 0xFFFFFFFFL);
    }

    private static double haversine(double lat1, double lon1, double lat2, double lon2) {
        double R = 6371000;
        double φ1 = Math.toRadians(lat1), φ2 = Math.toRadians(lat2);
        double dφ = Math.toRadians(lat2 - lat1), dλ = Math.toRadians(lon2 - lon1);
        double a = Math.sin(dφ/2) * Math.sin(dφ/2)
                + Math.cos(φ1) * Math.cos(φ2) * Math.sin(dλ/2) * Math.sin(dλ/2);
        return 2 * R * Math.atan2(Math.sqrt(a), Math.sqrt(1-a));
    }

    public StationInfo getStation(int code) { return stations.get(code); }

    private int countStopsInSegment(RoutePlan.Segment seg, List<Integer> nodePath) {
        int count = 0;
        boolean inSegment = false;
        for (int i = 0; i < nodePath.size() - 1; i++) {
            int a = nodePath.get(i);
            int b = nodePath.get(i + 1);
            if (a == seg.fromStationCode) inSegment = true;
            if (inSegment) {
                BusEdge be = findBusEdge(a, b);
                if (be != null && seg.routeCode != null && seg.routeCode.equals(be.routeCode)) {
                    count++;
                }
                if (b == seg.toStationCode) break;
            }
        }
        return Math.max(1, count);
    }
}
