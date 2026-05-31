package com.example.cropdr;

import java.util.ArrayList;

public class Plant {

    public String id;
    public String name;

    public ArrayList<ScanInstance> instances;

    public Plant() {
        ensureInit();
    }

    public Plant(String id, String name) {
        this.id = id;
        this.name = name;
        ensureInit();
    }

    private void ensureInit() {
        if (instances == null) {
            instances = new ArrayList<>();
        }
    }
}