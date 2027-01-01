package com.bithextransit.data.db;

import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.database.DatabaseUtils;
import android.database.sqlite.SQLiteOpenHelper;
import android.util.Log;

import com.bithextransit.domain.model.Favorite;
import com.bithextransit.domain.model.Poi;
import com.bithextransit.domain.model.Route;
import com.bithextransit.domain.model.RouteStation;
import com.bithextransit.domain.model.StaticTime;
import com.bithextransit.domain.model.Station;

import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.ArrayList;
import java.util.List;

public class DatabaseHelper extends SQLiteOpenHelper {

    private static final String TAG = "BitHexDB";
    private static final String DATABASE_NAME = "bithextransit.db";
    private static final String ASSET_DB_NAME = "bithex_transit.db";
    



    private static final int DATABASE_VERSION = 4;

    private final Context context;

    public DatabaseHelper(Context context) {
        super(context, DATABASE_NAME, null, DATABASE_VERSION);
        this.context = context;
        copyDatabaseFromAssets();
    }

    private void diag(String msg) {
        try {
            java.io.File f = new java.io.File(context.getFilesDir(), "copy_diag.txt");
            java.io.FileWriter w = new java.io.FileWriter(f, true);
            w.write(new java.text.SimpleDateFormat("HH:mm:ss", java.util.Locale.US).format(new java.util.Date()) + " " + msg + "\n");
            w.close();
        } catch (Exception ignored) {
        }
    }


    private void copyDatabaseFromAssets() {
        File dbFile = context.getDatabasePath(DATABASE_NAME);
        diag("=== copyDatabaseFromAssets start ===");
        diag("target: " + dbFile.getAbsolutePath());

        
        try {
            String[] root = context.getAssets().list("");
            StringBuilder sb = new StringBuilder("assets root: [");
            if (root != null) for (String s : root) sb.append(s).append(" ");
            sb.append("]");
            diag(sb.toString());
        } catch (Throwable e) {
            diag("list() FAILED: " + e.getClass().getSimpleName() + ": " + e.getMessage());
        }

        boolean needCopy = !dbFile.exists() || dbFile.length() < 1024 * 1024;
        if (!needCopy) {
            diag("DB healthy (" + dbFile.length() + " bytes), skip copy");
            return;
        }
        if (dbFile.exists()) dbFile.delete();

        File parent = dbFile.getParentFile();
        if (parent != null && !parent.exists()) parent.mkdirs();

        long t0 = System.currentTimeMillis();

        
        try {
            android.content.res.AssetFileDescriptor afd = context.getAssets().openFd(ASSET_DB_NAME);
            diag("openFd OK, length=" + afd.getLength() + " startOffset=" + afd.getStartOffset());
            java.io.FileInputStream fis = afd.createInputStream();
            java.io.FileOutputStream fos = new java.io.FileOutputStream(dbFile);
            byte[] buf = new byte[32768];
            int n;
            long total = 0;
            int logAt = 0;
            while ((n = fis.read(buf)) > 0) {
                fos.write(buf, 0, n);
                total += n;
                if (total - logAt > 5 * 1024 * 1024) {
                    diag("  progress: " + total + " bytes");
                    logAt = (int) total;
                }
            }
            fos.flush();
            fos.close();
            fis.close();
            afd.close();
            long elapsed = System.currentTimeMillis() - t0;
            diag("COPIED " + total + " bytes in " + elapsed + "ms via openFd");
            diag("final DB size: " + dbFile.length());
            return;
        } catch (Throwable e) {
            diag("openFd FAILED: " + e.getClass().getSimpleName() + ": " + e.getMessage());
            if (dbFile.exists() && dbFile.length() < 1024 * 1024) {
                dbFile.delete();
            }
        }

        
        try {
            java.io.InputStream is = context.getAssets().open(ASSET_DB_NAME);
            diag("open() OK");
            java.io.FileOutputStream fos = new java.io.FileOutputStream(dbFile);
            byte[] buf = new byte[32768];
            int n;
            long total = 0;
            while ((n = is.read(buf)) > 0) {
                fos.write(buf, 0, n);
                total += n;
            }
            fos.flush();
            fos.close();
            is.close();
            long elapsed = System.currentTimeMillis() - t0;
            diag("COPIED " + total + " bytes in " + elapsed + "ms via open()");
            diag("final DB size: " + dbFile.length());
            return;
        } catch (Throwable e) {
            diag("open() ALSO FAILED: " + e.getClass().getSimpleName() + ": " + e.getMessage());
        }

        diag("ALL ASSET PATHS FAILED");
    }

    @Override
    public void onCreate(SQLiteDatabase db) {
        Log.i(TAG, "onCreate");
        ensureSchema(db);
    }

    @Override
    public void onUpgrade(SQLiteDatabase db, int oldVersion, int newVersion) {
        Log.i(TAG, "onUpgrade: " + oldVersion + " -> " + newVersion);
        
        ensureSchema(db);
    }

