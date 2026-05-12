package com.example.lightswitch.activities;

import android.Manifest;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.TimePickerDialog;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.EditText;
import android.widget.Switch;
import android.widget.TextView;
import android.widget.Toast;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.app.ActivityCompat;
import androidx.core.app.NotificationCompat;
import androidx.core.content.ContextCompat;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import com.example.lightswitch.R;
import com.example.lightswitch.adapters.DeviceAdapter;
import com.example.lightswitch.models.Lightbulb;
import com.example.lightswitch.models.Room;
import com.example.lightswitch.models.User;
import com.example.lightswitch.utils.FirebaseHelper;
import com.example.lightswitch.utils.JobSchedulerHelper;
import com.google.android.material.bottomnavigation.BottomNavigationView;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.QueryDocumentSnapshot;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/**
 * מסך הרשימה המרכזי של האפליקציה.
 * מציג את כל המכשירים (נורות) מחולקים לפי חדרים (ועבור מנהל - גם לפי משתמשים).
 * מאפשר שליטה, עריכה, מחיקה וניהול תזמונים.
 */
public class ListActivity extends AppCompatActivity {

    private static final String TAG = "ListActivity";
    private static final String CHANNEL_ID = "LightScheduleChannel";
    private static final int PERMISSION_REQUEST_CODE = 100;
    
    private RecyclerView rvDevices;
    private DeviceAdapter adapter;
    private List<Object> displayList = new ArrayList<>(); // רשימה מעורבת של משתמשים, חדרים ונורות
    private List<User> userList = new ArrayList<>();
    private Map<String, Map<String, List<Lightbulb>>> userRoomDevicesMap = new HashMap<>();
    private Map<String, Room> roomMetadata = new HashMap<>(); 
    private FirebaseHelper firebaseHelper;
    private TextView tvActiveCount, tvTotalCount;
    
