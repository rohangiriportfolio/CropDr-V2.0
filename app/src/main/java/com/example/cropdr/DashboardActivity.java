package com.example.cropdr;

import android.content.Intent;
import android.content.SharedPreferences;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.Typeface;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.SwitchCompat;
import androidx.cardview.widget.CardView;

import com.github.mikephil.charting.components.Legend;
import com.github.mikephil.charting.formatter.IndexAxisValueFormatter;
import com.google.gson.Gson;
import com.google.gson.reflect.TypeToken;

import java.lang.reflect.Type;
import java.util.ArrayList;

import com.github.mikephil.charting.charts.BarChart;
import com.github.mikephil.charting.charts.LineChart;

import com.github.mikephil.charting.data.*;
import com.github.mikephil.charting.components.XAxis;

import com.github.mikephil.charting.formatter.ValueFormatter;

public class DashboardActivity extends AppCompatActivity {

    private ImageView btnHome, btnDashboard, btnBack;

    private LinearLayout cropContainer;
    private LinearLayout instanceContainer;
    private LinearLayout detailsContainer;

    private TextView tvCropTitle, tvInstanceTitle, tvDetailsTitle;

    private static final int GREEN_TINT = Color.parseColor("#12A54A");
    private static final int BG_SOFT = Color.parseColor("#E8F7EE");   // 🔥 same as XML bg
    private static final int CARD_BG = Color.parseColor("#FFFFFF");   // white card
    private static final int DARK_TEXT = Color.parseColor("#123325");
    private static final int LIGHT_TEXT = Color.parseColor("#7C8B86");

    private ArrayList<Plant> plants;

    // 0 = crops
    // 1 = instances
    // 2 = details
    private int currentStep = 0;

