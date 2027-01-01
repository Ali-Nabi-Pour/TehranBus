package com.bithextransit.data.repository;

import android.content.Context;

import com.bithextransit.data.db.DatabaseHelper;
import com.bithextransit.domain.model.EtaDetail;
import com.bithextransit.domain.repository.EtaRepository;

import java.util.ArrayList;
import java.util.List;

public class EtaRepositoryImpl implements EtaRepository {

    private final DatabaseHelper db;

    public EtaRepositoryImpl(Context context) {
        com.bithextransit.BitHexTransitApp _app = com.bithextransit.BitHexTransitApp.getInstance();
        this.db = (_app != null && _app.getDatabaseHelper() != null)
                ? _app.getDatabaseHelper()
                : new DatabaseHelper(context);
    }

    @Override
    public List<EtaDetail> getBusEta(String busStopCode) {
        
        return new ArrayList<EtaDetail>();
    }

    @Override
    public List<EtaDetail> getSubwayEta(int stationId) {
        
        return new ArrayList<EtaDetail>();
    }

    @Override
    public void saveEta(String busStopCode, List<EtaDetail> details) {
        
    }
}
