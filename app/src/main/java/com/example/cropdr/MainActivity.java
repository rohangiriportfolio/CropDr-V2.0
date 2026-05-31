package com.example.cropdr;


// --- ANDROID CORE & UI ---
import android.Manifest;
import android.animation.Animator;
import android.animation.AnimatorListenerAdapter;
import android.animation.AnimatorSet;
import android.animation.ObjectAnimator;
import android.app.Dialog;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.content.res.AssetManager;
import android.content.res.ColorStateList;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Color;
import android.graphics.Typeface;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Environment;
import android.provider.MediaStore;
import android.text.Spannable;
import android.text.SpannableString;
import android.text.style.StyleSpan;
import android.util.Log;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

// --- ANDROIDX LIBRARIES ---
import androidx.activity.result.ActivityResult;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AppCompatActivity;
import androidx.cardview.widget.CardView;
import androidx.core.content.ContextCompat;
import androidx.core.content.FileProvider;

import okhttp3.Call;
import okhttp3.Callback;
import okhttp3.MediaType;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.RequestBody;
import okhttp3.Response;
import org.json.JSONArray;
import org.json.JSONObject;

// --- LOTTIE (General Import) ---
import com.airbnb.lottie.LottieAnimationView;
import com.google.gson.Gson;
import com.google.gson.reflect.TypeToken;

// --- JAVA UTILS ---
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.lang.reflect.Type;
import java.text.SimpleDateFormat;
import java.util.AbstractMap;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;



public class MainActivity extends AppCompatActivity {

    private static final String[] CAMERA_PERMISSIONS = {Manifest.permission.CAMERA};
    private static final String[] GALLERY_PERMISSIONS = {Manifest.permission.READ_EXTERNAL_STORAGE};
    private static final int PREVIEW_SIZE = 280;

    private DiseaseDetector diseaseDetector;
    private String[] classLabels;

    // CROP SELECTION
    private int selectedCropIndex = 0;
    private String[] cropIds = {"btnRice", "btnPotato", "btnTomato", "btnOnion", "btnChili", "btnCauliflower",
            "btnCabbage", "btnSugarcane", "btnPumpkin"};
    private String[] cropNames = {"paddy", "potato", "tomato", "onion", "chili", "cauliflower",
            "cabbage", "sugarcane", "pumpkin"};

    String cropName;

    private LinearLayout btnRemedy;
    private TextView tvRemedy;
    private String detectedDisease = "";

    private ImageView imageView;
    private TextView tvResult;
    private LinearLayout btnCapture, btnGallery, btnConfirm, btnRetake;
    private LinearLayout confirmLayout;
    private LinearLayout background;
    private LinearLayout imageContainer;
    private Bitmap capturedBitmap;
    private Bitmap originalBitmap;
    private Bitmap fullscreenBitmap;
    private String currentPhotoPath;
    private Uri galleryImageUri;

    private ImageView btnHome, btnGuide, btnSupport, btnDashboard;
    private static final int GREEN_TINT = Color.parseColor("#12A54A");
    private static final int LIGHT_GREEN = Color.parseColor("#E8F7EE");
    private static final int GRAY_TINT = Color.parseColor("#7C807D");

    private Dialog guideDialog;
    private Dialog infoDialog;
    private Dialog supportDialog;

    // ---------- GUIDE STEPS DATA ----------
    private int currentStep = 0;

    private boolean scanAgainMode = false;
    private boolean isNewScanSession = true;
    private String instanceId = null;

    // ✅ FIX: One-shot guard — prevents saveScanData from saving more than
    // once per diagnosis. The chained animator in showStarScan can fire
    // onAnimationEnd twice on some devices, which triggered two scan saves.
    // This flag is set to false at the start of each new diagnosis and reset
    // whenever a new image is loaded, so it never blocks a legitimate second scan.
    private boolean scanDataSaved = false;

    private static class GuideStep {
        String title;
        String description;
        GuideStep(String t, String d) {
            title = t;
            description = d;
        }
    }

    private final GuideStep[] GUIDE_STEPS = new GuideStep[]{
            new GuideStep(
                    "Welcome to CropDr.",
                    "This quick guide will show you how to capture a sample, run diagnosis, and review the AI action plan."
            ),
            new GuideStep(
                    "1. Select Crop & Capture",
                    "Choose your crop first, then use 'Camera' or 'Gallery' to take a photo of affected leaves."
            ),
            new GuideStep(
                    "2. Initiate Diagnosis",
                    "Tap 'Diagnosis'. Our BioScan AI model will analyze the image against known plant pathologies."
            ),
            new GuideStep(
                    "3. Review Action Plan",
                    "Receive a detailed diagnosis, severity assessment, and treatment plan from the AI."
            ),
            new GuideStep(
                    "Guide Complete!",
                    "You're ready to start protecting your farm!"
            )
    };

    // ---------- ACTIVITY RESULT LAUNCHERS ----------
    private final ActivityResultLauncher<Intent> cameraLauncher =
            registerForActivityResult(new ActivityResultContracts.StartActivityForResult(),
                    this::handleImageResult);

    private final ActivityResultLauncher<Intent> galleryLauncher =
            registerForActivityResult(new ActivityResultContracts.StartActivityForResult(),
                    this::handleImageResult);

    private final ActivityResultLauncher<String[]> cameraPermissionLauncher =
            registerForActivityResult(new ActivityResultContracts.RequestMultiplePermissions(),
                    this::onCameraPermissionsResult);

    private final ActivityResultLauncher<String[]> galleryPermissionLauncher =
            registerForActivityResult(new ActivityResultContracts.RequestMultiplePermissions(),
                    this::onGalleryPermissionsResult);

    // ---------- LIFECYCLE ----------
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        initViews();
        initBottomNav();
        setupCropButtons();
        setupClickListeners();
        disableCaptureButtons();

        scanAgainMode = getIntent().getBooleanExtra("scan_again_mode", false);
        instanceId = getIntent().getStringExtra("instance_id");

