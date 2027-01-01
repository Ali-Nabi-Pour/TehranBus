package com.bithextransit.domain.model;

public class Station {
    
    public static final int TYPE_UNKNOWN = 0;   
    public static final int TYPE_BUS = 1;       
    public static final int TYPE_SUBWAY = 2;    
    public static final int TYPE_BOTH = 3;      

    private int stationCode;
    private String address;
    private double latitude;
    private double longitude;
    private String stationName;
    private int type;

    public Station() {}

    public Station(int stationCode, String address, double latitude,
                   double longitude, String stationName, int type) {
        this.stationCode = stationCode;
        this.address = address;
        this.latitude = latitude;
        this.longitude = longitude;
        this.stationName = stationName;
        this.type = type;
    }

    public int getStationCode() { return stationCode; }
    public void setStationCode(int stationCode) { this.stationCode = stationCode; }
    public String getAddress() { return address; }
    public void setAddress(String address) { this.address = address; }
    public double getLatitude() { return latitude; }
    public void setLatitude(double latitude) { this.latitude = latitude; }
    public double getLongitude() { return longitude; }
    public void setLongitude(double longitude) { this.longitude = longitude; }
    public String getStationName() { return stationName; }
    public void setStationName(String stationName) { this.stationName = stationName; }
    public int getType() { return type; }
    public void setType(int type) { this.type = type; }

    public boolean isBus() { return (type & TYPE_BUS) != 0; }
    public boolean isSubway() { return (type & TYPE_SUBWAY) != 0; }
    public boolean isBoth() { return (type & TYPE_BOTH) == TYPE_BOTH; }
    public boolean isUnknown() { return type == TYPE_UNKNOWN; }

    public static boolean isBus(int type) { return (type & TYPE_BUS) != 0; }
    public static boolean isSubway(int type) { return (type & TYPE_SUBWAY) != 0; }
    public static boolean isBoth(int type) { return (type & TYPE_BOTH) == TYPE_BOTH; }
    public static boolean isUnknown(int type) { return type == TYPE_UNKNOWN; }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        Station station = (Station) o;
        return stationCode == station.stationCode;
    }

    @Override
    public int hashCode() {
        return stationCode;
    }
}
