package com.respoi.app;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.service.notification.StatusBarNotification;

final class SummaryNotification {
    static final String CHANNEL = "inbox_summary";
    private static final String TAG = "inbox_summary";
    private static final int ID = 30002;

    static void ensureChannel(Context context) {
        context.getSystemService(NotificationManager.class).createNotificationChannel(
                new NotificationChannel(CHANNEL, "新着の集約通知", NotificationManager.IMPORTANCE_DEFAULT));
    }

    static boolean available(Context context) {
        ensureChannel(context);
        NotificationManager manager = context.getSystemService(NotificationManager.class);
        return manager.areNotificationsEnabled()
                && manager.getNotificationChannel(CHANNEL).getImportance() != NotificationManager.IMPORTANCE_NONE;
    }

    static synchronized void update(Context context, boolean newArrival) {
        NotificationManager manager = context.getSystemService(NotificationManager.class);
        int count = 0;
        for (String id : Store.prefs(context).getAll().keySet()) {
            if ("new".equals(Store.get(context, id).optString("state"))) count++;
        }
        if (count == 0) {
            manager.cancel(TAG, ID);
            return;
        }
        if (!newArrival) {
            boolean active = false;
            for (StatusBarNotification notification : manager.getActiveNotifications()) {
                if (ID == notification.getId() && TAG.equals(notification.getTag())) active = true;
            }
            if (!active) return;
        }
        if (!available(context)) return;
        PendingIntent open = PendingIntent.getActivity(context, 30002,
                new Intent(context, MainActivity.class).setAction("com.respoi.app.OPEN_SUMMARY")
                        .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP),
                PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
        try {
            manager.notify(TAG, ID, new Notification.Builder(context, CHANNEL)
                    .setSmallIcon(android.R.drawable.ic_dialog_email)
                    .setContentTitle("Filleting Fish")
                    .setContentText("新着 " + count + "件")
                    .setContentIntent(open).setAutoCancel(true)
                    .setOnlyAlertOnce(true).setVisibility(Notification.VISIBILITY_PRIVATE).build());
        } catch (RuntimeException e) {
            android.util.Log.w("FilletingFish", "Could not show summary notification", e);
        }
    }
}
