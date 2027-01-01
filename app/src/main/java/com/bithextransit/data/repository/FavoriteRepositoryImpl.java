package com.bithextransit.data.repository;

import android.content.Context;

import com.bithextransit.data.db.DatabaseHelper;
import com.bithextransit.domain.model.Favorite;
import com.bithextransit.domain.repository.FavoriteRepository;

import java.util.List;

public class FavoriteRepositoryImpl implements FavoriteRepository {

    private final DatabaseHelper db;

    public FavoriteRepositoryImpl(Context context) {
        com.bithextransit.BitHexTransitApp _app = com.bithextransit.BitHexTransitApp.getInstance();
        this.db = (_app != null && _app.getDatabaseHelper() != null)
                ? _app.getDatabaseHelper()
                : new DatabaseHelper(context);
    }

    @Override
    public List<Favorite> getAllFavorites() {
        return db.getAllFavorites();
    }

    @Override
    public Favorite getFavorite(int stationCode, int routeCode, String direction, int stationType) {
        List<Favorite> favorites = db.getAllFavorites();
        for (Favorite f : favorites) {
            if (f.getStationCode() == stationCode &&
                f.getRouteCode() == routeCode &&
                f.getStationType() == stationType &&
                (f.getDirection() != null && f.getDirection().equals(direction))) {
                return f;
            }
        }
        return null;
    }

    @Override
    public void addFavorite(Favorite favorite) {
        db.insertFavorite(favorite);
    }

    @Override
    public void removeFavorite(int stationCode, int routeCode, String direction, int stationType) {
        db.deleteFavorite(stationCode, routeCode, direction, stationType);
    }

    @Override
    public boolean isFavorite(int stationCode, int routeCode, String direction, int stationType) {
        return db.isFavorite(stationCode, routeCode, direction, stationType);
    }
}
