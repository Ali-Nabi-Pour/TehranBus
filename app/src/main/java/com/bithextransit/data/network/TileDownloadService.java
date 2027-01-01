package com.bithextransit.data.network;

import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;

import com.bithextransit.BitHexTransitApp;
import com.bithextransit.data.db.DatabaseHelper;
import com.bithextransit.util.NetworkCapability;
import com.bithextransit.util.TlsCompat;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.ArrayList;
import java.util.List;

public class TileDownloadService {

    private static final String SERVER = "https://tile.openstreetmap.org";
    private static final String UA = "BitHexTransit/1.0 (https://github.com/bithextransit; mailto:dev@bithextransit.local)";
    private static final String REFERER = "https://github.com/bithextransit";
    private static final double NORTH = 35.830, SOUTH = 35.355, WEST = 51.110, EAST = 51.670;

    public interface Callback {
        void onProgress(int done, int total, int failed);
        void onDone(int done, int failed, boolean cancelled);
        void onError(String message, Throwable t);
    }

    private static volatile boolean cancelled = false;
    public static void cancel() { cancelled = true; }

    public static void download(final Context ctx, final int zoomMin, final int zoomMax, final Callback cb) {
        if (!NetworkCapability.canUseOnlineDownload()) {
            cb.onError(NetworkCapability.getUnavailableReason(), null);
            return;
        }
        cancelled = false;
        new Thread(new Runnable() {
            @Override public void run() {
                try {
                    doDownload(ctx, zoomMin, zoomMax, cb);
                } catch (Throwable t) {
                    cb.onError(t.getMessage() != null ? t.getMessage() : t.getClass().getSimpleName(), t);
                }
            }
        }, "tile-dl").start();
    }

    private static void doDownload(Context ctx, int zMin, int zMax, Callback cb) throws Exception {
        List<int[]> tiles = new ArrayList<int[]>();
        for (int z = zMin; z <= zMax; z++) {
            int[] r = tileRange(z);
            for (int x = r[0]; x <= r[1]; x++) {
                for (int y = r[2]; y <= r[3]; y++) {
                    tiles.add(new int[]{z, x, y});
                }
            }
        }
        int total = tiles.size();
        int done = 0, failed = 0;

        DatabaseHelper db = BitHexTransitApp.getInstance().getDatabaseHelper();
        SQLiteDatabase sql = db.getWritableDatabase();
        long now = System.currentTimeMillis();
        long forever = 4102444800000L;

        
        int alreadyHave = countExisting(sql, zMin, zMax);
        if (alreadyHave > 0) {
            cb.onProgress(alreadyHave, total, 0);
        }

        for (int i = 0; i < tiles.size(); i++) {
            if (cancelled) { cb.onDone(done, failed, true); return; }
            int[] t = tiles.get(i);
            if (tileExists(sql, t[0], t[1], t[2])) { done++; continue; }

            byte[] data = null;
            try {
                data = fetchTile(t[0], t[1], t[2]);
            } catch (Throwable e) { failed++; }

            if (data != null) {
                try {
                    sql.execSQL("INSERT OR REPLACE INTO tile_cache (zoom,x,y,image_bytes,etag,last_modified,expires_at,access_time,size_bytes) VALUES (?,?,?,?,?,?,?,?,?)",
                        new Object[]{t[0], t[1], t[2], data, null, null, forever, now, data.length});
                    done++;
                } catch (Throwable e) { failed++; }
            }

            if (i % 3 == 0) cb.onProgress(done, total, failed);
            try { Thread.sleep(200); } catch (InterruptedException ignored) {}
        }

        cb.onProgress(done, total, failed);
        cb.onDone(done, failed, false);
    }

    private static boolean tileExists(SQLiteDatabase db, int z, int x, int y) {
        Cursor c = db.rawQuery("SELECT 1 FROM tile_cache WHERE zoom=? AND x=? AND y=?",
            new String[]{String.valueOf(z), String.valueOf(x), String.valueOf(y)});
        boolean ex = c.moveToFirst();
        c.close();
        return ex;
    }

    private static int countExisting(SQLiteDatabase db, int zMin, int zMax) {
        Cursor c = db.rawQuery("SELECT COUNT(*) FROM tile_cache WHERE zoom>=? AND zoom<=?",
            new String[]{String.valueOf(zMin), String.valueOf(zMax)});
        int n = 0;
        if (c.moveToFirst()) n = c.getInt(0);
        c.close();
        return n;
    }

    private static byte[] fetchTile(int z, int x, int y) throws Exception {
        URL url = new URL(SERVER + "/" + z + "/" + x + "/" + y + ".png");
        HttpURLConnection baseConn = (HttpURLConnection) url.openConnection();
        if (baseConn instanceof javax.net.ssl.HttpsURLConnection) {
            javax.net.ssl.HttpsURLConnection httpsConn =
                    (javax.net.ssl.HttpsURLConnection) baseConn;
            javax.net.ssl.SSLSocketFactory sf = TlsCompat.getSocketFactory();
            if (sf != null) httpsConn.setSSLSocketFactory(sf);
        }
        baseConn.setConnectTimeout(15000);
        baseConn.setReadTimeout(15000);
        baseConn.setRequestProperty("User-Agent", UA);
        baseConn.setRequestProperty("Referer", REFERER);
        baseConn.setRequestProperty("Accept", "image/png");
        int code = baseConn.getResponseCode();
        if (code != 200) { baseConn.disconnect(); throw new Exception("HTTP " + code); }
        InputStream in = baseConn.getInputStream();
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        byte[] buf = new byte[4096];
        int n;
        while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
        in.close(); baseConn.disconnect();
        byte[] data = out.toByteArray();
        if (data.length < 500 || data[0] != (byte) 0x89 || data[1] != 'P') {
            throw new Exception("not PNG");
        }
        return data;
    }

    private static int[] tileRange(int z) {
        return new int[]{
            lonToX(WEST, z), lonToX(EAST, z),
            latToY(NORTH, z), latToY(SOUTH, z)
        };
    }
    private static int lonToX(double lon, int z) {
        return (int) Math.floor((lon + 180.0) / 360.0 * (1 << z));
    }
    private static int latToY(double lat, int z) {
        double r = Math.toRadians(lat);
        return (int) Math.floor((1.0 - Math.log(Math.tan(r) + 1.0 / Math.cos(r)) / Math.PI) / 2.0 * (1 << z));
    }
}
