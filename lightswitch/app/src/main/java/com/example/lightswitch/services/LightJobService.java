package com.example.lightswitch.services;

import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.job.JobParameters;
import android.app.job.JobService;
import android.content.Context;
import android.os.Build;
import android.util.Log;

import androidx.core.app.NotificationCompat;

import com.example.lightswitch.utils.FirebaseHelper;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.QueryDocumentSnapshot;

import java.util.Calendar;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Service שרץ ברקע ומבצע בדיקות תקופתיות לכיבוי אוטומטי של נורות לפי לוח זמנים.
 * Service זה מופעל על ידי ה-JobScheduler.
 */
public class LightJobService extends JobService {
    private static final String TAG = "LightJobService";
    private static final String CHANNEL_ID = "LightScheduleChannel";

    /**
     * מתודה שמופעלת כאשר ה-JobScheduler מריץ את המשימה.
     * @param params פרמטרים של המשימה מה-JobScheduler.
     * @return true אם המשימה עדיין רצה (לדוגמה, בפעולות אסינכרוניות), ו-false אם היא הסתיימה.
     */
    @Override
    public boolean onStartJob(JobParameters params) {
        Log.d(TAG, "Starting schedule check cycle...");
        createNotificationChannel(); // יצירת ערוץ התראות (נדרש מ-Android 8 ומעלה)
        checkSchedules(params); // התחלת לוגיקת בדיקת התזמונים
        return true; // החזרת true כי העבודה מתבצעת באופן אסינכרוני (גישה לרשת)
    }

    /**
     * לוגיקת הליבה: בודקת את כל החדרים והנורות של המשתמש ומכבה אותם אם הגיע הזמן.
     */
    private void checkSchedules(JobParameters params) {
        FirebaseHelper helper = new FirebaseHelper();
        String userId = helper.getUserId();
        if (userId == null) {
            Log.w(TAG, "Job aborted: No user logged in.");
            jobFinished(params, false); // סיום המשימה כי אין משתמש מחובר
            return;
        }

        // חישוב הזמן הנוכחי בדקות מתחילת היום
        Calendar now = Calendar.getInstance();
        int currentMinutes = now.get(Calendar.HOUR_OF_DAY) * 60 + now.get(Calendar.MINUTE);

        // שליפת כל החדרים של המשתמש מ-Firestore
        FirebaseFirestore.getInstance()
            .collection("users").document(userId)
            .collection("rooms").get()
            .addOnSuccessListener(rooms -> {
                if (rooms.isEmpty()) {
                    jobFinished(params, false); // אין חדרים, סיום המשימה
                    return;
                }

                // מונה למעקב אחר מספר הפעולות האסינכרוניות שעדיין רצות
                AtomicInteger pendingTasks = new AtomicInteger(rooms.size());

                for (QueryDocumentSnapshot room : rooms) {
                    String roomTime = room.getString("scheduleTime");
                    String roomName = room.getString("name");
                    boolean roomEnabled = Boolean.TRUE.equals(room.getBoolean("scheduleEnabled"));

                    // אם התזמון מופעל ברמת החדר והשעה מתאימה, כבה את כל הנורות בחדר
                    if (roomEnabled && isWithinWindow(roomTime, currentMinutes)) {
                        room.getReference().collection("lightbulbs").get().addOnCompleteListener(task -> {
                            if (task.isSuccessful()) {
                                boolean anyUpdated = false;
                                for (QueryDocumentSnapshot bulb : task.getResult()) {
                                    if (Boolean.TRUE.equals(bulb.getBoolean("on"))) {
                                        bulb.getReference().update("on", false);
                                        anyUpdated = true;
                                    }
                                }
                                if (anyUpdated) {
                                    sendNotification("האורות כובו", "כל האורות ב\"" + roomName + "\" כובו לפי לוח הזמנים.");
                                }
                            } else {
                                sendNotification("שגיאה בלוח הזמנים", "נכשל כיבוי האורות ב\"" + roomName);
                            }
                            // הקטנת המונה וסיום המשימה אם כל הבדיקות הסתיימו
                            if (pendingTasks.decrementAndGet() == 0) jobFinished(params, false);
                        });
                    } else { // אחרת, בדוק תזמונים פרטניים לכל נורה
                        room.getReference().collection("lightbulbs").get().addOnCompleteListener(task -> {
                            if (task.isSuccessful()) {
                                for (QueryDocumentSnapshot bulb : task.getResult()) {
                                    String bulbTime = bulb.getString("scheduleTime");
                                    String bulbName = bulb.getString("name");
                                    boolean bulbEnabled = Boolean.TRUE.equals(bulb.getBoolean("scheduleEnabled"));
                                    if (bulbEnabled && isWithinWindow(bulbTime, currentMinutes)) {
                                        if (Boolean.TRUE.equals(bulb.getBoolean("on"))) {
                                            bulb.getReference().update("on", false)
                                                .addOnSuccessListener(aVoid -> sendNotification("האור כובה", bulbName + " כובה לפי לוח הזמנים."))
                                                .addOnFailureListener(e -> sendNotification("שגיאה בלוח הזמנים", "נכשל כיבוי " + bulbName));
                                        }
                                    }
                                }
                            }
                            if (pendingTasks.decrementAndGet() == 0) jobFinished(params, false);
                        });
                    }
                }
            })
            .addOnFailureListener(e -> jobFinished(params, false)); // סיום במקרה של שגיאה בשליפת החדרים
    }

