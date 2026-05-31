package com.example.cropdr;

import java.util.ArrayList;

public class ScanInstance {

    public String id;
    public String diseaseName;
    public long createdAt;

    public ArrayList<ScanData> scans;

    public ScanInstance() {
        ensureInit();
    }

    public ScanInstance(
            String id,
            String diseaseName,
            long createdAt
    ) {
        this.id = id;
        this.diseaseName = diseaseName;
        this.createdAt = createdAt;
        ensureInit();
    }

    private void ensureInit() {
        if (scans == null) {
            scans = new ArrayList<>();
        }
    }

    public void addScan(ScanData data) {
        ensureInit();
        scans.add(data);
    }
}