package com.example.lightswitch.activities;

import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.net.Uri;
import android.os.Bundle;
import android.speech.tts.TextToSpeech;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AppCompatActivity;

import com.example.lightswitch.R;
import com.example.lightswitch.models.Lightbulb;
import com.example.lightswitch.utils.FirebaseHelper;
import com.example.lightswitch.utils.JobSchedulerHelper;
import com.google.android.material.bottomnavigation.BottomNavigationView;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.QueryDocumentSnapshot;

import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

public class MapActivity extends AppCompatActivity {

    private FrameLayout mapContainer, itemsLayer;
    private TextView tvMapTitle;
    private ImageView btnBackToMap, btnResetPositions, imgMapBackground, btnPickMap;
    
    private FirebaseHelper firebaseHelper;
    private FirebaseFirestore db;
    private Map<String, Map<String, Object>> allSavedPositions = new HashMap<>();
    private boolean isClassView = false;

    private TextToSpeech tts;
    private ActivityResultLauncher<String> galleryLauncher;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_map);

        db = FirebaseFirestore.getInstance();
        firebaseHelper = new FirebaseHelper();

        if (firebaseHelper.getUserId() == null) {
            startActivity(new Intent(this, LoginActivity.class));
            finish();
            return;
        }

        mapContainer = findViewById(R.id.mapContainer);
        itemsLayer = findViewById(R.id.itemsLayer);
        tvMapTitle = findViewById(R.id.tvMapTitle);
        btnBackToMap = findViewById(R.id.btnBackToMap);
        btnResetPositions = findViewById(R.id.btnResetPositions);
        btnPickMap = findViewById(R.id.btnPickMap);
        imgMapBackground = findViewById(R.id.imgMapBackground);

        loadSavedMap();

        galleryLauncher = registerForActivityResult(
                new ActivityResultContracts.GetContent(),
                uri -> {
                    if (uri != null) {
                        saveMapUri(uri.toString());
                        imgMapBackground.setImageURI(uri);
                    }
                }
        );

        btnPickMap.setOnClickListener(v -> galleryLauncher.launch("image/*"));
        btnBackToMap.setOnClickListener(v -> showSchoolMap());
        btnResetPositions.setOnClickListener(v -> resetPositions());

        firebaseHelper.isAdmin().addOnSuccessListener(isAdmin -> {
            if (isAdmin) loadAllSystemData();
            else loadUserData(firebaseHelper.getUserId());
        });

        BottomNavigationView bottomNav = findViewById(R.id.bottomNav);
        bottomNav.setSelectedItemId(R.id.nav_home);
        bottomNav.setOnItemSelectedListener(item -> {
            int id = item.getItemId();
            if (id == R.id.nav_home) return true;
            if (id == R.id.nav_list) startActivity(new Intent(this, ListActivity.class));
            if (id == R.id.nav_color) startActivity(new Intent(this, RgbActivity.class));
            if (id == R.id.nav_profile) startActivity(new Intent(this, ProfileActivity.class));
            return true;
        });

        tts = new TextToSpeech(this, status -> {
            if (status != TextToSpeech.ERROR) tts.setLanguage(Locale.US);
        });

        JobSchedulerHelper.scheduleJob(this);
    }

    private void saveMapUri(String uriString) {
        SharedPreferences prefs = getSharedPreferences("LightSwitchPrefs", MODE_PRIVATE);
        prefs.edit().putString("map_uri", uriString).apply();
    }

    private void loadSavedMap() {
        SharedPreferences prefs = getSharedPreferences("LightSwitchPrefs", MODE_PRIVATE);
        String uriString = prefs.getString("map_uri", null);
        if (uriString != null) {
            try {
                imgMapBackground.setImageURI(Uri.parse(uriString));
            } catch (Exception e) {
                imgMapBackground.setImageResource(android.R.drawable.ic_menu_report_image);
            }
        } else {
            imgMapBackground.setBackgroundColor(Color.parseColor("#121212"));
        }
    }

    private void speak(String text) {
        if (tts != null) tts.speak(text, TextToSpeech.QUEUE_FLUSH, null, null);
    }

    private void sendStatusBroadcast(String message) {
        Intent intent = new Intent("com.example.lightswitch.ACTION_STATUS_UPDATE");
        intent.setPackage(getPackageName());
        intent.putExtra("message", message);
        sendBroadcast(intent);
    }

    private void resetPositions() {
        float midX = getResources().getDisplayMetrics().widthPixels / 2f - dpToPx(40);
        float midY = dpToPx(200);
        for (int i = 0; i < itemsLayer.getChildCount(); i++) {
            View v = itemsLayer.getChildAt(i);
            float finalY = midY + (i * dpToPx(80));
            v.animate().x(midX).y(finalY).setDuration(500).start();
            String ownerId = (String) v.getTag(R.id.tag_owner_id);
            String itemId = (String) v.getTag(R.id.tag_item_id);
            if (ownerId != null && itemId != null) firebaseHelper.saveMapPosition(ownerId, itemId, midX, finalY);
        }
    }

    private void loadAllSystemData() {
        db.collection("users").addSnapshotListener((snapshot, e) -> {
            if (snapshot == null) return;
            allSavedPositions.clear();
            for (QueryDocumentSnapshot userDoc : snapshot) {
                String uid = userDoc.getId();
                db.collection("users").document(uid).collection("maps").addSnapshotListener((mSnap, err) -> {
                    if (mSnap != null) {
                        for (QueryDocumentSnapshot mDoc : mSnap) allSavedPositions.put(mDoc.getId(), mDoc.getData());
                        if (!isClassView) refreshSchoolMap(snapshot);
                    }
                });
            }
        });
    }

    private void loadUserData(String userId) {
        db.collection("users").document(userId).collection("maps").addSnapshotListener((snapshot, e) -> {
            if (snapshot != null) for (QueryDocumentSnapshot doc : snapshot) allSavedPositions.put(doc.getId(), doc.getData());
            db.collection("users").document(userId).collection("rooms").addSnapshotListener((roomSnap, err) -> {
                if (roomSnap != null && !isClassView) {
                    itemsLayer.removeAllViews();
                    for (QueryDocumentSnapshot roomDoc : roomSnap) {
                        Map<String, Object> pos = allSavedPositions.get(roomDoc.getId());
                        float x = pos != null ? ((Double) pos.get("x")).floatValue() : dpToPx(100);
                        float y = pos != null ? ((Double) pos.get("y")).floatValue() : dpToPx(100);
                        addRoomIcon(userId, roomDoc.getId(), roomDoc.getString("name"), x, y);
                    }
                }
            });
        });
    }

    private void refreshSchoolMap(com.google.firebase.firestore.QuerySnapshot userSnap) {
        itemsLayer.removeAllViews();
        for (QueryDocumentSnapshot userDoc : userSnap) {
            String uid = userDoc.getId();
            db.collection("users").document(uid).collection("rooms").get().addOnSuccessListener(rooms -> {
                for (QueryDocumentSnapshot roomDoc : rooms) {
                    Map<String, Object> pos = allSavedPositions.get(roomDoc.getId());
                    float x = pos != null ? ((Double) pos.get("x")).floatValue() : dpToPx(100);
                    float y = pos != null ? ((Double) pos.get("y")).floatValue() : dpToPx(100);
                    addRoomIcon(uid, roomDoc.getId(), roomDoc.getString("name"), x, y);
                }
            });
        }
    }

    private void addRoomIcon(String ownerId, String roomId, String name, float x, float y) {
        LinearLayout layout = createIcon(name, R.drawable.bg_map_room, Color.TRANSPARENT);
        layout.setX(x); layout.setY(y);
        layout.setTag(R.id.tag_owner_id, ownerId);
        layout.setTag(R.id.tag_item_id, roomId);
        setupDrag(layout, ownerId, roomId, () -> {
            String msg = "נכנס לחדר: " + name;
            speak(msg);
            sendStatusBroadcast(msg);
            showClassLayout(ownerId, roomId, name);
        });
        itemsLayer.addView(layout);
    }

    private void showClassLayout(String ownerId, String roomId, String roomName) {
        isClassView = true;
        btnBackToMap.setVisibility(View.VISIBLE);
        tvMapTitle.setText("חדר: " + roomName);
        itemsLayer.removeAllViews();
        db.collection("users").document(ownerId).collection("rooms").document(roomId)
            .collection("lightbulbs").addSnapshotListener((bulbs, err) -> {
                if (bulbs == null || !isClassView) return;
                itemsLayer.removeAllViews();
                for (QueryDocumentSnapshot bulbDoc : bulbs) {
                    Lightbulb bulb = bulbDoc.toObject(Lightbulb.class);
                    Map<String, Object> pos = allSavedPositions.get(bulbDoc.getId());
                    float x = pos != null ? ((Double) pos.get("x")).floatValue() : dpToPx(150);
                    float y = pos != null ? ((Double) pos.get("y")).floatValue() : dpToPx(150);
                    
                    // Use the color from the database, or default to Yellow if On, Gray if Off
                    String colorHex = bulb.getColor();
                    int color;
                    if (colorHex != null && !colorHex.isEmpty()) {
                        color = Color.parseColor(colorHex);
                    } else {
                        color = bulb.isOn() ? Color.YELLOW : Color.GRAY;
                    }
                    
                    addLightIcon(ownerId, roomId, bulbDoc.getId(), bulb.getName(), bulb.isOn(), color, x, y);
                }
            });
    }

    private void addLightIcon(String ownerId, String roomId, String bulbId, String name, boolean isOn, int color, float x, float y) {
        // If the light is off, we force it to Gray to indicate status
        int finalColor = isOn ? color : Color.GRAY;
        
        LinearLayout layout = createIcon(name, android.R.drawable.btn_star_big_on, finalColor);
        layout.setX(x); layout.setY(y);
        layout.setTag(R.id.tag_owner_id, ownerId);
        layout.setTag(R.id.tag_item_id, bulbId);
        setupDrag(layout, ownerId, bulbId, () -> {
            String status = isOn ? "כובה" : "הודלק";
            String msg = "מנורה '" + name + "' " + status;
            speak(msg);
            sendStatusBroadcast(msg);
            firebaseHelper.toggleLightbulb(ownerId, roomId, bulbId, !isOn);
        });
        itemsLayer.addView(layout);
    }

    private LinearLayout createIcon(String text, int resId, int color) {
        LinearLayout l = new LinearLayout(this);
        l.setOrientation(LinearLayout.VERTICAL);
        l.setGravity(Gravity.CENTER);
        ImageView i = new ImageView(this);
        i.setImageResource(resId);
        if (color != Color.TRANSPARENT) i.setColorFilter(color);
        l.addView(i, dpToPx(45), dpToPx(45));
        TextView t = new TextView(this);
        t.setText(text); t.setTextColor(Color.WHITE);
        t.setShadowLayer(8, 0, 0, Color.BLACK);
        l.addView(t);
        l.setLayoutParams(new FrameLayout.LayoutParams(-2, -2));
        return l;
    }

    private void setupDrag(View v, String ownerId, String itemId, Runnable click) {
        v.setOnTouchListener(new View.OnTouchListener() {
            float dx, dy; long start;
            @Override
            public boolean onTouch(View view, MotionEvent event) {
                if (event.getAction() == MotionEvent.ACTION_DOWN) {
                    dx = view.getX() - event.getRawX(); dy = view.getY() - event.getRawY();
                    start = System.currentTimeMillis();
                    view.getParent().requestDisallowInterceptTouchEvent(true);
                } else if (event.getAction() == MotionEvent.ACTION_MOVE) {
                    view.setX(event.getRawX() + dx); view.setY(event.getRawY() + dy);
                } else if (event.getAction() == MotionEvent.ACTION_UP) {
                    firebaseHelper.saveMapPosition(ownerId, itemId, view.getX(), view.getY());
                    if (System.currentTimeMillis() - start < 300) click.run();
                }
                return true;
            }
        });
    }

    private void showSchoolMap() {
        isClassView = false;
        btnBackToMap.setVisibility(View.GONE);
        tvMapTitle.setText("מפת בית הספר - מבט על");
        firebaseHelper.isAdmin().addOnSuccessListener(isAdmin -> {
            if (isAdmin) loadAllSystemData(); else loadUserData(firebaseHelper.getUserId());
        });
    }

    private int dpToPx(int dp) {
        return (int) (dp * getResources().getDisplayMetrics().density);
    }

    @Override
    protected void onDestroy() {
        if (tts != null) {
            tts.stop();
            tts.shutdown();
        }
        super.onDestroy();
    }
}