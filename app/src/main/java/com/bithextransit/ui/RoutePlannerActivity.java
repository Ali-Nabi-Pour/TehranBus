package com.bithextransit.ui;

import android.app.AlertDialog;
import android.content.Intent;
import android.database.Cursor;
import android.graphics.Typeface;
import android.os.Bundle;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.AutoCompleteTextView;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import com.bithextransit.BitHexTransitApp;
import com.bithextransit.R;
import com.bithextransit.data.db.DatabaseHelper;
import com.bithextransit.domain.routing.RoutePlan;
import com.bithextransit.domain.routing.RoutePlanner;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;

public class RoutePlannerActivity extends BaseActivity {

    private RoutePlanner planner;
    private DatabaseHelper dbHelper;
    private Typeface tf;

    private AutoCompleteTextView etStart, etEnd;
    private Button btnSearch, btnLoc;
    private LinearLayout sortBar;
    private LinearLayout resultsBox;
    private ScrollView resultsScroll;

    private LinearLayout inputArea;
    private android.widget.TextView btnEditRoute;
    private List<RoutePlan> currentPlans = new ArrayList<RoutePlan>();
    private int sortMode = 0;

    public static void start(MainActivity from) {
        Intent i = new Intent(from, RoutePlannerActivity.class);
        from.startActivity(i);
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        requestWindowFeature(android.view.Window.FEATURE_NO_TITLE);
        setContentView(R.layout.activity_route_planner);

        tf = getAppTypeface(this);
        dbHelper = BitHexTransitApp.getInstance().getDatabaseHelper();

        etStart = (AutoCompleteTextView) findViewById(R.id.et_start);
        etEnd = (AutoCompleteTextView) findViewById(R.id.et_end);
        btnSearch = (Button) findViewById(R.id.btn_search);
        btnLoc = (Button) findViewById(R.id.btn_from_location);
        sortBar = (LinearLayout) findViewById(R.id.sort_bar);
        resultsBox = (LinearLayout) findViewById(R.id.results_container);
        

        inputArea = (LinearLayout) findViewById(R.id.input_area);
        btnEditRoute = (android.widget.TextView) findViewById(R.id.btn_edit_route);
        if (btnEditRoute != null) {
            btnEditRoute.setTypeface(tf);
            btnEditRoute.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    inputArea.setVisibility(View.VISIBLE);
                    btnEditRoute.setVisibility(View.GONE);
                    sortBar.setVisibility(View.GONE);
                    resultsBox.removeAllViews();
                }
            });
        }

        etStart.setTypeface(tf);
        etEnd.setTypeface(tf);
        btnSearch.setTypeface(tf);
        btnLoc.setTypeface(tf);


        setupAutoComplete(etStart);
        setupAutoComplete(etEnd);



        btnLoc.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                MainActivity main = MainActivity.getInstance();
                if (main == null || !main.hasLocation()) {
                    Toast.makeText(RoutePlannerActivity.this, "موقعیت شما مشخص نیست", Toast.LENGTH_SHORT).show();
                    return;
                }
                String nearest = main.findNearestStationCode();
                if (nearest != null) {
                    etStart.setText(nearest);
                    Toast.makeText(RoutePlannerActivity.this, "نزدیک‌ترین: " + nearest, Toast.LENGTH_SHORT).show();
                }
            }
        });

        btnSearch.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                String s1 = etStart.getText().toString().trim();
                String s2 = etEnd.getText().toString().trim();
                if (s1.isEmpty() || s2.isEmpty()) {
                    Toast.makeText(RoutePlannerActivity.this, "مبدأ و مقصد را وارد کنید", Toast.LENGTH_SHORT).show();
                    return;
                }
                int startCode = resolveStation(s1);
                int endCode = resolveStation(s2);
                if (startCode <= 0 || endCode <= 0) {
                    Toast.makeText(RoutePlannerActivity.this, "ایستگاه پیدا نشد", Toast.LENGTH_SHORT).show();
                    return;
                }
                if (planner == null) {
                    Toast.makeText(RoutePlannerActivity.this, "مسیریاب در حال آماده‌سازی است، لطفاً صبر کنید...", Toast.LENGTH_SHORT).show();
                    return;
                }
                if (planner.getStation(startCode) == null || planner.getStation(endCode) == null) {
                    Toast.makeText(RoutePlannerActivity.this, "کد ایستگاه نامعتبر", Toast.LENGTH_SHORT).show();
                    return;
                }
                runPlan(startCode, endCode);
            }
        });

        View btnTime = findViewById(R.id.btn_sort_time);
        View btnTrans = findViewById(R.id.btn_sort_transfer);
        View btnWalk = findViewById(R.id.btn_sort_walk);
        setTf(btnTime);
        setTf(btnTrans);
        setTf(btnWalk);
        btnTime.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { sortMode = 0; updateSortHighlight(); renderList(); }
        });
        btnTrans.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { sortMode = 1; updateSortHighlight(); renderList(); }
        });
        btnWalk.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { sortMode = 2; updateSortHighlight(); renderList(); }
        });

        
        btnSearch.setEnabled(false);
        new Thread(new Runnable() {
            @Override public void run() {
                try {
                    planner = new RoutePlanner(RoutePlannerActivity.this);
                } catch (Throwable ignored) {
                    planner = null;
                }
                runOnUiThread(new Runnable() {
                    @Override public void run() {
                        btnSearch.setEnabled(true);
                    }
                });
            }
        }, "planner-init").start();
    }

    private void setTf(View v) {
        if (v instanceof TextView) ((TextView) v).setTypeface(tf);
    }

    private int resolveStation(String query) {
        if (query == null) return -1;
        query = query.trim();
        
        try {
            int code = Integer.parseInt(query);
            if (code > 0) return code;
        } catch (Exception ignored) {}
        
        int idx = query.indexOf(" - ");
        if (idx > 0) {
            try { return Integer.parseInt(query.substring(0, idx).trim()); } catch (Exception ignored) {}
        }
        
        android.database.Cursor c = dbHelper.getReadableDatabase().rawQuery(
                "SELECT station_code FROM stations WHERE station_name LIKE ? LIMIT 1",
                new String[]{"%" + query + "%"});
        int code = -1;
        if (c.moveToFirst()) code = c.getInt(0);
        c.close();
        return code;
    }

    private void setupAutoComplete(final AutoCompleteTextView actv) {
        actv.addTextChangedListener(new android.text.TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int a, int b, int c) {}
            @Override public void onTextChanged(CharSequence s, int a, int b, int c) {}
            @Override public void afterTextChanged(android.text.Editable s) {
                try {
                    String q = s == null ? "" : s.toString().trim();
                    if (q.length() < 1) { actv.dismissDropDown(); return; }
                    List<String> suggestions = searchStations(q);
                    if (suggestions == null || suggestions.isEmpty()) {
                        actv.dismissDropDown();
                        return;
                    }
                    android.widget.ArrayAdapter<String> ad = new android.widget.ArrayAdapter<String>(
                            RoutePlannerActivity.this,
                            android.R.layout.simple_dropdown_item_1line, suggestions);
                    actv.setAdapter(ad);
                    ad.notifyDataSetChanged();
                    actv.showDropDown();
                } catch (Throwable t) {}
            }
        });

        actv.setOnItemClickListener(new android.widget.AdapterView.OnItemClickListener() {
            @Override public void onItemClick(android.widget.AdapterView<?> parent, View view, int pos, long id) {
                try {
                    if (parent == null) return;
                    if (pos < 0 || pos >= parent.getCount()) return;
                    Object item = parent.getItemAtPosition(pos);
                    if (item == null) return;
                    String s = String.valueOf(item);
                    int idx = s.indexOf(" - ");
                    if (idx > 0) actv.setText(s.substring(0, idx));
                } catch (Throwable t) {}
            }
        });
    }

    private List<String> searchStations(String query) {
        List<String> out = new ArrayList<String>();
        Cursor c = dbHelper.getReadableDatabase().rawQuery(
                "SELECT station_code, station_name FROM stations WHERE station_name LIKE ? LIMIT 10",
                new String[]{"%" + query + "%"});
        while (c.moveToNext()) {
            out.add(c.getInt(0) + " - " + c.getString(1));
        }
        c.close();
        return out;
    }

    private void runPlan(final int s, final int e) {
        resultsBox.removeAllViews();
        TextView loading = new TextView(this);
        loading.setText("در حال محاسبه...");
        loading.setTextColor(0xFF757575);
        loading.setTextSize(13);
        loading.setTypeface(tf);
        loading.setGravity(Gravity.CENTER);
        loading.setPadding(0, 40, 0, 40);
        resultsBox.addView(loading);

        new Thread(new Runnable() {
            @Override public void run() {
                final List<RoutePlan> plans;
                try {
                    plans = planner.plan(s, e, getFilesDir());
                } catch (Throwable t) {
                    final String err = t.getMessage();
                    runOnUiThread(new Runnable() {
                        @Override public void run() {
                            Toast.makeText(RoutePlannerActivity.this, "خطا: " + err, Toast.LENGTH_LONG).show();
                        }
                    });
                    return;
                }
                runOnUiThread(new Runnable() {
                    @Override public void run() {
                        currentPlans = plans != null ? plans : new ArrayList<RoutePlan>();
                        sortMode = 0;
                        if (currentPlans.isEmpty()) {
                            resultsBox.removeAllViews();
                            TextView tv = new TextView(RoutePlannerActivity.this);
                            tv.setText("مسیری پیدا نشد");
                            tv.setTextColor(0xFFB71C1C);
                            tv.setTextSize(13);
                            tv.setTypeface(tf);
                            tv.setGravity(Gravity.CENTER);
                            tv.setPadding(0, 40, 0, 40);
                            resultsBox.addView(tv);
                            sortBar.setVisibility(View.GONE);
                            return;
                        }
                        sortBar.setVisibility(View.VISIBLE);
                        if (inputArea != null) inputArea.setVisibility(View.GONE);
                        if (btnEditRoute != null) btnEditRoute.setVisibility(View.VISIBLE);
                        updateSortHighlight();
                        
                        RoutePlan first = currentPlans.get(0);
                        if (first.segments != null && !first.segments.isEmpty()) {
                            int sc = first.segments.get(0).fromStationCode;
                            int ec = first.segments.get(first.segments.size() - 1).toStationCode;
                            dbHelper.saveRouteToHistory(sc, ec, first.summary());
                        }
                        renderList();
                    }
                });
            }
        }, "route-plan").start();
    }

    private void renderList() {
        if (currentPlans.isEmpty()) return;
        if (sortMode == 0) {
            Collections.sort(currentPlans, new Comparator<RoutePlan>() {
                @Override public int compare(RoutePlan a, RoutePlan b) {
                    return a.totalSeconds - b.totalSeconds;
                }
            });
        } else if (sortMode == 1) {
            Collections.sort(currentPlans, new Comparator<RoutePlan>() {
                @Override public int compare(RoutePlan a, RoutePlan b) {
                    if (a.transferCount != b.transferCount) return a.transferCount - b.transferCount;
                    return a.totalSeconds - b.totalSeconds;
                }
            });
        } else {
            Collections.sort(currentPlans, new Comparator<RoutePlan>() {
                @Override public int compare(RoutePlan a, RoutePlan b) {
                    if (a.walkMeters != b.walkMeters) return a.walkMeters - b.walkMeters;
                    return a.totalSeconds - b.totalSeconds;
                }
            });
        }

        resultsBox.removeAllViews();
        LayoutInflater inflater = LayoutInflater.from(this);
        for (int i = 0; i < currentPlans.size(); i++) {
            final RoutePlan plan = currentPlans.get(i);
            final int idx = i + 1;
            View row = inflater.inflate(R.layout.row_route_plan, resultsBox, false);
            TextView tvIndex = (TextView) row.findViewById(R.id.tv_index);
            TextView tvSummary = (TextView) row.findViewById(R.id.tv_summary);
            TextView tvDetail = (TextView) row.findViewById(R.id.tv_detail);
            tvIndex.setText(RoutePlan.persian(idx));
            tvSummary.setText(plan.summary());
            tvDetail.setText(buildDetail(plan));
            tvIndex.setTypeface(tf);
            tvSummary.setTypeface(tf, Typeface.BOLD);
            tvDetail.setTypeface(tf);

            row.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    
                    MainActivity.setPendingPlan(plan);
                    Intent back = new Intent(RoutePlannerActivity.this, MainActivity.class);
                    back.setFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP);
                    startActivity(back);
                    finish();
                }
            });
            resultsBox.addView(row);
        }
    }

    private String buildDetail(RoutePlan plan) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < plan.segments.size(); i++) {
            RoutePlan.Segment s = plan.segments.get(i);
            if (s.type == RoutePlan.Segment.TYPE_BUS) {
                sb.append("🚌 خط ").append(s.routeCode != null ? RoutePlan.persian(safeInt(s.routeCode)) : "?");
                if (s.direction != null && !s.direction.isEmpty()) sb.append(" (").append(s.direction).append(")");
                sb.append(" — ").append(RoutePlan.persian(Math.max(1, s.busStopCount))).append(" ایستگاه");
                if (s.liveEta != null) sb.append(" • رسیدن: ").append(RoutePlan.persian(safeInt(s.liveEta))).append(" دقیقه");
                else if (s.waitSeconds > 0) sb.append(" • انتظار: ~").append(RoutePlan.persian(s.waitSeconds / 60)).append(" دقیقه");
            } else {
                sb.append("🚶 پیاده ").append(RoutePlan.persian((int)s.meters)).append(" متر");
            }
            if (i < plan.segments.size() - 1) sb.append("\n");
        }
        return sb.toString();
    }

    private int safeInt(String s) {
        try { return Integer.parseInt(s); } catch (Exception e) { return 0; }
    }

    private void showDetail(final RoutePlan plan) {
        LayoutInflater inflater = LayoutInflater.from(this);
        View root = inflater.inflate(R.layout.dialog_route_detail, null);
        AlertDialog dlg = new AlertDialog.Builder(this).setView(root).create();
        dlg.show();
        if (dlg.getWindow() != null) {
            dlg.getWindow().setLayout(
                    android.view.ViewGroup.LayoutParams.FILL_PARENT,
                    android.view.ViewGroup.LayoutParams.FILL_PARENT);
        }
        LinearLayout container = (LinearLayout) root.findViewById(R.id.detail_container);
        TextView tvTitle = (TextView) root.findViewById(R.id.tv_detail_title);
        tvTitle.setTypeface(tf);
        tvTitle.setText("جزئیات — " + plan.summary());
        root.findViewById(R.id.btn_close_detail).setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { dlg.dismiss(); finish(); }
        });

        int step = 1;
        for (RoutePlan.Segment s : plan.segments) {
            View row = inflater.inflate(R.layout.row_detail_step, container, false);
            TextView icon = (TextView) row.findViewById(R.id.tv_step_icon);
            TextView title = (TextView) row.findViewById(R.id.tv_step_title);
            TextView subtitle = (TextView) row.findViewById(R.id.tv_step_subtitle);
            icon.setTypeface(tf);
            title.setTypeface(tf, Typeface.BOLD);
            subtitle.setTypeface(tf);
            if (s.type == RoutePlan.Segment.TYPE_BUS) {
                icon.setText("🚌");
                title.setText("گام " + RoutePlan.persian(step) + ": خط " + (s.routeCode != null ? s.routeCode : "?"));
                subtitle.setText("از " + s.fromName + " تا " + s.toName + "\n" +
                        RoutePlan.persian(Math.max(1, s.busStopCount)) + " ایستگاه");
            } else {
                icon.setText("🚶");
                title.setText("گام " + RoutePlan.persian(step) + ": پیاده");
                subtitle.setText("از " + s.fromName + " به " + s.toName + "\n" +
                        RoutePlan.persian((int)s.meters) + " متر");
            }
            container.addView(row);
            step++;
        }
    }

    private long lastBackTime = 0;
    private static final long DOUBLE_BACK_MS = 2000;

    @Override
    public void onBackPressed() {
        
        if (inputArea != null && inputArea.getVisibility() != View.VISIBLE) {
            inputArea.setVisibility(View.VISIBLE);
            if (btnEditRoute != null) btnEditRoute.setVisibility(View.GONE);
            sortBar.setVisibility(View.GONE);
            resultsBox.removeAllViews();
            return;
        }
        
        long now = System.currentTimeMillis();
        if (now - lastBackTime < DOUBLE_BACK_MS) {
            finish();
        } else {
            lastBackTime = now;
            Toast.makeText(this, "برای خروج، دکمه بک را دوباره بزنید", Toast.LENGTH_SHORT).show();
        }
    }

    private void updateSortHighlight() {
        int active = 0xFF364A31, inactive = 0xFFE0E0E0;
        int activeText = 0xFFFFFFFF, inactiveText = 0xFF212121;
        android.widget.TextView t = (android.widget.TextView) findViewById(R.id.btn_sort_time);
        android.widget.TextView tr = (android.widget.TextView) findViewById(R.id.btn_sort_transfer);
        android.widget.TextView w = (android.widget.TextView) findViewById(R.id.btn_sort_walk);
        if (t != null) { t.setBackgroundColor(sortMode == 0 ? active : inactive); t.setTextColor(sortMode == 0 ? activeText : inactiveText); }
        if (tr != null) { tr.setBackgroundColor(sortMode == 1 ? active : inactive); tr.setTextColor(sortMode == 1 ? activeText : inactiveText); }
        if (w != null) { w.setBackgroundColor(sortMode == 2 ? active : inactive); w.setTextColor(sortMode == 2 ? activeText : inactiveText); }
    }
}
