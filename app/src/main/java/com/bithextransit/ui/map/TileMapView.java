package com.bithextransit.ui.map;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.util.AttributeSet;
import android.view.GestureDetector;
import android.view.MotionEvent;
import android.view.ScaleGestureDetector;
import android.view.SurfaceHolder;
import android.view.SurfaceView;
import android.view.View;

import com.bithextransit.R;
import com.bithextransit.data.db.DiskTileCache;
import com.bithextransit.domain.model.Route;
import com.bithextransit.domain.model.Station;

import java.util.ArrayList;
import java.util.List;





public class TileMapView extends SurfaceView implements SurfaceHolder.Callback, View.OnTouchListener {

    private static final int TILE_SIZE = 256;
    private static final int MIN_ZOOM = 10;
    private static final int MAX_ZOOM = 14;
    private static final int DEFAULT_ZOOM = 12;

    private static final double TEHRAN_NORTH = 35.830;
    private static final double TEHRAN_SOUTH = 35.355;
    private static final double TEHRAN_WEST = 51.110;
    private static final double TEHRAN_EAST = 51.670;

    private static final double TEHRAN_LAT = 35.6892;
    private static final double TEHRAN_LON = 51.3890;

    private static final int MARKER_SIZE = 24;
    private static final int MARKER_HALF = MARKER_SIZE / 2;
    private static final int BOUNDS_PADDING = 400;

    private static final long VIEWPORT_QUERY_INTERVAL_MS = 120;
    public static final int MIN_STATION_ZOOM = 13;

    private Context context;
    private SurfaceHolder holder;
    private Paint paint;
    private Paint textPaint;
    private Paint busPaint;
    private Paint subwayPaint;
    private Paint bothPaint;

    private double centerLat = TEHRAN_LAT;
    private double centerLon = TEHRAN_LON;
    private int zoom = DEFAULT_ZOOM;
    private int maxZoom = 14;
    private int minStationZoom = 13;
    private int screenWidth = 240;
    private int screenHeight = 320;

    private ScaleGestureDetector scaleDetector;
    private GestureDetector gestureDetector;

    private DiskTileCache diskTileCache;
    private volatile boolean isRunning = true;
    private volatile boolean needsRedraw = true;
    private volatile boolean isPinching = false;
    private volatile float currentScale = 1.0f;
    private Thread renderThread;

    private int backgroundColor;
    private long lastViewportQuery = 0;

    private Bitmap markerBusBitmap;
    private Bitmap markerSubwayBitmap;
    private Bitmap markerBothBitmap;

    private List<Station> visibleStations = new ArrayList<Station>();
    private double userLat = 0;
    private double userLon = 0;
    private float userBearing = -1f;
    private boolean hasUserLocation = false;
    private boolean nightMode = false;
    private boolean hasTiles = true;
    private android.graphics.Bitmap noMapGrid;
    private int noMapGridW = -1, noMapGridH = -1;
    private boolean noMapGridNight = false;
    private Route activeRoute;
    private com.bithextransit.domain.routing.RoutePlan activePlan;

    private OnStationClickListener stationClickListener;
    private OnPlanStationClickListener planStationClickListener;
    private OnViewportChangeListener viewportChangeListener;

    private boolean isPanning = false;
    private static final float TAP_THRESHOLD = 10.0f;

    public interface OnMapLongPressListener {
        void onLongPress(double lat, double lon);
    }

    private OnMapLongPressListener longPressListener;
    public void setOnMapLongPressListener(OnMapLongPressListener l) { this.longPressListener = l; }

    public interface OnPlanStationClickListener {
        void onPlanStationClicked(int stationCode, String stationName, boolean isTransfer);
    }

    public interface OnMapTapListener {
        void onMapTapped();
    }

    private OnMapTapListener mapTapListener;
    public void setOnMapTapListener(OnMapTapListener l) { this.mapTapListener = l; }

    public interface OnStationClickListener {
        void onStationClicked(int stationCode);
    }

    public interface OnViewportChangeListener {
        void onViewportChanged(double minLat, double maxLat, double minLon, double maxLon);
    }

    public TileMapView(Context context) {
        super(context);
        init(context);
    }

    public TileMapView(Context context, AttributeSet attrs) {
        super(context, attrs);
        init(context);
    }

    private void init(Context context) {
        this.context = context;
        holder = getHolder();
        holder.addCallback(this);
        setOnTouchListener(this);
        setFocusable(true);

        backgroundColor = Color.parseColor("#e0f0e0");

        paint = new Paint();
        paint.setColor(Color.parseColor("#e0e0e0"));

        textPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        textPaint.setColor(Color.BLACK);
        textPaint.setTextSize(14);

        busPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        busPaint.setColor(Color.BLUE);

        subwayPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        subwayPaint.setColor(Color.GREEN);

        bothPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        bothPaint.setColor(Color.MAGENTA);

        if (!pStnInited) {
            pStnInited = true;
            pStnRing.setColor(0xFFFFFFFF);
            pStnRing.setStyle(Paint.Style.STROKE);
            pStnRing.setStrokeWidth(2);
            pStnFill.setStyle(Paint.Style.FILL);
            pStnText.setColor(0xFFFFFFFF);
            pStnText.setFakeBoldText(true);
            pStnText.setTextAlign(Paint.Align.CENTER);
        }

        scaleDetector = new ScaleGestureDetector(context, new ScaleListener());
        gestureDetector = new GestureDetector(context, new GestureListener());

        try {
            markerBusBitmap = BitmapFactory.decodeResource(context.getResources(), R.drawable.ic_marker_bus);
            markerSubwayBitmap = BitmapFactory.decodeResource(context.getResources(), R.drawable.ic_marker_subway);
            markerBothBitmap = BitmapFactory.decodeResource(context.getResources(), R.drawable.ic_marker_both);
            android.util.Log.i("BitHexMap", "bus=" + (markerBusBitmap != null) + " subway=" + (markerSubwayBitmap != null) + " both=" + (markerBothBitmap != null));
        } catch (Exception ignored) {
        }

        diskTileCache = new DiskTileCache(context);
        diskTileCache.setListener(new DiskTileCache.TileCacheListener() {
            @Override
            public void onTileLoaded(int zoom, int x, int y, Bitmap bitmap) {
                invalidateMap();
            }

            @Override
            public void onTileError(int zoom, int x, int y, Exception e) {
            }
        });
    }

