package com.bithextransit.domain.model;

public class Poi {
    private Integer id;
    private String name;
    private String category;
    private String type;
    private Double latitude;
    private Double longitude;

    public Poi() {}

    public Poi(Integer id, String name, String category, String type,
               Double latitude, Double longitude) {
        this.id = id;
        this.name = name;
        this.category = category;
        this.type = type;
        this.latitude = latitude;
        this.longitude = longitude;
    }

    public Integer getId() { return id; }
    public void setId(Integer id) { this.id = id; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public String getCategory() { return category; }
    public void setCategory(String category) { this.category = category; }
    public String getType() { return type; }
    public void setType(String type) { this.type = type; }
    public Double getLatitude() { return latitude; }
    public void setLatitude(Double latitude) { this.latitude = latitude; }
    public Double getLongitude() { return longitude; }
    public void setLongitude(Double longitude) { this.longitude = longitude; }
}
