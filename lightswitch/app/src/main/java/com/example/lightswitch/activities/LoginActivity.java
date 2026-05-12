package com.example.lightswitch.activities;

import android.content.Intent;
import android.os.Bundle;
import android.util.Patterns;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.TextView;
import android.widget.Toast;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;

// ייבוא פיירבייס
import com.example.lightswitch.R;
import com.google.firebase.auth.AuthResult;
import com.google.firebase.auth.FirebaseAuth;
import com.google.android.gms.tasks.OnCompleteListener;
import com.google.android.gms.tasks.Task;

public class LoginActivity extends AppCompatActivity {

    private EditText etEmail, etPassword;
    private Button btnLogin, btnSignUp;
    private TextView tvError;
    private FirebaseAuth mAuth; // משתנה פיירבייס

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_login);

        mAuth = FirebaseAuth.getInstance(); // אתחול Firebase Auth - מאפשר גישה לשירותי הזיהוי

        etEmail = findViewById(R.id.etEmail);
        etPassword = findViewById(R.id.etPassword);
        btnLogin = findViewById(R.id.btnLogin);
        btnSignUp = findViewById(R.id.btnSignUp);
        tvError = findViewById(R.id.tvError);

        // בדיקה האם המשתמש כבר מחובר מפעם קודמת?
        if (mAuth.getCurrentUser() != null) { // getCurrentUser בודק אם קיים סשן פעיל של משתמש
            startActivity(new Intent(LoginActivity.this, MapActivity.class)); // מעבר למסך המפה
            finish(); // סגירת מסך ההתחברות כדי שלא ניתן יהיה לחזור אליו עם כפתור 'חזור'
        }

        btnLogin.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                String email = etEmail.getText().toString().trim();
                String password = etPassword.getText().toString().trim();

                if (email.isEmpty() || !Patterns.EMAIL_ADDRESS.matcher(email).matches()) {
                    tvError.setVisibility(View.VISIBLE);
                    tvError.setText("אימייל לא תקין");
                    return;
                }
                if (password.isEmpty()) {
                    tvError.setVisibility(View.VISIBLE);
                    tvError.setText("נא להזין סיסמה");
                    return;
                }

                // --- התחברות מול Firebase ---
                tvError.setVisibility(View.GONE);
                Toast.makeText(LoginActivity.this, "מתחבר...", Toast.LENGTH_SHORT).show();

                // פונקציית התחברות עם אימייל וסיסמה מול השרת של Firebase
                mAuth.signInWithEmailAndPassword(email, password)
                        .addOnCompleteListener(new OnCompleteListener<AuthResult>() {
                            @Override
                            public void onComplete(@NonNull Task<AuthResult> task) {
                                if (task.isSuccessful()) {
                                    // הצלחה
                                    Toast.makeText(LoginActivity.this, "התחברת!", Toast.LENGTH_SHORT).show();
                                    startActivity(new Intent(LoginActivity.this, MapActivity.class)); // מעבר למסך הראשי
                                    finish(); // סגירת מסך ההתחברות
                                } else {
                                    // כישלון
                                    tvError.setVisibility(View.VISIBLE);
                                    tvError.setText("שגיאה: פרטים שגויים או אין חיבור לרשת");
                                }
                            }
                        });
            }
        });

        // לחיצה על כפתור הרשמה תעביר את המשתמש למסך ההרשמה
        btnSignUp.setOnClickListener(v -> startActivity(new Intent(LoginActivity.this, SignUpActivity.class)));
    }
}