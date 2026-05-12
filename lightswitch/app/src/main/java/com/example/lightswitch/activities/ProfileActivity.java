package com.example.lightswitch.activities;

import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.net.Uri;
import android.os.Bundle;
import android.provider.MediaStore;
import android.util.Base64;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;

import com.example.lightswitch.R;
import com.example.lightswitch.utils.FirebaseHelper;
import com.google.android.material.bottomnavigation.BottomNavigationView;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.FirebaseFirestore;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.HashMap;
import java.util.Map;

/**
 * מסך פרופיל המשתמש.
 * מאפשר למשתמש לצפות בפרטיו, לערוך את שמו ומיקומו, להעלות תמונת פרופיל ולהתנתק מהמערכת.
 */
public class ProfileActivity extends AppCompatActivity {

    private static final int PICK_IMAGE_REQUEST = 1; // קוד לבקשת בחירת תמונה מהגלריה
    private TextView tvEmail;
    private EditText etName, etLocation;
    private ImageView ivProfilePic, btnEditProfile;
    private Button btnLogout, btnSaveProfile;
    private FirebaseHelper firebaseHelper;
    private boolean isEditing = false; // משתנה למעקב האם המשתמש במצב עריכה
    
    // משתנים לשמירת הנתונים המקוריים לפני עריכה (לצורך ביטול)
    private String originalName = "";
    private String originalLocation = "";

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_profile);

        firebaseHelper = new FirebaseHelper();
        etName = findViewById(R.id.etProfileName);
        tvEmail = findViewById(R.id.tvProfileEmail);
        etLocation = findViewById(R.id.etProfileLocation);
        ivProfilePic = findViewById(R.id.ivProfilePic);
        btnEditProfile = findViewById(R.id.btnEditProfile);
        btnSaveProfile = findViewById(R.id.btnSaveProfile);
        btnLogout = findViewById(R.id.btnLogout);

        // טעינת נתוני המשתמש מ-Firebase
        loadUserProfile();

        // לחיצה על התמונה מאפשרת לבחור תמונה חדשה
        ivProfilePic.setOnClickListener(v -> openFileChooser());

        // כפתור המעביר למצב עריכה או מבטל אותו
        btnEditProfile.setOnClickListener(v -> toggleEditMode());

        // שמירת השינויים שבוצעו בפרופיל
        btnSaveProfile.setOnClickListener(v -> saveProfileChanges());

        // התנתקות מהחשבון
        btnLogout.setOnClickListener(v -> {
            FirebaseAuth.getInstance().signOut(); // ביצוע התנתקות ב-Firebase Auth
            Intent intent = new Intent(ProfileActivity.this, LoginActivity.class);
            // ניקוי המחסנית של האקטיביטיז כדי שלא יוכלו לחזור אחורה
            intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
            startActivity(intent);
        });

        // הגדרת סרגל ניווט תחתון
        BottomNavigationView bottomNav = findViewById(R.id.bottomNav);
        bottomNav.setSelectedItemId(R.id.nav_profile);
        bottomNav.setOnItemSelectedListener(item -> {
            int id = item.getItemId();
            if (id == R.id.nav_profile) return true;
            else if (id == R.id.nav_home) {
                startActivity(new Intent(this, MapActivity.class));
                return true;
            }
            else if (id == R.id.nav_list) {
                startActivity(new Intent(this, ListActivity.class));
                return true;
            }
            return false;
        });
    }

    /**
     * החלפת מצב העריכה (פתיחה/נעילה של שדות הטקסט).
     */
    private void toggleEditMode() {
        if (!isEditing) {
            // התחלת עריכה - שמירת הערכים המקוריים
            originalName = etName.getText().toString().trim();
            originalLocation = etLocation.getText().toString().trim();
            isEditing = true;
        } else {
            // ביטול עריכה - החזרת הערכים המקוריים
            etName.setText(originalName);
            etLocation.setText(originalLocation);
            isEditing = false;
        }
        updateUIState();
    }

    /**
     * עדכון ה-UI (הפעלת/נטרול שדות) לפי מצב העריכה הנוכחי.
     */
    private void updateUIState() {
        etName.setEnabled(isEditing);
        etLocation.setEnabled(isEditing);
        btnSaveProfile.setVisibility(isEditing ? View.VISIBLE : View.GONE);
        
        if (isEditing) {
            etName.requestFocus();
            btnEditProfile.setColorFilter(getResources().getColor(android.R.color.white));
        } else {
            btnEditProfile.setColorFilter(getResources().getColor(R.color.brand_primary));
        }
    }

    /**
     * שמירת פרטי הפרופיל החדשים ב-Firestore.
     */
    private void saveProfileChanges() {
        String userId = firebaseHelper.getUserId();
        if (userId == null) return;

        String newName = etName.getText().toString().trim();
        String newLocation = etLocation.getText().toString().trim();

        if (newName.isEmpty()) {
            Toast.makeText(this, "נא להזין שם", Toast.LENGTH_SHORT).show();
            return;
        }

        Map<String, Object> updates = new HashMap<>();
        updates.put("name", newName);
        updates.put("location", newLocation);

        FirebaseFirestore.getInstance().collection("users").document(userId)
            .update(updates)
            .addOnSuccessListener(aVoid -> {
                Toast.makeText(this, "הפרופיל עודכן בהצלחה!", Toast.LENGTH_SHORT).show();
                originalName = newName;
                originalLocation = newLocation;
                isEditing = false;
                updateUIState();
            })
            .addOnFailureListener(e -> Toast.makeText(this, "שגיאה בעדכון הפרופיל", Toast.LENGTH_SHORT).show());
    }

    /**
     * פתיחת בוחר הקבצים לבחירת תמונה מהמכשיר.
     */
    private void openFileChooser() {
        Intent intent = new Intent();
        intent.setType("image/*");
        intent.setAction(Intent.ACTION_GET_CONTENT);
        startActivityForResult(Intent.createChooser(intent, "בחר תמונת פרופיל"), PICK_IMAGE_REQUEST);
    }

    /**
     * קבלת התוצאה מבוחר הקבצים (התמונה שנבחרה).
     */
    @Override
    protected void onActivityResult(int requestCode, int resultCode, @Nullable Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == PICK_IMAGE_REQUEST && resultCode == RESULT_OK && data != null && data.getData() != null) {
            Uri imageUri = data.getData();
            try {
                Bitmap bitmap = MediaStore.Images.Media.getBitmap(getContentResolver(), imageUri);
                // שינוי גודל התמונה כדי שלא תתפוס יותר מדי מקום במסד הנתונים
                Bitmap resized = Bitmap.createScaledBitmap(bitmap, 250, 250, true);
                uploadImage(resized);
            } catch (IOException e) {
                e.printStackTrace();
            }
        }
    }

    /**
     * העלאת התמונה ל-Firestore כטקסט מקודד (Base64).
     */
    private void uploadImage(Bitmap bitmap) {
        String userId = firebaseHelper.getUserId();
        if (userId == null) return;

        // המרת ה-Bitmap למערך בייטים ולאחר מכן למחרוזת Base64
        ByteArrayOutputStream baos = new ByteArrayOutputStream();
        bitmap.compress(Bitmap.CompressFormat.JPEG, 70, baos);
        byte[] b = baos.toByteArray();
        String encodedImage = Base64.encodeToString(b, Base64.DEFAULT);

        Map<String, Object> update = new HashMap<>();
        update.put("profilePic", encodedImage);

        FirebaseFirestore.getInstance().collection("users").document(userId)
            .update(update)
            .addOnSuccessListener(aVoid -> {
                ivProfilePic.setImageBitmap(bitmap);
                ivProfilePic.setColorFilter(null);
                Toast.makeText(this, "תמונת הפרופיל עודכנה!", Toast.LENGTH_SHORT).show();
            });
    }

    /**
     * טעינת נתוני המשתמש (שם, אימייל ותמונה) מ-Firestore.
     */
    private void loadUserProfile() {
        String userId = firebaseHelper.getUserId();
        if (userId == null) return;

        FirebaseFirestore.getInstance().collection("users").document(userId)
            .get()
            .addOnSuccessListener(doc -> {
                if (doc.exists()) {
                    originalName = doc.getString("name");
                    originalLocation = doc.getString("location");
                    
                    etName.setText(originalName);
                    tvEmail.setText(doc.getString("email"));
                    if (originalLocation != null) etLocation.setText(originalLocation);
                    
                    // פענוח התמונה מ-Base64 חזרה ל-Bitmap
                    String encoded = doc.getString("profilePic");
                    if (encoded != null) {
                        byte[] decodedString = Base64.decode(encoded, Base64.DEFAULT);
                        Bitmap decodedByte = BitmapFactory.decodeByteArray(decodedString, 0, decodedString.length);
                        ivProfilePic.setImageBitmap(decodedByte);
                        ivProfilePic.setColorFilter(null);
                    }
                }
            });
    }
}