    private void ensureSchema(SQLiteDatabase db) {
        db.execSQL("CREATE TABLE IF NOT EXISTS routes (" +
                "route_id INTEGER PRIMARY KEY, " +
                "route_code INTEGER, " +
                "direction TEXT, " +
                "origination_name TEXT, " +
                "destination_name TEXT, " +
                "vertices TEXT, " +
                "route_type INTEGER)");

        db.execSQL("CREATE TABLE IF NOT EXISTS stations (" +
                "station_code INTEGER PRIMARY KEY, " +
                "address TEXT, " +
                "latitude REAL NOT NULL, " +
                "longitude REAL NOT NULL, " +
                "station_name TEXT, " +
                "type INTEGER)");

        db.execSQL("CREATE TABLE IF NOT EXISTS route_stations (" +
                "id INTEGER PRIMARY KEY AUTOINCREMENT, " +
                "route_id INTEGER, " +
                "station_code INTEGER, " +
                "station_order INTEGER, " +
                "is_last_station INTEGER)");

        db.execSQL("CREATE TABLE IF NOT EXISTS subway_stations (" +
                "station_id INTEGER PRIMARY KEY, " +
                "name TEXT, " +
                "is_enabled INTEGER NOT NULL, " +
                "latitude REAL NOT NULL, " +
                "longitude REAL NOT NULL, " +
                "station_name TEXT)");

        db.execSQL("CREATE TABLE IF NOT EXISTS subway_routes (" +
                "route_id INTEGER PRIMARY KEY, " +
                "route_code INTEGER, " +
                "direction TEXT, " +
                "origination_name TEXT, " +
                "destination_name TEXT, " +
                "vertices TEXT, " +
                "route_type INTEGER)");

        db.execSQL("CREATE TABLE IF NOT EXISTS subway_route_stations (" +
                "id INTEGER PRIMARY KEY AUTOINCREMENT, " +
                "route_id INTEGER, " +
                "station_id INTEGER, " +
                "station_order INTEGER)");

        db.execSQL("CREATE TABLE IF NOT EXISTS static_times (" +
                "id INTEGER PRIMARY KEY AUTOINCREMENT, " +
                "static_time TEXT NOT NULL, " +
                "station_code INTEGER NOT NULL, " +
                "route_code INTEGER NOT NULL, " +
                "direction TEXT NOT NULL, " +
                "day_type INTEGER NOT NULL, " +
                "order_index INTEGER NOT NULL, " +
                "valid_until INTEGER NOT NULL)");

        db.execSQL("CREATE TABLE IF NOT EXISTS favorites (" +
                "server_id INTEGER, " +
                "station_code INTEGER NOT NULL, " +
                "route_code INTEGER NOT NULL, " +
                "nick_name TEXT NOT NULL, " +
                "direction TEXT NOT NULL, " +
                "is_favorite INTEGER NOT NULL, " +
                "station_type INTEGER NOT NULL, " +
                "PRIMARY KEY(station_code, station_type, route_code, direction))");

        db.execSQL("CREATE TABLE IF NOT EXISTS pois (" +
                "id INTEGER PRIMARY KEY, " +
                "name TEXT, " +
                "category TEXT, " +
                "type TEXT, " +
                "latitude REAL, " +
                "longitude REAL)");

        db.execSQL("CREATE TABLE IF NOT EXISTS last_update (" +
                "last_update INTEGER NOT NULL, " +
                "last_update_string TEXT NOT NULL, " +
                "PRIMARY KEY(last_update))");

        db.execSQL("CREATE TABLE IF NOT EXISTS message_titles (" +
                "id INTEGER NOT NULL PRIMARY KEY, " +
                "message_title_value TEXT NOT NULL)");

        db.execSQL("CREATE TABLE IF NOT EXISTS tile_cache (" +
                "zoom INTEGER NOT NULL, " +
                "x INTEGER NOT NULL, " +
                "y INTEGER NOT NULL, " +
                "image_bytes BLOB NOT NULL, " +
                "etag TEXT, " +
                "last_modified TEXT, " +
                "expires_at INTEGER NOT NULL, " +
                "access_time INTEGER NOT NULL, " +
                "size_bytes INTEGER NOT NULL, " +
                "PRIMARY KEY(zoom, x, y))");

        db.execSQL("CREATE TABLE IF NOT EXISTS route_schedules (" +
                "route_id INTEGER NOT NULL, " +
                "day_type INTEGER NOT NULL, " +
                "times_csv TEXT NOT NULL, " +
                "valid_until INTEGER, " +
                "PRIMARY KEY(route_id, day_type))");

        db.execSQL("CREATE INDEX IF NOT EXISTS idx_stations_lat_lon ON stations(latitude, longitude)");
        db.execSQL("CREATE TABLE IF NOT EXISTS saved_routes (" +
                "id INTEGER PRIMARY KEY AUTOINCREMENT, " +
                "start_station INTEGER NOT NULL, " +
                "end_station INTEGER NOT NULL, " +
                "start_name TEXT, " +
                "end_name TEXT, " +
                "summary TEXT, " +
                "is_favorite INTEGER NOT NULL DEFAULT 0, " +
                "saved_at INTEGER NOT NULL)");

        db.execSQL("CREATE TABLE IF NOT EXISTS route_history (" +
                "id INTEGER PRIMARY KEY AUTOINCREMENT, " +
                "start_station INTEGER NOT NULL, " +
                "end_station INTEGER NOT NULL, " +
                "summary TEXT, " +
                "searched_at INTEGER NOT NULL)");

        db.execSQL("CREATE INDEX IF NOT EXISTS idx_rs_station ON route_stations(station_code)");
        db.execSQL("CREATE INDEX IF NOT EXISTS idx_rs_route ON route_stations(route_id)");
        db.execSQL("CREATE INDEX IF NOT EXISTS idx_routes_code ON routes(route_code)");
    }

    

