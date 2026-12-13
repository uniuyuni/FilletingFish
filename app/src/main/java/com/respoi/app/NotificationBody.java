package com.respoi.app;

import android.app.Notification;
import android.os.Build;
import android.os.Bundle;
import android.text.TextUtils;

final class NotificationBody {
    private NotificationBody() {}

    static String fullText(Notification notification, String fallback) {
        Bundle extras = notification.extras;
        if (extras == null) return fallback;

        String messages = messageText(extras);
        if (!messages.isEmpty()) return messages;

        CharSequence[] lines = extras.getCharSequenceArray(Notification.EXTRA_TEXT_LINES);
        if (lines != null) {
            StringBuilder text = new StringBuilder();
            for (CharSequence line : lines) appendLine(text, line);
            if (text.length() > 0) return text.toString();
        }

        CharSequence bigText = extras.getCharSequence(Notification.EXTRA_BIG_TEXT);
        if (!TextUtils.isEmpty(bigText)) return bigText.toString();
        CharSequence text = extras.getCharSequence(Notification.EXTRA_TEXT);
        return TextUtils.isEmpty(text) ? fallback : text.toString();
    }

    @SuppressWarnings("deprecation")
    private static String messageText(Bundle extras) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) return "";
        StringBuilder text = new StringBuilder();
        try {
            android.os.Parcelable[] messages = extras.getParcelableArray(Notification.EXTRA_MESSAGES);
            if (messages != null) {
                for (Notification.MessagingStyle.Message message :
                        Notification.MessagingStyle.Message.getMessagesFromBundleArray(messages)) {
                    appendLine(text, message.getText());
                }
            }
        } catch (RuntimeException malformedMessages) {
            // Some apps provide incomplete message records; fall back to the notification text.
            return "";
        }
        return text.toString();
    }

    private static void appendLine(StringBuilder text, CharSequence line) {
        if (TextUtils.isEmpty(line)) return;
        if (text.length() > 0) text.append('\n');
        text.append(line);
    }
}