    private Plant currentPlant;  // 🔥 NEW
    private ScanInstance currentInstance;  // 🔥 NEW

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_dashboard);

        btnHome = findViewById(R.id.btnHome);
        btnDashboard = findViewById(R.id.btnDashboard);
        btnBack = findViewById(R.id.btnBack);

        cropContainer = findViewById(R.id.cropContainer);
        instanceContainer = findViewById(R.id.instanceContainer);
        detailsContainer = findViewById(R.id.detailsContainer);

        tvCropTitle = findViewById(R.id.tvCropTitle);
        tvInstanceTitle = findViewById(R.id.tvInstanceTitle);
        tvDetailsTitle = findViewById(R.id.tvDetailsTitle);

        if (btnDashboard != null) {
            btnDashboard.setBackgroundTintList(
                    ColorStateList.valueOf(GREEN_TINT)
            );
        }

        if (btnHome != null) {
            btnHome.setOnClickListener(v -> finish());
        }

        if (btnBack != null) {
            btnBack.setOnClickListener(v -> handleBackStep());
        }

        showCropScreen();
        loadPlantData();
    }

    /*
    =====================================================
    BACK BUTTON LOGIC
    =====================================================
    */

    private void handleBackStep() {
        if (currentStep == 2) {
            // details -> instances
            detailsContainer.setVisibility(View.GONE);
            tvDetailsTitle.setVisibility(View.GONE);

            instanceContainer.setVisibility(View.VISIBLE);
            tvInstanceTitle.setVisibility(View.VISIBLE);

            currentStep = 1;

        } else if (currentStep == 1) {
            // instances -> crops
            instanceContainer.setVisibility(View.GONE);
            tvInstanceTitle.setVisibility(View.GONE);

            cropContainer.setVisibility(View.VISIBLE);
            tvCropTitle.setVisibility(View.VISIBLE);

            currentStep = 0;

        } else {
            finish();
        }
    }

    @Override
    public void onBackPressed() {
        super.onBackPressed();
        handleBackStep();
    }

    /*
    =====================================================
    SCREEN STATE
    =====================================================
    */

    private void showCropScreen() {
        cropContainer.setVisibility(View.VISIBLE);
        tvCropTitle.setVisibility(View.VISIBLE);

        instanceContainer.setVisibility(View.GONE);
        tvInstanceTitle.setVisibility(View.GONE);

        detailsContainer.setVisibility(View.GONE);
        tvDetailsTitle.setVisibility(View.GONE);

        currentStep = 0;
    }

    /*
    =====================================================
    LOAD DATA
    =====================================================
    */

    private void loadPlantData() {
        SharedPreferences prefs = getSharedPreferences("crop_data", MODE_PRIVATE);
        Gson gson = new Gson();

        String json = prefs.getString("plants", "[]");
        Type type = new TypeToken<ArrayList<Plant>>() {}.getType();

        plants = gson.fromJson(json, type);

        cropContainer.removeAllViews();

        if (plants == null || plants.isEmpty()) {
            TextView empty = new TextView(this);
            empty.setText("No crops available");
            empty.setTextSize(16);
            empty.setTextColor(LIGHT_TEXT);
            cropContainer.addView(empty);
            return;
        }

        for (Plant plant : plants) {
            cropContainer.addView(createCropCard(plant));
        }
    }

    /*
    =====================================================
    STEP 1 → CROP CARD
    =====================================================
    */

    private CardView createCropCard(Plant plant) {

        CardView card = new CardView(this);

        LinearLayout.LayoutParams params =
                new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.WRAP_CONTENT
                );

        params.setMargins(0, 0, 0, 28);
        card.setLayoutParams(params);

        card.setRadius(26);
        card.setCardElevation(8);
        card.setUseCompatPadding(true);
        card.setCardBackgroundColor(CARD_BG);

    /*
    =========================================
    ROOT LAYOUT
    =========================================
    */
        LinearLayout rootLayout = new LinearLayout(this);
        rootLayout.setOrientation(LinearLayout.HORIZONTAL);
        rootLayout.setPadding(30, 25, 30, 25);
        rootLayout.setGravity(Gravity.CENTER_VERTICAL);

    /*
    =========================================
    🌿 IMAGE CARD (LARGER + ROUNDED)
    =========================================
    */
        CardView imageCard = new CardView(this);

        LinearLayout.LayoutParams imgCardParams =
                new LinearLayout.LayoutParams(200, 200); // 🔥 BIGGER IMAGE
        imgCardParams.setMargins(0, 0, 28, 0);

        imageCard.setLayoutParams(imgCardParams);
        imageCard.setRadius(22);
        imageCard.setCardElevation(5);
        imageCard.setUseCompatPadding(true);

        ImageView cropImage = new ImageView(this);
        cropImage.setLayoutParams(new ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
        ));
        cropImage.setScaleType(ImageView.ScaleType.CENTER_CROP);

        // 🔥 Dynamic image loading
        String imageName = plant.name.toLowerCase().replace(" ", "_");

        int imageResId = getResources().getIdentifier(
                imageName,
                "drawable",
                getPackageName()
        );

        if (imageResId != 0) {
            cropImage.setImageResource(imageResId);
        } else {
            cropImage.setImageResource(R.drawable.ic_launcher_background);
        }

        imageCard.addView(cropImage);

    /*
    =========================================
    TEXT CONTAINER
    =========================================
    */
        LinearLayout textLayout = new LinearLayout(this);
        textLayout.setOrientation(LinearLayout.VERTICAL);

        LinearLayout.LayoutParams textParams =
                new LinearLayout.LayoutParams(
                        0,
                        ViewGroup.LayoutParams.WRAP_CONTENT,
                        1f
                );
        textLayout.setLayoutParams(textParams);

    /*
    =========================================
    🌿 CAPITALIZED TITLE
    =========================================
    */
        String plantName = plant.name;
        if (plantName != null && plantName.length() > 0) {
            plantName = plantName.substring(0, 1).toUpperCase() + plantName.substring(1);
        }

        TextView title = new TextView(this);
        title.setText(plantName);
        title.setTextSize(18);
        title.setTypeface(null, Typeface.BOLD);
        title.setTextColor(GREEN_TINT);

        // SUBTEXT
        TextView sub = new TextView(this);
        sub.setText("Tap to view scan instances");
        sub.setTextSize(14);
        sub.setTextColor(LIGHT_TEXT);
        sub.setPadding(0, 8, 0, 0);

        textLayout.addView(title);
        textLayout.addView(sub);

    /*
    =========================================
    ADD TO ROOT
    =========================================
    */
        rootLayout.addView(imageCard);
        rootLayout.addView(textLayout);

        card.addView(rootLayout);

    /*
    =========================================
    CLICK
    =========================================
    */
        card.setOnClickListener(v -> showInstances(plant));

        return card;
    }

    /*
    =====================================================
    STEP 2 → SHOW INSTANCES
    =====================================================
    */

    private void showInstances(Plant plant) {
        currentPlant = plant;  // 🔥 Track
        cropContainer.setVisibility(View.GONE);
        tvCropTitle.setVisibility(View.GONE);

        instanceContainer.setVisibility(View.VISIBLE);
        tvInstanceTitle.setVisibility(View.VISIBLE);

        detailsContainer.setVisibility(View.GONE);
        tvDetailsTitle.setVisibility(View.GONE);

        currentStep = 1;

        instanceContainer.removeAllViews();

        if (plant.instances == null || plant.instances.isEmpty()) {
            TextView empty = new TextView(this);
            empty.setText("No scan instances found");
            empty.setTextColor(LIGHT_TEXT);
            instanceContainer.addView(empty);
            return;
        }

        int index = 1;

        for (ScanInstance instance : plant.instances) {
            instanceContainer.addView(createInstanceCard(plant, instance, index));
            index++;
        }
    }

    private CardView createInstanceCard(Plant plant, ScanInstance instance, int index) {

        CardView card = new CardView(this);

        LinearLayout.LayoutParams params =
                new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.WRAP_CONTENT
                );

        params.setMargins(0, 0, 0, 24);
        card.setLayoutParams(params);

        card.setRadius(26);
        card.setCardElevation(8);
        card.setUseCompatPadding(true);
        card.setCardBackgroundColor(Color.WHITE);

        LinearLayout layout = new LinearLayout(this);
        layout.setOrientation(LinearLayout.VERTICAL);
        layout.setPadding(40, 32, 40, 32);

    /*
    =========================================
    🔥 TOP ROW (TITLE + DELETE ICON)
    =========================================
    */
        LinearLayout topRow = new LinearLayout(this);
        topRow.setOrientation(LinearLayout.HORIZONTAL);
        topRow.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
        ));

        topRow.setGravity(Gravity.CENTER_VERTICAL);