    public void insertRoute(Route route) {
        SQLiteDatabase db = getWritableDatabase();
        db.execSQL("INSERT OR REPLACE INTO routes (route_id, route_code, direction, origination_name, destination_name, vertices, route_type) VALUES (?, ?, ?, ?, ?, ?, ?)",
                new Object[]{route.getRouteId(), route.getRouteCode(), route.getDirection(),
                        route.getOriginationName(), route.getDestinationName(),
                        route.getVertices(), route.getRouteType()});
    }

    public List<Route> getAllRoutes() {
        List<Route> routes = new ArrayList<>();
        SQLiteDatabase db = getReadableDatabase();
        Cursor c = db.rawQuery("SELECT * FROM routes", null);
        if (c.moveToFirst()) {
            do {
                Route route = new Route();
                route.setRouteId(c.getLong(c.getColumnIndex("route_id")));
                route.setRouteCode(c.isNull(c.getColumnIndex("route_code")) ? null : c.getInt(c.getColumnIndex("route_code")));
                route.setDirection(c.isNull(c.getColumnIndex("direction")) ? null : c.getString(c.getColumnIndex("direction")));
                route.setOriginationName(c.isNull(c.getColumnIndex("origination_name")) ? null : c.getString(c.getColumnIndex("origination_name")));
                route.setDestinationName(c.isNull(c.getColumnIndex("destination_name")) ? null : c.getString(c.getColumnIndex("destination_name")));
                route.setVertices(c.isNull(c.getColumnIndex("vertices")) ? null : c.getString(c.getColumnIndex("vertices")));
                route.setRouteType(c.isNull(c.getColumnIndex("route_type")) ? null : c.getInt(c.getColumnIndex("route_type")));
                routes.add(route);
            } while (c.moveToNext());
        }
        c.close();
        return routes;
    }

    public Route getRouteById(long routeId) {
        SQLiteDatabase db = getReadableDatabase();
        Cursor c = db.rawQuery("SELECT * FROM routes WHERE route_id = ?", new String[]{String.valueOf(routeId)});
        Route route = null;
        if (c.moveToFirst()) {
            route = new Route();
            route.setRouteId(c.getLong(c.getColumnIndex("route_id")));
            route.setRouteCode(c.isNull(c.getColumnIndex("route_code")) ? null : c.getInt(c.getColumnIndex("route_code")));
            route.setDirection(c.isNull(c.getColumnIndex("direction")) ? null : c.getString(c.getColumnIndex("direction")));
            route.setOriginationName(c.isNull(c.getColumnIndex("origination_name")) ? null : c.getString(c.getColumnIndex("origination_name")));
            route.setDestinationName(c.isNull(c.getColumnIndex("destination_name")) ? null : c.getString(c.getColumnIndex("destination_name")));
            route.setVertices(c.isNull(c.getColumnIndex("vertices")) ? null : c.getString(c.getColumnIndex("vertices")));
            route.setRouteType(c.isNull(c.getColumnIndex("route_type")) ? null : c.getInt(c.getColumnIndex("route_type")));
        }
        c.close();
        return route;
    }

    public void insertRouteStation(RouteStation rs) {
        SQLiteDatabase db = getWritableDatabase();
        db.execSQL("INSERT INTO route_stations (route_id, station_code, station_order, is_last_station) VALUES (?, ?, ?, ?)",
                new Object[]{rs.getRouteId(), rs.getStationCode(), rs.getStationOrder(), rs.isLastStation() ? 1 : 0});
    }

    public List<RouteStation> getStationsForRoute(long routeId) {
        List<RouteStation> list = new ArrayList<>();
        SQLiteDatabase db = getReadableDatabase();
        Cursor c = db.rawQuery("SELECT * FROM route_stations WHERE route_id = ? ORDER BY station_order", new String[]{String.valueOf(routeId)});
        if (c.moveToFirst()) {
            do {
                RouteStation rs = new RouteStation();
                rs.setId(c.getLong(c.getColumnIndex("id")));
                rs.setRouteId(c.getLong(c.getColumnIndex("route_id")));
                rs.setStationCode(c.isNull(c.getColumnIndex("station_code")) ? 0 : c.getInt(c.getColumnIndex("station_code")));
                rs.setStationOrder(c.isNull(c.getColumnIndex("station_order")) ? 0 : c.getInt(c.getColumnIndex("station_order")));
                rs.setLastStation(c.getInt(c.getColumnIndex("is_last_station")) == 1);
                list.add(rs);
            } while (c.moveToNext());
        }
        c.close();
        return list;
    }

    