    public void setPlanStationClickListener(OnPlanStationClickListener listener) {
        this.planStationClickListener = listener;
    }

    public void setStationClickListener(OnStationClickListener listener) {
        this.stationClickListener = listener;
    }

    public void setViewportChangeListener(OnViewportChangeListener listener) {
        this.viewportChangeListener = listener;
    }

    public void setUserLocation(double lat, double lon, float bearing) {
        this.userLat = lat;
        this.userLon = lon;
        this.userBearing = bearing;
        this.hasUserLocation = true;
        invalidateMap();
    }

    public void setUserBearing(float bearing) {
        if (!hasUserLocation) return;
        float diff = Math.abs(this.userBearing - bearing);
        if (diff < 4f || diff > 356f) return;  
        this.userBearing = bearing;
        invalidateMap();
    }

    public void setHasTiles(boolean has) {
        if (this.hasTiles != has) { this.hasTiles = has; invalidateMap(); }
    }

    public void setNightMode(boolean enabled) {
        if (this.nightMode == enabled) return;
        this.nightMode = enabled;
        noMapGrid = null;
        invalidateMap();
    }

    public boolean isNightMode() { return nightMode; }

    public void zoomIn() {
        if (zoom < maxZoom) {
            zoom++;
            centerLat = clampLat(centerLat, zoom);
            centerLon = clampLon(centerLon, zoom);
            lastViewportQuery = 0;
            notifyViewportChanged();
            invalidateMap();
        }
    }

    public void zoomOut() {
        if (zoom > MIN_ZOOM) {
            zoom--;
            centerLat = clampLat(centerLat, zoom);
            centerLon = clampLon(centerLon, zoom);
            lastViewportQuery = 0;
            notifyViewportChanged();
            invalidateMap();
        }
    }

    public void resetToTehran() {
        centerLat = TEHRAN_LAT; centerLon = TEHRAN_LON; zoom = DEFAULT_ZOOM;
        lastViewportQuery = 0; notifyViewportChanged(); invalidateMap();
    }

    public boolean hasUserLocation() {
        return hasUserLocation;
    }

    public double getUserLatitude() { return userLat; }
    public double getUserLongitude() { return userLon; }

    public void setStations(List<Station> stations) {
        this.visibleStations = stations != null ? stations : new ArrayList<Station>();
        invalidateMap();
    }

    @Override
    public void surfaceCreated(SurfaceHolder holder) {
        isRunning = true;
        renderThread = new Thread(renderLoop);
        renderThread.start();
    }

    @Override
    public void surfaceChanged(SurfaceHolder holder, int format, int width, int height) {
        screenWidth = width;
        screenHeight = height;
        invalidateMap();
    }

    @Override
    public void surfaceDestroyed(SurfaceHolder holder) {
        isRunning = false;
        if (renderThread != null) {
            renderThread.interrupt();
            renderThread = null;
        }
    }

    public void invalidateMap() {
        needsRedraw = true;
    }

    private final Runnable renderLoop = new Runnable() {
        @Override
        public void run() {
            while (isRunning) {
                if (needsRedraw) {
                    needsRedraw = false;
                    Canvas canvas = null;
                    try {
                        canvas = holder.lockCanvas();
                        if (canvas != null) {
                            drawMap(canvas);
                        }
                    } catch (Exception e) {
                    } finally {
                        if (canvas != null) {
                            try {
                                holder.unlockCanvasAndPost(canvas);
                            } catch (Exception ignored) {
                            }
                        }
                    }
                }
                try {
                    Thread.sleep(30);
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    break;
                }
            }
        }
    };

