package com.example.lightswitch.activities;

import android.app.TimePickerDialog;
import android.os.Bundle;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.TextView;
import android.widget.Toast;
import androidx.appcompat.app.AppCompatActivity;

import com.example.lightswitch.R;
import com.example.lightswitch.utils.FirebaseHelper;

import java.util.Calendar;

public class AddDeviceActivity extends AppCompatActivity {

    private EditText etName, etLocation, etId, etSchedule;
    private Button btnSave, btnCancel;
    private TextView tvTitle;
    private FirebaseHelper firebaseHelper;
    private boolean isEditMode = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_add_device);

        firebaseHelper = new FirebaseHelper();

        tvTitle = findViewById(R.id.tvAddDeviceTitle);
        
        etName = findViewById(R.id.etDeviceName);
        etLocation = findViewById(R.id.etDeviceLocation);
        etId = findViewById(R.id.etDeviceId);
        etSchedule = findViewById(R.id.etScheduleTime);
        btnSave = findViewById(R.id.btnSaveDevice);
        btnCancel = findViewById(R.id.btnCancel);

        // שיפור: פתיחת בחירת זמן בלחיצה במקום הקלדה חופשית
        etSchedule.setFocusable(false);
        etSchedule.setOnClickListener(v -> showTimePicker());

        // Check for Prefill Room (Add to Class)
        if (getIntent().hasExtra("prefill_location")) {
            String prefill = getIntent().getStringExtra("prefill_location");
            etLocation.setText(prefill);
            etLocation.setEnabled(false); // Lock it so it stays in that class
        }

        // Check if we are in Edit Mode
        if (getIntent().hasExtra("edit_mode")) {
            isEditMode = true;
            tvTitle.setText("עריכת מכשיר");
            
            String deviceId = getIntent().getStringExtra("device_id");
            String roomId = getIntent().getStringExtra("room_id");
            String deviceName = getIntent().getStringExtra("device_name");
            String schedule = getIntent().getStringExtra("schedule");

            etName.setText(deviceName);
            etLocation.setText(roomId);
            etId.setText(deviceId);
            etId.setEnabled(false); 
            etSchedule.setText(schedule != null ? schedule : "");
            
            btnSave.setText("עדכן מכשיר");
        }

        btnSave.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                String name = etName.getText().toString().trim();
                String location = etLocation.getText().toString().trim();
                String id = etId.getText().toString().trim();
                String schedule = etSchedule.getText().toString().trim();

                if(name.isEmpty() || location.isEmpty() || id.isEmpty()) {
                    Toast.makeText(AddDeviceActivity.this, "נא למלא את כל הפרטים", Toast.LENGTH_SHORT).show();
                    return;
                }

                if (!schedule.isEmpty() && !isValidTime(schedule)) {
                    Toast.makeText(AddDeviceActivity.this, "פורמט זמן לא תקין (HH:mm)", Toast.LENGTH_SHORT).show();
                    return;
                }

                btnSave.setEnabled(false);
                firebaseHelper.addDevice(location, name, id, schedule)
                    .addOnSuccessListener(aVoid -> {
                        String msg = isEditMode ? "המכשיר עודכן!" : "המכשיר נוסף בהצלחה!";
                        Toast.makeText(AddDeviceActivity.this, msg, Toast.LENGTH_LONG).show();
                        finish();
                    })
                    .addOnFailureListener(e -> {
                        btnSave.setEnabled(true);
                        Toast.makeText(AddDeviceActivity.this, "שגיאה: " + e.getMessage(), Toast.LENGTH_LONG).show();
                    });
            }
        });

        btnCancel.setOnClickListener(v -> finish());
    }

    private void showTimePicker() {
        Calendar c = Calendar.getInstance();
        int hour = c.get(Calendar.HOUR_OF_DAY);
        int minute = c.get(Calendar.MINUTE);

        TimePickerDialog timePickerDialog = new TimePickerDialog(this,
                (view, hourOfDay, minuteOfHour) -> {
                    String time = String.format("%02d:%02d", hourOfDay, minuteOfHour);
                    etSchedule.setText(time);
                }, hour, minute, true);
        timePickerDialog.show();
    }

    private boolean isValidTime(String time) {
        if (time == null || !time.contains(":")) return false;
        try {
            String[] parts = time.split(":");
            if (parts.length != 2) return false;
            int h = Integer.parseInt(parts[0]);
            int m = Integer.parseInt(parts[1]);
            return h >= 0 && h < 24 && m >= 0 && m < 60;
        } catch (Exception e) {
            return false;
        }
    }
}