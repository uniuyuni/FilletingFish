package com.respoi.app;

import android.app.Notification;
import android.app.PendingIntent;
import android.os.Build;
import android.os.Bundle;
import android.text.format.DateFormat;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;

final class NotificationDiagnostics {
    private static final int MAX_ENTRIES = 60;
    private static final Pattern HTTPS_CANDIDATE = Pattern.compile("(?i)https://[^\\s<>]+");
    private static final ArrayDeque<String> entries = new ArrayDeque<>();
    private static boolean enabled;

    private NotificationDiagnostics() {}

    static synchronized boolean isEnabled() {
        return enabled;
    }

    static synchronized void setEnabled(boolean value) {
        enabled = value;
    }

    static synchronized void clear() {
        entries.clear();
    }

    static synchronized List<String> snapshot() {
        return new ArrayList<>(entries);
    }

    static synchronized void record(String sourcePackage, Notification notification) {
        if (!enabled) return;
        Bundle extras = notification.extras;
        PendingIntent target = notification.contentIntent;
        String type = "なし";
        if (target != null) {
            if (Build.VERSION.SDK_INT < 31) type = "あり（種別不明）";
            else if (target.isActivity()) type = "Activity";
            else if (target.isBroadcast()) type = "Broadcast";
            else if (target.isForegroundService()) type = "Foreground service";
            else if (target.isService()) type = "Service";
            else type = "あり（その他）";
        }
        String creator = target == null ? null : target.getCreatorPackage();
        String creatorStatus = creator == null ? "不明" : sourcePackage.equals(creator) ? "通知元と同じ" : "通知元と異なる";
        String locus = Build.VERSION.SDK_INT >= 29
                ? presence(notification.getLocusId() != null) : "取得不可";
        boolean hasLink = hasHttps(extras, Notification.EXTRA_TITLE)
                || hasHttps(extras, Notification.EXTRA_TEXT)
                || hasHttps(extras, Notification.EXTRA_BIG_TEXT);
        String time = DateFormat.format("MM/dd HH:mm:ss", System.currentTimeMillis()).toString();
        entries.addFirst(time + "  " + sourcePackage
                + "\n起動: " + type + " · 作成元: " + creatorStatus
                + "\nショートカットID: " + presence(notification.getShortcutId() != null)
                + " · Locus ID: " + locus
                + "\n会話タイトル: " + presence(extras != null && extras.containsKey(Notification.EXTRA_CONVERSATION_TITLE))
                + " · HTTPS 候補: " + presence(hasLink));
        if (entries.size() > MAX_ENTRIES) entries.removeLast();
    }

    private static String presence(boolean present) {
        return present ? "あり" : "なし";
    }

    private static boolean hasHttps(Bundle extras, String key) {
        CharSequence value = extras == null ? null : extras.getCharSequence(key);
        return value != null && HTTPS_CANDIDATE.matcher(value).find();
    }
}
