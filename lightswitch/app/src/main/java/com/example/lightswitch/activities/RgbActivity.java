package com.example.lightswitch.activities;

import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.os.Bundle;
import android.view.MotionEvent;
import android.view.View;
import android.widget.Button;
import android.widget.ImageView;
import android.widget.SeekBar;
import android.widget.TextView;
import android.widget.Toast;
import androidx.appcompat.app.AppCompatActivity;

import com.example.lightswitch.R;
import com.example.lightswitch.utils.FirebaseHelper;
import com.google.android.material.bottomnavigation.BottomNavigationView;
import com.google.firebase.firestore.FirebaseFirestore;

import java.util.HashMap;
import java.util.Map;

/**
 * מסך שליטה בצבע ובהירות (RGB).
 * מאפשר למשתמש לבחור צבע מתוך "גלגל צבעים" ולקבוע את עוצמת הבהירות של הנורה.
 */
public class RgbActivity extends AppCompatActivity {

    private SeekBar seekBar;
    private TextView tvBrightness, tvTitle;
    private Button btnApply;
    private ImageView imgColorWheel;
    private View colorSelectionDot;
    private int selectedColor = Color.WHITE;
    private FirebaseHelper firebaseHelper;
    
    private String deviceId, roomId, deviceName;
    private Bitmap wheelBitmap;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_rgb);

        firebaseHelper = new FirebaseHelper();
        
        // קבלת פרטי המכשיר שנשלחו מהמסך הקודם (ListActivity)
        deviceId = getIntent().getStringExtra("device_id");
        roomId = getIntent().getStringExtra("room_id");
        deviceName = getIntent().getStringExtra("device_name");

        tvTitle = findViewById(R.id.tvRgbTitle);
        seekBar = findViewById(R.id.seekBarBrightness);
        tvBrightness = findViewById(R.id.tvBrightness);
        btnApply = findViewById(R.id.btnApplyColor);
        imgColorWheel = findViewById(R.id.imgColorWheel);
        colorSelectionDot = findViewById(R.id.colorSelectionDot);

        if (deviceName != null) {
            tvTitle.setText("אווירה: " + deviceName);
        } else {
            tvTitle.setText("בחירת אווירה");
            Toast.makeText(this, "נא לבחור מכשיר מהרשימה", Toast.LENGTH_SHORT).show();
        }

        // מאזין למגע על גלגל הצבעים לזיהוי הצבע הנבחר
        imgColorWheel.setOnTouchListener((v, event) -> {
            if (event.getAction() == MotionEvent.ACTION_DOWN || event.getAction() == MotionEvent.ACTION_MOVE) {
                // יצירת Bitmap מהתמונה כדי שנוכל לדגום את צבע הפיקסל
                if (wheelBitmap == null) {
                    wheelBitmap = Bitmap.createBitmap(v.getWidth(), v.getHeight(), Bitmap.Config.ARGB_8888);
                    Canvas canvas = new Canvas(wheelBitmap);
                    v.draw(canvas);
                }

                int x = (int) event.getX();
                int y = (int) event.getY();

                // בדיקה שהלחיצה היא בתוך גבולות התמונה
                if (x >= 0 && x < wheelBitmap.getWidth() && y >= 0 && y < wheelBitmap.getHeight()) {
                    int pixel = wheelBitmap.getPixel(x, y);
                    // אם הפיקסל אינו שקוף, נבחר את הצבע שלו
                    if (Color.alpha(pixel) > 0) {
                        selectedColor = pixel;
                        btnApply.setBackgroundColor(selectedColor);
                        
                        // חישוב ניגודיות כדי לקבוע אם הטקסט על הכפתור יהיה שחור או לבן
                        double darkness = 1 - (0.299 * Color.red(selectedColor) + 0.587 * Color.green(selectedColor) + 0.114 * Color.blue(selectedColor)) / 255;
                        btnApply.setTextColor(darkness < 0.5 ? Color.BLACK : Color.WHITE);

                        // הזזת נקודת הסימון למיקום הלחיצה
                        colorSelectionDot.setVisibility(View.VISIBLE);
                        colorSelectionDot.setX(imgColorWheel.getX() + x - (colorSelectionDot.getWidth() / 2f));
                        colorSelectionDot.setY(imgColorWheel.getY() + y - (colorSelectionDot.getHeight() / 2f));
                    }
                }
            }
            return true;
        });

        // עדכון טקסט הבהירות בזמן הזזת הסרגל
        seekBar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                tvBrightness.setText(progress + "%");
            }
            @Override
            public void onStartTrackingTouch(SeekBar seekBar) {}
            @Override
            public void onStopTrackingTouch(SeekBar seekBar) {}
        });

        // שמירת ההגדרות ב-Firebase בלחיצה על הכפתור
        btnApply.setOnClickListener(v -> saveAtmosphere());

        // תפריט ניווט תחתון
        BottomNavigationView bottomNav = findViewById(R.id.bottomNav);
        bottomNav.setSelectedItemId(R.id.nav_color);
        bottomNav.setOnItemSelectedListener(item -> {
            int id = item.getItemId();
            if (id == R.id.nav_color) return true;
            else if (id == R.id.nav_home) {
                startActivity(new Intent(this, MapActivity.class));
                return true;
            } else if (id == R.id.nav_list) {
                startActivity(new Intent(this, ListActivity.class));
                return true;
            } else if (id == R.id.nav_profile) {
                startActivity(new Intent(this, ProfileActivity.class));
                return true;
            }
            return false;
        });
    }

    /**
     * פונקציה לשמירת נתוני הצבע והבהירות במסד הנתונים (Firestore).
     */
    private void saveAtmosphere() {
        String userId = firebaseHelper.getUserId();
        if (userId == null || deviceId == null || roomId == null) {
            Toast.makeText(this, "נא לבחור מכשיר מהרשימה קודם", Toast.LENGTH_LONG).show();
            return;
        }

        // הכנת מפת הנתונים לעדכון
        Map<String, Object> updates = new HashMap<>();
        updates.put("color", String.format("#%06X", (0xFFFFFF & selectedColor))); // המרת הצבע לפורמט HEX
        updates.put("brightness", seekBar.getProgress());

        // עדכון המסמך הספציפי של הנורה ב-Firestore
        FirebaseFirestore.getInstance()
            .collection("users").document(userId)
            .collection("rooms").document(roomId)
            .collection("lightbulbs").document(deviceId)
            .update(updates)
            .addOnSuccessListener(aVoid -> Toast.makeText(this, "האווירה נשמרה במכשיר!", Toast.LENGTH_SHORT).show())
            .addOnFailureListener(e -> Toast.makeText(this, "שגיאה בשמירה: " + e.getMessage(), Toast.LENGTH_SHORT).show());
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        // שחרור זיכרון של ה-Bitmap למניעת דליפות זיכרון
        if (wheelBitmap != null) {
            wheelBitmap.recycle();
            wheelBitmap = null;
        }
    }
}