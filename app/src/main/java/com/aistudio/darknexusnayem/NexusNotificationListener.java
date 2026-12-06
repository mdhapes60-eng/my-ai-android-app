package com.aistudio.darknexusnayem;
import android.os.Bundle;
import android.service.notification.NotificationListenerService;
import android.service.notification.StatusBarNotification;
public class NexusNotificationListener extends NotificationListenerService {
    @Override public void onNotificationPosted(StatusBarNotification sbn) {
        if (!MainActivity.readNotifsEnabled || sbn == null) return;
        if (sbn.getPackageName().equals(getPackageName())) return;
        Bundle extras = sbn.getNotification().extras;
        if (extras == null) return;
        CharSequence t = extras.getCharSequence("android.title"), txt = extras.getCharSequence("android.text");
        String title = t != null ? t.toString() : "", body = txt != null ? txt.toString() : "";
        if (title.isEmpty() && body.isEmpty()) return;
        if (MainActivity.activeInstance != null) MainActivity.activeInstance.speakNotification("নতুন নোটিফিকেশন: " + title + "। " + body);
    }
}