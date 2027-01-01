package com.bithextransit.domain.repository;

import com.bithextransit.domain.model.Favorite;

import java.util.List;

public interface FavoriteRepository {
    List<Favorite> getAllFavorites();
    Favorite getFavorite(int stationCode, int routeCode, String direction, int stationType);
    void addFavorite(Favorite favorite);
    void removeFavorite(int stationCode, int routeCode, String direction, int stationType);
    boolean isFavorite(int stationCode, int routeCode, String direction, int stationType);
}
