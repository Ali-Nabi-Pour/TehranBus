package com.bithextransit.ui;

import android.content.Intent;
import android.os.Bundle;
import android.view.Window;

import com.bithextransit.BitHexTransitApp;
import com.bithextransit.R;
import com.bithextransit.data.prefs.SharedPrefs;

public class SplashActivity extends BaseActivity {

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        requestWindowFeature(Window.FEATURE_NO_TITLE);
        setContentView(R.layout.activity_splash);

        SharedPrefs prefs = BitHexTransitApp.getInstance().getSharedPrefs();
        prefs.setNotFirstOpen(true);

        int tileCount = 0;
        try {
            tileCount = BitHexTransitApp.getInstance().getDatabaseHelper().getTileCount();
        } catch (Throwable ignored) {}

        boolean isNomapVersion = false;
        try {
            isNomapVersion = getResources().getBoolean(R.bool.is_nomap_version);
        } catch (Throwable ignored) {}

        Intent next;
        if (!isNomapVersion && tileCount == 0 && !prefs.isTilesDownloaded()) {
            next = new Intent(SplashActivity.this, TileDownloadActivity.class);
        } else {
            prefs.setTilesDownloaded(true);
            next = new Intent(SplashActivity.this, MainActivity.class);
        }
        startActivity(next);
        finish();
    }
}