    public void insertStation(Station station) {
        SQLiteDatabase db = getWritableDatabase();
        db.execSQL("INSERT OR REPLACE INTO stations (station_code, address, latitude, longitude, station_name, type) VALUES (?, ?, ?, ?, ?, ?)",
                new Object[]{station.getStationCode(), station.getAddress(), station.getLatitude(),
                        station.getLongitude(), station.getStationName(), station.getType()});
    }

    public List<Station> getAllStations() {
        List<Station> list = new ArrayList<>();
        SQLiteDatabase db = getReadableDatabase();
        Cursor c = db.rawQuery("SELECT * FROM stations", null);
        if (c.moveToFirst()) {
            do {
                Station s = new Station();
                s.setStationCode(c.isNull(c.getColumnIndex("station_code")) ? 0 : c.getInt(c.getColumnIndex("station_code")));
                s.setAddress(c.isNull(c.getColumnIndex("address")) ? null : c.getString(c.getColumnIndex("address")));
                s.setLatitude(c.getDouble(c.getColumnIndex("latitude")));
                s.setLongitude(c.getDouble(c.getColumnIndex("longitude")));
                s.setStationName(c.isNull(c.getColumnIndex("station_name")) ? null : c.getString(c.getColumnIndex("station_name")));
                s.setType(c.getInt(c.getColumnIndex("type")));
                list.add(s);
            } while (c.moveToNext());
        }
        c.close();
        return list;
    }

    public Station getStationByCode(int stationCode) {
        SQLiteDatabase db = getReadableDatabase();
        Cursor c = db.rawQuery("SELECT * FROM stations WHERE station_code = ?", new String[]{String.valueOf(stationCode)});
        Station s = null;
        if (c.moveToFirst()) {
            s = new Station();
            s.setStationCode(c.getInt(c.getColumnIndex("station_code")));
            s.setAddress(c.isNull(c.getColumnIndex("address")) ? null : c.getString(c.getColumnIndex("address")));
            s.setLatitude(c.getDouble(c.getColumnIndex("latitude")));
            s.setLongitude(c.getDouble(c.getColumnIndex("longitude")));
            s.setStationName(c.isNull(c.getColumnIndex("station_name")) ? null : c.getString(c.getColumnIndex("station_name")));
            s.setType(c.getInt(c.getColumnIndex("type")));
        }
        c.close();
        return s;
    }

    public List<Station> searchStations(String query) {
        List<Station> list = new ArrayList<>();
        SQLiteDatabase db = getReadableDatabase();
        Cursor c = db.rawQuery("SELECT * FROM stations WHERE station_name LIKE ?", new String[]{"%" + query + "%"});
        if (c.moveToFirst()) {
            do {
                Station s = new Station();
                s.setStationCode(c.isNull(c.getColumnIndex("station_code")) ? 0 : c.getInt(c.getColumnIndex("station_code")));
                s.setAddress(c.isNull(c.getColumnIndex("address")) ? null : c.getString(c.getColumnIndex("address")));
                s.setLatitude(c.getDouble(c.getColumnIndex("latitude")));
                s.setLongitude(c.getDouble(c.getColumnIndex("longitude")));
                s.setStationName(c.isNull(c.getColumnIndex("station_name")) ? null : c.getString(c.getColumnIndex("station_name")));
                s.setType(c.getInt(c.getColumnIndex("type")));
                list.add(s);
            } while (c.moveToNext());
        }
        c.close();
        return list;
    }

    public List<Station> getStationsInBounds(double minLat, double maxLat, double minLon, double maxLon) {
        List<Station> list = new ArrayList<>();
        SQLiteDatabase db = getReadableDatabase();
        Cursor c = db.rawQuery(
                "SELECT * FROM stations WHERE latitude BETWEEN ? AND ? AND longitude BETWEEN ? AND ?",
                new String[]{String.valueOf(minLat), String.valueOf(maxLat), String.valueOf(minLon), String.valueOf(maxLon)}
        );
        if (c.moveToFirst()) {
            do {
                Station s = new Station();
                s.setStationCode(c.isNull(c.getColumnIndex("station_code")) ? 0 : c.getInt(c.getColumnIndex("station_code")));
                s.setAddress(c.isNull(c.getColumnIndex("address")) ? null : c.getString(c.getColumnIndex("address")));
                s.setLatitude(c.getDouble(c.getColumnIndex("latitude")));
                s.setLongitude(c.getDouble(c.getColumnIndex("longitude")));
                s.setStationName(c.isNull(c.getColumnIndex("station_name")) ? null : c.getString(c.getColumnIndex("station_name")));
                s.setType(c.getInt(c.getColumnIndex("type")));
                list.add(s);
            } while (c.moveToNext());
        }
        c.close();
        return list;
    }

    

    public void insertStaticTime(StaticTime st) {
        SQLiteDatabase db = getWritableDatabase();
        db.execSQL("INSERT INTO static_times (static_time, station_code, route_code, direction, day_type, order_index, valid_until) VALUES (?, ?, ?, ?, ?, ?, ?)",
                new Object[]{st.getStaticTime(), st.getStationCode(), st.getRouteCode(),
                        st.getDirection(), st.getDayType(), st.getOrder(), st.getValidUntil()});
    }

