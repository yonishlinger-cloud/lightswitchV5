package com.example.lightswitch.activities;

import android.content.Intent;
import android.os.Bundle;
import android.util.Patterns;
import android.widget.Button;
import android.widget.EditText;
import android.widget.TextView;
import android.widget.Toast;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;

import com.example.lightswitch.R;
import com.example.lightswitch.utils.FirebaseHelper;
import com.google.android.gms.tasks.OnCompleteListener;
import com.google.android.gms.tasks.Task;
import com.google.firebase.auth.AuthResult;
import com.google.firebase.auth.FirebaseAuth;

public class SignUpActivity extends AppCompatActivity {

    private EditText etName, etEmail, etPassword, etConfirmPass;
    private Button btnRegister;
    private TextView tvBackToLogin;

    private FirebaseAuth mAuth;
    private FirebaseHelper firebaseHelper;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_sign_up);

        mAuth = FirebaseAuth.getInstance(); // אתחול Firebase Auth לניהול משתמשים
        firebaseHelper = new FirebaseHelper(); // אתחול מחלקת עזר לעבודה מול ה-Database

        etName = findViewById(R.id.etName);
        etEmail = findViewById(R.id.etRegEmail);
        etPassword = findViewById(R.id.etRegPassword);
        etConfirmPass = findViewById(R.id.etConfirmPassword);
        btnRegister = findViewById(R.id.btnRegister);
        tvBackToLogin = findViewById(R.id.tvBackToLogin);

        btnRegister.setOnClickListener(v -> {
            String name = etName.getText().toString().trim();
            String email = etEmail.getText().toString().trim();
            String pass = etPassword.getText().toString().trim();
            String confirmPass = etConfirmPass.getText().toString().trim();

            // בדיקות תקינות קלט בסיסיות
            if (name.isEmpty() || email.isEmpty() || pass.isEmpty()) {
                Toast.makeText(this, "נא למלא את כל השדות", Toast.LENGTH_SHORT).show();
                return;
            }
            if (!pass.equals(confirmPass)) {
                etConfirmPass.setError("סיסמאות לא תואמות");
                return;
            }

            btnRegister.setEnabled(false); // נטרול הכפתור למניעת לחיצות כפולות בזמן הרישום
            
            // 1. יצירת משתמש חדש ב-Firebase Authentication
            mAuth.createUserWithEmailAndPassword(email, pass)
                .addOnCompleteListener(task -> {
                    if (task.isSuccessful()) {
                        // 2. לאחר הצלחת הרישום, יצירת המבנה המתאים במסד הנתונים (Firestore)
                        firebaseHelper.initializeUserData(email, name)
                            .addOnCompleteListener(dbTask -> {
                                if (dbTask.isSuccessful()) {
                                    Toast.makeText(SignUpActivity.this, "נרשמת בהצלחה!", Toast.LENGTH_SHORT).show();
                                    startActivity(new Intent(SignUpActivity.this, MapActivity.class)); // מעבר למסך המפה
                                    finish(); // סגירת מסך ההרשמה
                                } else {
                                    btnRegister.setEnabled(true);
                                    Toast.makeText(SignUpActivity.this, "שגיאה ביצירת מסד נתונים. וודא שחוקי ה-Firestore מוגדרים.", Toast.LENGTH_LONG).show();
                                }
                            });
                    } else {
                        btnRegister.setEnabled(true);
                        Toast.makeText(SignUpActivity.this, "שגיאת הרשמה: " + task.getException().getMessage(), Toast.LENGTH_LONG).show();
                    }
                });
        });

        // חזרה למסך ההתחברות
        tvBackToLogin.setOnClickListener(v -> finish());
    }
}