    private void drawMap(Canvas canvas) {
        canvas.drawColor(backgroundColor);

        boolean scaled = isPinching && Math.abs(currentScale - 1.0f) > 0.01f;
        if (scaled) {
            canvas.save();
            canvas.scale(currentScale, currentScale, screenWidth / 2.0f, screenHeight / 2.0f);
        }

        int tileSize = TILE_SIZE;
        double centerX = lonToX(centerLon, zoom);
        double centerY = latToY(centerLat, zoom);
        int tileCenterX = (int) (centerX / tileSize);
        int tileCenterY = (int) (centerY / tileSize);
        int offsetX = (int) (centerX - tileCenterX * tileSize);
        int offsetY = (int) (centerY - tileCenterY * tileSize);
        int tilesX = screenWidth / tileSize + 2;
        int tilesY = screenHeight / tileSize + 2;

        if (hasTiles) {
            for (int ty = tileCenterY - tilesY / 2 - 1; ty <= tileCenterY + tilesY / 2 + 1; ty++) {
                for (int tx = tileCenterX - tilesX / 2 - 1; tx <= tileCenterX + tilesX / 2 + 1; tx++) {
                    Bitmap tile = getTile(tx, ty, zoom);
                    int left = (tx - tileCenterX) * tileSize - offsetX + screenWidth / 2;
                    int top = (ty - tileCenterY) * tileSize - offsetY + screenHeight / 2;
                    if (tile != null) {
                        canvas.drawBitmap(tile, left, top, paint);
                    } else {
                        canvas.drawRect(left, top, left + tileSize, top + tileSize, paint);
                        canvas.drawText("?", left + tileSize / 2, top + tileSize / 2, textPaint);
                    }
                }
            }
        } else {
            drawNoMapBackground(canvas);
        }

        drawActiveRoute(canvas);
        drawPlan(canvas);
        drawPlanStations(canvas);
        drawStationMarkers(canvas);
        drawUserMarker(canvas);

        paint.setColor(Color.BLACK);
        paint.setTextSize(10);
        paint.setStyle(Paint.Style.FILL);
        canvas.drawRect(2, screenHeight - 14, 200, screenHeight - 2, paint);
        paint.setColor(Color.WHITE);
        paint.setTextSize(10);
        canvas.drawText("\u00A9 OpenStreetMap contributors", 4, screenHeight - 6, paint);

        if (scaled) {
            canvas.restore();
        }

        if (nightMode) {
            drawNightOverlay(canvas);
        }
    }

    private void drawNoMapBackground(Canvas canvas) {
        if (noMapGrid == null || noMapGridW != screenWidth || noMapGridH != screenHeight
                || noMapGridNight != nightMode) {
            if (screenWidth <= 0 || screenHeight <= 0) return;
            noMapGrid = Bitmap.createBitmap(screenWidth, screenHeight, Bitmap.Config.ARGB_8888);
            Canvas c = new Canvas(noMapGrid);
            c.drawColor(nightMode ? 0xFF1A2025 : 0xFFE8ECEF);
            Paint grid = new Paint();
            grid.setColor(nightMode ? 0xFF2A3035 : 0xFFD5DBE0);
            grid.setStrokeWidth(1);
            int gridSize = 64;
            for (int x = 0; x < screenWidth; x += gridSize) c.drawLine(x, 0, x, screenHeight, grid);
            for (int y = 0; y < screenHeight; y += gridSize) c.drawLine(0, y, screenWidth, y, grid);
            noMapGridW = screenWidth;
            noMapGridH = screenHeight;
            noMapGridNight = nightMode;
        }
        canvas.drawBitmap(noMapGrid, 0, 0, null);

        if (hasUserLocation) {
            float ux = (float) lonToScreenX(userLon, zoom, centerLon, screenWidth);
            float uy = (float) latToScreenY(userLat, zoom, centerLat, screenHeight);
            double mpp = 156543.03392 * Math.cos(Math.toRadians(centerLat)) / Math.pow(2, zoom);
            Paint ring = new Paint(Paint.ANTI_ALIAS_FLAG);
            ring.setStyle(Paint.Style.STROKE);
            ring.setStrokeWidth(1);
            ring.setColor(nightMode ? 0x66FFFFFF : 0x662196F3);
            int[] distances = {200, 500, 1000, 2000};
            for (int d : distances) {
                float r = (float)(d / mpp);
                if (r > 20 && r < screenWidth * 1.5f) {
                    canvas.drawCircle(ux, uy, r, ring);
                }
            }
        }

        Paint msg = new Paint(Paint.ANTI_ALIAS_FLAG);
        msg.setColor(nightMode ? 0xFF9AA5B1 : 0xFF7A8792);
        msg.setTextAlign(Paint.Align.CENTER);
        msg.setTextSize(14);
        msg.setFakeBoldText(true);
        canvas.drawText("نقشه در دسترس نیست", screenWidth / 2, screenHeight / 2 - 20, msg);
        msg.setTextSize(10);
        msg.setFakeBoldText(false);
        canvas.drawText("ایستگاه‌ها و مسیریابی فعال هستند", screenWidth / 2, screenHeight / 2, msg);
        msg.setTextSize(9);
        canvas.drawText("از جستجو یا ضربه روی نقشه استفاده کنید", screenWidth / 2, screenHeight / 2 + 18, msg);
    }

