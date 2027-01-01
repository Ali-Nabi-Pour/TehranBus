package com.bithextransit.data.prefs;

import android.content.Context;
import android.content.SharedPreferences;

public class SharedPrefs {

    private static final String PREFS_NAME = "bithextransit_prefs";
    private final SharedPreferences prefs;

    public SharedPrefs(Context context) {
        prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
    }

    public String getToken() {
        return prefs.getString("token", null);
    }

    public void setToken(String token) {
        prefs.edit().putString("token", token).apply();
    }

    public String getUserId() {
        return prefs.getString("user_id", null);
    }

    public void setUserId(String userId) {
        prefs.edit().putString("user_id", userId).apply();
    }

    public String getMobileNumber() {
        return prefs.getString("mobile_number", null);
    }

    public void setMobileNumber(String mobileNumber) {
        prefs.edit().putString("mobile_number", mobileNumber).apply();
    }

    public String getFirstName() {
        return prefs.getString("first_name", null);
    }

    public void setFirstName(String firstName) {
        prefs.edit().putString("first_name", firstName).apply();
    }

    public String getLastName() {
        return prefs.getString("last_name", null);
    }

    public void setLastName(String lastName) {
        prefs.edit().putString("last_name", lastName).apply();
    }

    public String getFcmKey() {
        return prefs.getString("fcm_key", null);
    }

    public void setFcmKey(String fcmKey) {
        prefs.edit().putString("fcm_key", fcmKey).apply();
    }

    public long getLastRouteStationSync() {
        return prefs.getLong("last_route_station_sync", 0);
    }

    public void setLastRouteStationSync(long time) {
        prefs.edit().putLong("last_route_station_sync", time).apply();
    }

    public long getLastRouteSync() {
        return prefs.getLong("last_route_sync", 0);
    }

    public void setLastRouteSync(long time) {
        prefs.edit().putLong("last_route_sync", time).apply();
    }

    public long getLastStationSync() {
        return prefs.getLong("last_station_sync", 0);
    }

    public void setLastStationSync(long time) {
        prefs.edit().putLong("last_station_sync", time).apply();
    }

    public boolean getDatabaseDownloaded() {
        return prefs.getBoolean("database_downloaded", false);
    }

    public void setDatabaseDownloaded(boolean downloaded) {
        prefs.edit().putBoolean("database_downloaded", downloaded).apply();
    }

    public boolean getNotFirstOpen() {
        return prefs.getBoolean("not_first_open", false);
    }

    public void setNotFirstOpen(boolean notFirstOpen) {
        prefs.edit().putBoolean("not_first_open", notFirstOpen).apply();
    }

    public boolean getListModeActivated() {
        return prefs.getBoolean("list_mode_activated", false);
    }

    public void setListModeActivated(boolean activated) {
        prefs.edit().putBoolean("list_mode_activated", activated).apply();
    }

    public boolean getViewModeHasSetUp() {
        return prefs.getBoolean("view_mode_has_setup", false);
    }

    public void setViewModeHasSetUp(boolean setup) {
        prefs.edit().putBoolean("view_mode_has_setup", setup).apply();
    }

    public boolean getFavoritesMigrated() {
        return prefs.getBoolean("favorites_migrated", false);
    }

    public void setFavoritesMigrated(boolean migrated) {
        prefs.edit().putBoolean("favorites_migrated", migrated).apply();
    }

    public long getLastMessageTitleSyncDate() {
        return prefs.getLong("last_message_title_sync", 0);
    }

    public void setLastMessageTitleSyncDate(long time) {
        prefs.edit().putLong("last_message_title_sync", time).apply();
    }

    public String getSubscribeVersion() {
        return prefs.getString("subscribe_version", null);
    }

    public void setSubscribeVersion(String version) {
        prefs.edit().putString("subscribe_version", version).apply();
    }

    public String getLastSentFcmKey() {
        return prefs.getString("last_sent_fcm_key", null);
    }

    public void setLastSentFcmKey(String key) {
        prefs.edit().putString("last_sent_fcm_key", key).apply();
    }

    public boolean getOfflineTilesImported() {
        return prefs.getBoolean("offline_tiles_imported", false);
    }

    public void setOfflineTilesImported(boolean imported) {
        prefs.edit().putBoolean("offline_tiles_imported", imported).apply();
    }

    public void clear() {
        prefs.edit().clear().apply();
    }

    public boolean isNightMode() {
        return prefs.getBoolean("night_mode", false);
    }

    public void setNightMode(boolean enabled) {
        prefs.edit().putBoolean("night_mode", enabled).apply();
    }

    public boolean isNightAuto() {
        return prefs.getBoolean("night_auto", true);
    }

    public void setNightAuto(boolean auto) {
        prefs.edit().putBoolean("night_auto", auto).apply();
    }

    public boolean isTilesDownloaded() {
        return prefs.getBoolean("tiles_downloaded", false);
    }

    public void setTilesDownloaded(boolean v) {
        prefs.edit().putBoolean("tiles_downloaded", v).apply();
    }

    public int getTileZoomMax() {
        return prefs.getInt("tile_zoom_max", 0);
    }

    public void setTileZoomMax(int z) {
        prefs.edit().putInt("tile_zoom_max", z).apply();
    }
}
