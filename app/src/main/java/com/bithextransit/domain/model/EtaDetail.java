package com.bithextransit.domain.model;

public class EtaDetail {
    private String eta;
    private Integer etaValue;
    private String etaValueText;
    private String nickName;

    public EtaDetail() {}

    public EtaDetail(String eta, Integer etaValue, String etaValueText, String nickName) {
        this.eta = eta;
        this.etaValue = etaValue;
        this.etaValueText = etaValueText;
        this.nickName = nickName;
    }

    public String getEta() { return eta; }
    public void setEta(String eta) { this.eta = eta; }
    public Integer getEtaValue() { return etaValue; }
    public void setEtaValue(Integer etaValue) { this.etaValue = etaValue; }
    public String getEtaValueText() { return etaValueText; }
    public void setEtaValueText(String etaValueText) { this.etaValueText = etaValueText; }
    public String getNickName() { return nickName; }
    public void setNickName(String nickName) { this.nickName = nickName; }
}