    private void drawPlan(Canvas canvas) {
        if (activePlan == null || activePlan.segments == null) return;

        
        int[] palette = ROUTE_PALETTE;

        int transferCount = 0;
        int busColorIdx = 0;

        for (com.bithextransit.domain.routing.RoutePlan.Segment seg : activePlan.segments) {
            if (seg.type == com.bithextransit.domain.routing.RoutePlan.Segment.TYPE_BUS) {
                drawBusSegment(canvas, seg, palette[busColorIdx % palette.length]);
                busColorIdx++;
            } else {
                drawWalkSegment(canvas, seg);
            }
        }

        
        if (!activePlan.segments.isEmpty()) {
            com.bithextransit.domain.routing.RoutePlan.Segment first = activePlan.segments.get(0);
            com.bithextransit.domain.routing.RoutePlan.Segment last =
                    activePlan.segments.get(activePlan.segments.size() - 1);
            drawEndpointMarker(canvas, first.fromLat, first.fromLon, 0xFF2E7D32, "مبدأ");
            drawEndpointMarker(canvas, last.toLat, last.toLon, 0xFFC62828, "مقصد");

            
            for (int i = 0; i < activePlan.segments.size() - 1; i++) {
                com.bithextransit.domain.routing.RoutePlan.Segment a = activePlan.segments.get(i);
                com.bithextransit.domain.routing.RoutePlan.Segment b = activePlan.segments.get(i + 1);
                if (a.type == com.bithextransit.domain.routing.RoutePlan.Segment.TYPE_BUS
                        && b.type == com.bithextransit.domain.routing.RoutePlan.Segment.TYPE_BUS) {
                    drawEndpointMarker(canvas, a.toLat, a.toLon, 0xFFFFB300, null);
                    transferCount++;
                }
            }
        }
    }

    private void drawBusSegment(Canvas canvas, com.bithextransit.domain.routing.RoutePlan.Segment seg, int color) {
        if (seg.vertices == null || seg.vertices.length() < 5) {
            
            float sx1 = (float) lonToScreenX(seg.fromLon, zoom, centerLon, screenWidth);
            float sy1 = (float) latToScreenY(seg.fromLat, zoom, centerLat, screenHeight);
            float sx2 = (float) lonToScreenX(seg.toLon, zoom, centerLon, screenWidth);
            float sy2 = (float) latToScreenY(seg.toLat, zoom, centerLat, screenHeight);
            Paint line = new Paint(Paint.ANTI_ALIAS_FLAG);
            line.setColor(color);
            line.setStyle(Paint.Style.STROKE);
            line.setStrokeWidth(5);
            canvas.drawLine(sx1, sy1, sx2, sy2, line);
            return;
        }

        String[] pairs = seg.vertices.split(";");
        android.graphics.Path path = new android.graphics.Path();
        boolean started = false;
        for (String pair : pairs) {
            String[] parts = pair.trim().split(",");
            if (parts.length < 2) continue;
            try {
                double lon = Double.parseDouble(parts[0].trim());
                double lat = Double.parseDouble(parts[1].trim());
                float x = (float) lonToScreenX(lon, zoom, centerLon, screenWidth);
                float y = (float) latToScreenY(lat, zoom, centerLat, screenHeight);
                if (!started) { path.moveTo(x, y); started = true; }
                else path.lineTo(x, y);
            } catch (NumberFormatException ignored) {}
        }

        if (!started) return;

        
        Paint casing = new Paint(Paint.ANTI_ALIAS_FLAG);
        casing.setStyle(Paint.Style.STROKE);
        casing.setStrokeWidth(9);
        casing.setColor(0xCCFFFFFF);
        canvas.drawPath(path, casing);

        
        Paint line = new Paint(Paint.ANTI_ALIAS_FLAG);
        line.setStyle(Paint.Style.STROKE);
        line.setStrokeWidth(5);
        line.setColor(color);
        canvas.drawPath(path, line);
    }

    private void drawWalkSegment(Canvas canvas, com.bithextransit.domain.routing.RoutePlan.Segment seg) {
        float sx1 = (float) lonToScreenX(seg.fromLon, zoom, centerLon, screenWidth);
        float sy1 = (float) latToScreenY(seg.fromLat, zoom, centerLat, screenHeight);
        float sx2 = (float) lonToScreenX(seg.toLon, zoom, centerLon, screenWidth);
        float sy2 = (float) latToScreenY(seg.toLat, zoom, centerLat, screenHeight);

        Paint dash = new Paint(Paint.ANTI_ALIAS_FLAG);
        dash.setStyle(Paint.Style.STROKE);
        dash.setStrokeWidth(4);
        dash.setColor(0xFF757575);
        dash.setPathEffect(new android.graphics.DashPathEffect(new float[]{8, 6}, 0));
        canvas.drawLine(sx1, sy1, sx2, sy2, dash);
    }

    private void drawEndpointMarker(Canvas canvas, double lat, double lon, int color, String label) {
        if (lat == 0 && lon == 0) return;
        float sx = (float) lonToScreenX(lon, zoom, centerLon, screenWidth);
        float sy = (float) latToScreenY(lat, zoom, centerLat, screenHeight);
        if (sx < -30 || sx > screenWidth + 30 || sy < -30 || sy > screenHeight + 30) return;

        Paint white = new Paint(Paint.ANTI_ALIAS_FLAG);
        white.setColor(0xFFFFFFFF);
        white.setStyle(Paint.Style.STROKE);
        white.setStrokeWidth(3);
        canvas.drawCircle(sx, sy, 9, white);

        Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
        fill.setColor(color);
        canvas.drawCircle(sx, sy, 9, fill);

        if (label != null) {
            Paint text = new Paint(Paint.ANTI_ALIAS_FLAG);
            text.setColor(0xFFFFFFFF);
            text.setTextSize(16);
            text.setFakeBoldText(true);
            text.setTextAlign(Paint.Align.CENTER);
            float ty = sy + 5;
            canvas.drawText(label, sx, ty, text);
        }
    }