    public List<StaticTime> getStaticTimesForStation(int stationCode, int routeCode, String direction) {
        List<StaticTime> list = new ArrayList<>();
        SQLiteDatabase db = getReadableDatabase();
        Cursor c = db.rawQuery("SELECT * FROM static_times WHERE station_code = ? AND route_code = ? AND direction = ? ORDER BY order_index",
                new String[]{String.valueOf(stationCode), String.valueOf(routeCode), direction});
        if (c.moveToFirst()) {
            do {
                StaticTime st = new StaticTime();
                st.setId(c.getLong(c.getColumnIndex("id")));
                st.setStaticTime(c.getString(c.getColumnIndex("static_time")));
                st.setStationCode(c.getInt(c.getColumnIndex("station_code")));
                st.setRouteCode(c.getInt(c.getColumnIndex("route_code")));
                st.setDirection(c.getString(c.getColumnIndex("direction")));
                st.setDayType(c.getInt(c.getColumnIndex("day_type")));
                st.setOrder(c.getInt(c.getColumnIndex("order_index")));
                st.setValidUntil(c.getLong(c.getColumnIndex("valid_until")));
                list.add(st);
            } while (c.moveToNext());
        }
        c.close();
        return list;
    }

    

    public void insertFavorite(Favorite favorite) {
        SQLiteDatabase db = getWritableDatabase();
        db.execSQL("INSERT OR REPLACE INTO favorites (server_id, station_code, route_code, nick_name, direction, is_favorite, station_type) VALUES (?, ?, ?, ?, ?, ?, ?)",
                new Object[]{favorite.getServerId(), favorite.getStationCode(), favorite.getRouteCode(),
                        favorite.getNickName(), favorite.getDirection(), favorite.isFavorite() ? 1 : 0,
                        favorite.getStationType()});
    }

    public List<Favorite> getAllFavorites() {
        List<Favorite> list = new ArrayList<>();
        SQLiteDatabase db = getReadableDatabase();
        Cursor c = db.rawQuery("SELECT * FROM favorites", null);
        if (c.moveToFirst()) {
            do {
                Favorite f = new Favorite();
                f.setServerId(c.isNull(c.getColumnIndex("server_id")) ? null : c.getLong(c.getColumnIndex("server_id")));
                f.setStationCode(c.getInt(c.getColumnIndex("station_code")));
                f.setRouteCode(c.getInt(c.getColumnIndex("route_code")));
                f.setNickName(c.getString(c.getColumnIndex("nick_name")));
                f.setDirection(c.getString(c.getColumnIndex("direction")));
                f.setFavorite(c.getInt(c.getColumnIndex("is_favorite")) == 1);
                f.setStationType(c.getInt(c.getColumnIndex("station_type")));
                list.add(f);
            } while (c.moveToNext());
        }
        c.close();
        return list;
    }

    public void deleteFavorite(int stationCode, int routeCode, String direction, int stationType) {
        SQLiteDatabase db = getWritableDatabase();
        db.execSQL("DELETE FROM favorites WHERE station_code = ? AND route_code = ? AND direction = ? AND station_type = ?",
                new Object[]{stationCode, routeCode, direction, stationType});
    }

    public boolean isFavorite(int stationCode, int routeCode, String direction, int stationType) {
        SQLiteDatabase db = getReadableDatabase();
        Cursor c = db.rawQuery(
                "SELECT * FROM favorites WHERE station_code = ? AND route_code = ? AND direction = ? AND station_type = ?",
                new String[]{
                        String.valueOf(stationCode),
                        String.valueOf(routeCode),
                        direction,
                        String.valueOf(stationType)
                }
        );
        boolean exists = c.getCount() > 0;
        c.close();
        return exists;
    }

    

    public void insertPoi(Poi poi) {
        SQLiteDatabase db = getWritableDatabase();
        db.execSQL("INSERT OR REPLACE INTO pois (id, name, category, type, latitude, longitude) VALUES (?, ?, ?, ?, ?, ?)",
                new Object[]{poi.getId(), poi.getName(), poi.getCategory(), poi.getType(),
                        poi.getLatitude(), poi.getLongitude()});
    }

    public List<Poi> getAllPois() {
        List<Poi> list = new ArrayList<>();
        SQLiteDatabase db = getReadableDatabase();
        Cursor c = db.rawQuery("SELECT * FROM pois", null);
        if (c.moveToFirst()) {
            do {
                Poi p = new Poi();
                p.setId(c.isNull(c.getColumnIndex("id")) ? null : c.getInt(c.getColumnIndex("id")));
                p.setName(c.isNull(c.getColumnIndex("name")) ? null : c.getString(c.getColumnIndex("name")));
                p.setCategory(c.isNull(c.getColumnIndex("category")) ? null : c.getString(c.getColumnIndex("category")));
                p.setType(c.isNull(c.getColumnIndex("type")) ? null : c.getString(c.getColumnIndex("type")));
                p.setLatitude(c.isNull(c.getColumnIndex("latitude")) ? null : c.getDouble(c.getColumnIndex("latitude")));
                p.setLongitude(c.isNull(c.getColumnIndex("longitude")) ? null : c.getDouble(c.getColumnIndex("longitude")));
                list.add(p);
            } while (c.moveToNext());
        }
        c.close();
        return list;
    }

    

