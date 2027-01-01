package com.bithextransit.domain.model;

public class Favorite {
    public static final int TYPE_BUS = 0;
    public static final int TYPE_SUBWAY = 1;

    private Long serverId;
    private int stationCode;
    private int routeCode;
    private String nickName;
    private String direction;
    private boolean isFavorite;
    private int stationType;

    public Favorite() {}

    public Favorite(Long serverId, int stationCode, int routeCode,
                    String nickName, String direction, boolean isFavorite,
                    int stationType) {
        this.serverId = serverId;
        this.stationCode = stationCode;
        this.routeCode = routeCode;
        this.nickName = nickName;
        this.direction = direction;
        this.isFavorite = isFavorite;
        this.stationType = stationType;
    }

    public Long getServerId() { return serverId; }
    public void setServerId(Long serverId) { this.serverId = serverId; }
    public int getStationCode() { return stationCode; }
    public void setStationCode(int stationCode) { this.stationCode = stationCode; }
    public int getRouteCode() { return routeCode; }
    public void setRouteCode(int routeCode) { this.routeCode = routeCode; }
    public String getNickName() { return nickName; }
    public void setNickName(String nickName) { this.nickName = nickName; }
    public String getDirection() { return direction; }
    public void setDirection(String direction) { this.direction = direction; }
    public boolean isFavorite() { return isFavorite; }
    public void setFavorite(boolean favorite) { isFavorite = favorite; }
    public int getStationType() { return stationType; }
    public void setStationType(int stationType) { this.stationType = stationType; }
}