    private void drawPlanStations(Canvas canvas) {
        if (activePlan == null) return;
        java.util.List<com.bithextransit.domain.routing.RoutePlan.StationOnPlan> stations =
                activePlan.getAllStations();
        if (stations == null) return;

        for (com.bithextransit.domain.routing.RoutePlan.StationOnPlan st : stations) {
            float sx = (float) lonToScreenX(st.lon, zoom, centerLon, screenWidth);
            float sy = (float) latToScreenY(st.lat, zoom, centerLat, screenHeight);
            if (sx < -20 || sx > screenWidth + 20 || sy < -20 || sy > screenHeight + 20) continue;

            int color;
            float radius;
            if (st.isStart) {
                color = 0xFF2E7D32; radius = 11;
            } else if (st.isEnd) {
                color = 0xFFC62828; radius = 11;
            } else if (st.isTransfer) {
                color = 0xFFFFB300; radius = 10;
            } else {
                color = 0xFF1976D2; radius = 7;
            }

            canvas.drawCircle(sx, sy, radius + 1, pStnRing);
            pStnFill.setColor(color);
            canvas.drawCircle(sx, sy, radius, pStnFill);
            pStnText.setTextSize(radius > 9 ? 11 : 9);
            String num = String.valueOf(st.order);
            canvas.drawText(num, sx, sy + (radius / 3.0f), pStnText);
        }
    }

    private void drawNightOverlay(Canvas canvas) {
        Paint p = new Paint();
        p.setColor(0xAA000000);  
        canvas.drawRect(0, 0, screenWidth, screenHeight, p);
    }

    private void drawUserMarker(Canvas canvas) {
        if (!hasUserLocation) return;
        float sx = (float) lonToScreenX(userLon, zoom, centerLon, screenWidth);
        float sy = (float) latToScreenY(userLat, zoom, centerLat, screenHeight);
        if (sx < -30 || sx > screenWidth + 30 || sy < -30 || sy > screenHeight + 30) return;

        
        Paint halo = new Paint(Paint.ANTI_ALIAS_FLAG);
        halo.setColor(0x222196F3);
        canvas.drawCircle(sx, sy, 12, halo);

        
        Paint ring = new Paint(Paint.ANTI_ALIAS_FLAG);
        ring.setColor(0xFFFFFFFF);
        ring.setStyle(Paint.Style.STROKE);
        ring.setStrokeWidth(2);
        canvas.drawCircle(sx, sy, 6, ring);

        
        Paint blue = new Paint(Paint.ANTI_ALIAS_FLAG);
        blue.setColor(0xFF2196F3);
        canvas.drawCircle(sx, sy, 6, blue);

        
        if (userBearing >= 0 && userBearing < 360) {
            canvas.save();
            canvas.rotate(userBearing, sx, sy);
            android.graphics.Path arrow = new android.graphics.Path();
            arrow.moveTo(sx, sy - 15);          
            arrow.lineTo(sx - 5, sy - 9);       
            arrow.lineTo(sx + 5, sy - 9);       
            arrow.close();
            Paint arr = new Paint(Paint.ANTI_ALIAS_FLAG);
            arr.setColor(0xFF2196F3);
            arr.setStyle(Paint.Style.FILL);
            canvas.drawPath(arrow, arr);
            canvas.restore();
        }
    }

    private void drawStationMarkers(Canvas canvas) {
        if (zoom < minStationZoom) return;
        int drawn = 0;
        for (Station station : visibleStations) {
            float sx = (float) lonToScreenX(station.getLongitude(), zoom, centerLon, screenWidth);
            float sy = (float) latToScreenY(station.getLatitude(), zoom, centerLat, screenHeight);
            if (sx < -MARKER_HALF || sx > screenWidth + MARKER_HALF
                    || sy < -MARKER_HALF || sy > screenHeight + MARKER_HALF) {
                continue;
            }
            
            Bitmap icon = markerBusBitmap;
            if (icon != null && !icon.isRecycled()) {
                canvas.drawBitmap(icon, sx - icon.getWidth() / 2f, sy - icon.getHeight() / 2f, null);
            } else {
                
                Paint p = getStationPaint(station.getType());
                canvas.drawCircle(sx, sy, MARKER_HALF + 2, paint_white_border);
                canvas.drawCircle(sx, sy, MARKER_HALF, p);
            }
            drawn++;
        }

    }

    private static final int[] ROUTE_PALETTE = {
        0xFF1976D2, 0xFF388E3C, 0xFFD32F2F, 0xFF7B1FA2,
        0xFFF57C00, 0xFF00796B, 0xFFC2185B, 0xFF455A64
    };

    private final Paint pStnRing = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint pStnFill = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint pStnText = new Paint(Paint.ANTI_ALIAS_FLAG);
    private boolean pStnInited = false;

    private final Paint paint_white_border = makeBorderPaint();
    private static Paint makeBorderPaint() {
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setColor(0xFFFFFFFF);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(2);
        return p;
    }





    private Paint getStationPaint(int type) {
        if (Station.isBoth(type)) return bothPaint;
        if (Station.isSubway(type)) return subwayPaint;
        return busPaint;
    }

    private Bitmap getTile(int x, int y, int z) {
        return diskTileCache.getTile(z, x, y);
    }

    private double lonToX(double lon, int zoom) {
        return (lon + 180.0) / 360.0 * Math.pow(2, zoom) * TILE_SIZE;
    }