    /**
     * בודק אם השעה הנוכחית נמצאת ב"חלון הזמן" של 16 דקות מהשעה שהוגדרה.
     * חלון הזמן נחוץ כי ה-JobScheduler אינו מדויק לשנייה.
     */
    private boolean isWithinWindow(String timeStr, int currentMins) {
        if (timeStr == null || timeStr.isEmpty() || !timeStr.contains(":")) return false;
        try {
            String[] parts = timeStr.split(":");
            int h = Integer.parseInt(parts[0].trim());
            int m = Integer.parseInt(parts[1].trim());
            int targetTotalMins = h * 60 + m;
            // בודק אם הזמן הנוכחי הוא בין זמן המטרה לזמן המטרה + 16 דקות
            return (currentMins >= targetTotalMins && currentMins < targetTotalMins + 16);
        } catch (Exception e) { return false; }
    }

    /**
     * שולח התראה למשתמש.
     */
    private void sendNotification(String title, String message) {
        NotificationCompat.Builder builder = new NotificationCompat.Builder(this, CHANNEL_ID)
                .setSmallIcon(android.R.drawable.ic_dialog_info)
                .setContentTitle(title)
                .setContentText(message)
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setAutoCancel(true);

        NotificationManager manager = (NotificationManager) getSystemService(Context.NOTIFICATION_SERVICE);
        if (manager != null) {
            manager.notify((int) System.currentTimeMillis(), builder.build());
        }
    }

    /**
     * יוצר ערוץ התראות, הכרחי עבור אנדרואיד 8 (Oreo) ומעלה.
     */
    private void createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            CharSequence name = "Light Schedule Notifications";
            String description = "Notifications for automatic light scheduling";
            int importance = NotificationManager.IMPORTANCE_HIGH;
            NotificationChannel channel = new NotificationChannel(CHANNEL_ID, name, importance);
            channel.setDescription(description);
            NotificationManager notificationManager = getSystemService(NotificationManager.class);
            if (notificationManager != null) {
                notificationManager.createNotificationChannel(channel);
            }
        }
    }

    /**
     * מתודה שמופעלת אם המערכת מחליטה לבטל את המשימה לפני שהסתיימה.
     * @return true אם יש לתזמן מחדש את המשימה.
     */
    @Override
    public boolean onStopJob(JobParameters params) {
        return true; // החזרת true אומרת שכדאי לנסות שוב מאוחר יותר
    }
}