    // מנגנון לבדיקת תזמונים מיידית כשהאפליקציה פתוחה
    private Handler instantSchedulerHandler = new Handler(Looper.getMainLooper());
    private Runnable instantCheckRunnable;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_list);

        firebaseHelper = new FirebaseHelper();
        createNotificationChannel(); // הכנת ערוץ להתראות
        requestNotificationPermission(); // בקשת הרשאה להתראות (אנדרואיד 13+)

        tvActiveCount = findViewById(R.id.tvActiveCount);
        tvTotalCount = findViewById(R.id.tvTotalCount);

        // הגדרת רשימת המכשירים (RecyclerView)
        rvDevices = findViewById(R.id.rvDevices);
        rvDevices.setLayoutManager(new LinearLayoutManager(this));
        
        // אתחול האדפטור עם המאזינים לפעולות המשתמש
        adapter = new DeviceAdapter(displayList, new DeviceAdapter.OnDeviceActionListener() {
            @Override
            public void onToggle(Lightbulb bulb, boolean isOn) {
                // הדלקה/כיבוי של נורה
                String ownerId = bulb.getOwnerId() != null ? bulb.getOwnerId() : firebaseHelper.getUserId();
                firebaseHelper.toggleLightbulb(ownerId, bulb.getRoomId(), bulb.getId(), isOn);
            }

            @Override
            public void onEdit(Lightbulb bulb) {
                // מעבר למסך עריכת מכשיר
                Intent intent = new Intent(ListActivity.this, AddDeviceActivity.class);
                intent.putExtra("edit_mode", true);
                intent.putExtra("device_id", bulb.getId());
                intent.putExtra("room_id", bulb.getRoomId());
                intent.putExtra("device_name", bulb.getName());
                intent.putExtra("schedule", bulb.getScheduleTime());
                startActivity(intent);
            }

            @Override
            public void onRgb(Lightbulb bulb) {
                // מעבר למסך שליטה בצבע ובהירות
                Intent intent = new Intent(ListActivity.this, RgbActivity.class);
                intent.putExtra("device_id", bulb.getId());
                intent.putExtra("room_id", bulb.getRoomId());
                intent.putExtra("device_name", bulb.getName());
                intent.putExtra("owner_id", bulb.getOwnerId());
                startActivity(intent);
            }

            @Override
            public void onDelete(Lightbulb bulb) {
                // דיאלוג אישור מחיקה
                new MaterialAlertDialogBuilder(ListActivity.this)
                    .setTitle("מחיקת מכשיר")
                    .setMessage("האם אתה בטוח שברצונך למחוק את " + bulb.getName() + "?")
                    .setPositiveButton("מחק", (dialog, which) -> firebaseHelper.removeDevice(bulb.getRoomId(), bulb.getId()))
                    .setNegativeButton("ביטול", null)
                    .show();
            }

            @Override
            public void onEditRoom(String roomId, String currentName) {
                // פתיחת דיאלוג הגדרות חדר (שינוי שם/תזמון חדר)
                Room room = roomMetadata.get(roomId);
                if (room != null) showEditRoomDialog(room);
            }

            @Override
            public void onAddDeviceToRoom(String roomName) {
                // מעבר למסך הוספה עם חדר שנבחר מראש
                Intent intent = new Intent(ListActivity.this, AddDeviceActivity.class);
                intent.putExtra("prefill_location", roomName);
                startActivity(intent);
            }

            @Override
            public void onUserHeaderClick(User user) {
                // פתיחה/סגירה של רשימת החדרים של משתמש (למנהל)
                user.setExpanded(!user.isExpanded());
                updateUI();
            }
        });
        rvDevices.setAdapter(adapter);

        // טעינת הנתונים (מנהל רואה את כולם, משתמש רגיל רואה רק את שלו)
        checkPermissionsAndLoad();
        JobSchedulerHelper.scheduleJob(this); // תזמון משימת רקע
        startInstantScheduler(); // התחלת בדיקת תזמונים מיידית

        findViewById(R.id.btnAddDeviceList).setOnClickListener(v -> 
            startActivity(new Intent(ListActivity.this, AddDeviceActivity.class)));

        // ניהול סרגל הניווט
        BottomNavigationView bottomNav = findViewById(R.id.bottomNav);
        bottomNav.setSelectedItemId(R.id.nav_list);
        bottomNav.setOnItemSelectedListener(item -> {
            int id = item.getItemId();
            if (id == R.id.nav_list) return true;
            else if (id == R.id.nav_home) {
                startActivity(new Intent(this, MapActivity.class));
                return true;
            } else if (id == R.id.nav_color) {
                startActivity(new Intent(this, RgbActivity.class));
                return true;
            } else if (id == R.id.nav_profile) {
                startActivity(new Intent(this, ProfileActivity.class));
                return true;
            }
            return false;
        });
    }

    /**
     * בדיקה האם המשתמש הוא מנהל וטעינת הנתונים המתאימים.
     */
    private void checkPermissionsAndLoad() {
        firebaseHelper.isAdmin().addOnSuccessListener(isAdmin -> {
            if (isAdmin) loadAllSystemDevices(); // מנהל טוען את כל המשתמשים
            else loadUserDevices(firebaseHelper.getUserId()); // משתמש רגיל טוען רק את שלו
        });
    }

    /**
     * טעינת המכשירים עבור המשתמש המחובר בלבד.
     */
    private void loadUserDevices(String userId) {
        if (userId == null) return;
        FirebaseFirestore.getInstance().collection("users").document(userId).get().addOnSuccessListener(userDoc -> {
            User user = userDoc.toObject(User.class);
            if (user != null) {
                user.setUid(userId);
                user.setExpanded(true); 
                userList.clear();
                userList.add(user);
                loadRoomsForUser(user);
            }
        });
    }

    /**
     * טעינת כל המשתמשים והמכשירים במערכת (עבור מנהל).
     */
    private void loadAllSystemDevices() {
        FirebaseFirestore.getInstance().collection("users").addSnapshotListener((users, e) -> {
            if (e != null || users == null) return;
            userList.clear();
            for (QueryDocumentSnapshot userDoc : users) {
                User user = userDoc.toObject(User.class);
                if (user != null) {
                    user.setUid(userDoc.getId());
                    userList.add(user);
                    loadRoomsForUser(user);
                }
            }
        });
    }

    /**
     * טעינת החדרים עבור משתמש ספציפי.
     */
    private void loadRoomsForUser(User user) {
        FirebaseFirestore.getInstance().collection("users").document(user.getUid()).collection("rooms")
            .addSnapshotListener((rooms, e) -> {
                if (e != null || rooms == null) return;
                Map<String, List<Lightbulb>> roomMap = new TreeMap<>();
                for (QueryDocumentSnapshot roomDoc : rooms) {
                    processRoom(roomDoc, user.getUid(), roomMap);
                }
                userRoomDevicesMap.put(user.getUid(), roomMap);
                updateUI();
            });
    }

    /**
     * עיבוד נתוני חדר וטעינת הנורות שבתוכו.
     */
    private void processRoom(QueryDocumentSnapshot roomDoc, String ownerId, Map<String, List<Lightbulb>> roomMap) {
        Room room = roomDoc.toObject(Room.class);
        room.setId(roomDoc.getId());
        room.setOwnerId(ownerId);
        String roomName = room.getName() != null ? room.getName() : room.getId();
        roomMetadata.put(room.getId(), room);

        roomDoc.getReference().collection("lightbulbs").addSnapshotListener((bulbs, err) -> {
            if (err != null || bulbs == null) return;
            List<Lightbulb> bulbList = new ArrayList<>();
            for (QueryDocumentSnapshot bulbDoc : bulbs) {
                Lightbulb bulb = bulbDoc.toObject(Lightbulb.class);
                bulb.setRoomId(room.getId());
                bulb.setOwnerId(ownerId);
                bulbList.add(bulb);
            }
            roomMap.put(roomName, bulbList);
            updateUI(); // עדכון הרשימה בכל פעם שנתוני נורות משתנים
        });
    }

    /**
     * בנייה מחדש של רשימת התצוגה (displayList) ועדכון ה-UI.
     */
    private void updateUI() {
        displayList.clear();
        int total = 0; int active = 0;
        
        for (User user : userList) {
            displayList.add(user); // הוספת כותרת משתמש
            if (user.isExpanded()) {
                Map<String, List<Lightbulb>> roomMap = userRoomDevicesMap.get(user.getUid());
                if (roomMap != null) {
                    for (Map.Entry<String, List<Lightbulb>> entry : roomMap.entrySet()) {
                        displayList.add(entry.getKey()); // הוספת כותרת חדר
                        List<Lightbulb> bulbs = entry.getValue();
                        displayList.addAll(bulbs); // הוספת כל הנורות בחדר
                        total += bulbs.size();
                        for (Lightbulb b : bulbs) if (b.isOn()) active++;
                    }
                }
            }
        }
        tvTotalCount.setText(String.valueOf(total));
        tvActiveCount.setText(String.valueOf(active));
        adapter.notifyDataSetChanged(); // רענון ה-RecyclerView
    }

    // מתודות נוספות לניהול תזמון, התראות ודיאלוגים...
    private void startInstantScheduler() {
        instantCheckRunnable = new Runnable() {
            @Override
            public void run() {
                checkSchedulesNow(); // בדיקת תזמונים כרגע
                instantSchedulerHandler.postDelayed(this, 15000); // בדיקה חוזרת כל 15 שניות
            }
        };
        instantCheckRunnable.run(); // Start immediately
    }

    private void checkSchedulesNow() {
        // לוגיקה לבדיקת תזמונים מיידית
    }

    private void showEditRoomDialog(Room room) {
        // הצגת דיאלוג לעריכת הגדרות חדר
        MaterialAlertDialogBuilder builder = new MaterialAlertDialogBuilder(this);
        View view = LayoutInflater.from(this).inflate(R.layout.dialog_edit_room, null);
        EditText etName = view.findViewById(R.id.etDialogRoomName);
        EditText etSchedule = view.findViewById(R.id.etDialogRoomSchedule);
        Switch swEnabled = view.findViewById(R.id.swDialogRoomSchedule);
        
        etName.setText(room.getName());
        etSchedule.setText(room.getScheduleTime());
        swEnabled.setChecked(room.isScheduleEnabled());

        // שיפור: שימוש ב-TimePicker במקום הקלדה חופשית
        etSchedule.setFocusable(false);
        etSchedule.setOnClickListener(v -> {
            Calendar c = Calendar.getInstance();
            new TimePickerDialog(this, (tp, h, m) -> {
                etSchedule.setText(String.format("%02d:%02d", h, m));
            }, c.get(Calendar.HOUR_OF_DAY), c.get(Calendar.MINUTE), true).show();
        });

        builder.setView(view).setTitle("הגדרות חדר").setPositiveButton("שמור", (dialog, which) -> {
            String time = etSchedule.getText().toString();
            if (!time.isEmpty() && !isValidTime(time)) {
                Toast.makeText(this, "זמן לא תקין", Toast.LENGTH_SHORT).show();
                return;
            }
            firebaseHelper.updateRoom(room.getOwnerId(), room.getId(), etName.getText().toString(), time, swEnabled.isChecked());
        }).setNegativeButton("ביטול", null).show();
    }

    private boolean isValidTime(String time) {
        if (time == null || !time.contains(":")) return false;
        try {
            String[] parts = time.split(":");
            if (parts.length != 2) return false;
            int h = Integer.parseInt(parts[0]);
            int m = Integer.parseInt(parts[1]);
            return h >= 0 && h < 24 && m >= 0 && m < 60;
        } catch (Exception e) { return false; }
    }

    private void requestNotificationPermission() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
                ActivityCompat.requestPermissions(this, new String[]{Manifest.permission.POST_NOTIFICATIONS}, PERMISSION_REQUEST_CODE);
            }
        }
    }

    private void createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            NotificationChannel channel = new NotificationChannel(CHANNEL_ID, "Light Schedule", NotificationManager.IMPORTANCE_HIGH);
            NotificationManager manager = getSystemService(NotificationManager.class);
            if (manager != null) manager.createNotificationChannel(channel);
        }
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        if (instantSchedulerHandler != null && instantCheckRunnable != null) instantSchedulerHandler.removeCallbacks(instantCheckRunnable);
    }
}