// =====================
// LEAF ICON (BEFORE TITLE)
// =====================
        ImageView leafIcon = new ImageView(this);
        leafIcon.setImageResource(R.drawable.ic_leaf_disease);

        LinearLayout.LayoutParams iconParams =
                new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.WRAP_CONTENT,
                        ViewGroup.LayoutParams.WRAP_CONTENT
                );
        iconParams.setMargins(0, 0, 10, 0); // spacing between icon & text
        leafIcon.setLayoutParams(iconParams);

// optional size control
        int iconSize = (int) (25 * getResources().getDisplayMetrics().density);
        leafIcon.getLayoutParams().width = iconSize;
        leafIcon.getLayoutParams().height = iconSize;

// =====================
// TITLE TEXT
// =====================
        TextView title = new TextView(this);

        String titleText = "Unknown";

        if (instance.scans != null && !instance.scans.isEmpty()) {
            ScanData firstScan = instance.scans.get(0);
            if (firstScan.disease != null && !firstScan.disease.isEmpty()) {
                titleText = firstScan.disease;
            }
        }

        title.setText(titleText);
        title.setTextSize(17);
        title.setTypeface(null, Typeface.BOLD);
        title.setTextColor(GREEN_TINT);

        LinearLayout.LayoutParams titleParams =
                new LinearLayout.LayoutParams(
                        0,
                        ViewGroup.LayoutParams.WRAP_CONTENT,
                        1f
                );
        title.setLayoutParams(titleParams);

// =====================
// ADD VIEWS TO ROW
// =====================
        topRow.addView(leafIcon);
//        topRow.addView(title);

        // 🗑 DELETE ICON
        ImageView deleteIcon = new ImageView(this);
        deleteIcon.setImageResource(R.drawable.ic_deletebin);
        deleteIcon.setImageTintList(
                ColorStateList.valueOf(GREEN_TINT)
        );
