package com.bithextransit.domain.model;

public class StaticTime {
    private long id;
    private String staticTime;
    private int stationCode;
    private int routeCode;
    private String direction;
    private int dayType;
    private int order;
    private long validUntil;

    public StaticTime() {}

    public StaticTime(long id, String staticTime, int stationCode,
                      int routeCode, String direction, int dayType,
                      int order, long validUntil) {
        this.id = id;
        this.staticTime = staticTime;
        this.stationCode = stationCode;
        this.routeCode = routeCode;
        this.direction = direction;
        this.dayType = dayType;
        this.order = order;
        this.validUntil = validUntil;
    }

    public long getId() { return id; }
    public void setId(long id) { this.id = id; }
    public String getStaticTime() { return staticTime; }
    public void setStaticTime(String staticTime) { this.staticTime = staticTime; }
    public int getStationCode() { return stationCode; }
    public void setStationCode(int stationCode) { this.stationCode = stationCode; }
    public int getRouteCode() { return routeCode; }
    public void setRouteCode(int routeCode) { this.routeCode = routeCode; }
    public String getDirection() { return direction; }
    public void setDirection(String direction) { this.direction = direction; }
    public int getDayType() { return dayType; }
    public void setDayType(int dayType) { this.dayType = dayType; }
    public int getOrder() { return order; }
    public void setOrder(int order) { this.order = order; }
    public long getValidUntil() { return validUntil; }
    public void setValidUntil(long validUntil) { this.validUntil = validUntil; }
}