    private double latToY(double lat, int zoom) {
        double latRad = Math.toRadians(lat);
        return (1.0 - Math.log(Math.tan(latRad) + 1.0 / Math.cos(latRad)) / Math.PI) / 2.0
                * Math.pow(2, zoom) * TILE_SIZE;
    }

    private double screenXToLon(float screenX, int zoom, double centerLon, int screenWidth) {
        double centerX = lonToX(centerLon, zoom);
        double x = centerX + screenX - screenWidth / 2.0;
        return x / Math.pow(2, zoom) / TILE_SIZE * 360.0 - 180.0;
    }

    private double screenYToLat(float screenY, int zoom, double centerLat, int screenHeight) {
        double centerY = latToY(centerLat, zoom);
        double y = centerY + screenY - screenHeight / 2.0;
        double n = Math.PI - 2.0 * Math.PI * y / (Math.pow(2, zoom) * TILE_SIZE);
        return Math.toDegrees(Math.atan(Math.sinh(n)));
    }

    private float lonToScreenX(double lon, int zoom, double centerLon, int screenWidth) {
        double centerX = lonToX(centerLon, zoom);
        double lonX = lonToX(lon, zoom);
        return (float) (lonX - centerX + screenWidth / 2.0);
    }

    private float latToScreenY(double lat, int zoom, double centerLat, int screenHeight) {
        double centerY = latToY(centerLat, zoom);
        double latY = latToY(lat, zoom);
        return (float) (latY - centerY + screenHeight / 2.0);
    }

    @Override
    public boolean onTouch(View v, MotionEvent event) {
        scaleDetector.onTouchEvent(event);
        gestureDetector.onTouchEvent(event);

        if (event.getAction() == MotionEvent.ACTION_UP || event.getAction() == MotionEvent.ACTION_CANCEL) {
            lastViewportQuery = 0;
            notifyViewportChanged();
        }

        if (!isPanning && event.getAction() == MotionEvent.ACTION_UP) {
            float tx = event.getX(), ty = event.getY();

            
            if (activePlan != null && planStationClickListener != null) {
                com.bithextransit.domain.routing.RoutePlan.StationOnPlan ps = getTappedPlanStation(tx, ty);
                if (ps != null) {
                    planStationClickListener.onPlanStationClicked(ps.code, ps.name, ps.isTransfer);
                    return true;
                }
            }

            
            if (stationClickListener != null) {
                Station tappedStation = getTappedStation(tx, ty);
                if (tappedStation != null) {
                    stationClickListener.onStationClicked(tappedStation.getStationCode());
                    return true;
                }
            }

            
            if (mapTapListener != null) {
                mapTapListener.onMapTapped();
            }
        }
        return true;
    }

    private com.bithextransit.domain.routing.RoutePlan.StationOnPlan getTappedPlanStation(float tx, float ty) {
        if (activePlan == null) return null;
        java.util.List<com.bithextransit.domain.routing.RoutePlan.StationOnPlan> stations =
                activePlan.getAllStations();
        if (stations == null) return null;
        com.bithextransit.domain.routing.RoutePlan.StationOnPlan best = null;
        float bestDist = Float.MAX_VALUE;
        for (com.bithextransit.domain.routing.RoutePlan.StationOnPlan st : stations) {
            float sx = (float) lonToScreenX(st.lon, zoom, centerLon, screenWidth);
            float sy = (float) latToScreenY(st.lat, zoom, centerLat, screenHeight);
            float dx = sx - tx;
            float dy = sy - ty;
            float dist = dx * dx + dy * dy;
            if (dist < bestDist && dist < 30 * 30) {
                best = st;
                bestDist = dist;
            }
        }
        return best;
    }

    private Station getTappedStation(float touchX, float touchY) {
        if (zoom < minStationZoom) return null;
        Station closest = null;
        float closestDist = Float.MAX_VALUE;
        for (Station station : visibleStations) {
            float screenX = (float) lonToScreenX(station.getLongitude(), zoom, centerLon, screenWidth);
            float screenY = (float) latToScreenY(station.getLatitude(), zoom, centerLat, screenHeight);
            float dx = screenX - touchX;
            float dy = screenY - touchY;
            float dist = dx * dx + dy * dy;
            if (dist < closestDist && dist < MARKER_HALF * MARKER_HALF * 4) {
                closest = station;
                closestDist = dist;
            }
        }
        return closest;
    }

    private class ScaleListener extends ScaleGestureDetector.SimpleOnScaleGestureListener {
        @Override
        public boolean onScaleBegin(ScaleGestureDetector d) {
            currentScale = 1.0f;
            isPinching = true;
            invalidateMap();
            return super.onScaleBegin(d);
        }

        @Override
        public boolean onScale(ScaleGestureDetector d) {
            currentScale *= d.getScaleFactor();
            if (currentScale > 3.0f) currentScale = 3.0f;
            if (currentScale < 0.34f) currentScale = 0.34f;
            invalidateMap();
            return true;
        }

        @Override
        public void onScaleEnd(ScaleGestureDetector d) {
            isPinching = false;
            int delta = (int) Math.round(Math.log(currentScale) / Math.log(2));
            if (delta != 0) {
                int old = zoom;
                zoom = Math.max(MIN_ZOOM, Math.min(maxZoom, zoom + delta));
                if (zoom != old) lastViewportQuery = 0;
            }
            currentScale = 1.0f;
            notifyViewportChanged();
            invalidateMap();
        }
    }