//        deleteIcon.setColorFilter(Color.parseColor("#E53935"));
        deleteIcon.setPadding(10, 10, 10, 10);

        deleteIcon.setOnClickListener(v -> {
            plant.instances.remove(instance);

            SharedPreferences prefs =
                    getSharedPreferences("crop_data", MODE_PRIVATE);

            Gson gson = new Gson();

            prefs.edit()
                    .putString("plants", gson.toJson(plants))
                    .apply();

            showInstances(plant);
        });

        topRow.addView(title);
        topRow.addView(deleteIcon);

    /*
    =========================================
    FIRST SCAN DATE
    =========================================
    */
        LinearLayout firstScanDateRow = new LinearLayout(this);
        firstScanDateRow.setOrientation(LinearLayout.HORIZONTAL);
        firstScanDateRow.setGravity(Gravity.CENTER_VERTICAL);

        ImageView dateIcon = new ImageView(this);
        dateIcon.setImageResource(R.drawable.ic_time);

        int iconSize1 = (int) (18 * getResources().getDisplayMetrics().density);
        LinearLayout.LayoutParams dateIconParams =
                new LinearLayout.LayoutParams(iconSize1, iconSize1);
        dateIconParams.setMargins(0, 0, 12, 0);
        dateIcon.setLayoutParams(dateIconParams);

        TextView firstScanDate = new TextView(this);

        String scanDate = new java.text.SimpleDateFormat(
                "dd MMM yyyy, hh:mm a",
                java.util.Locale.getDefault()
        ).format(new java.util.Date(instance.createdAt));

        firstScanDate.setText("Started On: " + scanDate);
        firstScanDate.setTextSize(13);
        firstScanDate.setTextColor(LIGHT_TEXT);
        firstScanDate.setPadding(0, 10, 0, 0);

        firstScanDateRow.addView(dateIcon);
        firstScanDateRow.addView(firstScanDate);

        LinearLayout recoveryRow = new LinearLayout(this);
        recoveryRow.setOrientation(LinearLayout.HORIZONTAL);
        recoveryRow.setGravity(Gravity.CENTER_VERTICAL);

        ImageView recoveryIcon = new ImageView(this);
        recoveryIcon.setImageResource(R.drawable.ic_status);

        LinearLayout.LayoutParams recoveryIconParams =
                new LinearLayout.LayoutParams(iconSize1, iconSize1);
        recoveryIconParams.setMargins(0, 0, 12, 0);
        recoveryIcon.setLayoutParams(recoveryIconParams);

        float confidence = 0f;
        if (instance.scans != null && !instance.scans.isEmpty())
        {
            ScanData lastScan = instance.scans.get(instance.scans.size() - 1);
            confidence = lastScan.confidence;
        }
        TextView recovery = new TextView(this);
        recovery.setText("Recovery Status: " + getRecoveryStatus(instance));
        recovery.setTextSize(13);
        recovery.setTypeface(null, Typeface.BOLD);
        recovery.setTextColor(GREEN_TINT);
        recovery.setPadding(0, 12, 0, 0);

        recoveryRow.addView(recoveryIcon);
        recoveryRow.addView(recovery);


    /*
    =========================================
    ADD VIEWS
    =========================================
    */
        layout.addView(topRow);
        layout.addView(firstScanDateRow);
        layout.addView(recoveryRow);

        card.addView(layout);

    /*
    =========================================
    CLICK LISTENER
    =========================================
    */
        card.setOnClickListener(v -> {
            currentInstance = instance;
            showDetails(instance, index);
        });

        return card;
    }


    private LinearLayout createRow(int iconRes, String text) {

        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
//        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(0, 10, 0, 10);

        ImageView icon = new ImageView(this);
        icon.setImageResource(iconRes);

        int size = (int) (18 * getResources().getDisplayMetrics().density);
        LinearLayout.LayoutParams iconParams =
                new LinearLayout.LayoutParams(size, size);
        iconParams.setMargins(0, 0, 16, 0);
        icon.setLayoutParams(iconParams);

        TextView tv = new TextView(this);
        tv.setText(text);
        tv.setTextSize(14);
        tv.setTextColor(Color.parseColor("#1F2937"));

        row.addView(icon);
        row.addView(tv);

        return row;
    }

    /*
    =====================================================
    STEP 3 → SHOW DETAILS + SCAN AGAIN BUTTON
    =====================================================
    */

    private void showDetails(ScanInstance instance, int index) {

        cropContainer.setVisibility(View.GONE);
        tvCropTitle.setVisibility(View.GONE);

        instanceContainer.setVisibility(View.GONE);
        tvInstanceTitle.setVisibility(View.GONE);

        detailsContainer.setVisibility(View.VISIBLE);
        tvDetailsTitle.setVisibility(View.VISIBLE);

        currentStep = 2;

        detailsContainer.removeAllViews();

        CardView detailsCard = new CardView(this);
        detailsCard.setRadius(28);
        detailsCard.setCardElevation(10);
        detailsCard.setUseCompatPadding(true);
        detailsCard.setCardBackgroundColor(Color.WHITE);

        LinearLayout layout = new LinearLayout(this);
        layout.setOrientation(LinearLayout.VERTICAL);
        layout.setPadding(45, 40, 45, 40);

    /*
    =========================================
    HEADER
    =========================================
    */
        TextView header = new TextView(this);
        header.setText("Scan Summary");
        header.setTextSize(18);
        header.setTypeface(null, Typeface.BOLD);
        header.setTextColor(DARK_TEXT);
        header.setPadding(0, 0, 0, 10);

        layout.addView(header);

    /*
    =========================================
    🌿 SUMMARY CARD (UPDATED)
    =========================================
    */
        CardView summaryCard = new CardView(this);
        summaryCard.setRadius(24);
        summaryCard.setCardElevation(2);
        summaryCard.setCardBackgroundColor(Color.parseColor("#ECFFF3")); // 🌿 soft green

        LinearLayout summaryLayout = new LinearLayout(this);
        summaryLayout.setOrientation(LinearLayout.VERTICAL);
        summaryLayout.setPadding(32, 28, 32, 28);

        int total = (instance.scans != null) ? instance.scans.size() : 0;

        ScanData lastScan = null;
        if (instance.scans != null && !instance.scans.isEmpty()) {
            lastScan = instance.scans.get(instance.scans.size() - 1);
        }

        String diseaseName = (lastScan != null) ? lastScan.disease : "N/A";
        float confidenceValue = (lastScan != null) ? lastScan.confidence : 0f;
        String dateTime = (lastScan != null) ? lastScan.dateTime : "N/A";
        String remedyText = (lastScan != null) ? lastScan.remedy : "N/A";

// =====================
// Helper method style rows
// =====================

// TOTAL SCANS
        summaryLayout.addView(createRow(R.drawable.ic_scan, "Total Scans: " + total));

// DISEASE
        summaryLayout.addView(createRow(R.drawable.ic_leaf_disease, "Disease: " + diseaseName));

// CONFIDENCE
        summaryLayout.addView(createRow(R.drawable.ic_confidence, "Confidence: " +
                String.format("%.0f", confidenceValue) + "%"));

// LATEST SCAN
        summaryLayout.addView(createRow(R.drawable.ic_time, "Latest Scan: " + dateTime));

// REMEDY
        summaryLayout.addView(createRow(R.drawable.ic_pill,
                "Remedy: " + (remedyText.isEmpty() ? "Pending" : remedyText)));

// STATUS
        summaryLayout.addView(createRow(R.drawable.ic_status,
                "Status: " + getRecoveryStatus(instance)));

        summaryCard.addView(summaryLayout);
        layout.addView(summaryCard);

    /*
=========================================
📊 TREND ANALYSIS WITH TOGGLE
=========================================
*/

        TextView trendHeader = new TextView(this);
        trendHeader.setText("Trend Analysis");
        trendHeader.setTextSize(16);
        trendHeader.setTypeface(null, Typeface.BOLD);
        trendHeader.setTextColor(DARK_TEXT);
        trendHeader.setPadding(0, 25, 0, 12);

        layout.addView(trendHeader);

// Toggle Button
        SwitchCompat toggleSwitch = new SwitchCompat(this);

        toggleSwitch.setText("Bar Plot");
        toggleSwitch.setTextSize(17);
        toggleSwitch.setScaleX(0.75f);
        toggleSwitch.setScaleY(0.75f);

        toggleSwitch.setSwitchMinWidth(0);
        toggleSwitch.setPadding(0, 0, 0, 0);
        toggleSwitch.setTextColor(DARK_TEXT);

// Default state → Bar Chart ON
        toggleSwitch.setChecked(true);

// Styling (optional but looks 🔥)
        toggleSwitch.getThumbDrawable().setTint(GREEN_TINT);
        toggleSwitch.getTrackDrawable().setTint(Color.parseColor("#A5D6A7"));

// Margin
        LinearLayout.LayoutParams switchParams =
                new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.WRAP_CONTENT,
                        ViewGroup.LayoutParams.WRAP_CONTENT
                );
        switchParams.setMargins(0, 0, 0, 12);

        toggleSwitch.setLayoutParams(switchParams);

        layout.addView(toggleSwitch);

