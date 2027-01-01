package com.bithextransit.domain.repository;

import com.bithextransit.domain.model.Route;
import com.bithextransit.domain.model.RouteStation;
import com.bithextransit.domain.model.StaticTime;

import java.util.List;

public interface RouteRepository {
    List<Route> getAllRoutes();
    Route getRouteById(long routeId);
    List<RouteStation> getStationsForRoute(long routeId);
    void saveRoutes(List<Route> routes);
    void saveRouteStations(List<RouteStation> routeStations);
    void saveStaticTimes(List<StaticTime> staticTimes);
    List<StaticTime> getStaticTimesForStation(int stationCode, int routeCode, String direction);
    long getLastRouteSync();
    void setLastRouteSync(long time);
}
