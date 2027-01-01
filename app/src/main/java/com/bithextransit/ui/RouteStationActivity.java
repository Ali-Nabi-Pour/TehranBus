package com.bithextransit.ui;

import android.os.AsyncTask;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.view.Window;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import com.bithextransit.BitHexTransitApp;
import com.bithextransit.util.PersianDigits;
import android.content.Intent;
import com.bithextransit.data.db.DatabaseHelper;
import com.bithextransit.domain.model.Route;
import com.bithextransit.domain.model.RouteStation;
import com.bithextransit.domain.model.Station;

import java.util.ArrayList;
import java.util.List;

public class RouteStationActivity extends BaseActivity {

    public static final String EXTRA_ROUTE_ID = "route_id";

    private DatabaseHelper db;
    private LinearLayout container;

    private int dp(int v) {
        return (int)(v * getResources().getDisplayMetrics().density);
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        requestWindowFeature(Window.FEATURE_NO_TITLE);

        long routeId = getIntent().getLongExtra(EXTRA_ROUTE_ID, -1L);
        if (routeId < 0) { finish(); return; }

        db = BitHexTransitApp.getInstance().getDatabaseHelper();

        ScrollView sv = new ScrollView(this);
        sv.setBackgroundColor(0xFF1D2D1F);
        sv.setFillViewport(true);

        container = new LinearLayout(this);
        container.setOrientation(LinearLayout.VERTICAL);
        container.setPadding(dp(12), dp(12), dp(12), dp(12));
        sv.addView(container, new LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));

        setContentView(sv);

        LinearLayout header = new LinearLayout(this);
        header.setOrientation(LinearLayout.HORIZONTAL);
        header.setGravity(Gravity.CENTER_VERTICAL);
        header.setBackgroundColor(0xFF364A31);
        header.setPadding(dp(10), dp(10), dp(10), dp(10));

        TextView backBtn = new TextView(this);
        backBtn.setText("<");
        backBtn.setTextSize(20);
        backBtn.setTextColor(0xFFFFFFFF);
        backBtn.setPadding(0, 0, dp(20), 0);
        backBtn.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { finish(); }
        });
        header.addView(backBtn);

        TextView title = new TextView(this);
        title.setText("ایستگاه‌های خط");
        title.setTextSize(16);
        title.setTextColor(0xFFFFFFFF);
        title.setLayoutParams(new LinearLayout.LayoutParams(0, -2, 1.0f));
        header.addView(title);
        applyFont(title);

        container.addView(header);
        applyFont(header);

        new AsyncTask<Long, Void, LoadResult>() {
            @Override protected LoadResult doInBackground(Long... p) {
                LoadResult r = new LoadResult();
                r.route = db.getRouteById(p[0]);
                List<RouteStation> rss = db.getStationsForRoute(p[0]);
                r.stations = new ArrayList<Station>();
                if (rss != null) {
                    for (RouteStation rs : rss) {
                        Station st = db.getStationByCode(rs.getStationCode());
                        if (st != null) r.stations.add(st);
                    }
                }
                return r;
            }
            @Override protected void onPostExecute(LoadResult r) {
                render(r);
            }
        }.execute(routeId);
    }

    private void render(LoadResult r) {
        if (r.route == null) {
            TextView err = new TextView(this);
            err.setText("خط یافت نشد");
            err.setTextColor(0xFFFF8888);
            err.setTextSize(14);
            container.addView(err);
            return;
        }

        int type = r.route.getRouteType() != null ? r.route.getRouteType() : 0;
        String typeStr = type == 2 ? "مترو" : (type == 3 ? "اتوبوس + مترو" : "اتوبوس");
        String code = r.route.getRouteCode() != null ? " خط " + r.route.getRouteCode() : "";
        String orig = r.route.getOriginationName() != null ? r.route.getOriginationName() : "?";
        String dest = r.route.getDestinationName() != null ? r.route.getDestinationName() : "?";
        String dir = r.route.getDirection() != null ? r.route.getDirection() : "";

        TextView info = new TextView(this);
        info.setText(typeStr + code + (dir.isEmpty() ? "" : " (" + dir + ")") + "\n" + orig + " ← " + dest);
        info.setTextSize(13);
        info.setTextColor(0xFFA8B8A4);
        info.setPadding(0, dp(10), 0, dp(10));
        container.addView(info);

        int idx = 0;
        for (Station s : r.stations) {
            idx++;
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setPadding(0, dp(10), 0, dp(10));

            TextView num = new TextView(this);
            num.setText(PersianDigits.toPersian(idx));
            num.setTextSize(12);
            num.setTextColor(0xFF6ECF6E);
            num.setWidth(dp(40));
            num.setGravity(Gravity.CENTER);
            row.addView(num);
            applyFont(num);

            TextView name = new TextView(this);
            name.setText(s.getStationName() != null ? s.getStationName() : "?");
            name.setTextSize(14);
            name.setTextColor(0xFFFFFFFF);
            name.setLayoutParams(new LinearLayout.LayoutParams(0, -2, 1.0f));
            row.addView(name);
            applyFont(name);

            TextView codeView = new TextView(this);
            codeView.setText(PersianDigits.toPersian(s.getStationCode()));
            codeView.setTextSize(11);
            codeView.setTextColor(0xFFA8B8A4);
            row.addView(codeView);
            applyFont(codeView);

            final int clickedStationCode = s.getStationCode();
            row.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    
                    Intent intent = new Intent(RouteStationActivity.this, MainActivity.class);
                    intent.setFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP);
                    intent.putExtra("open_station", clickedStationCode);
                    startActivity(intent);
                    finish();
                }
            });

            container.addView(row);

            View div = new View(this);
            div.setBackgroundColor(0xFF4A6046);
            LinearLayout.LayoutParams dlp = new LinearLayout.LayoutParams(-1, 1);
            dlp.leftMargin = dp(40);
            container.addView(div, dlp);
        }

        if (idx == 0) {
            TextView none = new TextView(this);
            none.setText("هیچ ایستگاهی برای این خط یافت نشد");
            none.setTextColor(0xFFA8B8A4);
            none.setTextSize(13);
            container.addView(none);
        }
    }

    private static class LoadResult {
        Route route;
        List<Station> stations;
    }
}
