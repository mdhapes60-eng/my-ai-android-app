package com.aistudio.darknexusnayem;
import android.app.Service; import android.content.Intent; import android.graphics.*; import android.graphics.drawable.GradientDrawable;
import android.os.*; import android.view.*; import android.widget.TextView;
public class FloatingBubbleService extends Service {
    public static FloatingBubbleService instance; private WindowManager wm; private TextView bubble; private WindowManager.LayoutParams params; private GradientDrawable bg;
    private Handler animHandler = new Handler(Looper.getMainLooper()); private int pulseIdx = 0;
    private final int[] ELECTRIC = { Color.parseColor("#00F5FF"), Color.parseColor("#EC4899"), Color.parseColor("#FACC15"), Color.parseColor("#8B5CF6") };
    @Override public IBinder onBind(Intent i) { return null; }
    @Override public void onCreate() {
        super.onCreate(); instance = this; wm = (WindowManager) getSystemService(WINDOW_SERVICE);
        bubble = new TextView(this); bubble.setText("⚡"); bubble.setTextSize(22); bubble.setGravity(Gravity.CENTER); bubble.setAlpha(0.75f);
        bg = new GradientDrawable(); bg.setShape(GradientDrawable.OVAL); bg.setColor(Color.parseColor("#66EC4899")); bg.setStroke(5, ELECTRIC[0]); bubble.setBackground(bg);
        int type = Build.VERSION.SDK_INT >= Build.VERSION_CODES.O ? WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY : WindowManager.LayoutParams.TYPE_PHONE;
        params = new WindowManager.LayoutParams(120, 120, type, WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE, PixelFormat.TRANSLUCENT);
        params.gravity = Gravity.TOP | Gravity.START; params.x = 40; params.y = 280;
        bubble.setOnTouchListener(new View.OnTouchListener() {
            int initX, initY; float touchX, touchY;
            @Override public boolean onTouch(View v, MotionEvent e) {
                if (e.getAction() == MotionEvent.ACTION_DOWN) { initX = params.x; initY = params.y; touchX = e.getRawX(); touchY = e.getRawY(); return true; }
                if (e.getAction() == MotionEvent.ACTION_MOVE) { params.x = initX + (int)(e.getRawX() - touchX); params.y = initY + (int)(e.getRawY() - touchY); wm.updateViewLayout(bubble, params); return true; }
                if (e.getAction() == MotionEvent.ACTION_UP && Math.abs(e.getRawX() - touchX) < 12 && Math.abs(e.getRawY() - touchY) < 12) { Intent i = new Intent(FloatingBubbleService.this, MainActivity.class); i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_SINGLE_TOP); startActivity(i); return true; } return false;
            }
        }); wm.addView(bubble, params);
        animHandler.postDelayed(new Runnable() { @Override public void run() { if (bg != null && bubble != null) { pulseIdx = (pulseIdx + 1) % ELECTRIC.length; bg.setStroke(pulseIdx % 2 == 0 ? 7 : 4, ELECTRIC[pulseIdx]); bubble.invalidate(); animHandler.postDelayed(this, 260); } } }, 260);
    }
    public void setOrbColor(String mode) { if (bg == null || bubble == null) return; bubble.post(() -> { if ("listening".equals(mode)) bg.setColor(Color.parseColor("#6610B981")); else if ("speaking".equals(mode)) bg.setColor(Color.parseColor("#66EC4899")); else bg.setColor(Color.parseColor("#558B5CF6")); }); }
    @Override public void onDestroy() { super.onDestroy(); instance = null; animHandler.removeCallbacksAndMessages(null); if (bubble != null && wm != null) wm.removeView(bubble); }
}