// Chart Container Card
        CardView chartCard = new CardView(this);
        chartCard.setRadius(24);
        chartCard.setCardElevation(2);
        chartCard.setCardBackgroundColor(Color.parseColor("#ECFFF3"));

        LinearLayout chartLayout = new LinearLayout(this);
        chartLayout.setOrientation(LinearLayout.VERTICAL);
        chartLayout.setPadding(20, 20, 20, 20);

// Create Charts
        BarChart barChart = new BarChart(this);
        LineChart lineChart = new LineChart(this);

// Default heights
        barChart.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 500));

        lineChart.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 500));

        lineChart.setVisibility(View.GONE); // start with bar chart

        ArrayList<Entry> lineEntries = new ArrayList<>();
        ArrayList<BarEntry> barEntries = new ArrayList<>();
        ArrayList<String> labels = new ArrayList<>();

        if (instance.scans != null) {
            for (int i = 0; i < instance.scans.size(); i++) {
                ScanData scan = instance.scans.get(i);

                barEntries.add(new BarEntry(i, scan.confidence));
                lineEntries.add(new Entry(i, scan.confidence));

                labels.add("S" + (i + 1));
            }
        }

        barChart.setExtraLeftOffset(12f);
        lineChart.setExtraLeftOffset(12f);

/*
=========================================
📊 BAR CHART SETUP
=========================================
*/
        BarDataSet barDataSet = new BarDataSet(barEntries, "Confidence");
        barDataSet.setColor(GREEN_TINT);
        barDataSet.setValueTextSize(11f);

