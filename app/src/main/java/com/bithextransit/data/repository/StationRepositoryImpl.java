package com.bithextransit.data.repository;

import android.content.Context;

import com.bithextransit.BitHexTransitApp;
import com.bithextransit.data.db.DatabaseHelper;
import com.bithextransit.domain.model.Station;
import com.bithextransit.domain.repository.StationRepository;

import java.util.List;

public class StationRepositoryImpl implements StationRepository {

    private final DatabaseHelper db;

    public StationRepositoryImpl(Context context) {
        this(BitHexTransitApp.getInstance().getDatabaseHelper());
    }

    public StationRepositoryImpl(DatabaseHelper db) {
        this.db = db;
    }

    @Override
    public List<Station> getAllStations() {
        return db.getAllStations();
    }

    @Override
    public List<Station> getStationsInBounds(double minLat, double maxLat, double minLon, double maxLon) {
        return db.getStationsInBounds(minLat, maxLat, minLon, maxLon);
    }

    @Override
    public Station getStationByCode(int stationCode) {
        return db.getStationByCode(stationCode);
    }

    @Override
    public List<Station> searchStations(String query) {
        return db.searchStations(query);
    }

    @Override
    public void saveStations(List<Station> stations) {
        for (Station station : stations) {
            db.insertStation(station);
        }
    }

    @Override
    public long getLastStationSync() {
        return db.getLastUpdate();
    }

    @Override
    public void setLastStationSync(long time) {
        db.setLastUpdate(time, String.valueOf(time));
    }
}
