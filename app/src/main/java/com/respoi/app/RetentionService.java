package com.respoi.app;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ServiceInfo;
import android.os.Build;
import android.os.IBinder;
import android.util.Log;

/** Keeps notification actions in the listener's process while the experiment is running. */
public final class RetentionService extends Service {
    static final String CHANNEL = "retention_experiment";
    private static final int NOTIFICATION_ID = 30001;
    private static volatile boolean running;

    static boolean isRunning() {
        return running;
    }

    static void ensureChannel(Context context) {
        context.getSystemService(NotificationManager.class).createNotificationChannel(
                new NotificationChannel(CHANNEL, "通知管理の常駐実験", NotificationManager.IMPORTANCE_LOW));
    }

    /** Call while an activity is visible. */
    static boolean start(Context context) {
        try {
            context.startForegroundService(new Intent(context, RetentionService.class));
            return true;
        } catch (RuntimeException e) {
            Log.w("FilletingFish", "Could not start retention experiment", e);
            return false;
        }
    }

    static void stop(Context context) {
        context.stopService(new Intent(context, RetentionService.class));
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        try {
            ensureChannel(this);
            PendingIntent open = PendingIntent.getActivity(this, 0,
                    new Intent(this, MainActivity.class),
                    PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
            Notification notification = new Notification.Builder(this, CHANNEL)
                    .setSmallIcon(android.R.drawable.ic_dialog_info)
                    .setContentTitle("Filleting Fish")
                    .setContentText("通知の開き先を保持中")
                    .setContentIntent(open)
                    .setOngoing(true)
                    .build();
            if (Build.VERSION.SDK_INT >= 34) {
                startForeground(NOTIFICATION_ID, notification,
                        ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE);
            } else {
                startForeground(NOTIFICATION_ID, notification);
            }
            running = true;
            return START_STICKY;
        } catch (RuntimeException e) {
            Log.w("FilletingFish", "Could not enter foreground for retention experiment", e);
            running = false;
            stopSelf();
            return START_NOT_STICKY;
        }
    }

    @Override
    public void onDestroy() {
        running = false;
        super.onDestroy();
    }

    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }
}