// ✅ ROUND VALUES
        barDataSet.setValueFormatter(new ValueFormatter() {
            @Override
            public String getBarLabel(BarEntry entry) {
                return String.format("%.0f", entry.getY());
            }
        });

        BarData barData = new BarData(barDataSet);
        barChart.setData(barData);

        barChart.animateY(800);
        barChart.invalidate();

        barChart.getDescription().setEnabled(false);
        barChart.getAxisRight().setEnabled(false);

// ✅ ENABLE LEGEND
        barChart.getLegend().setEnabled(true);

// ✅ STYLE LEGEND
        Legend barLegend = barChart.getLegend();
        barLegend.setTextColor(DARK_TEXT);
        barLegend.setTextSize(12f);
        barLegend.setForm(Legend.LegendForm.CIRCLE);

/*
=========================================
📈 LINE CHART SETUP
=========================================
*/
        LineDataSet lineDataSet = new LineDataSet(lineEntries, "Confidence");

        lineDataSet.setColor(GREEN_TINT);
        lineDataSet.setCircleColor(GREEN_TINT);
        lineDataSet.setLineWidth(2f);
        lineDataSet.setCircleRadius(4f);
        lineDataSet.setValueTextSize(11f);

// ✅ ROUND VALUES
        lineDataSet.setValueFormatter(new ValueFormatter() {
            @Override
            public String getPointLabel(Entry entry) {
                return String.format("%.0f", entry.getY());
            }
        });

        LineData lineData = new LineData(lineDataSet);
        lineChart.setData(lineData);

        lineChart.animateX(800);
        lineChart.invalidate();

        lineChart.getDescription().setEnabled(false);
        lineChart.getAxisRight().setEnabled(false);

// ✅ ENABLE LEGEND
        lineChart.getLegend().setEnabled(true);

// ✅ STYLE LEGEND
        Legend lineLegend = lineChart.getLegend();
        lineLegend.setTextColor(DARK_TEXT);
        lineLegend.setTextSize(12f);
        lineLegend.setForm(Legend.LegendForm.CIRCLE);

/*
=========================================
AXIS FORMATTER (COMMON)
=========================================
*/
        XAxis xAxisBar = barChart.getXAxis();
        xAxisBar.setValueFormatter(new IndexAxisValueFormatter(labels));
        xAxisBar.setGranularity(1f);
        xAxisBar.setPosition(XAxis.XAxisPosition.BOTTOM);

        XAxis xAxisLine = lineChart.getXAxis();
        xAxisLine.setValueFormatter(new IndexAxisValueFormatter(labels));
        xAxisLine.setGranularity(1f);
        xAxisLine.setPosition(XAxis.XAxisPosition.BOTTOM);

/*
=========================================
TOGGLE LOGIC
=========================================
*/
        toggleSwitch.setOnCheckedChangeListener((buttonView, isChecked) -> {

            if (isChecked) {
                // Bar Chart
                lineChart.setVisibility(View.GONE);
                barChart.setVisibility(View.VISIBLE);

                barChart.animateY(800);   // 🔥 animation
                barChart.invalidate();    // refresh

                toggleSwitch.setText("Bar Plot");

            } else {
                // Line Chart
                barChart.setVisibility(View.GONE);
                lineChart.setVisibility(View.VISIBLE);

                lineChart.animateX(800);  // 🔥 animation
                lineChart.invalidate();   // refresh

                toggleSwitch.setText("Line Plot");
            }
        });