        String selectedCropName = getIntent().getStringExtra("selected_crop_name");

        if (selectedCropName != null && !selectedCropName.trim().isEmpty()) {
            autoSelectCrop(selectedCropName);
        }

        tvResult.setText("Tap any crop to start analysis");
    }

    private void autoSelectCrop(String cropName) {
        if (cropName == null || cropName.trim().isEmpty()) return;

        for (int i = 0; i < cropNames.length; i++) {
            if (cropNames[i].equalsIgnoreCase(cropName.trim())) {

                selectedCropIndex = i;

                updateCropButtonSelection(i);
                loadCropSpecificModel();
                enableCaptureButtons();

                TextView selectCropText = findViewById(R.id.select_crop);
                if (selectCropText != null) {
                    String displayText =
                            cropNames[i].substring(0, 1).toUpperCase()
                                    + cropNames[i].substring(1)
                                    + " selected!";

                    SpannableString spannable = new SpannableString(displayText);
                    spannable.setSpan(new StyleSpan(Typeface.BOLD),
                            0, cropNames[i].length(),
                            Spannable.SPAN_EXCLUSIVE_EXCLUSIVE);

                    selectCropText.setText(spannable);
                }

                tvResult.setText("🔄 Scan Again: " + cropNames[i] + " ready!");
                Toast.makeText(this, cropNames[i] + " auto-selected!", Toast.LENGTH_SHORT).show();
                return;
            }
        }

        Toast.makeText(this, "Crop '" + cropName + "' not found", Toast.LENGTH_SHORT).show();
    }

    private void disableCaptureButtons() {
        if (btnCapture != null) btnCapture.setAlpha(0.5f);
        if (btnGallery != null) btnGallery.setAlpha(0.5f);
    }

    private void enableCaptureButtons() {
        if (btnCapture != null) btnCapture.setAlpha(1f);
        if (btnGallery != null) btnGallery.setAlpha(1f);
    }

    // ---------- INIT UI ----------
    private void initViews() {
        imageView = findViewById(R.id.imageView);
        imageContainer = findViewById(R.id.imageContainer);
        background = findViewById(R.id.background);
        tvResult = findViewById(R.id.tvResult);
        btnCapture = findViewById(R.id.btnCapture);
        btnGallery = findViewById(R.id.btnGallery);
        btnConfirm = findViewById(R.id.btnConfirm);
        btnRetake = findViewById(R.id.btnRetake);
        confirmLayout = findViewById(R.id.confirmLayout);
        imageContainer.setVisibility(View.GONE);
        btnRemedy = findViewById(R.id.btnRemedy);
        tvRemedy = findViewById(R.id.tvRemedy);
    }

    private void setupCropButtons() {
        for (String id : cropIds) {
            int resId = getResources().getIdentifier(id, "id", getPackageName());
            ImageView cropBtn = findViewById(resId);
            if (cropBtn != null) {
                cropBtn.setClipToOutline(true);
                final int index = getCropIndex(id);
                cropBtn.setOnClickListener(v -> selectCrop(index));
            }
        }
    }

    private int getCropIndex(String cropId) {
        for (int i = 0; i < cropIds.length; i++) {
            if (cropIds[i].equals(cropId)) return i;
        }
        return 0;
    }

    private void selectCrop(int index) {
        selectedCropIndex = index;
        updateCropButtonSelection(index);
        loadCropSpecificModel();
        enableCaptureButtons();
    }

    private void updateCropButtonSelection(int activeIndex) {
        for (int i = 0; i < cropIds.length; i++) {
            int resId = getResources().getIdentifier(cropIds[i], "id", getPackageName());
            ImageView cropBtn = findViewById(resId);
            if (cropBtn != null) {
                if (i == activeIndex) {
                    cropBtn.setBackgroundTintList(ColorStateList.valueOf(GREEN_TINT));
                    cropBtn.setImageTintList(null);
                    cropBtn.animate().scaleX(1.07f).scaleY(1.07f).alpha(0.5f).setDuration(300).start();
                    tvResult.setText(cropNames[i] + " selected ✓\nTap Camera or Gallery to analyze " + cropNames[i].toLowerCase() + " leaf disease");
                } else {
                    cropBtn.setBackgroundTintList(ColorStateList.valueOf(LIGHT_GREEN));
                    cropBtn.setImageTintList(null);
                    cropBtn.animate().scaleX(1f).scaleY(1f).alpha(1f).setDuration(250).start();
                }
            }
        }

        TextView selectCropText = findViewById(R.id.select_crop);
        if (selectCropText != null) {
            cropName = cropNames[activeIndex];
            String displayText = cropName.substring(0, 1).toUpperCase() +
                    (cropName.length() > 1 ? cropName.substring(1) : "") + " selected!";
            SpannableString spannable = new SpannableString(displayText);
            spannable.setSpan(new StyleSpan(Typeface.BOLD), 0, 1, Spannable.SPAN_EXCLUSIVE_EXCLUSIVE);
            selectCropText.setText(spannable);
        }

        tvResult.setText("Tap Camera or Gallery to analyze " + cropNames[activeIndex].toLowerCase() + " leaf disease");
    }

    // ---------- CROP-SPECIFIC MODEL LOADING ----------
    private void loadCropSpecificModel() {
        if (diseaseDetector != null) diseaseDetector.close();

        String modelFile = cropNames[selectedCropIndex].toLowerCase() + ".tflite";
        String labelsFile = cropNames[selectedCropIndex].toLowerCase() + ".txt";

        try {
            diseaseDetector = new DiseaseDetector(this, modelFile);
            loadClassLabels(labelsFile);
        } catch (Exception e) {
            Toast.makeText(this, "Model not found for " + cropNames[selectedCropIndex] + ". Using default.", Toast.LENGTH_SHORT).show();
        }
    }

    private void loadClassLabels(String labelsFile) {
        try {
            AssetManager assetManager = getAssets();
            java.io.BufferedReader reader = new java.io.BufferedReader(
                    new java.io.InputStreamReader(assetManager.open(labelsFile)));
            List<String> labels = new ArrayList<>();
            String line;
            while ((line = reader.readLine()) != null) labels.add(line.trim());
            reader.close();
            classLabels = labels.toArray(new String[0]);
        } catch (IOException e) {
            Toast.makeText(this, labelsFile + " not found!", Toast.LENGTH_SHORT).show();
            classLabels = new String[0];
        }
    }

    private void initBottomNav() {
        btnHome = findViewById(R.id.btnHome);
        btnGuide = findViewById(R.id.btnGuide);
        btnSupport = findViewById(R.id.btnSupport);
        btnDashboard = findViewById(R.id.btnDashboard);

        if (btnHome != null) {
            btnHome.setBackgroundTintList(ColorStateList.valueOf(GREEN_TINT));
            btnHome.setOnClickListener(v -> {
                setBottomNavActive(btnHome);
                resetScreen();
            });
        }

        if (btnGuide != null) {
            btnGuide.setOnClickListener(v -> {
                setBottomNavActive(btnGuide);
                showGuideDialog();
            });
        }

        if (btnSupport != null) {
            btnSupport.setOnClickListener(v -> {
                setBottomNavActive(btnSupport);
                showSupportDialog();
            });
        }

        if (btnDashboard != null) {
            btnDashboard.setOnClickListener(v -> {
                Intent intent = new Intent(MainActivity.this, DashboardActivity.class);
                startActivity(intent);
            });
        }
    }

    private void setupClickListeners() {

        Button btnNewScan = findViewById(R.id.btnNewScan);
        if (btnNewScan != null) {
            btnNewScan.setOnClickListener(v -> resetForNewScan());
        }

        if (btnRemedy != null) {
            btnRemedy.setOnClickListener(v -> {
                btnRemedy.setEnabled(false);
                btnRemedy.setAlpha(0.5f);
                generateRemedy();
            });
        }

        View btnInfo = findViewById(R.id.btnInfo);
        if (btnInfo != null) {
            btnInfo.setOnClickListener(v -> showInfoDialog());
        }

        if (btnCapture != null) {
            btnCapture.setOnClickListener(v -> {
                if (selectedCropIndex == 0 && diseaseDetector == null) {
                    Toast.makeText(this, "Select a crop first!", Toast.LENGTH_SHORT).show();
                    return;
                }
                checkCameraPermission();
            });
        }

        if (btnGallery != null) {
            btnGallery.setOnClickListener(v -> {
                if (selectedCropIndex == 0 && diseaseDetector == null) {
                    Toast.makeText(this, "Select a crop first!", Toast.LENGTH_SHORT).show();
                    return;
                }
                checkGalleryPermission();
            });
        }

        if (btnConfirm != null) btnConfirm.setOnClickListener(v -> diagnoseImage());
        if (btnRetake != null) btnRetake.setOnClickListener(v -> resetScreen());
    }

    private void resetForNewScan() {

        // Reset scan session state
        instanceId = null;
        detectedDisease = "";
        scanAgainMode = false;
        isNewScanSession = true;
        scanDataSaved = false; // ✅ reset the one-shot guard

        tvRemedy.setText("");
        tvRemedy.setVisibility(View.GONE);

        btnRemedy.setEnabled(false);
        btnRemedy.setAlpha(0.5f);

        tvResult.setText("Tap Camera or Gallery to start new scan");

        confirmLayout.setVisibility(View.GONE);
        imageContainer.setVisibility(View.GONE);
        background.setVisibility(View.VISIBLE);

        if (capturedBitmap != null) { capturedBitmap.recycle(); capturedBitmap = null; }
        if (originalBitmap != null) { originalBitmap.recycle(); originalBitmap = null; }

        galleryImageUri = null;
        currentPhotoPath = null;

        btnCapture.setVisibility(View.VISIBLE);
        btnGallery.setVisibility(View.VISIBLE);
        btnCapture.setAlpha(1f);
        btnGallery.setAlpha(1f);

        imageView.setOnClickListener(null);
        btnConfirm.setEnabled(true);

        Toast.makeText(this, "Ready for new scan", Toast.LENGTH_SHORT).show();
    }

    private void generateRemedy() {
        if (detectedDisease.isEmpty()) {
            Toast.makeText(this, "No disease detected", Toast.LENGTH_SHORT).show();
            return;
        }

        tvRemedy.setVisibility(View.VISIBLE);
        tvRemedy.setText("AI is generating remedy...");

        String prompt = "Crop: " + cropNames[selectedCropIndex] +
                ". Disease: " + detectedDisease +
                ". Provide 3 short remedy points under Immediate, Organic, and Chemical treatment in maximum 5 lines.";

        OkHttpClient client = new OkHttpClient();

        try {
            JSONObject jsonBody = new JSONObject();
            jsonBody.put("model", "llama-3.3-70b-versatile");

            JSONArray messages = new JSONArray();
            JSONObject userMessage = new JSONObject();
            userMessage.put("role", "user");
            userMessage.put("content", prompt);
            messages.put(userMessage);

            jsonBody.put("messages", messages);
            jsonBody.put("temperature", 0.5);
            jsonBody.put("max_tokens", 150);

            RequestBody body = RequestBody.create(
                    jsonBody.toString(),
                    MediaType.parse("application/json")
            );

            Request request = new Request.Builder()
                    .url("https://api.groq.com/openai/v1/chat/completions")
                    .addHeader("Authorization", "Bearer " + BuildConfig.GROQ_API_KEY)
                    .addHeader("Content-Type", "application/json")
                    .post(body)
                    .build();

            client.newCall(request).enqueue(new Callback() {
                @Override
                public void onFailure(Call call, IOException e) {
                    runOnUiThread(() -> {
                        String fallback = "Immediate: Remove infected leaves.\n" +
                                "Organic: Spray neem oil.\n" +
                                "Chemical: Use suitable fungicide.";
                        tvRemedy.setText(fallback);
                        saveRemedyToCurrentScan(fallback);
                    });
                }

                @Override
                public void onResponse(Call call, Response response) throws IOException {
                    Log.d("GROQ_LIMIT", "Remaining Requests: " + response.header("x-ratelimit-remaining-requests"));
                    Log.d("GROQ_LIMIT", "Remaining Tokens: " + response.header("x-ratelimit-remaining-tokens"));
                    Log.d("GROQ_LIMIT", "Reset Requests: " + response.header("x-ratelimit-reset-requests"));

                    if (response.code() == 429) {
                        runOnUiThread(() -> tvRemedy.setText("Daily free limit reached. Try again later."));
                        return;
                    }

                    String responseBody = response.body().string();

                    try {
                        JSONObject jsonResponse = new JSONObject(responseBody);
                        JSONArray choices = jsonResponse.getJSONArray("choices");
                        String remedy = choices.getJSONObject(0).getJSONObject("message").getString("content");

                        runOnUiThread(() -> {
                            tvRemedy.setText(remedy);
                            saveRemedyToCurrentScan(remedy);
                        });

                    } catch (Exception e) {
                        runOnUiThread(() -> tvRemedy.setText(
                                "Immediate: Remove infected leaves.\n" +
                                        "Organic: Spray neem oil.\n" +
                                        "Chemical: Use suitable fungicide."
                        ));
                    }
                }
            });

        } catch (Exception e) {
            tvRemedy.setText("Failed to generate remedy.");
        }
    }

    private void saveRemedyToCurrentScan(String remedy) {
        if (detectedDisease == null || detectedDisease.isEmpty()) return;

        SharedPreferences prefs = getSharedPreferences("crop_data", MODE_PRIVATE);
        Gson gson = new Gson();

        String json = prefs.getString("plants", "[]");
        Type type = new TypeToken<ArrayList<Plant>>() {}.getType();
        ArrayList<Plant> plants = gson.fromJson(json, type);

        if (plants == null || plants.isEmpty()) return;

        String selectedCrop = cropNames[selectedCropIndex];

        for (Plant p : plants) {
            if (!p.name.equals(selectedCrop)) continue;
            if (p.instances == null) p.instances = new ArrayList<>();

            ScanInstance targetInstance = null;

            if (instanceId != null) {
                for (ScanInstance inst : p.instances) {
                    if (instanceId.equals(inst.id)) {
                        targetInstance = inst;
                        break;
                    }
                }
            }

            if (targetInstance == null) return;

            if (targetInstance.scans == null) targetInstance.scans = new ArrayList<>();

            if (targetInstance.scans.isEmpty()) {
                ScanData temp = new ScanData(
                        detectedDisease, 0f, System.currentTimeMillis(), "", "",
                        new java.text.SimpleDateFormat("dd MMM yyyy, hh:mm a", java.util.Locale.getDefault())
                                .format(new java.util.Date())
                );
                targetInstance.scans.add(temp);
            }

            ScanData lastScan = targetInstance.scans.get(targetInstance.scans.size() - 1);
            lastScan.remedy = remedy;

            prefs.edit().putString("plants", gson.toJson(plants)).apply();
            return;
        }
    }

    // ---------- BOTTOM NAV ----------
    private void setBottomNavActive(ImageView activeButton) {
        if (btnHome != null) {
            btnHome.setBackgroundTintList(ColorStateList.valueOf(GRAY_TINT));
            btnHome.setImageTintList(ColorStateList.valueOf(GRAY_TINT));
        }
        if (btnGuide != null) {
            btnGuide.setBackgroundTintList(ColorStateList.valueOf(GRAY_TINT));
            btnGuide.setImageTintList(ColorStateList.valueOf(GRAY_TINT));
        }
        if (btnSupport != null) {
            btnSupport.setBackgroundTintList(ColorStateList.valueOf(GRAY_TINT));
            btnSupport.setImageTintList(ColorStateList.valueOf(GRAY_TINT));
        }
        if (activeButton != null) {
            activeButton.setBackgroundTintList(ColorStateList.valueOf(GREEN_TINT));
            activeButton.setImageTintList(ColorStateList.valueOf(GREEN_TINT));
        }
    }

    // ---------- PERMISSIONS ----------
    private void checkCameraPermission() {
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA)
                == PackageManager.PERMISSION_GRANTED) {
            launchCamera();
        } else {
            cameraPermissionLauncher.launch(CAMERA_PERMISSIONS);
        }
    }

    private void checkGalleryPermission() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q &&
                ContextCompat.checkSelfPermission(this, Manifest.permission.READ_EXTERNAL_STORAGE)
                        != PackageManager.PERMISSION_GRANTED) {
            galleryPermissionLauncher.launch(GALLERY_PERMISSIONS);
        } else {
            openGallery();
        }
    }

    // ---------- IMAGE PICK / CAPTURE ----------
    private void openGallery() {
        Intent galleryIntent = new Intent(Intent.ACTION_PICK);
        galleryIntent.setDataAndType(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, "image/*");
        galleryLauncher.launch(galleryIntent);
    }

    private void launchCamera() {
        Intent takePictureIntent = new Intent(MediaStore.ACTION_IMAGE_CAPTURE);
        if (takePictureIntent.resolveActivity(getPackageManager()) != null) {
            try {
                File photoFile = createImageFile();
                if (photoFile != null) {
                    Uri photoURI = FileProvider.getUriForFile(this, getPackageName() + ".fileprovider", photoFile);
                    takePictureIntent.putExtra(MediaStore.EXTRA_OUTPUT, photoURI);
                    cameraLauncher.launch(takePictureIntent);
                } else {
                    Toast.makeText(this, "Failed to create photo file", Toast.LENGTH_SHORT).show();
                }
            } catch (Exception ex) {
                Toast.makeText(this, "Camera launch error: " + ex.getMessage(), Toast.LENGTH_SHORT).show();
            }
        } else {
            Toast.makeText(this, "No camera app available", Toast.LENGTH_SHORT).show();
        }
    }

    private File createImageFile() {
        try {
            String timeStamp = new SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(new Date());
            String imageFileName = "CROPDR_" + cropNames[selectedCropIndex] + "_" + timeStamp + "_";
            File storageDir = getExternalFilesDir(Environment.DIRECTORY_PICTURES);

            if (storageDir == null) {
                Toast.makeText(this, "Storage directory unavailable", Toast.LENGTH_SHORT).show();
                return null;
            }

            File image = File.createTempFile(imageFileName, ".jpg", storageDir);
            currentPhotoPath = image.getAbsolutePath();
            return image;
        } catch (IOException ex) {
            Toast.makeText(this, "File creation failed: " + ex.getMessage(), Toast.LENGTH_SHORT).show();
            return null;
        }
    }

    private void handleImageResult(ActivityResult result) {
        if (result.getResultCode() == RESULT_OK) {
            try {
                Bitmap bitmap = null;
                if (currentPhotoPath != null && !currentPhotoPath.isEmpty()) {
                    bitmap = BitmapFactory.decodeFile(currentPhotoPath);
                    galleryImageUri = null;
                    currentPhotoPath = null;
                } else if (result.getData() != null) {
                    galleryImageUri = result.getData().getData();
                    InputStream imageStream = getContentResolver().openInputStream(galleryImageUri);
                    bitmap = BitmapFactory.decodeStream(imageStream);
                    if (imageStream != null) imageStream.close();
                }

                if (bitmap != null) {
                    originalBitmap = bitmap;
                    capturedBitmap = createSquarePreviewBitmap(originalBitmap);
                    if (capturedBitmap != null) {
                        background.setVisibility(View.GONE);
                        imageContainer.setVisibility(View.VISIBLE);
                        imageView.setImageBitmap(capturedBitmap);
                        imageView.setOnClickListener(v -> showOriginalImage());
                        showConfirmLayout();

                        // ✅ Reset guard when a fresh image is loaded
                        scanDataSaved = false;

                        String source = galleryImageUri == null ? "Camera" : "Gallery";
                        Toast.makeText(this, cropNames[selectedCropIndex] + " image from " + source + " loaded ✓", Toast.LENGTH_SHORT).show();
                    } else {
                        Toast.makeText(this, "Failed to create preview", Toast.LENGTH_SHORT).show();
                    }
                } else {
                    Toast.makeText(this, "Failed to load image", Toast.LENGTH_SHORT).show();
                }
            } catch (Exception e) {
                Toast.makeText(this, "Load error: " + e.getMessage(), Toast.LENGTH_SHORT).show();
            }
        }
    }

    // ---------- AI DIAGNOSIS ----------
    private void diagnoseImage() {
        if (capturedBitmap == null || diseaseDetector == null) {
            Toast.makeText(this, "Please select " + cropNames[selectedCropIndex] + " crop and capture image first", Toast.LENGTH_SHORT).show();
            return;
        }

        final CardView cardView = findViewById(R.id.cardImageContainer);
        final ImageView imageView = findViewById(R.id.imageView);

        btnConfirm.setEnabled(false);
        // ✅ Reset guard at the start of every new diagnosis run
        scanDataSaved = false;
        tvResult.setText("🔍 Analyzing " + cropNames[selectedCropIndex] + " leaf...");

        cardView.animate()
                .scaleX(1.08f).scaleY(1.08f)
                .alpha(0.85f)
                .setDuration(600)
                .start();

        showStarScan(imageView, cardView);
    }

    private void showStarScan(ImageView imageView, CardView cardView) {
        ViewGroup parent = (ViewGroup) imageView.getParent();

        View scanOverlay = new View(this);
        scanOverlay.setLayoutParams(new ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        scanOverlay.setBackgroundColor(Color.TRANSPARENT);
        parent.addView(scanOverlay);

        ObjectAnimator cyanWave = ObjectAnimator.ofArgb(scanOverlay, "backgroundColor",
                Color.argb(0, 0, 255, 200), Color.argb(90, 0, 150, 255), Color.argb(30, 0, 120, 220));
        cyanWave.setDuration(900);

        ObjectAnimator blueWave = ObjectAnimator.ofArgb(scanOverlay, "backgroundColor",
                Color.argb(0, 50, 100, 200), Color.argb(110, 30, 80, 255), Color.argb(20, 20, 70, 230));
        blueWave.setDuration(900);
        blueWave.setStartDelay(500);

        ObjectAnimator purpleWave = ObjectAnimator.ofArgb(scanOverlay, "backgroundColor",
                Color.argb(0, 100, 50, 200), Color.argb(100, 120, 60, 255), Color.argb(0, 90, 40, 220));
        purpleWave.setDuration(900);
        purpleWave.setStartDelay(1000);

        AnimatorSet colorWaves = new AnimatorSet();
        colorWaves.playTogether(cyanWave, blueWave, purpleWave);

        ObjectAnimator scanWave = ObjectAnimator.ofFloat(imageView, "alpha",
                1f, 0.65f, 0.35f, 0.7f, 0.45f, 1f);
        scanWave.setDuration(2500);

        AnimatorSet fullScan = new AnimatorSet();
        fullScan.playTogether(colorWaves, scanWave);
        fullScan.setDuration(3000);

        fullScan.addListener(new AnimatorListenerAdapter() {
            @Override
            public void onAnimationEnd(Animator animation) {
                parent.removeView(scanOverlay);
                cardView.animate()
                        .scaleX(1f).scaleY(1f).alpha(1f)
                        .setDuration(400)
                        .setListener(new AnimatorListenerAdapter() {
                            @Override
                            public void onAnimationEnd(Animator animation) {
                                tvResult.setText("✅ " + cropNames[selectedCropIndex] + " analysis complete!");
                                runAIProcessing();
                            }
                        }).start();
            }
        });

        fullScan.start();
    }

    private void runAIProcessing() {
        new Thread(() -> {
            try {
                Map<String, Float> results = diseaseDetector.detect(capturedBitmap);
                runOnUiThread(() -> {
                    displayTopPrediction(results);
                    btnConfirm.setEnabled(true);
                });
            } catch (final Exception e) {
                runOnUiThread(() -> {
                    Toast.makeText(MainActivity.this, "AI Error: " + e.getMessage(), Toast.LENGTH_LONG).show();
                    tvResult.setText("Analysis failed for " + cropNames[selectedCropIndex]);
                    btnConfirm.setEnabled(true);
                });
            }
        }).start();
    }

    private void displayTopPrediction(Map<String, Float> rawResults) {
        List<Map.Entry<Integer, Float>> indexedResults = new ArrayList<>();
        for (Map.Entry<String, Float> entry : rawResults.entrySet()) {
            int classIndex = Integer.parseInt(entry.getKey().replace("Class_", ""));
            indexedResults.add(new AbstractMap.SimpleEntry<>(classIndex, entry.getValue()));
        }
        indexedResults.sort((a, b) -> Float.compare(b.getValue(), a.getValue()));

        if (indexedResults.isEmpty()) {
            tvResult.setText(cropNames[selectedCropIndex] + ": No diseases detected");
            tvResult.setTextColor(Color.parseColor("#4CAF50"));
            return;
        }

        Map.Entry<Integer, Float> topPrediction = indexedResults.get(0);
        String diseaseName = classLabels.length > topPrediction.getKey()
                ? classLabels[topPrediction.getKey()] : "Unknown Disease";
        detectedDisease = diseaseName;

        float accuracy = topPrediction.getValue() * 100f;

        String output = String.format(Locale.US, "%s Leaf\nAccuracy: %.1f%%", diseaseName, accuracy);

        // ✅ One-shot guard: only save scan data once per diagnosis.
        // Without this, the chained animator callbacks (fullScan -> cardView.animate)
        // can both fire onAnimationEnd on certain devices, causing runAIProcessing
        // to be called twice and writing two scan entries.
        if (!scanDataSaved) {
            scanDataSaved = true;
            saveScanData(cropName, detectedDisease, accuracy);
        }

        tvResult.setText(output);
        tvResult.setTextColor(Color.parseColor("#4CAF50"));
        btnRemedy.setEnabled(true);
        btnRemedy.setAlpha(1f);
        btnRemedy.setVisibility(View.VISIBLE);
        tvRemedy.setVisibility(View.GONE);
    }

    private void saveScanData(String selectedCrop, String detectedDisease, float confidenceValue) {
        SharedPreferences prefs = getSharedPreferences("crop_data", MODE_PRIVATE);
        Gson gson = new Gson();

        String json = prefs.getString("plants", "[]");
        Type type = new TypeToken<ArrayList<Plant>>(){}.getType();
        ArrayList<Plant> plants = gson.fromJson(json, type);

        if (plants == null) plants = new ArrayList<>();

        // Find plant
        Plant selectedPlant = null;
        for (Plant p : plants) {
            if (p.name.equals(selectedCrop)) {
                selectedPlant = p;
                break;
            }
        }

        // Create plant if not exists
        if (selectedPlant == null) {
            selectedPlant = new Plant(UUID.randomUUID().toString(), selectedCrop);
            plants.add(selectedPlant);
        }

        // Ensure instances list exists
        if (selectedPlant.instances == null) selectedPlant.instances = new ArrayList<>();

        ScanInstance activeInstance = null;

        // Always try to find existing instance by instanceId first
        if (instanceId != null) {
            for (ScanInstance inst : selectedPlant.instances) {
                if (instanceId.equals(inst.id)) {
                    activeInstance = inst;
                    break;
                }
            }
        }

        // Only create a new instance if none was found
        if (activeInstance == null) {
            activeInstance = new ScanInstance(
                    UUID.randomUUID().toString(),
                    selectedCrop,
                    System.currentTimeMillis()
            );
            instanceId = activeInstance.id; // lock instanceId for this session
            selectedPlant.instances.add(activeInstance);
        }

        // Ensure scans list exists
        if (activeInstance.scans == null) activeInstance.scans = new ArrayList<>();

        // Add scan data
        activeInstance.scans.add(
                new ScanData(
                        detectedDisease,
                        confidenceValue,
                        System.currentTimeMillis(),
                        "",  // imagePath
                        "",  // remedy - generated later
                        new java.text.SimpleDateFormat(
                                "dd MMM yyyy, hh:mm a",
                                java.util.Locale.getDefault()
                        ).format(new java.util.Date())
                )
        );

        prefs.edit().putString("plants", gson.toJson(plants)).apply();
    }

    // ---------- PERMISSION CALLBACKS ----------
    private void onCameraPermissionsResult(Map<String, Boolean> permissions) {
        if (Boolean.TRUE.equals(permissions.get(Manifest.permission.CAMERA))) {
            launchCamera();
        } else {
            Toast.makeText(this, "Camera permission denied", Toast.LENGTH_LONG).show();
        }
    }

    private void onGalleryPermissionsResult(Map<String, Boolean> permissions) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q &&
                Boolean.TRUE.equals(permissions.get(Manifest.permission.READ_EXTERNAL_STORAGE))) {
            openGallery();
        } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            openGallery();
        } else {
            Toast.makeText(this, "Storage permission denied", Toast.LENGTH_LONG).show();
        }
    }

    // ---------- DIALOGS ----------
    private void showSupportDialog() {
        if (supportDialog != null && supportDialog.isShowing()) return;

        supportDialog = new Dialog(this);
        supportDialog.setContentView(R.layout.dialog_support);
        if (supportDialog.getWindow() != null) {
            supportDialog.getWindow().setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            supportDialog.getWindow().setBackgroundDrawableResource(android.R.color.transparent);
        }
        supportDialog.setCancelable(true);

        LinearLayout btnWhatsApp = supportDialog.findViewById(R.id.btnWhatsApp);
        if (btnWhatsApp != null) btnWhatsApp.setOnClickListener(v -> openWhatsAppGroup());

        LinearLayout btnEmail = supportDialog.findViewById(R.id.btnEmail);
        if (btnEmail != null) btnEmail.setOnClickListener(v -> openEmail());

        supportDialog.setOnDismissListener(dialog -> setBottomNavActive(btnHome));
        supportDialog.show();
    }

    private void openWhatsAppGroup() {
        try {
            Intent intent = new Intent(Intent.ACTION_VIEW);
            intent.setData(Uri.parse("https://chat.whatsapp.com/CkF4ct2aalaECNuidPqO4y"));
            startActivity(intent);
        } catch (Exception e) {
            Toast.makeText(this, "WhatsApp not installed", Toast.LENGTH_SHORT).show();
        }
    }

    private void openEmail() {
        try {
            Intent emailIntent = new Intent(Intent.ACTION_SENDTO);
            emailIntent.setData(Uri.parse("mailto:support.cropdr@gmail.com"));
            emailIntent.putExtra(Intent.EXTRA_SUBJECT, "CropDr - " + cropNames[selectedCropIndex] + " Issue");
            emailIntent.putExtra(Intent.EXTRA_TEXT, "Crop: " + cropNames[selectedCropIndex] + "\nIssue: [describe]");
            startActivity(Intent.createChooser(emailIntent, "Send Email"));
        } catch (Exception e) {
            Toast.makeText(this, "No email app found", Toast.LENGTH_SHORT).show();
        }
    }

    private void showInfoDialog() {
        if (infoDialog != null && infoDialog.isShowing()) return;
        infoDialog = new Dialog(this);
        infoDialog.setContentView(R.layout.dialog_info);
        if (infoDialog.getWindow() != null) {
            infoDialog.getWindow().setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            infoDialog.getWindow().setBackgroundDrawable(new android.graphics.drawable.ColorDrawable(android.graphics.Color.TRANSPARENT));
        }
        infoDialog.setCancelable(true);
        infoDialog.show();
    }

    private void showGuideDialog() {
        if (guideDialog != null && guideDialog.isShowing()) return;

        guideDialog = new Dialog(this);
        guideDialog.setContentView(R.layout.dialog_guide);
        if (guideDialog.getWindow() != null) {
            guideDialog.getWindow().setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            guideDialog.getWindow().setBackgroundDrawable(new android.graphics.drawable.ColorDrawable(android.graphics.Color.TRANSPARENT));
        }
        guideDialog.setCancelable(false);
        guideDialog.setCanceledOnTouchOutside(false);

        currentStep = 0;
        setupGuideButtons();
        updateGuideUI();

        guideDialog.setOnDismissListener(dialog -> setBottomNavActive(btnHome));
        guideDialog.show();
    }

    private void setupGuideButtons() {
        if (guideDialog == null) return;

        TextView btnSkip = guideDialog.findViewById(R.id.btnSkip);
        Button btnBack = guideDialog.findViewById(R.id.btnBack);
        Button btnNext = guideDialog.findViewById(R.id.btnNext);

        if (btnSkip != null) btnSkip.setOnClickListener(v -> guideDialog.dismiss());

        if (btnBack != null) {
            btnBack.setOnClickListener(v -> {
                if (currentStep > 0) { currentStep--; updateGuideUI(); }
            });
        }

        if (btnNext != null) {
            btnNext.setOnClickListener(v -> {
                if (currentStep < GUIDE_STEPS.length - 1) { currentStep++; updateGuideUI(); }
                else guideDialog.dismiss();
            });
        }
    }

    private void updateGuideUI() {
        if (guideDialog == null) return;

        TextView tvTitle = guideDialog.findViewById(R.id.tvGuideStepTitle);
        TextView tvDesc = guideDialog.findViewById(R.id.tvGuideStepDescription);
        ImageView imgIcon = guideDialog.findViewById(R.id.imgGuideIcon);

        View dot1 = guideDialog.findViewById(R.id.dot1);
        View dot2 = guideDialog.findViewById(R.id.dot2);
        View dot3 = guideDialog.findViewById(R.id.dot3);
        View dot4 = guideDialog.findViewById(R.id.dot4);
        View dot5 = guideDialog.findViewById(R.id.dot5);

        TextView btnSkip = guideDialog.findViewById(R.id.btnSkip);
        Button btnBack = guideDialog.findViewById(R.id.btnBack);
        Button btnNext = guideDialog.findViewById(R.id.btnNext);

        GuideStep step = GUIDE_STEPS[currentStep];
        if (tvTitle != null) tvTitle.setText(step.title);
        if (tvDesc != null) tvDesc.setText(step.description);

        if (imgIcon != null) {
            switch (currentStep) {
                case 0: imgIcon.setImageResource(R.drawable.ic_leaf); break;
                case 1: imgIcon.setImageResource(R.drawable.ic_camera); break;
                case 2: imgIcon.setImageResource(R.drawable.ic_diagnose); break;
                case 3: imgIcon.setImageResource(R.drawable.ic_microscope); break;
                case 4: imgIcon.setImageResource(R.drawable.ic_tick); break;
            }
            imgIcon.requestLayout();
        }

        View[] dots = {dot1, dot2, dot3, dot4, dot5};
        int normalSize = (int) (getResources().getDisplayMetrics().density * 8 + 0.5f);
        int activeWidth = (int) (getResources().getDisplayMetrics().density * 16 + 0.5f);

        for (int i = 0; i < dots.length; i++) {
            if (dots[i] == null) continue;
            dots[i].setBackgroundResource(i == currentStep ? R.drawable.guide_dot_active : R.drawable.guide_dot_inactive);
            ViewGroup.LayoutParams params = dots[i].getLayoutParams();
            params.width = i == currentStep ? activeWidth : normalSize;
            params.height = normalSize;
            dots[i].setLayoutParams(params);
            dots[i].requestLayout();
        }

        if (btnBack != null) btnBack.setVisibility(currentStep == 0 ? View.INVISIBLE : View.VISIBLE);
        if (btnNext != null) btnNext.setText(currentStep == GUIDE_STEPS.length - 1 ? "✓ Finish" : "Next ▶");
        if (btnSkip != null) btnSkip.setVisibility(currentStep == GUIDE_STEPS.length - 1 ? View.INVISIBLE : View.VISIBLE);
    }

    // ---------- IMAGE HELPERS ----------
    private Bitmap createSquarePreviewBitmap(Bitmap source) {
        if (source == null) return null;
        int sourceWidth = source.getWidth();
        int sourceHeight = source.getHeight();
        int startX = 0, startY = 0;
        int cropSize;
        if (sourceWidth > sourceHeight) {
            cropSize = sourceHeight;
            startX = (sourceWidth - sourceHeight) / 2;
        } else {
            cropSize = sourceWidth;
            startY = (sourceHeight - sourceWidth) / 2;
        }
        Bitmap squareBitmap = Bitmap.createBitmap(source, startX, startY, cropSize, cropSize);
        Bitmap scaledBitmap = Bitmap.createScaledBitmap(squareBitmap, PREVIEW_SIZE, PREVIEW_SIZE, true);
        if (squareBitmap != scaledBitmap) squareBitmap.recycle();
        return scaledBitmap;
    }

    private void showOriginalImage() {
        try {
            Bitmap tempBitmap = galleryImageUri != null ?
                    BitmapFactory.decodeStream(getContentResolver().openInputStream(galleryImageUri)) : originalBitmap;

            if (tempBitmap == null || tempBitmap.isRecycled()) {
                Toast.makeText(this, "Cannot load fullscreen image", Toast.LENGTH_SHORT).show();
                return;
            }

            int screenWidth = getResources().getDisplayMetrics().widthPixels;
            int screenHeight = getResources().getDisplayMetrics().heightPixels;
            float scale = Math.min((float)screenWidth / tempBitmap.getWidth(), (float)screenHeight / tempBitmap.getHeight());
            int scaledWidth = Math.round(tempBitmap.getWidth() * scale);
            int scaledHeight = Math.round(tempBitmap.getHeight() * scale);

            fullscreenBitmap = Bitmap.createScaledBitmap(tempBitmap, scaledWidth, scaledHeight, true);
            if (tempBitmap != originalBitmap) tempBitmap.recycle();

            Dialog dialog = new Dialog(this, android.R.style.Theme_Black_NoTitleBar_Fullscreen);
            dialog.setContentView(R.layout.dialog_fullscreen_image);
            dialog.setCancelable(true);
            if (dialog.getWindow() != null) {
                dialog.getWindow().setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT);
                dialog.getWindow().setFlags(WindowManager.LayoutParams.FLAG_FULLSCREEN, WindowManager.LayoutParams.FLAG_FULLSCREEN);
            }

            ImageView fullImageView = dialog.findViewById(R.id.fullImageView);
            if (fullImageView != null) {
                fullImageView.setScaleType(ImageView.ScaleType.FIT_CENTER);
                fullImageView.setImageBitmap(fullscreenBitmap);
                fullImageView.setOnClickListener(v -> {
                    if (fullscreenBitmap != null && !fullscreenBitmap.isRecycled()) fullscreenBitmap.recycle();
                    dialog.dismiss();
                });
            }

            Button btnClose = dialog.findViewById(R.id.btnClose);
            if (btnClose != null) {
                btnClose.setOnClickListener(v -> {
                    if (fullscreenBitmap != null && !fullscreenBitmap.isRecycled()) fullscreenBitmap.recycle();
                    dialog.dismiss();
                });
            }

            dialog.show();
        } catch (Exception e) {
            Toast.makeText(this, "Fullscreen error: " + e.getMessage(), Toast.LENGTH_SHORT).show();
        }
    }

    private void showConfirmLayout() {
        confirmLayout.setVisibility(View.VISIBLE);
        btnCapture.setVisibility(View.GONE);
        btnGallery.setVisibility(View.GONE);
        tvResult.setText("Perfect " + cropNames[selectedCropIndex] + " image! Tap to zoom → Diagnose for AI analysis");
    }

    private void resetScreen() {
        confirmLayout.setVisibility(View.GONE);
        if (capturedBitmap != null && !capturedBitmap.isRecycled()) { capturedBitmap.recycle(); capturedBitmap = null; }
        if (originalBitmap != null && !originalBitmap.isRecycled()) { originalBitmap.recycle(); originalBitmap = null; }
        if (fullscreenBitmap != null && !fullscreenBitmap.isRecycled()) { fullscreenBitmap.recycle(); fullscreenBitmap = null; }
        galleryImageUri = null;
        currentPhotoPath = null;
        background.setVisibility(View.VISIBLE);
        imageView.setImageBitmap(null);
        imageContainer.setVisibility(View.GONE);
        imageView.setOnClickListener(null);
        btnCapture.setVisibility(View.VISIBLE);
        btnGallery.setVisibility(View.VISIBLE);
        setBottomNavActive(btnHome);
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        if (diseaseDetector != null) diseaseDetector.close();
        if (capturedBitmap != null && !capturedBitmap.isRecycled()) capturedBitmap.recycle();
        if (originalBitmap != null && !originalBitmap.isRecycled()) originalBitmap.recycle();
        if (fullscreenBitmap != null && !fullscreenBitmap.isRecycled()) fullscreenBitmap.recycle();
        if (guideDialog != null && guideDialog.isShowing()) guideDialog.dismiss();
        if (infoDialog != null && infoDialog.isShowing()) infoDialog.dismiss();
        if (supportDialog != null && supportDialog.isShowing()) supportDialog.dismiss();
    }
}