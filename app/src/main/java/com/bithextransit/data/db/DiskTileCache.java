package com.bithextransit.data.db;

import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.os.AsyncTask;

import com.bithextransit.BitHexTransitApp;
import com.bithextransit.util.BitmapCompat;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.text.ParseException;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;
import java.util.Map;










public class DiskTileCache {

    private static final long DEFAULT_MAX_SIZE_BYTES = 4L * 1024 * 1024;
    private static final int TILE_STORAGE_SIZE = 128;  
    private static final int DEFAULT_MAX_CONCURRENT_DOWNLOADS = 2;
    private static final int DEFAULT_CONNECT_TIMEOUT_MS = 5000;
    private static final int DEFAULT_READ_TIMEOUT_MS = 5000;
    private static final long DEFAULT_TTL_MS = 7L * 24 * 60 * 60 * 1000;

    private static final String USER_AGENT = "BitHexTransit/1.0 (Android)";
    private static final String TILE_URL_FORMAT = "https://tile.openstreetmap.org/%d/%d/%d.png";

    private final Context context;
    private final DatabaseHelper dbHelper;
    private final long maxSizeBytes;
    private final int maxConcurrentDownloads;
    private final int connectTimeoutMs;
    private final int readTimeoutMs;
    private final long defaultTtlMs;

    private final Map<Long, android.graphics.Bitmap> memoryCache = new java.util.LinkedHashMap<>(16, 0.75f, true);
    private long currentSizeBytes = 0;

    private final Object cacheLock = new Object();
    private int activeDownloads = 0;

    private TileCacheListener listener;

    public interface TileCacheListener {
        void onTileLoaded(int zoom, int x, int y, android.graphics.Bitmap bitmap);
        void onTileError(int zoom, int x, int y, Exception e);
    }

    public DiskTileCache(Context context) {
        this(context, DEFAULT_MAX_SIZE_BYTES, DEFAULT_MAX_CONCURRENT_DOWNLOADS,
                DEFAULT_CONNECT_TIMEOUT_MS, DEFAULT_READ_TIMEOUT_MS, DEFAULT_TTL_MS);
    }

    public DiskTileCache(Context context, long maxSizeBytes, int maxConcurrentDownloads,
                         int connectTimeoutMs, int readTimeoutMs, long defaultTtlMs) {
        this.context = context.getApplicationContext();
        BitHexTransitApp app = BitHexTransitApp.getInstance();
        this.dbHelper = (app != null) ? app.getDatabaseHelper() : new DatabaseHelper(this.context);
        this.maxSizeBytes = maxSizeBytes;
        this.maxConcurrentDownloads = maxConcurrentDownloads;
        this.connectTimeoutMs = connectTimeoutMs;
        this.readTimeoutMs = readTimeoutMs;
        this.defaultTtlMs = defaultTtlMs;
    }

    public void setListener(TileCacheListener listener) {
        this.listener = listener;
    }

    public long getMaxSizeBytes() {
        return maxSizeBytes;
    }

    public long getCurrentSizeBytes() {
        synchronized (cacheLock) {
            return currentSizeBytes;
        }
    }

    public int getCachedTileCount() {
        synchronized (cacheLock) {
            return memoryCache.size();
        }
    }

    public android.graphics.Bitmap getTile(int zoom, int x, int y) {
        long key = tileKey(zoom, x, y);

        synchronized (cacheLock) {
            android.graphics.Bitmap cached = memoryCache.get(key);
            if (cached != null) {
                memoryCache.remove(key);
                memoryCache.put(key, cached);
                return cached;
            }
        }

        TileEntry diskEntry = readFromDisk(zoom, x, y);
        if (diskEntry != null && !isExpired(diskEntry)) {
            android.graphics.Bitmap bitmap = decodeTileBitmap(diskEntry.imageBytes);
            if (bitmap != null) {
                addToMemoryCache(key, bitmap, diskEntry.imageBytes.length);
                return bitmap;
            }
        }

        fetchTile(zoom, x, y);
        return null;
    }

    private long tileKey(int zoom, int x, int y) {
        return ((long) zoom << 32) | ((long) x << 16) | (long) y;
    }

