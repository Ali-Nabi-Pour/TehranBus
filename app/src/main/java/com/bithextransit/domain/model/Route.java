package com.bithextransit.domain.model;

public class Route {
    private long routeId;
    private Integer routeCode;
    private String direction;
    private String originationName;
    private String destinationName;
    private String vertices;
    private Integer routeType;

    public Route() {}

    public Route(long routeId, Integer routeCode, String direction,
                 String originationName, String destinationName,
                 String vertices, Integer routeType) {
        this.routeId = routeId;
        this.routeCode = routeCode;
        this.direction = direction;
        this.originationName = originationName;
        this.destinationName = destinationName;
        this.vertices = vertices;
        this.routeType = routeType;
    }

    public long getRouteId() { return routeId; }
    public void setRouteId(long routeId) { this.routeId = routeId; }
    public Integer getRouteCode() { return routeCode; }
    public void setRouteCode(Integer routeCode) { this.routeCode = routeCode; }
    public String getDirection() { return direction; }
    public void setDirection(String direction) { this.direction = direction; }
    public String getOriginationName() { return originationName; }
    public void setOriginationName(String originationName) { this.originationName = originationName; }
    public String getDestinationName() { return destinationName; }
    public void setDestinationName(String destinationName) { this.destinationName = destinationName; }
    public String getVertices() { return vertices; }
    public void setVertices(String vertices) { this.vertices = vertices; }
    public Integer getRouteType() { return routeType; }
    public void setRouteType(Integer routeType) { this.routeType = routeType; }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        Route route = (Route) o;
        return routeId == route.routeId;
    }

    @Override
    public int hashCode() {
        int result = (int) (routeId ^ (routeId >>> 32));
        result = 31 * result + (routeCode != null ? routeCode.hashCode() : 0);
        return result;
    }
}
