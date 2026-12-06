package com.aistudio.darknexusnayem;
import android.app.*; import android.content.Intent; import android.os.*;
public class CallForegroundService extends Service {
    @Override public IBinder onBind(Intent i) { return null; }
    @Override public int onStartCommand(Intent intent, int flags, int startId) {
        if (Build.VERSION.SDK_INT >= 26) {
            NotificationChannel ch = new NotificationChannel("maya_call", "Live Call", NotificationManager.IMPORTANCE_LOW);
            ((NotificationManager) getSystemService(NOTIFICATION_SERVICE)).createNotificationChannel(ch);
            Notification n = new Notification.Builder(this, "maya_call").setContentTitle("লাইভ কল চলছে").setContentText("ব্যাকগ্রাউন্ডে শুনছে...").setSmallIcon(android.R.drawable.ic_btn_speak_now).build();
            startForeground(1001, n);
        } return START_STICKY;
    }
}