/*
=========================================
ADD TO LAYOUT
=========================================
*/
        chartLayout.addView(barChart);
        chartLayout.addView(lineChart);
        chartCard.addView(chartLayout);
        layout.addView(chartCard);

    /*
    =========================================
    🌿 SCAN HISTORY (UPDATED CARDS)
    =========================================
    */
        if (total > 0) {

            TextView scansHeader = new TextView(this);
            scansHeader.setText("All Scans");
            scansHeader.setTextSize(16);
            scansHeader.setTypeface(null, Typeface.BOLD);
            scansHeader.setTextColor(DARK_TEXT);
            scansHeader.setPadding(0, 25, 0, 10);

            layout.addView(scansHeader);

            for (int i = 0; i < instance.scans.size(); i++) {

                ScanData scan = instance.scans.get(i);

                CardView scanCard = new CardView(this);

                LinearLayout.LayoutParams scanParams =
                        new LinearLayout.LayoutParams(
                                ViewGroup.LayoutParams.MATCH_PARENT,
                                ViewGroup.LayoutParams.WRAP_CONTENT
                        );

                scanParams.setMargins(0, 10, 0, 10);
                scanCard.setLayoutParams(scanParams);

                scanCard.setRadius(24); // 🔥 more rounded
                scanCard.setCardElevation(2);
                scanCard.setCardBackgroundColor(Color.parseColor("#ECFFF3")); // 🌿 same tint

                LinearLayout scanLayout = new LinearLayout(this);
                scanLayout.setOrientation(LinearLayout.VERTICAL);
                scanLayout.setPadding(30, 22, 30, 22);

                // SCAN INFO ROW
                int iconSize = (int) (17 * getResources().getDisplayMetrics().density);
                LinearLayout scanInfoRow = new LinearLayout(this);
                scanInfoRow.setOrientation(LinearLayout.HORIZONTAL);

                ImageView scanInfoIcon = new ImageView(this);
                scanInfoIcon.setImageResource(R.drawable.ic_scan);

                LinearLayout.LayoutParams scanIconParams =
                        new LinearLayout.LayoutParams(iconSize, iconSize);
                scanIconParams.setMargins(0, 0, 12, 0);
                scanInfoIcon.setLayoutParams(scanIconParams);

                TextView scanInfo = new TextView(this);
                scanInfo.setText("#" + (i + 1) + " • " + scan.dateTime);
                scanInfo.setTextSize(13);
                scanInfo.setTypeface(null, Typeface.BOLD);
                scanInfo.setTextColor(DARK_TEXT);

                scanInfoRow.addView(scanInfoIcon);
                scanInfoRow.addView(scanInfo);


// SCAN RESULT ROW
                LinearLayout scanResultRow = new LinearLayout(this);
                scanResultRow.setOrientation(LinearLayout.HORIZONTAL);

                ImageView scanResultIcon = new ImageView(this);
                scanResultIcon.setImageResource(R.drawable.ic_leaf_disease);

                LinearLayout.LayoutParams resultIconParams =
                        new LinearLayout.LayoutParams(iconSize, iconSize);
                resultIconParams.setMargins(0, 0, 12, 0);
                scanResultIcon.setLayoutParams(resultIconParams);

                TextView scanResult = new TextView(this);
                scanResult.setText(scan.disease + " (" + String.format("%.0f", scan.confidence) + "%)");
                scanResult.setTextSize(13);
                scanResult.setTextColor(GREEN_TINT);
                scanResult.setPadding(0, 6, 0, 0);

                scanResultRow.addView(scanResultIcon);
                scanResultRow.addView(scanResult);


// SCAN REMEDY ROW
                LinearLayout scanRemedyRow = new LinearLayout(this);
                scanRemedyRow.setOrientation(LinearLayout.HORIZONTAL);

                ImageView scanRemedyIcon = new ImageView(this);
                scanRemedyIcon.setImageResource(R.drawable.ic_pill);

                LinearLayout.LayoutParams remedyIconParams =
                        new LinearLayout.LayoutParams(iconSize, iconSize);
                remedyIconParams.setMargins(0, 0, 12, 0);
                scanRemedyIcon.setLayoutParams(remedyIconParams);

                TextView scanRemedy = new TextView(this);
                String remedy = (scan.remedy != null && !scan.remedy.isEmpty()) ? scan.remedy : "Pending";
                scanRemedy.setText("Remedy: " + remedy);
                scanRemedy.setTextSize(12);
                scanRemedy.setTextColor(LIGHT_TEXT);
                scanRemedy.setPadding(0, 4, 0, 0);

                scanRemedyRow.addView(scanRemedyIcon);
                scanRemedyRow.addView(scanRemedy);

                scanLayout.addView(scanInfoRow);
                scanLayout.addView(scanResultRow);
                scanLayout.addView(scanRemedyRow);

                scanCard.addView(scanLayout);
                layout.addView(scanCard);
            }
        }

    /*
    =========================================
    SCAN AGAIN BUTTON
    =========================================
    */
        CardView scanAgainCard = new CardView(this);

        LinearLayout.LayoutParams buttonParams =
                new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.WRAP_CONTENT
                );

        buttonParams.setMargins(0, 35, 0, 0);

        scanAgainCard.setLayoutParams(buttonParams);
        scanAgainCard.setRadius(24);
        scanAgainCard.setCardElevation(6);
        scanAgainCard.setCardBackgroundColor(GREEN_TINT);

        // 🌿 SCAN AGAIN BUTTON CONTENT (CENTERED ICON + TEXT)
        LinearLayout scanAgainLayout = new LinearLayout(this);
        scanAgainLayout.setOrientation(LinearLayout.HORIZONTAL);
        scanAgainLayout.setGravity(Gravity.CENTER);
        scanAgainLayout.setPadding(30, 26, 30, 26);