    public long getLastUpdate() {
        SQLiteDatabase db = getReadableDatabase();
        Cursor c = db.rawQuery("SELECT MAX(last_update) FROM last_update", null);
        long time = 0;
        if (c.moveToFirst()) {
            time = c.getLong(0);
        }
        c.close();
        return time;
    }

    public void setLastUpdate(long time, String timeString) {
        SQLiteDatabase db = getWritableDatabase();
        db.execSQL("INSERT OR REPLACE INTO last_update (last_update, last_update_string) VALUES (?, ?)",
                new Object[]{time, timeString});
    }

    public void clearAll() {
        SQLiteDatabase db = getWritableDatabase();
        db.execSQL("DELETE FROM routes");
        db.execSQL("DELETE FROM stations");
        db.execSQL("DELETE FROM route_stations");
        db.execSQL("DELETE FROM subway_stations");
        db.execSQL("DELETE FROM subway_routes");
        db.execSQL("DELETE FROM subway_route_stations");
        db.execSQL("DELETE FROM static_times");
        db.execSQL("DELETE FROM favorites");
        db.execSQL("DELETE FROM pois");
        db.execSQL("DELETE FROM last_update");
        db.execSQL("DELETE FROM message_titles");
        db.execSQL("DELETE FROM tile_cache");
    }

    

    public void insertTile(int zoom, int x, int y, byte[] imageBytes, String etag, String lastModified, long expiresAt, long accessTime, long sizeBytes) {
        SQLiteDatabase db = getWritableDatabase();
        db.execSQL("INSERT OR REPLACE INTO tile_cache (zoom, x, y, image_bytes, etag, last_modified, expires_at, access_time, size_bytes) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)",
                new Object[]{zoom, x, y, imageBytes, etag, lastModified, expiresAt, accessTime, sizeBytes});
    }

    public byte[] getTileImage(int zoom, int x, int y) {
        SQLiteDatabase db = getReadableDatabase();
        Cursor c = db.rawQuery(
                "SELECT image_bytes FROM tile_cache WHERE zoom = ? AND x = ? AND y = ?",
                new String[]{String.valueOf(zoom), String.valueOf(x), String.valueOf(y)});
        byte[] imageBytes = null;
        if (c.moveToFirst()) {
            imageBytes = c.getBlob(c.getColumnIndex("image_bytes"));
        }
        c.close();
        return imageBytes;
    }

    public String getTileETag(int zoom, int x, int y) {
        SQLiteDatabase db = getReadableDatabase();
        Cursor c = db.rawQuery(
                "SELECT etag FROM tile_cache WHERE zoom = ? AND x = ? AND y = ?",
                new String[]{String.valueOf(zoom), String.valueOf(x), String.valueOf(y)});
        String etag = null;
        if (c.moveToFirst()) {
            etag = c.getString(c.getColumnIndex("etag"));
        }
        c.close();
        return etag;
    }

    public String getTileLastModified(int zoom, int x, int y) {
        SQLiteDatabase db = getReadableDatabase();
        Cursor c = db.rawQuery(
                "SELECT last_modified FROM tile_cache WHERE zoom = ? AND x = ? AND y = ?",
                new String[]{String.valueOf(zoom), String.valueOf(x), String.valueOf(y)});
        String lastModified = null;
        if (c.moveToFirst()) {
            lastModified = c.getString(c.getColumnIndex("last_modified"));
        }
        c.close();
        return lastModified;
    }

    public long getTileValidUntil(int zoom, int x, int y) {
        SQLiteDatabase db = getReadableDatabase();
        Cursor c = db.rawQuery(
                "SELECT expires_at FROM tile_cache WHERE zoom = ? AND x = ? AND y = ?",
                new String[]{String.valueOf(zoom), String.valueOf(x), String.valueOf(y)});
        long expiresAt = 0;
        if (c.moveToFirst()) {
            expiresAt = c.getLong(c.getColumnIndex("expires_at"));
        }
        c.close();
        return expiresAt;
    }

    public long getTileAccessTime(int zoom, int x, int y) {
        SQLiteDatabase db = getReadableDatabase();
        Cursor c = db.rawQuery(
                "SELECT access_time FROM tile_cache WHERE zoom = ? AND x = ? AND y = ?",
                new String[]{String.valueOf(zoom), String.valueOf(x), String.valueOf(y)});
        long accessTime = 0;
        if (c.moveToFirst()) {
            accessTime = c.getLong(c.getColumnIndex("access_time"));
        }
        c.close();
        return accessTime;
    }

    public long getTileSizeBytes(int zoom, int x, int y) {
        SQLiteDatabase db = getReadableDatabase();
        Cursor c = db.rawQuery(
                "SELECT size_bytes FROM tile_cache WHERE zoom = ? AND x = ? AND y = ?",
                new String[]{String.valueOf(zoom), String.valueOf(x), String.valueOf(y)});
        long sizeBytes = 0;
        if (c.moveToFirst()) {
            sizeBytes = c.getLong(c.getColumnIndex("size_bytes"));
        }
        c.close();
        return sizeBytes;
    }

