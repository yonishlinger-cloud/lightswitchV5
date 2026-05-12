package com.example.lightswitch.utils;

import android.app.job.JobInfo;
import android.app.job.JobScheduler;
import android.content.ComponentName;
import android.content.Context;
import com.example.lightswitch.services.LightJobService;

/**
 * מחלקת עזר לניהול תזמון משימות רקע במערכת האנדרואיד.
 */
public class JobSchedulerHelper {
    private static final int JOB_ID = 1001; // מזהה ייחודי למשימה במערכת

    /**
     * קביעת משימה מחזורית שתרוץ ברקע.
     */
    public static void scheduleJob(Context context) {
        // הגדרת הרכיב שירוץ (Service)
        ComponentName componentName = new ComponentName(context, LightJobService.class);
        
        // הגדרת פרמטרי המשימה:
        // מינימום 15 דקות בין ריצה לריצה (מגבלת מערכת)
        // דרישה לחיבור רשת פעיל
        JobInfo.Builder builder = new JobInfo.Builder(JOB_ID, componentName)
                .setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY) // דורש חיבור אינטרנט כלשהו
                .setPersisted(false) // האם המשימה תישמר גם לאחר הפעלה מחדש של המכשיר
                .setPeriodic(15 * 60 * 1000); // תזמון מחזורי של 15 דקות

        JobScheduler scheduler = (JobScheduler) context.getSystemService(Context.JOB_SCHEDULER_SERVICE);
        if (scheduler != null) {
            // בדיקה האם המשימה כבר קיימת כדי למנוע כפילויות
            boolean isScheduled = false;
            for (JobInfo jobInfo : scheduler.getAllPendingJobs()) {
                if (jobInfo.getId() == JOB_ID) {
                    isScheduled = true;
                    break;
                }
            }
            
            // אם המשימה לא מתוזמנת, מתזמנים אותה
            if (!isScheduled) {
                scheduler.schedule(builder.build());
            }
        }
    }

    /**
     * ביטול המשימה המתוזמנת.
     */
    public static void cancelJob(Context context) {
        JobScheduler scheduler = (JobScheduler) context.getSystemService(Context.JOB_SCHEDULER_SERVICE);
        if (scheduler != null) {
            scheduler.cancel(JOB_ID); // ביטול לפי ה-ID הייחודי
        }
    }
}