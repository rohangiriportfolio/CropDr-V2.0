package com.example.cropdr;

public class ScanData {

    public String disease;
    public float confidence;
    public long timestamp;
    public String imagePath;
    public String remedy;
    public String dateTime;

    public ScanData() {
        // Gson
    }

    public ScanData(
            String disease,
            float confidence,
            long timestamp,
            String imagePath,
            String remedy,
            String dateTime
    ) {
        this.disease = disease;

        // 🔥 normalize confidence to percentage safely
        this.confidence = (confidence <= 1.0f) ? confidence * 100f : confidence;

        this.timestamp = timestamp;
        this.imagePath = imagePath;
        this.remedy = remedy;
        this.dateTime = dateTime;
    }
}