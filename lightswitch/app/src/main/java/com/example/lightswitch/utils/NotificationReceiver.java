package com.example.lightswitch.utils;

import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.os.Build;
import android.widget.Toast;
import androidx.core.app.NotificationCompat;
import com.example.lightswitch.R;

public class NotificationReceiver extends BroadcastReceiver {

    private static final String CHANNEL_ID = "lightswitch_channel";

    @Override
    public void onReceive(Context context, Intent intent) {
        if (intent != null && "com.example.lightswitch.ACTION_STATUS_UPDATE".equals(intent.getAction())) {
            String message = intent.getStringExtra("message");
            
            if (message != null) {
                // Show a Toast message for immediate feedback
                Toast.makeText(context, message, Toast.LENGTH_SHORT).show();
                
                // Also send a system notification
                sendNotification(context, message);
            }
        }
    }

    private void sendNotification(Context context, String message) {
        NotificationManager notificationManager = (NotificationManager) context.getSystemService(Context.NOTIFICATION_SERVICE);

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            NotificationChannel channel = new NotificationChannel(CHANNEL_ID, "Status Update", NotificationManager.IMPORTANCE_DEFAULT);
            notificationManager.createNotificationChannel(channel);
        }

        NotificationCompat.Builder builder = new NotificationCompat.Builder(context, CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_app_logo)
                .setContentTitle("LightSwitch Update")
                .setContentText(message)
                .setPriority(NotificationCompat.PRIORITY_DEFAULT)
                .setAutoCancel(true);

        notificationManager.notify((int) System.currentTimeMillis(), builder.build());
    }
}