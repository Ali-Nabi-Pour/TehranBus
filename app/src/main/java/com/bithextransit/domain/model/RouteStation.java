package com.bithextransit.domain.model;

public class RouteStation {
    private long id;
    private long routeId;
    private int stationCode;
    private int stationOrder;
    private boolean isLastStation;

    public RouteStation() {}

    public RouteStation(long id, long routeId, int stationCode,
                        int stationOrder, boolean isLastStation) {
        this.id = id;
        this.routeId = routeId;
        this.stationCode = stationCode;
        this.stationOrder = stationOrder;
        this.isLastStation = isLastStation;
    }

    public long getId() { return id; }
    public void setId(long id) { this.id = id; }
    public long getRouteId() { return routeId; }
    public void setRouteId(long routeId) { this.routeId = routeId; }
    public int getStationCode() { return stationCode; }
    public void setStationCode(int stationCode) { this.stationCode = stationCode; }
    public int getStationOrder() { return stationOrder; }
    public void setStationOrder(int stationOrder) { this.stationOrder = stationOrder; }
    public boolean isLastStation() { return isLastStation; }
    public void setLastStation(boolean lastStation) { isLastStation = lastStation; }
}