    public void updateTileAccessTime(int zoom, int x, int y, long accessTime) {
        SQLiteDatabase db = getWritableDatabase();
        db.execSQL("UPDATE tile_cache SET access_time = ? WHERE zoom = ? AND x = ? AND y = ?",
                new Object[]{accessTime, zoom, x, y});
    }

    public long getTotalCacheSize() {
        SQLiteDatabase db = getReadableDatabase();
        Cursor c = db.rawQuery("SELECT SUM(size_bytes) FROM tile_cache", null);
        long totalSize = 0;
        if (c.moveToFirst()) {
            totalSize = c.getLong(0);
        }
        c.close();
        return totalSize;
    }

    public int getTileCount() {
        SQLiteDatabase db = getReadableDatabase();
        Cursor c = db.rawQuery("SELECT COUNT(*) FROM tile_cache", null);
        int count = 0;
        if (c.moveToFirst()) {
            count = c.getInt(0);
        }
        c.close();
        return count;
    }

    public void clearTileCache() {
        SQLiteDatabase db = getWritableDatabase();
        db.execSQL("DELETE FROM tile_cache");
    }



    public java.util.List<Route> getRoutesForStation(int stationCode) {
        java.util.List<Route> routes = new java.util.ArrayList<Route>();
        SQLiteDatabase db = getReadableDatabase();
        Cursor c = db.rawQuery(
                "SELECT r.route_id, r.route_code, r.direction, r.origination_name, " +
                "r.destination_name, r.vertices, r.route_type " +
                "FROM routes r INNER JOIN route_stations rs ON r.route_id = rs.route_id " +
                "WHERE rs.station_code = ? ORDER BY r.route_code",
                new String[]{String.valueOf(stationCode)});
        if (c.moveToFirst()) {
            do {
                Route route = new Route();
                route.setRouteId(c.getLong(c.getColumnIndex("route_id")));
                route.setRouteCode(c.isNull(c.getColumnIndex("route_code")) ? null : c.getInt(c.getColumnIndex("route_code")));
                route.setDirection(c.isNull(c.getColumnIndex("direction")) ? null : c.getString(c.getColumnIndex("direction")));
                route.setOriginationName(c.isNull(c.getColumnIndex("origination_name")) ? null : c.getString(c.getColumnIndex("origination_name")));
                route.setDestinationName(c.isNull(c.getColumnIndex("destination_name")) ? null : c.getString(c.getColumnIndex("destination_name")));
                route.setVertices(c.isNull(c.getColumnIndex("vertices")) ? null : c.getString(c.getColumnIndex("vertices")));
                route.setRouteType(c.isNull(c.getColumnIndex("route_type")) ? null : c.getInt(c.getColumnIndex("route_type")));
                routes.add(route);
            } while (c.moveToNext());
        }
        c.close();
        return routes;
    }

    public boolean isStationFavorite(int stationCode) {
        SQLiteDatabase db = getReadableDatabase();
        Cursor c = db.rawQuery(
                "SELECT COUNT(*) FROM favorites WHERE station_code = ? AND station_type = -1",
                new String[]{String.valueOf(stationCode)});
        boolean fav = false;
        if (c.moveToFirst()) fav = c.getInt(0) > 0;
        c.close();
        return fav;
    }

    public void addStationFavorite(int stationCode) {
        SQLiteDatabase db = getWritableDatabase();
        db.execSQL("INSERT OR IGNORE INTO favorites (server_id, station_code, route_code, nick_name, direction, is_favorite, station_type) VALUES (?, ?, ?, ?, ?, ?, ?)",
                new Object[]{null, stationCode, 0, "", "", 1, -1});
    }

    public void removeStationFavorite(int stationCode) {
        SQLiteDatabase db = getWritableDatabase();
        db.execSQL("DELETE FROM favorites WHERE station_code = ? AND station_type = -1",
                new Object[]{stationCode});
    }

    public List<Integer> getAllFavoriteStationCodes() {
        List<Integer> list = new ArrayList<Integer>();
        SQLiteDatabase db = getReadableDatabase();
        Cursor c = db.rawQuery(
                "SELECT station_code FROM favorites WHERE station_type = -1 ORDER BY station_code",
                null);
        while (c.moveToNext()) list.add(c.getInt(0));
        c.close();
        return list;
    }

    public void saveRouteToHistory(int startStation, int endStation, String summary) {
        SQLiteDatabase db = getWritableDatabase();
        db.execSQL("INSERT INTO route_history (start_station, end_station, summary, searched_at) VALUES (?, ?, ?, ?)",
                new Object[]{startStation, endStation, summary, System.currentTimeMillis()});
        
        db.execSQL("DELETE FROM route_history WHERE id NOT IN (SELECT id FROM route_history ORDER BY searched_at DESC LIMIT 10)");
    }

