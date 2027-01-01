package com.bithextransit.ui;

import android.app.Activity;
import android.os.AsyncTask;
import android.os.Bundle;
import android.text.TextUtils;
import android.view.View;
import android.view.Window;
import android.widget.Button;
import android.widget.EditText;
import android.widget.Toast;

import com.bithextransit.R;
import com.bithextransit.domain.routing.RoutePlan;
import com.bithextransit.domain.routing.RoutePlanner;
import android.hardware.SensorManager;
import android.hardware.SensorEventListener;
import android.hardware.SensorEvent;
import android.hardware.Sensor;
import com.bithextransit.data.network.StationInfoService;
import android.location.LocationManager;
import android.location.LocationListener;
import android.location.Location;
import com.bithextransit.util.PersianDigits;
import android.content.Intent;
import com.bithextransit.domain.model.EtaDetail;
import com.bithextransit.data.network.EtaService;
import com.bithextransit.data.prefs.SharedPrefs;
import com.bithextransit.data.network.StaticTimeService;
import android.os.Handler;
import android.content.Context;
import android.graphics.Typeface;
import android.widget.TextView;
import android.widget.ImageView;
import android.view.ViewGroup;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.ListView;
import com.bithextransit.domain.model.Route;
import com.bithextransit.data.db.DatabaseHelper;
import android.widget.LinearLayout;
import com.bithextransit.data.repository.StationRepositoryImpl;
import com.bithextransit.domain.model.Station;
import com.bithextransit.domain.repository.StationRepository;
import com.bithextransit.ui.map.TileMapView;

import java.util.List;

public class MainActivity extends BaseActivity {

    private static MainActivity instance;
    private static RoutePlan pendingPlan;
    public static void setPendingPlan(RoutePlan p) { pendingPlan = p; }
    public static MainActivity getInstance() { return instance; }

    private android.widget.AutoCompleteTextView etSearch;
    private Button btnSearch;
    private TileMapView mapView;
    private StationRepository stationRepository;
    private DatabaseHelper dbHelper;
    private LinearLayout searchBar;
    private LinearLayout stationCard;
    private LinearLayout cardRoutesContainer;
    private android.widget.ScrollView cardRoutesScroll;
    private android.widget.TextView tvCardName;
    private android.widget.TextView tvCardCode;
    private ListView lvSearchResults;
    private android.widget.ImageView btnFavoriteStar;
    private final Handler etaRefreshHandler = new Handler();
    private final Runnable etaRefreshRunnable = new Runnable() {
        @Override
        public void run() {
            if (currentStationCode > 0 && stationCard.getVisibility() == View.VISIBLE) {
                fetchEtaForCard(currentStationCode);
                etaRefreshHandler.postDelayed(this, 30000);
            }
        }
    };
    private int currentStationCode = 0;
    private int cardGeneration = 0;
    private java.util.List<RowData> cardRows = new java.util.ArrayList<RowData>();


    private long lastRequestId = 0;
    private LocationManager locationManager;
    private LocationListener locationListener;
    private Location lastKnownLocation;
    private RoutePlanner routePlanner;
    private SensorManager sensorManager;
    private SensorEventListener orientationListener;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        instance = this;
        super.onCreate(savedInstanceState);
        getWindow().setSoftInputMode(android.view.WindowManager.LayoutParams.SOFT_INPUT_STATE_HIDDEN);
        requestWindowFeature(Window.FEATURE_NO_TITLE);
        setContentView(R.layout.activity_main);

        dbHelper = com.bithextransit.BitHexTransitApp.getInstance().getDatabaseHelper();
        stationRepository = new StationRepositoryImpl(this);

        etSearch = (android.widget.AutoCompleteTextView) findViewById(R.id.et_search);
        setupSearchAutoComplete();
        searchBar = findViewById(R.id.search_bar);
        stationCard = findViewById(R.id.station_card);
        cardRoutesContainer = findViewById(R.id.card_routes_container);
        cardRoutesScroll = (android.widget.ScrollView) findViewById(R.id.card_routes_scroll);
        tvCardName = findViewById(R.id.tv_card_name);
        tvCardCode = findViewById(R.id.tv_card_code);
        lvSearchResults = (ListView) findViewById(R.id.lv_search_results);
        btnFavoriteStar = findViewById(R.id.btn_favorite_star);
        btnSearch = findViewById(R.id.btn_search);
        mapView = findViewById(R.id.map_view);
        try {
            int tileCount = dbHelper.getTileCount();
            if (tileCount == 0) mapView.setHasTiles(false);
        } catch (Throwable ignored) {}
        try {
            int maxZ = dbHelper.getMaxTileZoom();
            if (maxZ >= 10) {
                mapView.setMaxZoom(maxZ);
                mapView.setMinStationZoom(Math.min(13, maxZ));
            }
        } catch (Throwable ignored) {}


