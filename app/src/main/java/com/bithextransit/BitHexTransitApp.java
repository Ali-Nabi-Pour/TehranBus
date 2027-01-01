package com.bithextransit;

import android.app.Application;

import com.bithextransit.data.db.DatabaseHelper;
import com.bithextransit.data.prefs.SharedPrefs;

public class BitHexTransitApp extends Application {

    private static BitHexTransitApp instance;
    private DatabaseHelper databaseHelper;
    private SharedPrefs sharedPrefs;

    @Override
    public void onCreate() {
        super.onCreate();
        instance = this;
        sharedPrefs = new SharedPrefs(this);
        databaseHelper = new DatabaseHelper(this);
    }

    public static BitHexTransitApp getInstance() {
        return instance;
    }

    public DatabaseHelper getDatabaseHelper() {
        return databaseHelper;
    }

    public SharedPrefs getSharedPrefs() {
        return sharedPrefs;
    }
}