    private class GestureListener extends GestureDetector.SimpleOnGestureListener {
        private float downX = 0;
        private float downY = 0;

        @Override
        public boolean onDown(MotionEvent e) {
            downX = e.getX();
            downY = e.getY();
            isPanning = false;
            return true;
        }

        @Override
        public boolean onScroll(MotionEvent e1, MotionEvent e2, float distanceX, float distanceY) {
            if (!isPanning && (Math.abs(e2.getX() - downX) > TAP_THRESHOLD
                    || Math.abs(e2.getY() - downY) > TAP_THRESHOLD)) {
                isPanning = true;
            }

            double metersPerPixel = 156543.03392 * Math.cos(Math.toRadians(centerLat)) / Math.pow(2, zoom);
            double deltaLon = distanceX * metersPerPixel / 111320.0;
            double deltaLat = -distanceY * metersPerPixel / 111320.0;

            centerLon += deltaLon;
            centerLat += deltaLat;

            centerLat = clampLat(centerLat, zoom);
            centerLon = clampLon(centerLon, zoom);

            invalidateMap();
            notifyViewportChanged();
            return true;
        }

        @Override
        public void onLongPress(MotionEvent e) {
            double lon = screenXToLon(e.getX(), zoom, centerLon, screenWidth);
            double lat = screenYToLat(e.getY(), zoom, centerLat, screenHeight);
            if (longPressListener != null) longPressListener.onLongPress(lat, lon);
        }

        @Override
        public boolean onSingleTapUp(MotionEvent e) {
            
            return false;
        }
    }

    public void setCenter(double lat, double lon) {
        this.centerLat = clampLat(lat, zoom);
        this.centerLon = clampLon(lon, zoom);
        lastViewportQuery = 0;
        notifyViewportChanged();
        invalidateMap();
    }

    public int getZoom() { return zoom; }

    public void setMaxZoom(int z) {
        this.maxZoom = Math.max(MIN_ZOOM, Math.min(14, z));
        if (zoom > maxZoom) zoom = maxZoom;
        invalidateMap();
    }

    public void setMinStationZoom(int z) {
        this.minStationZoom = Math.max(10, Math.min(14, z));
        invalidateMap();
    }

    public void setZoom(int zoom) {
        this.zoom = Math.max(MIN_ZOOM, Math.min(maxZoom, zoom));
        invalidateMap();
    }

    public void setActivePlan(com.bithextransit.domain.routing.RoutePlan plan) {
        this.activePlan = plan;
        this.activeRoute = null;  
        if (plan != null) {
            double[] b = plan.getBounds();
            if (b != null) {
                double centerLat2 = (b[0] + b[1]) / 2.0;
                double centerLon2 = (b[2] + b[3]) / 2.0;
                setCenter(centerLat2, centerLon2);
                
                double latSpan = b[1] - b[0];
                double lonSpan = b[3] - b[2];
                double span = Math.max(latSpan, lonSpan);
                int newZoom;
                if (span > 0.20) newZoom = 11;
                else if (span > 0.10) newZoom = 12;
                else if (span > 0.05) newZoom = 13;
                else if (span > 0.02) newZoom = 14;
                else newZoom = 15;
                setZoom(newZoom);
            }
        }
        invalidateMap();
    }

    public void clearActivePlan() {
        this.activePlan = null;
        invalidateMap();
    }

    public void setActiveRoute(Route route) {
        this.activeRoute = route;
        invalidateMap();
    }

    public void clearActiveRoute() {
        this.activeRoute = null;
        this.activePlan = null;
        invalidateMap();
    }

    private void drawActiveRoute(Canvas canvas) {
        if (activeRoute == null || activeRoute.getVertices() == null) return;
        String verts = activeRoute.getVertices();
        if (verts.length() < 5) return;

        String[] pairs = verts.split(";");
        java.util.ArrayList<float[]> pts = new java.util.ArrayList<float[]>();
        for (String pair : pairs) {
            String[] parts = pair.trim().split(",");
            if (parts.length < 2) continue;
            try {
                double lon = Double.parseDouble(parts[0].trim());
                double lat = Double.parseDouble(parts[1].trim());
                pts.add(new float[]{
                    (float) lonToScreenX(lon, zoom, centerLon, screenWidth),
                    (float) latToScreenY(lat, zoom, centerLat, screenHeight)
                });
            } catch (NumberFormatException ignored) {}
        }
        if (pts.size() < 2) return;

        android.graphics.Path path = new android.graphics.Path();
        path.moveTo(pts.get(0)[0], pts.get(0)[1]);
        for (int i = 1; i < pts.size(); i++) path.lineTo(pts.get(i)[0], pts.get(i)[1]);

        int type = activeRoute.getRouteType() != null ? activeRoute.getRouteType() : 0;
        int color = type == 2 ? 0xFF4CAF50 : (type == 3 ? 0xFF9C27B0 : 0xFF2196F3);

        Paint casing = new Paint(Paint.ANTI_ALIAS_FLAG);
        casing.setStyle(Paint.Style.STROKE);
        casing.setStrokeWidth(9);
        casing.setColor(0xCCFFFFFF);
        canvas.drawPath(path, casing);

        Paint linePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        linePaint.setStyle(Paint.Style.STROKE);
        linePaint.setStrokeWidth(5);
        linePaint.setColor(color);
        canvas.drawPath(path, linePaint);

        drawDirectionArrows(canvas, pts, color);
    }

