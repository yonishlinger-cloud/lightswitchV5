package com.example.lightswitch.utils;

import com.example.lightswitch.models.Lightbulb;
import com.example.lightswitch.models.Room;
import com.google.android.gms.tasks.Task;
import com.google.android.gms.tasks.Tasks;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.DocumentReference;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.SetOptions;
import com.google.firebase.firestore.WriteBatch;

import java.util.HashMap;
import java.util.Map;

/**
 * מחלקת עזר לניהול כל הפעולות מול Firebase (Auth ו-Firestore).
 */
public class FirebaseHelper {
    public static final String USERS_COLLECTION = "users";
    public static final String ROOMS_COLLECTION = "rooms";
    public static final String LIGHTBULBS_COLLECTION = "lightbulbs";
    public static final String MAPS_COLLECTION = "maps";

    private final FirebaseFirestore db;
    private final FirebaseAuth auth;

    public FirebaseHelper() {
        // אתחול הגישה למסד הנתונים ולמערכת האימות
        db = FirebaseFirestore.getInstance();
        auth = FirebaseAuth.getInstance();
    }

    /**
     * מחזירה את ה-UID הייחודי של המשתמש המחובר כרגע.
     */
    public String getUserId() {
        if (auth.getCurrentUser() != null) return auth.getCurrentUser().getUid();
        return null;
    }

    /**
     * בודקת האם המשתמש המחובר מוגדר כ-Admin במסד הנתונים.
     */
    public Task<Boolean> isAdmin() {
        String userId = getUserId();
        if (userId == null) return Tasks.forResult(false);
        return db.collection(USERS_COLLECTION).document(userId).get()
                .continueWith(task -> {
                    DocumentSnapshot doc = task.getResult();
                    return doc.exists() && Boolean.TRUE.equals(doc.getBoolean("isAdmin"));
                });
    }

    /**
     * יוצרת רשומה ראשונית למשתמש חדש ב-Firestore מיד לאחר ההרשמה.
     */
    public Task<Void> initializeUserData(String email, String name) {
        String userId = getUserId();
        if (userId == null) return Tasks.forException(new Exception("No user"));
        
        // שימוש ב-Batch מאפשר לבצע מספר פעולות כפעולה אחת אטומית
        WriteBatch batch = db.batch();
        DocumentReference userRef = db.collection(USERS_COLLECTION).document(userId);
        
        Map<String, Object> userMap = new HashMap<>();
        userMap.put("email", email);
        userMap.put("name", name);
        userMap.put("uid", userId);
        userMap.put("isAdmin", false);
        
        batch.set(userRef, userMap);
        return batch.commit();
    }

    /**
     * הוספת מכשיר (נורה) חדש לחדר מסוים תחת המשתמש המחובר.
     */
    public Task<Void> addDevice(String roomName, String deviceName, String deviceId, String scheduleTime) {
        String userId = getUserId();
        if (userId == null) return Tasks.forException(new Exception("Not logged in"));
        
        // יצירת מזהה חדר ייחודי על בסיס השם
        String roomId = roomName.toLowerCase().replace(" ", "_");
        DocumentReference roomRef = db.collection(USERS_COLLECTION).document(userId).collection(ROOMS_COLLECTION).document(roomId);
        
        // יצירת/עדכון פרטי החדר
        Map<String, Object> roomData = new HashMap<>();
        roomData.put("id", roomId);
        roomData.put("name", roomName);
        roomRef.set(roomData, SetOptions.merge());

        // יצירת אובייקט נורה ושמירתו בתת-אוסף של החדר
        Lightbulb newBulb = new Lightbulb(deviceId, deviceName, false, roomId, userId);
        if (scheduleTime != null && !scheduleTime.isEmpty()) {
            newBulb.setScheduleTime(scheduleTime);
            newBulb.setScheduleEnabled(true);
        }
        return roomRef.collection(LIGHTBULBS_COLLECTION).document(deviceId).set(newBulb);
    }

    /**
     * מחיקת מכשיר ממסד הנתונים לפי מזהה חדר ומזהה מכשיר.
     */
    public Task<Void> removeDevice(String roomId, String deviceId) {
        String userId = getUserId();
        if (userId == null) return Tasks.forException(new Exception("No user"));
        return db.collection(USERS_COLLECTION).document(userId).collection(ROOMS_COLLECTION).document(roomId).collection(LIGHTBULBS_COLLECTION).document(deviceId).delete();
    }

    /**
     * עדכון פרטי חדר (שם ותזמון) עבור משתמש מסוים (יכול לשמש גם מנהל).
     */
    public Task<Void> updateRoom(String targetUserId, String roomId, String roomName, String scheduleTime, boolean scheduleEnabled) {
        if (targetUserId == null) return Tasks.forException(new Exception("No target user"));
        Map<String, Object> updates = new HashMap<>();
        updates.put("name", roomName);
        updates.put("scheduleTime", scheduleTime);
        updates.put("scheduleEnabled", scheduleEnabled);
        return db.collection(USERS_COLLECTION).document(targetUserId).collection(ROOMS_COLLECTION).document(roomId).update(updates);
    }

    /**
     * שינוי מצב הנורה (דולק/כבוי) ב-Firestore.
     */
    public Task<Void> toggleLightbulb(String userId, String roomId, String lightbulbId, boolean isOn) {
        if (userId == null) return Tasks.forException(new Exception("No user"));
        return db.collection(USERS_COLLECTION).document(userId).collection(ROOMS_COLLECTION).document(roomId).collection(LIGHTBULBS_COLLECTION).document(lightbulbId).update("on", isOn);
    }

    /**
     * שמירת מיקום של פריט (חדר או נורה) על המפה עבור בעלים ספציפי.
     */
    public Task<Void> saveMapPosition(String ownerId, String itemId, float x, float y) {
        if (ownerId == null) return Tasks.forException(new Exception("No owner specified"));
        Map<String, Object> pos = new HashMap<>();
        pos.put("x", x);
        pos.put("y", y);
        return db.collection(USERS_COLLECTION).document(ownerId)
                .collection(MAPS_COLLECTION).document(itemId).set(pos, SetOptions.merge());
    }
}