        findViewById(R.id.btn_zoom_in).setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { mapView.zoomIn(); }
        });
        findViewById(R.id.btn_zoom_out).setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { mapView.zoomOut(); }
        });

        
        mapView.setOnMapTapListener(new TileMapView.OnMapTapListener() {
            @Override
            public void onMapTapped() {
                if (stationCard.getVisibility() != View.VISIBLE) return;
                if (!isCardCollapsed()) collapseStationCard();
            }
        });

        mapView.setStationClickListener(new TileMapView.OnStationClickListener() {
            @Override
            public void onStationClicked(int stationCode) {
                showStationCard(stationCode);
            }
        });

        mapView.setPlanStationClickListener(new TileMapView.OnPlanStationClickListener() {
            @Override
            public void onPlanStationClicked(int stationCode, String stationName, boolean isTransfer) {
                if (isTransfer) {
                    Toast.makeText(MainActivity.this, "ایستگاه تعویض: " + stationName, Toast.LENGTH_SHORT).show();
                } else {
                    Toast.makeText(MainActivity.this, stationName + " (" + stationCode + ")", Toast.LENGTH_SHORT).show();
                }
                showStationCard(stationCode);
            }
        });

        mapView.setOnMapLongPressListener(new TileMapView.OnMapLongPressListener() {
            @Override
            public void onLongPress(double lat, double lon) {
                Toast.makeText(MainActivity.this,
                        String.format("%.5f, %.5f", lat, lon), Toast.LENGTH_LONG).show();
            }
        });

        stationCard.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                if (isCardCollapsed()) expandStationCard();
                else collapseStationCard();
            }
        });

        mapView.setViewportChangeListener(new TileMapView.OnViewportChangeListener() {
            @Override
            public void onViewportChanged(double minLat, double maxLat, double minLon, double maxLon) {
                loadStationsInBounds(minLat, maxLat, minLon, maxLon);
            }
        });

        findViewById(R.id.btn_card_close).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                hideStationCard();
            }
        });

        findViewById(R.id.nav_map).setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                if (stationCard.getVisibility() == View.VISIBLE) {
                    if (!isCardCollapsed()) {
                        collapseStationCard();
                        return;
                    }
                }
                hideStationCard();
                mapView.clearActiveRoute();
                mapView.clearActivePlan();
            }
        });

        findViewById(R.id.nav_favorites).setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                if (routePlanner == null) {
                    Toast.makeText(MainActivity.this, "لطفاً صبر کنید...", Toast.LENGTH_SHORT).show();
                    return;
                }
                RouteHistoryDialog.show(MainActivity.this,
                        new RouteHistoryDialog.OnRouteSelected() {
                    @Override public void onRouteSelected(int start, int end) {
                        if (routePlanner != null) {
                            runRoute(start, end);
                        }
                    }
                }, new RouteHistoryDialog.OnStationSelected() {
                    @Override public void onStationSelected(int stationCode) {
                        Station st = stationRepository.getStationByCode(stationCode);
                        if (st != null) {
                            mapView.setCenter(st.getLatitude(), st.getLongitude());
                            mapView.setZoom(15);
                            showStationCard(stationCode);
                        }
                    }
                });
            }
        });

        findViewById(R.id.nav_night).setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                SharedPrefs prefs = com.bithextransit.BitHexTransitApp.getInstance().getSharedPrefs();
                boolean newMode = !prefs.isNightMode();
                prefs.setNightMode(newMode);
                prefs.setNightAuto(false);
                applyNightMode(newMode);
            }
        });

        findViewById(R.id.nav_route).setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                RoutePlannerActivity.start(MainActivity.this);
            }
        });

        btnSearch.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                String query = etSearch.getText().toString().trim();
                if (TextUtils.isEmpty(query)) {
                    double[] bounds = mapView.getCurrentViewportBounds();
                    if (bounds != null) {
                        loadStationsInBounds(bounds[0], bounds[1], bounds[2], bounds[3]);
                    }
                } else {
                    searchStations(query);
                }
            }
        });

        findViewById(R.id.btn_card_close).setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { hideStationCard(); }
        });

        findViewById(R.id.btn_features).setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                if (currentStationCode > 0) openFeaturesDialog(currentStationCode);
            }
        });

        findViewById(R.id.btn_pois).setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                if (currentStationCode > 0) openPoisDialog(currentStationCode);
            }
        });

        findViewById(R.id.btn_ussd).setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                if (currentStationCode > 0) showUssdDialog(currentStationCode);
            }
        });

        findViewById(R.id.btn_menu).setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                showOptionsMenu();
            }
        });

        findViewById(R.id.btn_locate).setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                locateMe();
            }
        });

        initLocation();
        applyNightModeFromPrefs();
        new Thread(new Runnable() {
            @Override public void run() {
                try {
                    final RoutePlanner rp = new RoutePlanner(MainActivity.this);
                    rp.setDiagContext(MainActivity.this);
                    routePlanner = rp;
                    android.util.Log.i("BitHexRoute", "RoutePlanner init OK (async)");
                } catch (Throwable t) {
                    android.util.Log.e("BitHexRoute", "RoutePlanner init FAILED", t);
                }
            }
        }, "planner-init").start();
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (pendingPlan != null) {
            final RoutePlan p = pendingPlan;
            pendingPlan = null;
            renderPlanOnMap(p);
        }
        double[] bounds = mapView.getCurrentViewportBounds();
        if (bounds != null) {
            loadStationsInBounds(bounds[0], bounds[1], bounds[2], bounds[3]);
        }
    }

    



    private void loadStationsInBounds(final double minLat, final double maxLat,
                                      final double minLon, final double maxLon) {
        
        if (mapView != null && mapView.getZoom() < TileMapView.MIN_STATION_ZOOM) {
            mapView.setStations(new java.util.ArrayList<Station>());
            return;
        }
        final long requestId = ++lastRequestId;

        new AsyncTask<Void, Void, List<Station>>() {
            @Override
            protected List<Station> doInBackground(Void... params) {
                return stationRepository.getStationsInBounds(minLat, maxLat, minLon, maxLon);
            }

            @Override
            protected void onPostExecute(List<Station> stations) {
                if (isFinishing()) return;
                if (requestId < lastRequestId) return;
                if (stations != null && !stations.isEmpty()) {
                    
                    
                    final double cLat = (minLat + maxLat) / 2.0;
                    final double cLon = (minLon + maxLon) / 2.0;
                                        
                    double latSpan = maxLat - minLat;
                    int cap = latSpan > 0.20 ? 400 : (latSpan > 0.08 ? 600 : 900);
                    

                    mapView.setStations(stations);
                }
            }
        }.execute();
    }

    


    private int dp(int v) {
        return (int)(v * getResources().getDisplayMetrics().density);
    }

    private void searchStations(final String query) {
        new AsyncTask<Void, Void, List<Station>>() {
            @Override
            protected List<Station> doInBackground(Void... params) {
                return stationRepository.searchStations(query);
            }

            @Override
            protected void onPostExecute(final List<Station> stations) {
                if (isFinishing()) return;
                if (stations == null || stations.isEmpty()) {
                    Toast.makeText(MainActivity.this, "ایستگاهی یافت نشد", Toast.LENGTH_SHORT).show();
                    lvSearchResults.setVisibility(View.GONE);
                    return;
                }

                Toast.makeText(MainActivity.this, stations.size() + " ایستگاه یافت شد", Toast.LENGTH_SHORT).show();

                lvSearchResults.setAdapter(new StationListAdapter(MainActivity.this, stations));

                int maxRows = 4;
                int rowH = dp(52);
                int h = Math.min(stations.size(), maxRows) * rowH;
                android.view.ViewGroup.LayoutParams lp = lvSearchResults.getLayoutParams();
                lp.height = h;
                lvSearchResults.setLayoutParams(lp);
                lvSearchResults.setVisibility(View.VISIBLE);
                setMapControlsVisible(false);

                lvSearchResults.setOnItemClickListener(new AdapterView.OnItemClickListener() {
                    @Override
                    public void onItemClick(AdapterView<?> parent, View view, int pos, long id) {
                        Station s = stations.get(pos);
                        lvSearchResults.setVisibility(View.GONE);
                        mapView.setStations(stations);
                        mapView.setZoom(15);
                        mapView.setCenter(s.getLatitude(), s.getLongitude());
                        showStationCard(s.getStationCode());
                    }
                });
            }
        }.execute();
    }

    private static class StationListAdapter extends ArrayAdapter<Station> {
        StationListAdapter(Context c, List<Station> items) {
            super(c, 0, items);
        }

        @Override
        public View getView(int pos, View convertView, ViewGroup parent) {
            Context c = getContext();
            float density = c.getResources().getDisplayMetrics().density;
            int dp10 = (int)(10 * density);
            int dp8 = (int)(8 * density);
            int dp20 = (int)(20 * density);

            LinearLayout row = new LinearLayout(c);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setPadding(dp10, dp8, dp10, dp8);
            row.setGravity(android.view.Gravity.CENTER_VERTICAL);

            Station s = getItem(pos);
            int type = s.getType();

            ImageView icon = new ImageView(c);
            LinearLayout.LayoutParams ip = new LinearLayout.LayoutParams(dp20, dp20);
            ip.rightMargin = dp8;
            icon.setLayoutParams(ip);
            icon.setImageResource(type == 2 ? R.drawable.ic_marker_subway : R.drawable.ic_marker_bus);
            row.addView(icon);

            TextView tv = new TextView(c);
            tv.setText(s.getStationName() != null ? s.getStationName() : "?");
            tv.setTextSize(13);
            tv.setTextColor(0xFFFFFFFF);
            tv.setLayoutParams(new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1.0f));
            row.addView(tv);

            TextView code = new TextView(c);
            code.setText(PersianDigits.toPersian(s.getStationCode()));
            code.setTextSize(11);
            code.setTextColor(0xFFA8B8A4);
            row.addView(code);

            
            Typeface tf = getAppTypeface(c);
            if (tf != null) {
                tv.setTypeface(tf);
                code.setTypeface(tf);
            }
            return row;
        }
    }

    private void showStationCard(int stationCode) {
        Station station = stationRepository.getStationByCode(stationCode);
        if (station == null) return;

        currentStationCode = stationCode;
        cardGeneration++;

        cardCollapsed = false;
        setMapControlsVisible(false);
        cardRoutesContainer.setVisibility(View.VISIBLE);
        if (cardRoutesScroll != null) cardRoutesScroll.setVisibility(View.VISIBLE);
        findViewById(R.id.card_footer).setVisibility(View.VISIBLE);
        tvCardCode.setVisibility(View.VISIBLE);
        findViewById(R.id.btn_card_close).setVisibility(View.VISIBLE);
        findViewById(R.id.btn_favorite_star).setVisibility(View.VISIBLE);
        searchBar.setVisibility(View.GONE);
        lvSearchResults.setVisibility(View.GONE);
        stationCard.setVisibility(View.VISIBLE);
        stationCard.setBackgroundColor(0xFF1D2D1F);
        stationCard.startAnimation(android.view.animation.AnimationUtils.loadAnimation(this, android.R.anim.fade_in));
        updateFavoriteStar(stationCode);
        btnFavoriteStar.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                if (currentStationCode > 0) {
                    if (dbHelper.isStationFavorite(currentStationCode)) {
                        dbHelper.removeStationFavorite(currentStationCode);
                        Toast.makeText(MainActivity.this, "از علاقه‌مندی‌ها حذف شد", Toast.LENGTH_SHORT).show();
                    } else {
                        dbHelper.addStationFavorite(currentStationCode);
                        Toast.makeText(MainActivity.this, "به علاقه‌مندی‌ها اضافه شد", Toast.LENGTH_SHORT).show();
                    }
                    updateFavoriteStar(currentStationCode);
                }
            }
        });
        tvCardName.setText(station.getStationName() != null ? station.getStationName() : "ایستگاه");
        applyFont(tvCardName);
        tvCardCode.setText("کد: " + PersianDigits.toPersian(stationCode));
        applyFont(tvCardCode);

        cardRoutesContainer.removeAllViews();
        cardRows.clear();

        List<Route> routes = dbHelper.getRoutesForStation(stationCode);
        if (routes == null || routes.isEmpty()) {
            android.widget.TextView empty = new android.widget.TextView(this);
            empty.setText("خطی یافت نشد");
            empty.setTextSize(12);
            empty.setTextColor(0xFFA8B8A4);
            empty.setPadding(10, 8, 10, 8);
            cardRoutesContainer.addView(empty);
            return;
        }

        for (Route route : routes) {
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setPadding(dp(10), dp(6), dp(10), dp(6));
            row.setGravity(android.view.Gravity.CENTER_VERTICAL);

            android.widget.ImageView icon = new android.widget.ImageView(this);
            LinearLayout.LayoutParams ip = new LinearLayout.LayoutParams(dp(20), dp(20));
            ip.rightMargin = dp(8);
            icon.setLayoutParams(ip);
            int type = route.getRouteType() != null ? route.getRouteType() : 0;
            icon.setImageResource(type == 2 ? R.drawable.ic_marker_subway : R.drawable.ic_marker_bus);
            row.addView(icon);

            android.widget.TextView tv = new android.widget.TextView(this);
            tv.setTextSize(12);
            tv.setTextColor(0xFFFFFFFF);
            tv.setText(formatRouteLine(route));
            tv.setLayoutParams(new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1.0f));
            row.addView(tv);
            applyFont(tv);

            android.widget.TextView eta = new android.widget.TextView(this);
            eta.setTextSize(12);
            eta.setTextColor(0xFFA8B8A4);
            eta.setText("...");
            eta.setMinWidth(dp(50));
            eta.setGravity(android.view.Gravity.END);
            row.addView(eta);
            applyFont(eta);

            final Route routeForTT = route;
            final int stationForTT = stationCode;
            android.widget.ImageView btnTimetable = new android.widget.ImageView(this);
            LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(dp(24), dp(24));
            tlp.leftMargin = dp(4);
            btnTimetable.setLayoutParams(tlp);
            btnTimetable.setImageResource(android.R.drawable.ic_menu_recent_history);
            btnTimetable.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    openTimetable(stationForTT, routeForTT);
                }
            });
            row.addView(btnTimetable);

            final long routeIdForBtn = route.getRouteId();
            final Route finalRoute = route;

            android.widget.ImageView listBtn = new android.widget.ImageView(this);
            LinearLayout.LayoutParams lbp = new LinearLayout.LayoutParams(dp(28), dp(28));
            lbp.leftMargin = dp(6);
            listBtn.setLayoutParams(lbp);
            listBtn.setImageResource(android.R.drawable.ic_menu_sort_by_size);
            listBtn.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    Intent intent = new Intent(MainActivity.this, RouteStationActivity.class);
                    intent.putExtra(RouteStationActivity.EXTRA_ROUTE_ID, routeIdForBtn);
                    startActivity(intent);
                }
            });
            row.addView(listBtn);

            row.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    mapView.setActiveRoute(finalRoute);
                }
            });

            cardRoutesContainer.addView(row);

            RowData rd = new RowData();
            rd.container = row;
            rd.etaView = eta;
            rd.route = route;
            cardRows.add(rd);

            View div = new View(this);
            div.setLayoutParams(new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 1));
            div.setBackgroundColor(0xFF4A6046);
            cardRoutesContainer.addView(div);
        }

        
        etaRefreshHandler.removeCallbacks(etaRefreshRunnable);
        etaRefreshHandler.post(etaRefreshRunnable);
    }

    private void fetchEtaForCard(final int stationCode) {
        final int gen = cardGeneration;
        EtaService.fetchBusEta(stationCode, getFilesDir(), new EtaService.Callback() {
            @Override
            public void onSuccess(final List<EtaService.BusEtaEntry> entries) {
                runOnUiThread(new Runnable() {
                    @Override
                    public void run() {
                        if (gen != cardGeneration) return;
                        applyEtaToRows(entries);
                    }
                });
            }

            @Override
            public void onError(final Exception e) {
                runOnUiThread(new Runnable() {
                    @Override
                    public void run() {
                        if (gen != cardGeneration) return;
                        applyEtaToRows(null);
                    }
                });
            }
        });
    }

    private void applyEtaToRows(List<EtaService.BusEtaEntry> entries) {
        for (RowData rd : cardRows) {
            rd.etaView.setOnClickListener(null);
            EtaService.BusEtaEntry matched = (entries != null) ? findEtaEntry(entries, rd.route) : null;
            boolean shown = tryShowApiEta(rd, matched);
            if (!shown) shown = tryShowTimetableEta(rd);
            if (!shown) showUssdButton(rd);
        }
    }

    private String formatEtaDisplay(EtaDetail d) {
        String result;
        if (d.getEtaValue() != null && d.getEtaValue() >= 0) {
            result = d.getEtaValue() + " دقیقه";
        } else {
            String eta = d.getEta();
            if (eta != null && !eta.isEmpty()) {
                result = eta;
            } else {
                String vtext = d.getEtaValueText();
                if (vtext != null && !vtext.isEmpty()) {
                    if (vtext.length() >= 5 && vtext.charAt(2) == ':') {
                        result = "از " + vtext.substring(0, 5);
                    } else {
                        result = vtext;
                    }
                } else {
                    result = "--";
                }
            }
        }
        return PersianDigits.toPersian(result);
    }

    private EtaService.BusEtaEntry findEtaEntry(List<EtaService.BusEtaEntry> entries, Route route) {
        if (route.getRouteCode() == null) return null;
        String rc = String.valueOf(route.getRouteCode());
        Integer expectedType = route.getRouteType();

        EtaService.BusEtaEntry fallback = null;
        for (EtaService.BusEtaEntry e : entries) {
            if (e.routeCode == null) continue;
            if (!e.routeCode.equals(rc)) continue;

            
            boolean typeMatch = expectedType != null && e.routeType != null
                    && expectedType.equals(e.routeType);
            boolean dirMatch = route.getDirection() == null || e.direction == null
                    || e.direction.equals(route.getDirection());

            if (typeMatch && dirMatch) return e;
            if (fallback == null && dirMatch) fallback = e;
        }
        return fallback;
    }

    private String formatRouteLine(Route route) {
        StringBuilder sb = new StringBuilder();
        Integer type = route.getRouteType();
        if (type != null && type == 2) {
            sb.append("مترو");
        } else {
            sb.append("اتوبوس");
        }
        if (route.getRouteCode() != null) {
            sb.append(" خط ").append(PersianDigits.toPersian(route.getRouteCode()));
        }
        if (route.getOriginationName() != null || route.getDestinationName() != null) {
            sb.append(" | ");
            sb.append(route.getOriginationName() != null ? route.getOriginationName() : "?");
            sb.append(" ← ");
            sb.append(route.getDestinationName() != null ? route.getDestinationName() : "?");
        }
        return sb.toString();
    }

    private void hideStationCard() {
        etaRefreshHandler.removeCallbacks(etaRefreshRunnable);
        currentStationCode = 0;
        cardGeneration++;
        cardCollapsed = false;
        setMapControlsVisible(true);
        stationCard.setVisibility(View.GONE);
        lvSearchResults.setVisibility(View.GONE);
        searchBar.setVisibility(View.VISIBLE);
        mapView.clearActiveRoute();
    }

    @Override
    public void onBackPressed() {
        if (stationCard.getVisibility() == View.VISIBLE) {
            hideStationCard();
        } else if (lvSearchResults.getVisibility() == View.VISIBLE) {
            lvSearchResults.setVisibility(View.GONE);
            setMapControlsVisible(true);
        } else {
            super.onBackPressed();
        }
    }

    private static class RowData {
        LinearLayout container;
        android.widget.TextView etaView;
        Route route;
    }

    @Override
    protected void onDestroy() {
        if (instance == this) instance = null;
        etaRefreshHandler.removeCallbacks(etaRefreshRunnable);
        if (locationManager != null && locationListener != null) {
            try { locationManager.removeUpdates(locationListener); } catch (Throwable ignored) {}
        }
        if (sensorManager != null && orientationListener != null) {
            try { sensorManager.unregisterListener(orientationListener); } catch (Throwable ignored) {}
        }
        super.onDestroy();
    }

    private void openTimetable(int stationCode, Route route) {
        if (route.getRouteCode() == null) {
            Toast.makeText(this, "خط بدون کد", Toast.LENGTH_SHORT).show();
            return;
        }
        final android.app.AlertDialog.Builder builder = new android.app.AlertDialog.Builder(this);
        builder.setTitle("زمان‌بندی " + (route.getOriginationName() != null ? route.getOriginationName() : "")
                + " - " + (route.getDestinationName() != null ? route.getDestinationName() : ""));
        final TextView content = new TextView(this);
        content.setPadding(dp(16), dp(16), dp(16), dp(16));
        content.setTextSize(12);
        content.setText("در حال دریافت...");
        content.setTypeface(getAppTypeface(this));
        content.setTextColor(0xFF212121);
        content.setBackgroundColor(0xFFFFFFFF);
        content.setGravity(android.view.Gravity.RIGHT);
        content.setLineSpacing(dp(3), 1.0f);
        final android.widget.ScrollView scroll = new android.widget.ScrollView(this);
        scroll.setBackgroundColor(0xFFFFFFFF);
        scroll.addView(content);
        builder.setView(scroll);
        final int _stForUssd = stationCode;
        builder.setPositiveButton("بستن", null);
        builder.setNeutralButton("📞 USSD", new android.content.DialogInterface.OnClickListener() {
            @Override public void onClick(android.content.DialogInterface d, int w) {
                showUssdDialog(_stForUssd);
            }
        });
        builder.create().show();

        if (android.os.Build.VERSION.SDK_INT >= 16) {
            StaticTimeService.fetchBusTimetable(stationCode, route.getRouteCode(),
                    route.getDirection(), getFilesDir(), new StaticTimeService.Callback() {
                @Override
                public void onSuccess(final StaticTimeService.TimetableResult r) {
                    runOnUiThread(new Runnable() {
                        @Override public void run() {
                            if (r.isEmpty()) {
                                showTimetableFromDb(route, content);
                                return;
                            }
                            content.setTextColor(0xFF1D2D1F);
                            StringBuilder sb = new StringBuilder();
                            if (!r.normal.isEmpty()) {
                                sb.append("● شنبه تا چهارشنبه:\n").append(formatTimes(r.normal)).append("\n\n");
                            }
                            if (!r.halfHoliday.isEmpty()) {
                                sb.append("● پنجشنبه:\n").append(formatTimes(r.halfHoliday)).append("\n\n");
                            }
                            if (!r.holiday.isEmpty()) {
                                sb.append("● تعطیل:\n").append(formatTimes(r.holiday));
                            }
                            content.setText(sb.toString().trim());
                        }
                    });
                }
                @Override
                public void onError(final Exception e) {
                    runOnUiThread(new Runnable() {
                        @Override public void run() {
                            showTimetableFromDb(route, content);
                        }
                    });
                }
            });
        } else {
            showTimetableFromDb(route, content);
        }
    }

    private void showTimetableFromDb(Route route, TextView content) {
        try {
            long routeId = route.getRouteId();
            String[] dayNames = {"عادی (شنبه تا چهارشنبه)", "پنجشنبه", "جمعه و تعطیل"};
            StringBuilder sb = new StringBuilder();
            boolean any = false;
            for (int dayType = 0; dayType <= 2; dayType++) {
                String csv = dbHelper.getRouteSchedule(routeId, dayType);
                if (csv != null && !csv.isEmpty()) {
                    any = true;
                    sb.append("● ").append(dayNames[dayType]).append(":\n");
                    sb.append(formatTimes(java.util.Arrays.asList(csv.split(",")))).append("\n\n");
                }
            }
            if (any) {
                content.setText(sb.toString().trim());
                content.setTextColor(0xFF1D2D1F);
            } else {
                content.setText("⛔ زمان‌بندی برای این خط در دسترس نیست");
                content.setTextColor(0xFFB71C1C);
            }
        } catch (Throwable t) {
            content.setText("خطا: " + t.getMessage());
            content.setTextColor(0xFFB71C1C);
        }
    }

    private String formatTimes(java.util.List<String> times) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < times.size(); i++) {
            if (i > 0) {
                if (i % 8 == 0) sb.append("\n");
                else sb.append("  ");
            }
            sb.append(PersianDigits.toPersian(times.get(i)));
        }
        return sb.toString();
    }

    

    private String joinTimes(java.util.List<String> list) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < list.size(); i++) {
            if (i > 0) sb.append("  |  ");
            sb.append(list.get(i));
        }
        return sb.toString();
    }


    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        if (intent == null) return;
        int stationCode = intent.getIntExtra("open_station", 0);
        if (stationCode > 0) {
            Station st = stationRepository.getStationByCode(stationCode);
            if (st != null) {
                mapView.setCenter(st.getLatitude(), st.getLongitude());
                mapView.setZoom(16);
                showStationCard(stationCode);
            }
        }
    }

    private void initLocation() {
        try {
            locationManager = (LocationManager) getSystemService(LOCATION_SERVICE);
            if (locationManager == null) return;

            locationListener = new LocationListener() {
                @Override public void onLocationChanged(Location loc) {
                    lastKnownLocation = loc;
                    if (loc != null) {
                        float bearing = loc.hasBearing() ? loc.getBearing() : -1f;
                        mapView.setUserLocation(loc.getLatitude(), loc.getLongitude(), bearing);
                    }
                }
                @Override public void onProviderDisabled(String provider) {}
                @Override public void onProviderEnabled(String provider) {}
                @Override public void onStatusChanged(String provider, int status, android.os.Bundle extras) {}
            };

            try {
                locationManager.requestLocationUpdates(
                        LocationManager.GPS_PROVIDER, 30000, 10, locationListener);
            } catch (Throwable ignored) {}
            try {
                locationManager.requestLocationUpdates(
                        LocationManager.NETWORK_PROVIDER, 60000, 20, locationListener);
            } catch (Throwable ignored) {}

            Location last = null;
            try { last = locationManager.getLastKnownLocation(LocationManager.GPS_PROVIDER); } catch (Throwable ignored) {}
            if (last == null) {
                try { last = locationManager.getLastKnownLocation(LocationManager.NETWORK_PROVIDER); } catch (Throwable ignored) {}
            }
            if (last != null) {
                lastKnownLocation = last;
                float bearing = last.hasBearing() ? last.getBearing() : -1f;
                mapView.setUserLocation(last.getLatitude(), last.getLongitude(), bearing);
            }
        } catch (Throwable e) {
            Toast.makeText(this, "دسترسی به موقعیت ممکن نیست", Toast.LENGTH_SHORT).show();
        }

        
        try {
            sensorManager = (SensorManager) getSystemService(SENSOR_SERVICE);
            if (sensorManager != null) {
                Sensor ori = sensorManager.getDefaultSensor(Sensor.TYPE_ORIENTATION);
                if (ori != null) {
                    orientationListener = new SensorEventListener() {
                        @Override public void onSensorChanged(SensorEvent event) {
                            if (event.values == null || event.values.length == 0) return;
                            float azimuth = event.values[0];
                            mapView.setUserBearing(azimuth);
                        }
                        @Override public void onAccuracyChanged(Sensor sensor, int accuracy) {}
                    };
                    sensorManager.registerListener(orientationListener, ori,
                            SensorManager.SENSOR_DELAY_NORMAL);
                }
            }
        } catch (Throwable ignored) {}
    }

    private void locateMe() {
        if (lastKnownLocation == null) {
            Toast.makeText(this, "موقعیت شما هنوز مشخص نیست...", Toast.LENGTH_SHORT).show();
            try {
                Location loc = locationManager != null
                        ? locationManager.getLastKnownLocation(LocationManager.GPS_PROVIDER) : null;
                if (loc == null && locationManager != null) {
                    loc = locationManager.getLastKnownLocation(LocationManager.NETWORK_PROVIDER);
                }
                if (loc != null) {
                    lastKnownLocation = loc;
                    mapView.setUserLocation(loc.getLatitude(), loc.getLongitude(),
                            loc.hasBearing() ? loc.getBearing() : -1f);
                }
            } catch (Throwable ignored) {}
            if (lastKnownLocation == null) return;
        }
        mapView.setCenter(lastKnownLocation.getLatitude(), lastKnownLocation.getLongitude());
        mapView.setZoom(16);
        Toast.makeText(this, "موقعیت شما", Toast.LENGTH_SHORT).show();
    }

    private void openFeaturesDialog(int stationCode) {
        final android.app.AlertDialog.Builder b = new android.app.AlertDialog.Builder(this);
        b.setTitle("امکانات ایستگاه");
        final TextView content = new TextView(this);
        content.setPadding(dp(16), dp(16), dp(16), dp(16));
        content.setTextSize(12);
        content.setText("در حال دریافت...");
        content.setTypeface(getAppTypeface(this));
        content.setTextColor(0xFF212121);
        content.setBackgroundColor(0xFFFFFFFF);
        content.setGravity(android.view.Gravity.RIGHT);
        content.setLineSpacing(dp(3), 1.0f);
        content.setPadding(dp(16), dp(16), dp(16), dp(16));
        final android.widget.ScrollView sv = new android.widget.ScrollView(this);
        sv.setBackgroundColor(0xFFFFFFFF);
        sv.addView(content);
        b.setView(sv);
        b.setPositiveButton("بستن", null);
        b.create().show();

        StationInfoService.fetchFeatures(stationCode, getFilesDir(),
                new StationInfoService.Callback<java.util.List<StationInfoService.Feature>>() {
                    @Override public void onSuccess(final java.util.List<StationInfoService.Feature> list) {
                        runOnUiThread(new Runnable() {
                            @Override public void run() {
                                if (list == null || list.isEmpty()) {
                                    content.setText("اطلاعاتی ثبت نشده");
                                    content.setTextColor(0xFF757575);
                                    return;
                                }
                                StringBuilder sb = new StringBuilder();
                                for (StationInfoService.Feature f : list) {
                                    sb.append("● ").append(f.key).append(": ")
                                      .append(f.value != null ? f.value : "—").append("\n");
                                }
                                content.setText(sb.toString());
                            }
                        });
                    }
                    @Override public void onError(final Exception e) {
                        runOnUiThread(new Runnable() {
                            @Override public void run() {
                                content.setText("خطا: " + e.getMessage());
                                content.setTextColor(0xFFB71C1C);
                            }
                        });
                    }
                });
    }

    private void openPoisDialog(int stationCode) {
        final android.app.AlertDialog.Builder b = new android.app.AlertDialog.Builder(this);
        b.setTitle("مکان‌های اطراف");
        final TextView content = new TextView(this);
        content.setPadding(dp(16), dp(16), dp(16), dp(16));
        content.setTextSize(12);
        content.setText("در حال دریافت...");
        content.setTypeface(getAppTypeface(this));
        content.setTextColor(0xFF212121);
        content.setBackgroundColor(0xFFFFFFFF);
        content.setGravity(android.view.Gravity.RIGHT);
        content.setLineSpacing(dp(3), 1.0f);
        content.setPadding(dp(16), dp(16), dp(16), dp(16));
        final android.widget.ScrollView sv = new android.widget.ScrollView(this);
        sv.setBackgroundColor(0xFFFFFFFF);
        sv.addView(content);
        b.setView(sv);
        b.setPositiveButton("بستن", null);
        b.create().show();

        StationInfoService.fetchPois(stationCode, getFilesDir(),
                new StationInfoService.Callback<java.util.List<StationInfoService.Poi>>() {
                    @Override public void onSuccess(final java.util.List<StationInfoService.Poi> list) {
                        runOnUiThread(new Runnable() {
                            @Override public void run() {
                                if (list == null || list.isEmpty()) {
                                    content.setText("مکانی ثبت نشده");
                                    content.setTextColor(0xFF757575);
                                    return;
                                }
                                StringBuilder sb = new StringBuilder();
                                for (StationInfoService.Poi p : list) {
                                    sb.append("● ").append(p.name);
                                    if (p.subCategory != null && !p.subCategory.isEmpty()) {
                                        sb.append(" (").append(p.subCategory).append(")");
                                    }
                                    sb.append("\n");
                                }
                                content.setText(sb.toString());
                            }
                        });
                    }
                    @Override public void onError(final Exception e) {
                        runOnUiThread(new Runnable() {
                            @Override public void run() {
                                content.setText("خطا: " + e.getMessage());
                                content.setTextColor(0xFFB71C1C);
                            }
                        });
                    }
                });
    }

    private void renderPlanOnMap(RoutePlan plan) {
        if (plan == null || plan.segments == null || plan.segments.isEmpty()) {
            Toast.makeText(this, "مسیر خالی است", Toast.LENGTH_SHORT).show();
            return;
        }
        mapView.setActivePlan(plan);
        Toast.makeText(this, "مسیر روی نقشه نمایش داده شد", Toast.LENGTH_SHORT).show();
    }

    private Integer safeInt(String s) {
        try { return Integer.parseInt(s); } catch (Exception e) { return null; }
    }

    public DatabaseHelper getDbHelper() { return dbHelper; }

    public boolean hasLocation() {
        return mapView != null && mapView.hasUserLocation();
    }

    public String findNearestStationCode() {
        if (!hasLocation()) return null;
        double lat = mapView.getUserLatitude(), lon = mapView.getUserLongitude();
        DatabaseHelper db = dbHelper;
        android.database.Cursor c = db.getReadableDatabase().rawQuery(
                "SELECT station_code FROM stations WHERE "
                        + "ABS(latitude - ?) < 0.01 AND ABS(longitude - ?) < 0.01 "
                        + "ORDER BY ((latitude - ?)*(latitude - ?) + (longitude - ?)*(longitude - ?)) LIMIT 1",
                new String[]{String.valueOf(lat), String.valueOf(lon),
                             String.valueOf(lat), String.valueOf(lat),
                             String.valueOf(lon), String.valueOf(lon)});
        String code = null;
        if (c.moveToFirst()) code = String.valueOf(c.getInt(0));
        c.close();
        return code;
    }

    private void updateFavoriteStar(int stationCode) {
        if (btnFavoriteStar == null) return;
        boolean fav = dbHelper.isStationFavorite(stationCode);
        btnFavoriteStar.setImageResource(fav
                ? android.R.drawable.btn_star_big_on
                : android.R.drawable.btn_star_big_off);
    }

    private void runRoute(int start, int end) {
        new android.os.AsyncTask<Void, Void, java.util.List<RoutePlan>>() {
            private int sStart, sEnd;
            private android.os.AsyncTask<Void, Void, java.util.List<RoutePlan>> init(int s, int e) {
                this.sStart = s; this.sEnd = e; return this;
            }
            @Override protected java.util.List<RoutePlan> doInBackground(Void... p) {
                try { return routePlanner.plan(sStart, sEnd, getFilesDir()); }
                catch (Throwable t) { return null; }
            }
            @Override protected void onPostExecute(final java.util.List<RoutePlan> plans) {
                if (plans == null || plans.isEmpty()) {
                    Toast.makeText(MainActivity.this, "مسیری پیدا نشد", Toast.LENGTH_SHORT).show();
                    return;
                }
                runOnUiThread(new Runnable() {
                    @Override public void run() { renderPlanOnMap(plans.get(0)); }
                });
            }
        }.init(start, end).execute();
    }

    private void applyNightModeFromPrefs() {
        SharedPrefs prefs = com.bithextransit.BitHexTransitApp.getInstance().getSharedPrefs();
        boolean night;
        if (prefs.isNightAuto()) {
            int hour = java.util.Calendar.getInstance().get(java.util.Calendar.HOUR_OF_DAY);
            night = (hour >= 18 || hour < 6);
        } else {
            night = prefs.isNightMode();
        }
        applyNightMode(night);
    }

    private void applyNightMode(boolean night) {
        if (mapView != null) mapView.setNightMode(night);
        android.widget.TextView label = (android.widget.TextView) findViewById(R.id.tv_night_label);
        android.widget.ImageView icon = (android.widget.ImageView) findViewById(R.id.iv_night_icon);
        if (label != null) label.setText(night ? "حالت شب" : "حالت روز");
        if (icon != null) {
            icon.setImageResource(night
                    ? android.R.drawable.ic_menu_myplaces
                    : android.R.drawable.ic_menu_compass);
        }
    }

    @Override
    public boolean onKeyDown(int keyCode, android.view.KeyEvent event) {
        if (keyCode == android.view.KeyEvent.KEYCODE_MENU) {
            showOptionsMenu();
            return true;
        }
        return super.onKeyDown(keyCode, event);
    }

    private void showOptionsMenu() {
        final android.app.AlertDialog.Builder b = new android.app.AlertDialog.Builder(this);
        b.setTitle("گزینه‌ها");
        String[] items = {"مسیریابی", "علاقه‌مندی‌ها", "حالت شب/روز", "بازگشت به تهران", "درباره", "استعلام USSD"};
        b.setItems(items, new android.content.DialogInterface.OnClickListener() {
            @Override public void onClick(android.content.DialogInterface d, int which) {
                switch (which) {
                    case 0: RoutePlannerActivity.start(MainActivity.this); break;
                    case 1: openFavoritesFromMenu(); break;
                    case 2: toggleNightMode(); break;
                    case 3: mapView.resetToTehran(); Toast.makeText(MainActivity.this, "بازگشت به تهران", Toast.LENGTH_SHORT).show(); break;
                    case 4: startActivity(new android.content.Intent(MainActivity.this, AboutActivity.class)); break;
                    case 5:
                        if (currentStationCode > 0) {
                            showUssdDialog(currentStationCode);
                        } else {
                            Toast.makeText(MainActivity.this, "ابتدا یک ایستگاه انتخاب کنید", Toast.LENGTH_SHORT).show();
                        }
                        break;
                }
            }
        });
        b.show();
    }

    private void openFavoritesFromMenu() {
        if (routePlanner == null) {
            Toast.makeText(MainActivity.this, "لطفاً صبر کنید", Toast.LENGTH_SHORT).show();
            return;
        }
        RouteHistoryDialog.show(MainActivity.this,
                new RouteHistoryDialog.OnRouteSelected() {
            @Override public void onRouteSelected(int s, int e) {
                RoutePlannerActivity.start(MainActivity.this);
            }
        }, new RouteHistoryDialog.OnStationSelected() {
            @Override public void onStationSelected(int stationCode) {
                Station st = stationRepository.getStationByCode(stationCode);
                if (st != null) {
                    mapView.setCenter(st.getLatitude(), st.getLongitude());
                    mapView.setZoom(15);
                    showStationCard(stationCode);
                }
            }
        });
    }

    private void toggleNightMode() {
        SharedPrefs prefs = com.bithextransit.BitHexTransitApp.getInstance().getSharedPrefs();
        boolean newMode = !prefs.isNightMode();
        prefs.setNightMode(newMode);
        prefs.setNightAuto(false);
        applyNightMode(newMode);
    }

    private boolean cardCollapsed = false;

    public void collapseStationCard() {
        if (stationCard.getVisibility() != View.VISIBLE) return;
        cardCollapsed = true;
        setMapControlsVisible(true);
        cardRoutesContainer.setVisibility(View.GONE);
        if (cardRoutesScroll != null) cardRoutesScroll.setVisibility(View.GONE);
        findViewById(R.id.card_footer).setVisibility(View.GONE);
        tvCardCode.setVisibility(View.GONE);
        findViewById(R.id.btn_card_close).setVisibility(View.GONE);
        findViewById(R.id.btn_favorite_star).setVisibility(View.GONE);
        
        android.widget.TextView name = (android.widget.TextView) findViewById(R.id.tv_card_name);
        if (name != null) name.setTextSize(13);
        stationCard.setBackgroundColor(0xFF364A31);
    }

    public void expandStationCard() {
        if (stationCard.getVisibility() != View.VISIBLE) return;
        cardCollapsed = false;
        setMapControlsVisible(false);
        cardRoutesContainer.setVisibility(View.VISIBLE);
        if (cardRoutesScroll != null) cardRoutesScroll.setVisibility(View.VISIBLE);
        findViewById(R.id.card_footer).setVisibility(View.VISIBLE);
        tvCardCode.setVisibility(View.VISIBLE);
        findViewById(R.id.btn_card_close).setVisibility(View.VISIBLE);
        findViewById(R.id.btn_favorite_star).setVisibility(View.VISIBLE);
        android.widget.TextView name = (android.widget.TextView) findViewById(R.id.tv_card_name);
        if (name != null) name.setTextSize(16);
        stationCard.setBackgroundColor(0xFF1D2D1F);
    }

    public boolean isCardCollapsed() { return cardCollapsed; }

    private void setupSearchAutoComplete() {
        if (etSearch == null) return;
        etSearch.addTextChangedListener(new android.text.TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int a, int b, int c) {}
            @Override public void onTextChanged(CharSequence s, int a, int b, int c) {}
            @Override public void afterTextChanged(android.text.Editable s) {
                try {
                    String q = s == null ? "" : s.toString().trim();
                    if (q.length() < 1) { etSearch.dismissDropDown(); return; }
                    java.util.List<String> names = new java.util.ArrayList<String>();
                    java.util.List<Integer> codes = new java.util.ArrayList<Integer>();
                    android.database.Cursor c = dbHelper.getReadableDatabase().rawQuery(
                            "SELECT station_code, station_name FROM stations WHERE station_name LIKE ? LIMIT 8",
                            new String[]{"%" + q + "%"});
                    while (c.moveToNext()) {
                        names.add(c.getString(1));
                        codes.add(c.getInt(0));
                    }
                    c.close();
                    if (names.isEmpty()) { etSearch.dismissDropDown(); return; }
                    etSearch.setTag(codes);
                    android.widget.ArrayAdapter<String> ad = new android.widget.ArrayAdapter<String>(
                            MainActivity.this, android.R.layout.simple_dropdown_item_1line, names);
                    etSearch.setAdapter(ad);
                    ad.notifyDataSetChanged();
                    etSearch.showDropDown();
                } catch (Throwable t) {}
            }
        });
        etSearch.setOnItemClickListener(new android.widget.AdapterView.OnItemClickListener() {
            @Override public void onItemClick(android.widget.AdapterView<?> parent, View view, int pos, long id) {
                try {
                    Object tag = etSearch.getTag();
                    if (!(tag instanceof java.util.List)) return;
                    java.util.List<Integer> codes = (java.util.List<Integer>) tag;
                    if (pos < 0 || pos >= codes.size()) return;
                    int code = codes.get(pos);
                    etSearch.setText("");
                    hideKeyboard();
                    showStationCard(code);
                } catch (Throwable t) {}
            }
        });
    }

    private void hideKeyboard() {
        try {
            android.view.inputmethod.InputMethodManager imm =
                    (android.view.inputmethod.InputMethodManager) getSystemService(INPUT_METHOD_SERVICE);
            if (imm != null && getCurrentFocus() != null) {
                imm.hideSoftInputFromWindow(getCurrentFocus().getWindowToken(), 0);
            }
        } catch (Throwable ignored) {}
    }

    private void setMapControlsVisible(boolean visible) {
        int v = visible ? View.VISIBLE : View.GONE;
        View zc = findViewById(R.id.zoom_controls);
        if (zc != null) zc.setVisibility(v);
        View loc = findViewById(R.id.btn_locate);
        if (loc != null) loc.setVisibility(v);
    }

    private int getCurrentDayType() {
        int dow = java.util.Calendar.getInstance().get(java.util.Calendar.DAY_OF_WEEK);
        if (dow == java.util.Calendar.FRIDAY) return 2;
        if (dow == java.util.Calendar.THURSDAY) return 1;
        return 0;
    }

    private int parseTimeMinutes(String t) {
        try {
            String[] parts = t.trim().split(":");
            return Integer.parseInt(parts[0]) * 60 + Integer.parseInt(parts[1]);
        } catch (Exception e) {
            return -1;
        }
    }

    private int computeTimetableEta(Route route, int stationCode) {
        try {
            long routeId = route.getRouteId();
            int dayType = getCurrentDayType();
            String csv = dbHelper.getRouteSchedule(routeId, dayType);
            if (csv == null || csv.isEmpty()) return -1;
            int order = dbHelper.getStationOrderForRoute(routeId, stationCode);
            if (order < 0) return -1;
            double offsetMin = order * 1.3;
            java.util.Calendar cal = java.util.Calendar.getInstance();
            int nowMin = cal.get(java.util.Calendar.HOUR_OF_DAY) * 60 + cal.get(java.util.Calendar.MINUTE);
            int best = Integer.MAX_VALUE;
            for (String t : csv.split(",")) {
                int depMin = parseTimeMinutes(t);
                if (depMin < 0) continue;
                double arrival = depMin + offsetMin;
                double wait = arrival - nowMin;
                if (wait >= 0 && wait < best) best = (int) Math.round(wait);
            }
            return best == Integer.MAX_VALUE ? -1 : best;
        } catch (Throwable t) {
            return -1;
        }
    }

    private boolean hasRealEta(EtaDetail d) {
        if (d == null) return false;
        if (d.getEtaValue() != null && d.getEtaValue() >= 0) return true;
        String eta = d.getEta();
        if (eta != null && !eta.isEmpty() && !eta.equals("--")) return true;
        String vtext = d.getEtaValueText();
        if (vtext != null && !vtext.isEmpty()) return true;
        return false;
    }

    private boolean tryShowApiEta(RowData rd, EtaService.BusEtaEntry matched) {
        if (matched == null) return false;
        if (matched.details == null || matched.details.isEmpty()) return false;
        EtaDetail first = matched.details.get(0);
        if (!hasRealEta(first)) return false;
        String display = formatEtaDisplay(first);
        rd.etaView.setText(display);
        if (first.getEtaValue() != null && first.getEtaValue() >= 0) {
            rd.etaView.setTextColor(0xFF6ECF6E);
        } else if (first.getEta() != null && first.getEta().contains("شروع")) {
            rd.etaView.setTextColor(0xFFFFB74D);
        } else {
            rd.etaView.setTextColor(0xFFA8B8A4);
        }
        return true;
    }

    private boolean tryShowTimetableEta(RowData rd) {
        int eta = computeTimetableEta(rd.route, currentStationCode);
        if (eta >= 0) {
            rd.etaView.setText("📅 " + PersianDigits.toPersian(eta) + " دقیقه");
            rd.etaView.setTextColor(0xFFFF9800);
            return true;
        }
        return false;
    }

    private void showUssdButton(final RowData rd) {
        rd.etaView.setText("📞");
        rd.etaView.setTextColor(0xFF1565C0);
        rd.etaView.setPadding(dp(6), dp(4), dp(6), dp(4));
        final int stationCode = currentStationCode;
        rd.etaView.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                showUssdDialog(stationCode);
            }
        });
    }

    private void showUssdDialog(final int stationCode) {
        final android.app.AlertDialog.Builder b = new android.app.AlertDialog.Builder(this);
        b.setTitle("استعلام ETA با USSD");

        android.widget.LinearLayout root = new android.widget.LinearLayout(this);
        root.setOrientation(android.widget.LinearLayout.VERTICAL);
        root.setPadding(dp(16), dp(16), dp(16), dp(16));
        root.setBackgroundColor(0xFFFFFFFF);

        android.widget.TextView info = new android.widget.TextView(this);
        info.setText("کد ایستگاه: " + PersianDigits.toPersian(stationCode) + "\n\n"
                + "مراحل:\n"
                + "۱. کد *137*22# را شماره‌گیری کنید\n"
                + "۲. گزینه ۱ (زمان رسیدن اتوبوس) را انتخاب کنید\n"
                + "۳. کد ایستگاه " + PersianDigits.toPersian(stationCode) + " را وارد کنید");
        info.setTextSize(12);
        info.setTextColor(0xFF212121);
        info.setGravity(android.view.Gravity.RIGHT);
        info.setTypeface(getAppTypeface(this));
        info.setLineSpacing(dp(2), 1.0f);
        root.addView(info);

        b.setView(root);
        b.setPositiveButton("باز کردن اپ تلفن", new android.content.DialogInterface.OnClickListener() {
            @Override public void onClick(android.content.DialogInterface d, int w) {
                launchUssdDialer();
            }
        });
        b.setNeutralButton("کپی کد ایستگاه", new android.content.DialogInterface.OnClickListener() {
            @Override public void onClick(android.content.DialogInterface d, int w) {
                try {
                    if (android.os.Build.VERSION.SDK_INT >= 11) {
                        android.content.ClipboardManager cm = (android.content.ClipboardManager)
                                getSystemService(CLIPBOARD_SERVICE);
                        cm.setText(String.valueOf(stationCode));
                    } else {
                        android.text.ClipboardManager cm = (android.text.ClipboardManager)
                                getSystemService(CLIPBOARD_SERVICE);
                        cm.setText(String.valueOf(stationCode));
                    }
                    Toast.makeText(MainActivity.this, "کد ایستگاه کپی شد", Toast.LENGTH_SHORT).show();
                } catch (Throwable t) {
                    Toast.makeText(MainActivity.this, "کپی نشد", Toast.LENGTH_SHORT).show();
                }
            }
        });
        b.setNegativeButton("بستن", null);
        b.show();
    }

    private void launchUssdDialer() {
        try {
            Intent intent = new Intent(Intent.ACTION_DIAL);
            intent.setData(android.net.Uri.parse("tel:" + android.net.Uri.encode("*137*22#")));
            startActivity(intent);
        } catch (Exception e) {
            Toast.makeText(this, "امکان باز کردن اپ تلفن نیست", Toast.LENGTH_SHORT).show();
        }
    }
}