    private TileEntry readFromDisk(int zoom, int x, int y) {
        SQLiteDatabase db = dbHelper.getReadableDatabase();
        Cursor c = null;
        try {
            c = db.query("tile_cache",
                    new String[]{"zoom", "x", "y", "image_bytes", "etag", "last_modified", "expires_at", "access_time", "size_bytes"},
                    "zoom = ? AND x = ? AND y = ?",
                    new String[]{String.valueOf(zoom), String.valueOf(x), String.valueOf(y)},
                    null, null, null);
            if (c.moveToFirst()) {
                TileEntry entry = new TileEntry();
                entry.zoom = c.getInt(c.getColumnIndex("zoom"));
                entry.x = c.getInt(c.getColumnIndex("x"));
                entry.y = c.getInt(c.getColumnIndex("y"));
                entry.imageBytes = c.getBlob(c.getColumnIndex("image_bytes"));
                entry.etag = c.getString(c.getColumnIndex("etag"));
                entry.lastModified = c.getString(c.getColumnIndex("last_modified"));
                entry.expiresAt = c.getLong(c.getColumnIndex("expires_at"));
                entry.accessTime = c.getLong(c.getColumnIndex("access_time"));
                entry.sizeBytes = c.getLong(c.getColumnIndex("size_bytes"));
                return entry;
            }
            return null;
        } finally {
            if (c != null) c.close();
        }
    }

    private android.graphics.Bitmap decodeTileBitmap(byte[] bytes) {
        if (bytes == null || bytes.length == 0) return null;
        try {
            return android.graphics.BitmapFactory.decodeByteArray(bytes, 0, bytes.length);
        } catch (OutOfMemoryError oom) {
            synchronized (cacheLock) {
                memoryCache.clear();
                currentSizeBytes = 0;
            }
            System.gc();
            try {
                return android.graphics.BitmapFactory.decodeByteArray(bytes, 0, bytes.length);
            } catch (OutOfMemoryError oom2) {
                return null;
            }
        }
    }

    private boolean isExpired(TileEntry entry) {
        if (entry.expiresAt <= 0) return true;
        return System.currentTimeMillis() > entry.expiresAt;
    }

    private void fetchTile(final int zoom, final int x, final int y) {
        
        
        if (android.os.Build.VERSION.SDK_INT < 21) {
            return;
        }
        synchronized (cacheLock) {
            if (activeDownloads >= maxConcurrentDownloads) {
                return;
            }
            activeDownloads++;
        }

        new AsyncTask<Void, Void, android.graphics.Bitmap>() {
            private Exception error;

            @Override
            protected android.graphics.Bitmap doInBackground(Void... params) {
                try {
                    return fetchTileFromNetwork(zoom, x, y);
                } catch (Exception e) {
                    error = e;
                    return null;
                }
            }

            @Override
            protected void onPostExecute(android.graphics.Bitmap bitmap) {
                synchronized (cacheLock) {
                    activeDownloads--;
                }
                if (bitmap != null) {
                    if (listener != null) {
                        listener.onTileLoaded(zoom, x, y, bitmap);
                    }
                } else {
                    if (listener != null) {
                        listener.onTileError(zoom, x, y, error);
                    }
                }
            }
        }.execute();
    }

    private android.graphics.Bitmap fetchTileFromNetwork(int zoom, int x, int y) throws Exception {
        TileEntry existing = readFromDisk(zoom, x, y);
        URL url = new URL(String.format(TILE_URL_FORMAT, zoom, x, y));
        HttpURLConnection conn = (HttpURLConnection) url.openConnection();
        conn.setConnectTimeout(connectTimeoutMs);
        conn.setReadTimeout(readTimeoutMs);
        conn.setRequestProperty("User-Agent", USER_AGENT);
        conn.setRequestProperty("Accept", "image/png");

        if (existing != null) {
            if (existing.etag != null) {
                conn.setRequestProperty("If-None-Match", existing.etag);
            }
            if (existing.lastModified != null) {
                conn.setRequestProperty("If-Modified-Since", existing.lastModified);
            }
        }

        int responseCode = conn.getResponseCode();
        if (responseCode == HttpURLConnection.HTTP_NOT_MODIFIED) {
            if (existing != null && existing.imageBytes != null) {
                android.graphics.Bitmap bitmap = android.graphics.BitmapFactory.decodeByteArray(existing.imageBytes, 0, existing.imageBytes.length);
                if (bitmap != null) {
                    updateExpiration(existing);
                    return bitmap;
                }
            }
            return null;
        }

        if (responseCode != HttpURLConnection.HTTP_OK) {
            if (existing != null && existing.imageBytes != null) {
                return android.graphics.BitmapFactory.decodeByteArray(existing.imageBytes, 0, existing.imageBytes.length);
            }
            return null;
        }

        InputStream in = conn.getInputStream();
        byte[] imageBytes = readAllBytes(in);
        in.close();

        String etag = conn.getHeaderField("ETag");
        String lastModified = conn.getHeaderField("Last-Modified");
        long expiresAt = calculateExpiration(conn);

        TileEntry newEntry = new TileEntry();
        newEntry.zoom = zoom;
        newEntry.x = x;
        newEntry.y = y;
        newEntry.imageBytes = imageBytes;
        newEntry.etag = etag;
        newEntry.lastModified = lastModified;
        newEntry.expiresAt = expiresAt;
        newEntry.accessTime = System.currentTimeMillis();
        newEntry.sizeBytes = imageBytes.length;

        writeToDisk(newEntry);

        android.graphics.Bitmap bitmap = android.graphics.BitmapFactory.decodeByteArray(imageBytes, 0, imageBytes.length);
        if (bitmap != null) {
            addToMemoryCache(tileKey(zoom, x, y), bitmap, imageBytes.length);
        }
        return bitmap;
    }

