package com.bithextransit.domain.repository;

import com.bithextransit.domain.model.Station;

import java.util.List;

public interface StationRepository {
    List<Station> getAllStations();
    List<Station> getStationsInBounds(double minLat, double maxLat, double minLon, double maxLon);
    Station getStationByCode(int stationCode);
    List<Station> searchStations(String query);
    void saveStations(List<Station> stations);
    long getLastStationSync();
    void setLastStationSync(long time);
}
