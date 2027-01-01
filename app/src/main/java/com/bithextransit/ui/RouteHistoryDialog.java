package com.bithextransit.ui;

import android.app.AlertDialog;
import android.content.DialogInterface;
import android.graphics.Typeface;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import com.bithextransit.R;
import com.bithextransit.data.db.DatabaseHelper;

import java.util.List;

public class RouteHistoryDialog {
    public interface OnRouteSelected {
        void onRouteSelected(int startStation, int endStation);
    }

    public interface OnStationSelected {
        void onStationSelected(int stationCode);
    }

    public static void show(final MainActivity activity, final OnRouteSelected cb) {
        show(activity, cb, null);
    }

    public static void show(final MainActivity activity, final OnRouteSelected cb, final OnStationSelected stationCb) {
        final Typeface tf = BaseActivity.getAppTypeface(activity);
        final DatabaseHelper db = activity.getDbHelper();
        LayoutInflater inflater = LayoutInflater.from(activity);

        View root = inflater.inflate(R.layout.dialog_route_history, null);
        final AlertDialog dlg = new AlertDialog.Builder(activity).setView(root).create();
        dlg.show();
        if (dlg.getWindow() != null) {
            dlg.getWindow().setLayout(
                    android.view.ViewGroup.LayoutParams.FILL_PARENT,
                    android.view.ViewGroup.LayoutParams.FILL_PARENT);
        }

        root.findViewById(R.id.btn_close_history).setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { dlg.dismiss(); }
        });

        final LinearLayout favBox = (LinearLayout) root.findViewById(R.id.favorites_container);
        final LinearLayout histBox = (LinearLayout) root.findViewById(R.id.history_container);

        render(activity, db, favBox, histBox, tf, dlg, cb, stationCb);

        dlg.setOnDismissListener(new DialogInterface.OnDismissListener() {
            @Override public void onDismiss(DialogInterface d) { }
        });
    }

    private static void render(final MainActivity activity, DatabaseHelper db,
                               LinearLayout favBox, LinearLayout histBox, Typeface tf,
                               final AlertDialog dlg, final OnRouteSelected cb,
                               final OnStationSelected stationCb) {
        LayoutInflater inflater = LayoutInflater.from(activity);
        favBox.removeAllViews();
        histBox.removeAllViews();

        
        final LinearLayout stationsBox = (LinearLayout) dlg.findViewById(R.id.stations_container);
        if (stationsBox != null) {
            stationsBox.removeAllViews();
            java.util.List<com.bithextransit.domain.model.Station> stars = db.getFavoriteStations();
            if (stars == null || stars.isEmpty()) {
                TextView tv = new TextView(activity);
                tv.setText("هنوز ایستگاهی ستاره‌دار نکرده‌اید");
                tv.setTextSize(12);
                tv.setTextColor(0xFF9E9E9E);
                tv.setGravity(Gravity.RIGHT);
                tv.setPadding(10, 8, 10, 8);
                stationsBox.addView(tv);
            } else {
                for (final com.bithextransit.domain.model.Station st : stars) {
                    View row = inflater.inflate(R.layout.row_station_fav, stationsBox, false);
                    ImageView star = (ImageView) row.findViewById(R.id.btn_star);
                    TextView name = (TextView) row.findViewById(R.id.tv_station_name);
                    TextView code = (TextView) row.findViewById(R.id.tv_station_code);
                    name.setText(st.getStationName() != null ? st.getStationName() : "?");
                    name.setTypeface(tf, Typeface.BOLD);
                    code.setText("کد: " + com.bithextransit.util.PersianDigits.toPersian(st.getStationCode()));
                    code.setTypeface(tf);

                    final int sc = st.getStationCode();
                    star.setOnClickListener(new View.OnClickListener() {
                        @Override public void onClick(View v) {
                            db.removeStationFavorite(sc);
                            dlg.dismiss();
                            show(activity, cb, stationCb);
                        }
                    });
                    row.setOnClickListener(new View.OnClickListener() {
                        @Override public void onClick(View v) {
                            if (stationCb != null) {
                                stationCb.onStationSelected(sc);
                                dlg.dismiss();
                            }
                        }
                    });
                    stationsBox.addView(row);
                }
            }
        }

        List<DatabaseHelper.SavedRoute> saved = db.getSavedRoutes();
        if (saved.isEmpty()) {
            TextView tv = new TextView(activity);
            tv.setText("هنوز مسیری ذخیره نکرده‌اید");
            tv.setTextSize(12);
            tv.setTextColor(0xFF9E9E9E);
            tv.setGravity(Gravity.RIGHT);
            tv.setPadding(10, 8, 10, 8);
            favBox.addView(tv);
        } else {
            for (final DatabaseHelper.SavedRoute r : saved) {
                View row = inflater.inflate(R.layout.row_route_saved, favBox, false);
                ImageView star = (ImageView) row.findViewById(R.id.btn_star);
                TextView title = (TextView) row.findViewById(R.id.tv_route_title);
                TextView summary = (TextView) row.findViewById(R.id.tv_route_summary);

                star.setImageResource(r.isFavorite
                        ? android.R.drawable.btn_star_big_on
                        : android.R.drawable.btn_star_big_off);

                String fromName = r.startName != null ? r.startName : String.valueOf(r.startStation);
                String toName = r.endName != null ? r.endName : String.valueOf(r.endStation);
                title.setText(fromName + " ← " + toName);
                title.setTypeface(tf, Typeface.BOLD);
                summary.setText(r.summary != null ? r.summary : "");
                summary.setTypeface(tf);

                final int fs = r.startStation, fe = r.endStation;
                final boolean isFav = r.isFavorite;
                star.setOnClickListener(new View.OnClickListener() {
                    @Override public void onClick(View v) {
                        if (isFav) {
                            db.removeRouteFavorite(fs, fe);
                        } else {
                            db.saveRouteFavorite(fs, fe, String.valueOf(fs), String.valueOf(fe), "");
                        }
                        dlg.dismiss();
                        show(activity, cb);
                    }
                });

                row.setOnClickListener(new View.OnClickListener() {
                    @Override public void onClick(View v) {
                        cb.onRouteSelected(fs, fe);
                        dlg.dismiss();
                    }
                });
                favBox.addView(row);
            }
        }

        
        List<DatabaseHelper.SavedRoute> history = db.getRouteHistory();
        if (history.isEmpty()) {
            TextView tv = new TextView(activity);
            tv.setText("تاریخچه خالی است");
            tv.setTextSize(12);
            tv.setTextColor(0xFF9E9E9E);
            tv.setGravity(Gravity.RIGHT);
            tv.setPadding(10, 8, 10, 8);
            histBox.addView(tv);
        } else {
            for (final DatabaseHelper.SavedRoute r : history) {
                View row = inflater.inflate(R.layout.row_route_saved, histBox, false);
                ImageView star = (ImageView) row.findViewById(R.id.btn_star);
                TextView title = (TextView) row.findViewById(R.id.tv_route_title);
                TextView summary = (TextView) row.findViewById(R.id.tv_route_summary);

                star.setVisibility(View.GONE);  

                title.setText(String.valueOf(r.startStation) + " ← " + String.valueOf(r.endStation));
                title.setTypeface(tf, Typeface.BOLD);
                summary.setText(r.summary != null ? r.summary : "");
                summary.setTypeface(tf);

                final int fs = r.startStation, fe = r.endStation;
                row.setOnClickListener(new View.OnClickListener() {
                    @Override public void onClick(View v) {
                        cb.onRouteSelected(fs, fe);
                        dlg.dismiss();
                    }
                });
                histBox.addView(row);
            }
        }
    }
}
