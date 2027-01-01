package com.bithextransit.domain.repository;

import com.bithextransit.domain.model.EtaDetail;
import com.bithextransit.domain.model.Favorite;

import java.util.List;

public interface EtaRepository {
    List<EtaDetail> getBusEta(String busStopCode);
    List<EtaDetail> getSubwayEta(int stationId);
    void saveEta(String busStopCode, List<EtaDetail> details);
}