    private byte[] readAllBytes(InputStream in) throws Exception {
        ByteArrayOutputStream buffer = new ByteArrayOutputStream();
        byte[] data = new byte[8192];
        int nRead;
        while ((nRead = in.read(data, 0, data.length)) != -1) {
            buffer.write(data, 0, nRead);
        }
        buffer.flush();
        return buffer.toByteArray();
    }

    private long calculateExpiration(HttpURLConnection conn) {
        String cacheControl = conn.getHeaderField("Cache-Control");
        if (cacheControl != null) {
            String[] parts = cacheControl.split(",");
            for (String part : parts) {
                part = part.trim();
                if (part.startsWith("max-age=")) {
                    try {
                        long seconds = Long.parseLong(part.substring("max-age=".length()).trim());
                        return System.currentTimeMillis() + seconds * 1000;
                    } catch (NumberFormatException e) {
                        
                    }
                }
            }
        }

        String expires = conn.getHeaderField("Expires");
        if (expires != null) {
            try {
                SimpleDateFormat dateFormat = new SimpleDateFormat("EEE, dd MMM yyyy HH:mm:ss zzz", Locale.US);
                dateFormat.setTimeZone(java.util.TimeZone.getTimeZone("GMT"));
                Date expiresDate = dateFormat.parse(expires);
                if (expiresDate != null && expiresDate.getTime() > 0) {
                    return expiresDate.getTime();
                }
            } catch (ParseException e) {
                
            }
        }

        return System.currentTimeMillis() + defaultTtlMs;
    }

    private void writeToDisk(final TileEntry entry) {
        new AsyncTask<Void, Void, Void>() {
            @Override
            protected Void doInBackground(Void... params) {
                SQLiteDatabase db = dbHelper.getWritableDatabase();
                db.beginTransaction();
                try {
                    db.execSQL("INSERT OR REPLACE INTO tile_cache (zoom, x, y, image_bytes, etag, last_modified, expires_at, access_time, size_bytes) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)",
                            new Object[]{entry.zoom, entry.x, entry.y, entry.imageBytes,
                                    entry.etag, entry.lastModified, entry.expiresAt,
                                    entry.accessTime, entry.sizeBytes});
                    db.setTransactionSuccessful();
                } finally {
                    db.endTransaction();
                }
                return null;
            }
        }.execute();
    }

    private void updateExpiration(TileEntry entry) {
        entry.expiresAt = System.currentTimeMillis() + defaultTtlMs;
        entry.accessTime = System.currentTimeMillis();
        writeToDisk(entry);
    }

    private void addToMemoryCache(long key, android.graphics.Bitmap bitmap, long sizeBytes) {
        synchronized (cacheLock) {
            long realBytes = BitmapCompat.getByteCount(bitmap);

            android.graphics.Bitmap existing = memoryCache.get(key);
            if (existing != null) {
                currentSizeBytes -= BitmapCompat.getByteCount(existing);
                memoryCache.remove(key);
            }

            while (currentSizeBytes + realBytes > maxSizeBytes && !memoryCache.isEmpty()) {
                java.util.Map.Entry<Long, android.graphics.Bitmap> oldest = memoryCache.entrySet().iterator().next();
                if (oldest == null) break;
                currentSizeBytes -= BitmapCompat.getByteCount(oldest.getValue());
                memoryCache.remove(oldest.getKey());
            }

            memoryCache.put(key, bitmap);
            currentSizeBytes += realBytes;
        }
    }

    public void clearCache() {
        new AsyncTask<Void, Void, Void>() {
            @Override
            protected Void doInBackground(Void... params) {
                SQLiteDatabase db = dbHelper.getWritableDatabase();
                db.execSQL("DELETE FROM tile_cache");
                return null;
            }
        }.execute();
    }

    public void shutdown() {
        synchronized (cacheLock) {
            memoryCache.clear();
            currentSizeBytes = 0;
        }
    }

    private static class TileEntry {
        int zoom;
        int x;
        int y;
        byte[] imageBytes;
        String etag;
        String lastModified;
        long expiresAt;
        long accessTime;
        long sizeBytes;
    }
}
