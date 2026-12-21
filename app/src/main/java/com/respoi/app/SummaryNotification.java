package com.respoi.app;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.service.notification.StatusBarNotification;
import android.view.View;
import android.widget.RemoteViews;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.Map;

import org.json.JSONObject;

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

    private static String appName(Context context, String pkg) {
        String fallback = pkg.isEmpty() ? "不明なアプリ" : pkg;
        PackageManager packageManager = context.getPackageManager();
        try {
            String name = packageManager.getApplicationLabel(packageManager.getApplicationInfo(pkg, 0)).toString();
            return name.trim().isEmpty() ? fallback : name;
        } catch (PackageManager.NameNotFoundException ignored) {
            return fallback;
        }
    }

    static synchronized void update(Context context, boolean newArrival) {
        try {
            updateInternal(context, newArrival);
        } catch (RuntimeException e) {
            android.util.Log.w("FilletingFish", "Could not update summary notification", e);
        }
    }

    private static void updateInternal(Context context, boolean newArrival) {
        NotificationManager manager = context.getSystemService(NotificationManager.class);
        if (!newArrival && !isActive(manager)) return;
        int count = 0;
        Map<String, Integer> counts = new HashMap<>();
        for (String id : Store.prefs(context).getAll().keySet()) {
            if (HistoryCleanup.isMarker(id)) continue;
            JSONObject record = Store.get(context, id);
            if ("new".equals(record.optString("state"))) {
                count++;
                String pkg = record.optString("pkg", "");
                counts.put(pkg, counts.getOrDefault(pkg, 0) + 1);
            }
        }
        if (count == 0) {
            manager.cancel(TAG, ID);
            return;
        }
        if (!available(context)) return;
        PendingIntent open = PendingIntent.getActivity(context, 30002,
                new Intent(context, MainActivity.class).setAction("com.respoi.app.OPEN_SUMMARY")
                        .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP),
                PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
        ArrayList<String> packages = new ArrayList<>(counts.keySet());
        Collections.sort(packages);
        RemoteViews expanded = new RemoteViews(context.getPackageName(), R.layout.summary_expanded);
        expanded.setTextViewText(R.id.summary_title, "新着 " + count + "件");
        float fontScale = context.getResources().getConfiguration().fontScale;
        int rows = 3;
        if (fontScale >= 1.6f) {
            rows = 1;
        } else if (fontScale >= 1.3f) {
            rows = 2;
        }
        int shown = Math.min(packages.size(), rows * 2);
        for (int i = 0; i < shown; i += 2) {
            RemoteViews row = new RemoteViews(context.getPackageName(), R.layout.summary_row);
            String left = packages.get(i);
            row.setTextViewText(R.id.summary_left, appName(context, left));
            row.setTextViewText(R.id.summary_left_count, " " + counts.get(left) + "件 ");
            if (i + 1 < shown) {
                String right = packages.get(i + 1);
                row.setTextViewText(R.id.summary_right, appName(context, right));
                row.setTextViewText(R.id.summary_right_count, " " + counts.get(right) + "件");
            }
            expanded.addView(R.id.summary_rows, row);
        }
        if (packages.size() > shown) {
            expanded.setTextViewText(R.id.summary_overflow, "ほか " + (packages.size() - shown) + "アプリ");
        } else {
            expanded.setViewVisibility(R.id.summary_overflow, View.GONE);
        }
        if (!newArrival && !isActive(manager)) return;
        manager.notify(TAG, ID, new Notification.Builder(context, CHANNEL)
                    .setSmallIcon(android.R.drawable.ic_dialog_email)
                    .setContentTitle("Filleting Fish")
                    .setContentText("新着 " + count + "件")
                    .setCustomBigContentView(expanded)
                    .setContentIntent(open).setAutoCancel(true)
                    .setOnlyAlertOnce(true).setVisibility(Notification.VISIBILITY_PRIVATE).build());
    }

    private static boolean isActive(NotificationManager manager) {
        for (StatusBarNotification notification : manager.getActiveNotifications()) {
            if (ID == notification.getId() && TAG.equals(notification.getTag())) return true;
        }
        return false;
    }
}
