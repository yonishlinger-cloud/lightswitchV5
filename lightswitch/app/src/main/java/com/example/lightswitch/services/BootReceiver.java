package com.example.lightswitch.services;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import com.example.lightswitch.utils.JobSchedulerHelper;

/**
 * BroadcastReceiver שמזהה את סיום האתחול של המכשיר.
 * תפקידו להבטיח שהמשימה המתוזמנת (Job) תופעל מחדש גם אם המכשיר כבה והודלק.
 */
public class BootReceiver extends BroadcastReceiver {
    @Override
    public void onReceive(Context context, Intent intent) {
        // בדיקה האם האירוע שהתקבל הוא אכן סיום אתחול המכשיר
        if (Intent.ACTION_BOOT_COMPLETED.equals(intent.getAction())) {
            // קריאה למתודה שתתזמן מחדש את המשימה המחזורית לבדיקת התאורה
            JobSchedulerHelper.scheduleJob(context);
        }
    }
}