// 🔥 ICON
        ImageView iconView = new ImageView(this);
        iconView.setImageResource(R.drawable.ic_retake);

// make icon white
        iconView.setColorFilter(Color.WHITE);

// size control (important)
        LinearLayout.LayoutParams iconParams =
                new LinearLayout.LayoutParams(64, 64);
        iconParams.setMargins(0, 0, 16, 0); // space between icon & text
        iconView.setLayoutParams(iconParams);

// 🔥 TEXT
        TextView scanAgain = new TextView(this);
        scanAgain.setText("Scan Again");
        scanAgain.setTextSize(16);
        scanAgain.setTypeface(null, Typeface.BOLD);
        scanAgain.setTextColor(Color.WHITE);

// ADD BOTH
        scanAgainLayout.addView(iconView);
        scanAgainLayout.addView(scanAgain);

// ADD TO CARD
        scanAgainCard.addView(scanAgainLayout);

        scanAgainCard.setOnClickListener(v -> {
            Intent intent = new Intent(DashboardActivity.this, MainActivity.class);

            Plant currentPlant = getCurrentPlant();
            intent.putExtra("selected_crop_name", currentPlant != null ? currentPlant.name : "");

            intent.putExtra("scan_again_mode", true);
            intent.putExtra("instance_id", instance.id);

            startActivity(intent);
            finish();
        });

        layout.addView(scanAgainCard);

        detailsCard.addView(layout);
        detailsContainer.addView(detailsCard);
    }

    private Plant getCurrentPlant() {

        if (currentInstance == null || currentInstance.id == null) return null;

        SharedPreferences prefs = getSharedPreferences("crop_data", MODE_PRIVATE);
        Gson gson = new Gson();

        String json = prefs.getString("plants", "[]");
        Type type = new TypeToken<ArrayList<Plant>>() {}.getType();

        ArrayList<Plant> allPlants = gson.fromJson(json, type);

        if (allPlants == null) return null;

        for (Plant plant : allPlants) {

            if (plant.instances == null) continue;

            for (ScanInstance instance : plant.instances) {

                if (instance.id != null &&
                        instance.id.equals(currentInstance.id)) {
                    return plant;
                }
            }
        }

        return null;
    }

    private String getRecoveryStatus(ScanInstance instance) {

        if (instance == null || instance.scans == null || instance.scans.size() < 2) {
            return "Insufficient Data";
        }

        float first = instance.scans.get(instance.scans.size() - 2).confidence;
        float last = instance.scans.get(instance.scans.size() - 1).confidence;

        float diff = last - first;

        if (diff >= 15) {
            return "Rapid Recovery";
        }
        else if (diff >= 5) {
            return "Improving";
        }
        else if (diff > -5) {
            return "Stable";
        }
        else if (diff > -15) {
            return "Declining";
        }
        else {
            return "Critical Drop";
        }
    }
}