    public void saveRouteFavorite(int startStation, int endStation, String startName, String endName, String summary) {
        SQLiteDatabase db = getWritableDatabase();
        
        Cursor c = db.rawQuery("SELECT id FROM saved_routes WHERE start_station = ? AND end_station = ?",
                new String[]{String.valueOf(startStation), String.valueOf(endStation)});
        boolean exists = c.moveToFirst();
        long existingId = exists ? c.getLong(0) : -1;
        c.close();
        if (exists) {
            db.execSQL("UPDATE saved_routes SET is_favorite = 1, saved_at = ? WHERE id = ?",
                    new Object[]{System.currentTimeMillis(), existingId});
        } else {
            db.execSQL("INSERT INTO saved_routes (start_station, end_station, start_name, end_name, summary, is_favorite, saved_at) VALUES (?, ?, ?, ?, ?, 1, ?)",
                    new Object[]{startStation, endStation, startName, endName, summary, System.currentTimeMillis()});
        }
    }

    public void removeRouteFavorite(int startStation, int endStation) {
        SQLiteDatabase db = getWritableDatabase();
        db.execSQL("DELETE FROM saved_routes WHERE start_station = ? AND end_station = ?",
                new Object[]{startStation, endStation});
    }

    public boolean isRouteFavorite(int startStation, int endStation) {
        SQLiteDatabase db = getReadableDatabase();
        Cursor c = db.rawQuery("SELECT COUNT(*) FROM saved_routes WHERE start_station = ? AND end_station = ? AND is_favorite = 1",
                new String[]{String.valueOf(startStation), String.valueOf(endStation)});
        boolean fav = c.moveToFirst() && c.getInt(0) > 0;
        c.close();
        return fav;
    }

    public List<SavedRoute> getSavedRoutes() {
        List<SavedRoute> list = new ArrayList<SavedRoute>();
        SQLiteDatabase db = getReadableDatabase();
        Cursor c = db.rawQuery("SELECT id, start_station, end_station, start_name, end_name, summary, is_favorite, saved_at FROM saved_routes ORDER BY saved_at DESC", null);
        while (c.moveToNext()) {
            SavedRoute r = new SavedRoute();
            r.id = c.getLong(0);
            r.startStation = c.getInt(1);
            r.endStation = c.getInt(2);
            r.startName = c.getString(3);
            r.endName = c.getString(4);
            r.summary = c.getString(5);
            r.isFavorite = c.getInt(6) == 1;
            r.savedAt = c.getLong(7);
            list.add(r);
        }
        c.close();
        return list;
    }

    public List<SavedRoute> getRouteHistory() {
        List<SavedRoute> list = new ArrayList<SavedRoute>();
        SQLiteDatabase db = getReadableDatabase();
        Cursor c = db.rawQuery("SELECT id, start_station, end_station, summary, searched_at FROM route_history ORDER BY searched_at DESC LIMIT 10", null);
        while (c.moveToNext()) {
            SavedRoute r = new SavedRoute();
            r.id = c.getLong(0);
            r.startStation = c.getInt(1);
            r.endStation = c.getInt(2);
            r.summary = c.getString(3);
            r.savedAt = c.getLong(4);
            list.add(r);
        }
        c.close();
        return list;
    }

    public static class SavedRoute {
        public long id;
        public int startStation, endStation;
        public String startName, endName, summary;
        public boolean isFavorite;
        public long savedAt;
    }

    public List<Station> getFavoriteStations() {
        List<Station> list = new ArrayList<Station>();
        SQLiteDatabase db = getReadableDatabase();
        Cursor c = db.rawQuery(
                "SELECT s.station_code, s.station_name, s.latitude, s.longitude, s.address, s.type " +
                "FROM stations s INNER JOIN favorites f ON s.station_code = f.station_code " +
                "WHERE f.station_type = -1 ORDER BY s.station_name", null);
        while (c.moveToNext()) {
            Station st = new Station();
            st.setStationCode(c.getInt(0));
            st.setStationName(c.getString(1));
            st.setLatitude(c.getDouble(2));
            st.setLongitude(c.getDouble(3));
            if (!c.isNull(4)) st.setAddress(c.getString(4));
            st.setType(c.getInt(5));
            list.add(st);
        }
        c.close();
        return list;
    }

    public int getMaxTileZoom() {
        SQLiteDatabase db = getReadableDatabase();
        Cursor c = db.rawQuery("SELECT MAX(zoom) FROM tile_cache", null);
        int max = 0;
        if (c.moveToFirst()) max = c.getInt(0);
        c.close();
        return max;
    }

    public String getRouteSchedule(long routeId, int dayType) {
        SQLiteDatabase db = getReadableDatabase();
        Cursor c = db.rawQuery(
            "SELECT times_csv FROM route_schedules WHERE route_id = ? AND day_type = ?",
            new String[]{String.valueOf(routeId), String.valueOf(dayType)});
        String csv = null;
        if (c.moveToFirst()) csv = c.getString(0);
        c.close();
        return csv;
    }

    public int getStationOrderForRoute(long routeId, int stationCode) {
        SQLiteDatabase db = getReadableDatabase();
        Cursor c = db.rawQuery(
            "SELECT station_order FROM route_stations WHERE route_id = ? AND station_code = ?",
            new String[]{String.valueOf(routeId), String.valueOf(stationCode)});
        int order = -1;
        if (c.moveToFirst()) order = c.getInt(0);
        c.close();
        return order;
    }
}