    private void drawDirectionArrows(Canvas canvas, java.util.ArrayList<float[]> pts, int color) {
        Paint arrowPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        arrowPaint.setStyle(Paint.Style.FILL);
        arrowPaint.setColor(color);

        float arrowSpacing = 100f;
        float accum = 0f;
        int nextArrow = 1;
        for (int i = 1; i < pts.size(); i++) {
            float[] a = pts.get(i - 1);
            float[] b = pts.get(i);
            float dx = b[0] - a[0];
            float dy = b[1] - a[1];
            float seg = (float) Math.sqrt(dx * dx + dy * dy);
            if (seg < 1f) continue;

            while (accum + seg >= nextArrow * arrowSpacing) {
                float t = (nextArrow * arrowSpacing - accum) / seg;
                float ax = a[0] + dx * t;
                float ay = a[1] + dy * t;
                float angle = (float) Math.atan2(dy, dx);
                float sz = 9f;
                android.graphics.Path tri = new android.graphics.Path();
                tri.moveTo(ax + (float) Math.cos(angle) * sz, ay + (float) Math.sin(angle) * sz);
                tri.lineTo(ax + (float) Math.cos(angle + 2.5f) * sz, ay + (float) Math.sin(angle + 2.5f) * sz);
                tri.lineTo(ax + (float) Math.cos(angle - 2.5f) * sz, ay + (float) Math.sin(angle - 2.5f) * sz);
                tri.close();
                Paint outline = new Paint(Paint.ANTI_ALIAS_FLAG);
                outline.setStyle(Paint.Style.FILL);
                outline.setColor(0xFFFFFFFF);
                canvas.drawPath(tri, outline);
                canvas.drawPath(tri, arrowPaint);
                nextArrow++;
            }
            accum += seg;
        }
    }

    public void setScreenSize(int width, int height) {
        this.screenWidth = width;
        this.screenHeight = height;
    }

    public double[] getCurrentViewportBounds() {
        if (screenWidth <= 0 || screenHeight <= 0) return null;
        double metersPerPixel = 156543.03392 * Math.cos(Math.toRadians(centerLat)) / Math.pow(2, zoom);
        double lonDelta = (screenWidth / 2.0 + BOUNDS_PADDING) * metersPerPixel / 111320.0;
        double latDelta = (screenHeight / 2.0 + BOUNDS_PADDING) * metersPerPixel / 111320.0;
        double minLat = centerLat - latDelta;
        double maxLat = centerLat + latDelta;
        double minLon = centerLon - lonDelta;
        double maxLon = centerLon + lonDelta;
        if (minLat > maxLat) { double _t = minLat; minLat = maxLat; maxLat = _t; }
        if (minLon > maxLon) { double _t = minLon; minLon = maxLon; maxLon = _t; }
        if (minLat < -85.0) minLat = -85.0;
        if (maxLat > 85.0) maxLat = 85.0;
        return new double[]{minLat, maxLat, minLon, maxLon};
    }

    private double clampLat(double lat, int z) {
        double mpp = 156543.03392 * Math.cos(Math.toRadians(lat)) / Math.pow(2, z);
        double halfLat = (screenHeight / 2.0) * mpp / 111320.0;
        double minC = TEHRAN_SOUTH + halfLat;
        double maxC = TEHRAN_NORTH - halfLat;
        if (minC >= maxC) return (TEHRAN_SOUTH + TEHRAN_NORTH) / 2.0;
        return Math.max(minC, Math.min(maxC, lat));
    }

    private double clampLon(double lon, int z) {
        double mpp = 156543.03392 * Math.cos(Math.toRadians(centerLat)) / Math.pow(2, z);
        double halfLon = (screenWidth / 2.0) * mpp / 111320.0;
        double minC = TEHRAN_WEST + halfLon;
        double maxC = TEHRAN_EAST - halfLon;
        if (minC >= maxC) return (TEHRAN_WEST + TEHRAN_EAST) / 2.0;
        return Math.max(minC, Math.min(maxC, lon));
    }

    private void notifyViewportChanged() {
        invalidateMap();
        if (viewportChangeListener == null) return;
        long now = System.currentTimeMillis();
        if (now - lastViewportQuery < VIEWPORT_QUERY_INTERVAL_MS) return;
        lastViewportQuery = now;

        double metersPerPixel = 156543.03392 * Math.cos(Math.toRadians(centerLat)) / Math.pow(2, zoom);
        double lonDelta = (screenWidth / 2.0 + BOUNDS_PADDING) * metersPerPixel / 111320.0;
        double latDelta = (screenHeight / 2.0 + BOUNDS_PADDING) * metersPerPixel / 111320.0;
        double minLat = centerLat - latDelta;
        double maxLat = centerLat + latDelta;
        double minLon = centerLon - lonDelta;
        double maxLon = centerLon + lonDelta;
        if (minLat > maxLat) { double _t = minLat; minLat = maxLat; maxLat = _t; }
        if (minLon > maxLon) { double _t = minLon; minLon = maxLon; maxLon = _t; }
        if (minLat < -85.0) minLat = -85.0;
        if (maxLat > 85.0) maxLat = 85.0;

        viewportChangeListener.onViewportChanged(minLat, maxLat, minLon, maxLon);
    }

}
