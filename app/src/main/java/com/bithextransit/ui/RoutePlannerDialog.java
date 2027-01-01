package com.bithextransit.ui;

import android.app.AlertDialog;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.graphics.Typeface;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.Button;
import android.widget.AutoCompleteTextView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import com.bithextransit.R;
import com.bithextransit.data.db.DatabaseHelper;
import com.bithextransit.domain.routing.RoutePlan;
import com.bithextransit.domain.routing.RoutePlanner;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;

public class RoutePlannerDialog {
    public interface OnPlanSelected {
        void onPlanSelected(RoutePlan plan);
    }

    private static List<RoutePlan> currentPlans = new ArrayList<RoutePlan>();
    private static int sortMode = 0; 

    public static void show(final MainActivity activity, final RoutePlanner planner,
                            final OnPlanSelected cb) {
        final Typeface tf = BaseActivity.getAppTypeface(activity);
        LayoutInflater inflater = LayoutInflater.from(activity);
        View root = inflater.inflate(R.layout.dialog_route_planner, null);

        AlertDialog dlg = new AlertDialog.Builder(activity)
                .setView(root)
                .create();
        dlg.show();

        dlg.setOnKeyListener(new android.content.DialogInterface.OnKeyListener() {
            @Override public boolean onKey(android.content.DialogInterface dialog, int keyCode, android.view.KeyEvent event) {
                if (keyCode == android.view.KeyEvent.KEYCODE_BACK && event.getAction() == android.view.KeyEvent.ACTION_UP) {
                    
                    dlg.dismiss();
                    return true;
                }
                return false;
            }
        });

        
        if (dlg.getWindow() != null) {
            dlg.getWindow().setLayout(
                    android.view.ViewGroup.LayoutParams.FILL_PARENT,
                    android.view.ViewGroup.LayoutParams.FILL_PARENT);
        }

        final AutoCompleteTextView etStart = (AutoCompleteTextView) root.findViewById(R.id.et_start);
        final AutoCompleteTextView etEnd = (AutoCompleteTextView) root.findViewById(R.id.et_end);
        final Button btnSearch = (Button) root.findViewById(R.id.btn_search);
        final Button btnHistory = new Button(activity);
        btnHistory.setText("مسیرهای من");
        btnHistory.setTextSize(11);
        btnHistory.setTypeface(tf);
        final Button btnLoc = (Button) root.findViewById(R.id.btn_from_location);
        final LinearLayout sortBar = (LinearLayout) root.findViewById(R.id.sort_bar);
        final LinearLayout resultsBox = (LinearLayout) root.findViewById(R.id.results_container);
        final ScrollView resultsScroll = (ScrollView) root.findViewById(R.id.results_scroll);

        etStart.setTypeface(tf);
        etEnd.setTypeface(tf);
        btnSearch.setTypeface(tf);
        btnLoc.setTypeface(tf);

        setupAutoComplete(activity, etStart);
        setupAutoComplete(activity, etEnd);

        root.findViewById(R.id.btn_close).setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { dlg.dismiss(); }
        });

        btnHistory.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                dlg.dismiss();
                RouteHistoryDialog.show(activity, new RouteHistoryDialog.OnRouteSelected() {
                    @Override public void onRouteSelected(int start, int end) {
                        etStart.setText(String.valueOf(start));
                        etEnd.setText(String.valueOf(end));
                    }
                });
                show(activity, planner, cb);
            }
        });

        btnLoc.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                if (!activity.hasLocation()) {
                    Toast.makeText(activity, "موقعیت شما مشخص نیست", Toast.LENGTH_SHORT).show();
                    return;
                }
                String nearest = activity.findNearestStationCode();
                if (nearest != null) {
                    etStart.setText(nearest);
                    Toast.makeText(activity, "نزدیک‌ترین ایستگاه: " + nearest, Toast.LENGTH_SHORT).show();
                }
            }
        });

        btnSearch.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                String s1 = etStart.getText().toString().trim();
                String s2 = etEnd.getText().toString().trim();
                if (s1.isEmpty() || s2.isEmpty()) {
                    Toast.makeText(activity, "مبدأ و مقصد را وارد کنید", Toast.LENGTH_SHORT).show();
                    return;
                }
                int startCode = resolveStation(activity, s1);
                int endCode = resolveStation(activity, s2);
                if (startCode <= 0 || endCode <= 0) {
                    Toast.makeText(activity, "ایستگاه پیدا نشد", Toast.LENGTH_SHORT).show();
                    return;
                }
                if (planner.getStation(startCode) == null || planner.getStation(endCode) == null) {
                    Toast.makeText(activity, "کد ایستگاه نامعتبر", Toast.LENGTH_SHORT).show();
                    return;
                }

                resultsBox.removeAllViews();
                TextView loading = new TextView(activity);
                loading.setText("در حال محاسبه...");
                loading.setTextColor(0xFF757575);
                loading.setTextSize(13);
                loading.setTypeface(tf);
                loading.setGravity(Gravity.CENTER);
                loading.setPadding(0, 40, 0, 40);
                resultsBox.addView(loading);

                final int fs = startCode, fe = endCode;
                new Thread(new Runnable() {
                    @Override public void run() {
                        final List<RoutePlan> plans;
                        try {
                            plans = planner.plan(fs, fe, activity.getFilesDir());
                        } catch (Throwable t) {
                            final String err = t.getClass().getSimpleName() + ": " + t.getMessage();
                            activity.runOnUiThread(new Runnable() {
                                @Override public void run() {
                                    resultsBox.removeAllViews();
                                    TextView tv = new TextView(activity);
                                    tv.setText("خطا: " + err);
                                    tv.setTextColor(0xFFB71C1C);
                                    tv.setTypeface(tf);
                                    resultsBox.addView(tv);
                                }
                            });
                            return;
                        }
                        activity.runOnUiThread(new Runnable() {
                            @Override public void run() {
                                currentPlans = plans != null ? plans : new ArrayList<RoutePlan>();
                                if (currentPlans != null && !currentPlans.isEmpty()) {
                                    RoutePlan first = currentPlans.get(0);
                                    if (first.segments != null && !first.segments.isEmpty()) {
                                        int s0 = first.segments.get(0).fromStationCode;
                                        int e0 = first.segments.get(first.segments.size() - 1).toStationCode;
                                        activity.getDbHelper().saveRouteToHistory(s0, e0, first.summary());
                                    }
                                }
                                sortMode = 0;
                                if (currentPlans.isEmpty()) {
                                    resultsBox.removeAllViews();
                                    TextView tv = new TextView(activity);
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
                                renderList(activity, resultsBox, currentPlans, tf, dlg, cb);
                            }
                        });
                    }
                }, "route-plan").start();
            }
        });

        View btnSortTime = root.findViewById(R.id.btn_sort_time);
        View btnSortTransfer = root.findViewById(R.id.btn_sort_transfer);
        View btnSortWalk = root.findViewById(R.id.btn_sort_walk);
        setTf(btnSortTime, tf);
        setTf(btnSortTransfer, tf);
        setTf(btnSortWalk, tf);

        btnSortTime.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                sortMode = 0;
                renderList(activity, resultsBox, currentPlans, tf, dlg, cb);
            }
        });
        btnSortTransfer.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                sortMode = 1;
                renderList(activity, resultsBox, currentPlans, tf, dlg, cb);
            }
        });
        btnSortWalk.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                sortMode = 2;
                renderList(activity, resultsBox, currentPlans, tf, dlg, cb);
            }
        });
    }

    private static void setTf(View v, Typeface tf) {
        if (v instanceof TextView) ((TextView) v).setTypeface(tf);
    }

    private static int resolveStation(MainActivity activity, String query) {
        try {
            int code = Integer.parseInt(query);
            if (code > 0) return code;
        } catch (Exception ignored) {}
        DatabaseHelper db = activity.getDbHelper();
        SQLiteDatabase d = db.getReadableDatabase();
        Cursor c = d.rawQuery(
                "SELECT station_code FROM stations WHERE station_name LIKE ? LIMIT 1",
                new String[]{"%" + query + "%"});
        int code = -1;
        if (c.moveToFirst()) code = c.getInt(0);
        c.close();
        return code;
    }

    private static void renderList(final MainActivity activity, final LinearLayout resultsBox,
                                   final List<RoutePlan> plans, final Typeface tf,
                                   final AlertDialog dlg, final OnPlanSelected cb) {
        if (plans == null || plans.isEmpty()) return;

        if (sortMode == 0) {
            Collections.sort(plans, new Comparator<RoutePlan>() {
                @Override public int compare(RoutePlan a, RoutePlan b) {
                    return a.totalSeconds - b.totalSeconds;
                }
            });
        } else if (sortMode == 1) {
            Collections.sort(plans, new Comparator<RoutePlan>() {
                @Override public int compare(RoutePlan a, RoutePlan b) {
                    if (a.transferCount != b.transferCount) return a.transferCount - b.transferCount;
                    return a.totalSeconds - b.totalSeconds;
                }
            });
        } else {
            Collections.sort(plans, new Comparator<RoutePlan>() {
                @Override public int compare(RoutePlan a, RoutePlan b) {
                    if (a.walkMeters != b.walkMeters) return a.walkMeters - b.walkMeters;
                    return a.totalSeconds - b.totalSeconds;
                }
            });
        }

        resultsBox.removeAllViews();
        LayoutInflater inflater = LayoutInflater.from(activity);

        for (int i = 0; i < plans.size(); i++) {
            final RoutePlan plan = plans.get(i);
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
                    showDetail(activity, plan, tf);
                    if (cb != null) cb.onPlanSelected(plan);
                    dlg.dismiss();
                }
            });
            resultsBox.addView(row);
        }
    }

    private static String buildDetail(RoutePlan plan) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < plan.segments.size(); i++) {
            RoutePlan.Segment s = plan.segments.get(i);
            if (s.type == RoutePlan.Segment.TYPE_BUS) {
                sb.append("🚌 خط ").append(s.routeCode != null ? RoutePlan.persian(safeInt(s.routeCode)) : "?");
                if (s.direction != null && !s.direction.isEmpty()) {
                    sb.append(" (").append(s.direction).append(")");
                }
                sb.append(" — ").append(RoutePlan.persian(Math.max(1, s.busStopCount)))
                  .append(" ایستگاه");
                if (s.liveEta != null) {
                    sb.append(" • رسیدن: ").append(RoutePlan.persian(safeInt(s.liveEta))).append(" دقیقه");
                } else if (s.waitSeconds > 0) {
                    sb.append(" • انتظار: ~").append(RoutePlan.persian(s.waitSeconds / 60)).append(" دقیقه");
                }
            } else {
                sb.append("🚶 پیاده ").append(RoutePlan.persian((int)s.meters)).append(" متر");
            }
            if (i < plan.segments.size() - 1) sb.append("\n");
        }
        return sb.toString();
    }

    private static int safeInt(String s) {
        try { return Integer.parseInt(s); } catch (Exception e) { return 0; }
    }

    private static void showDetail(final MainActivity activity, RoutePlan plan, Typeface tf) {
        LayoutInflater inflater = LayoutInflater.from(activity);
        View root = inflater.inflate(R.layout.dialog_route_detail, null);

        AlertDialog dlg = new AlertDialog.Builder(activity).setView(root).create();
        dlg.show();
        if (dlg.getWindow() != null) {
            dlg.getWindow().setLayout(
                    android.view.ViewGroup.LayoutParams.FILL_PARENT,
                    android.view.ViewGroup.LayoutParams.FILL_PARENT);
        }

        LinearLayout container = (LinearLayout) root.findViewById(R.id.detail_container);
        TextView tvTitle = (TextView) root.findViewById(R.id.tv_detail_title);
        tvTitle.setTypeface(tf);
        tvTitle.setText("جزئیات مسیر — " + plan.summary());

        root.findViewById(R.id.btn_close_detail).setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { dlg.dismiss(); }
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
                title.setText("گام " + RoutePlan.persian(step) + ": سوار خط "
                        + (s.routeCode != null ? RoutePlan.persian(safeInt(s.routeCode)) : "?"));
                StringBuilder sub = new StringBuilder();
                sub.append("از: ").append(s.fromName).append("\n");
                sub.append("تا: ").append(s.toName).append("\n");
                sub.append(RoutePlan.persian(Math.max(1, s.busStopCount))).append(" ایستگاه");
                if (s.liveEta != null) {
                    sub.append("\nزمان رسیدن اتوبوس: ").append(RoutePlan.persian(safeInt(s.liveEta))).append(" دقیقه");
                } else if (s.waitSeconds > 0) {
                    sub.append("\nانتظار: حدود ").append(RoutePlan.persian(s.waitSeconds / 60)).append(" دقیقه");
                }
                if (s.seconds > 0) sub.append(" • زمان تقریبی: ").append(RoutePlan.persian(s.seconds / 60)).append(" دقیقه");
                if (s.direction != null && !s.direction.isEmpty()) {
                    sub.append("\nجهت: ").append(s.direction);
                }
                subtitle.setText(sub.toString());
            } else {
                icon.setText("🚶");
                title.setText("گام " + RoutePlan.persian(step) + ": پیاده‌روی");
                subtitle.setText("از " + s.fromName + " به " + s.toName
                        + "\nمسافت: " + RoutePlan.persian((int)s.meters) + " متر");
            }
            container.addView(row);
            step++;
        }

        
        Button btnSave = new Button(activity);
        btnSave.setText("ذخیرهٔ این مسیر");
        btnSave.setTextSize(13);
        btnSave.setTypeface(tf);
        btnSave.setBackgroundColor(0xFF364A31);
        btnSave.setTextColor(0xFFFFFFFF);
        final int startCode = plan.segments.get(0).fromStationCode;
        final int endCode = plan.segments.get(plan.segments.size() - 1).toStationCode;
        final String startName = plan.segments.get(0).fromName;
        final String endName = plan.segments.get(plan.segments.size() - 1).toName;
        final String summaryStr = plan.summary();
        btnSave.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                DatabaseHelper db = activity.getDbHelper();
                db.saveRouteFavorite(startCode, endCode, startName, endName, summaryStr);
                android.widget.Toast.makeText(activity, "مسیر ذخیره شد", android.widget.Toast.LENGTH_SHORT).show();
                dlg.dismiss();
            }
        });
        container.addView(btnSave);
    }

    private static void setupAutoComplete(final MainActivity activity, final AutoCompleteTextView actv) {
        actv.addTextChangedListener(new android.text.TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {}
            @Override public void afterTextChanged(android.text.Editable s) {
                try {
                    String q = s == null ? "" : s.toString().trim();
                    if (q.length() < 1) { actv.dismissDropDown(); return; }
                    java.util.List<String> suggestions = searchStations(activity, q);
                    if (suggestions == null || suggestions.isEmpty()) {
                        actv.dismissDropDown();
                        return;
                    }
                    android.widget.ArrayAdapter<String> ad = new android.widget.ArrayAdapter<String>(
                            activity, android.R.layout.simple_dropdown_item_1line, suggestions);
                    actv.setAdapter(ad);
                    ad.notifyDataSetChanged();
                    actv.showDropDown();
                } catch (Throwable t) {
                    android.util.Log.e("BitHexRoute", "autocomplete watcher error", t);
                }
            }
        });

        actv.setOnItemClickListener(new android.widget.AdapterView.OnItemClickListener() {
            @Override public void onItemClick(android.widget.AdapterView<?> parent, android.view.View view, int position, long id) {
                try {
                    if (parent == null) return;
                    if (position < 0 || position >= parent.getCount()) return;
                    Object item = parent.getItemAtPosition(position);
                    if (item == null) return;
                    String selected = String.valueOf(item);
                    String code = extractCode(selected);
                    if (code != null) actv.setText(code);
                } catch (Throwable t) {
                    android.util.Log.e("BitHexRoute", "autocomplete click error", t);
                }
            }
        });
    }

    private static java.util.List<String> searchStations(MainActivity activity, String query) {
        java.util.List<String> out = new java.util.ArrayList<String>();
        DatabaseHelper db = activity.getDbHelper();
        android.database.Cursor c = db.getReadableDatabase().rawQuery(
                "SELECT station_code, station_name FROM stations WHERE station_name LIKE ? LIMIT 10",
                new String[]{"%" + query + "%"});
        while (c.moveToNext()) {
            out.add(c.getInt(0) + " - " + c.getString(1));
        }
        c.close();
        return out;
    }

    private static String extractCode(String s) {
        if (s == null) return null;
        int idx = s.indexOf(" - ");
        if (idx > 0) return s.substring(0, idx);
        return null;
    }
}
