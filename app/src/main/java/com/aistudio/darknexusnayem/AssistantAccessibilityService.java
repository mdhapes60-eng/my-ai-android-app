package com.aistudio.darknexusnayem;
import android.accessibilityservice.AccessibilityService; import android.os.Build; import android.view.accessibility.*;
public class AssistantAccessibilityService extends AccessibilityService {
    public static AssistantAccessibilityService instance;
    @Override public void onServiceConnected() { instance = this; }
    @Override public void onAccessibilityEvent(AccessibilityEvent e) {}
    @Override public void onInterrupt() {}
    public void runGlobal(int code) { if (code == 9 && Build.VERSION.SDK_INT < 28) return; performGlobalAction(code); }
    public String readScreen() { AccessibilityNodeInfo r = getRootInActiveWindow(); if (r == null) return "No screen"; StringBuilder sb = new StringBuilder(); collect(r, sb); return sb.toString(); }
    private void collect(AccessibilityNodeInfo n, StringBuilder sb) { if (n == null || sb.length() > 1500) return; if (n.getText() != null) sb.append(n.getText()).append(" | "); else if (n.getContentDescription() != null) sb.append(n.getContentDescription()).append(" | "); for (int i = 0; i < n.getChildCount(); i++) collect(n.getChild(i), sb); }
    public boolean clickByText(String t) { AccessibilityNodeInfo r = getRootInActiveWindow(); return r != null && clickMatch(r, t.toLowerCase()); }
    private boolean clickMatch(AccessibilityNodeInfo n, String q) { if (n == null) return false; CharSequence t = n.getText(), d = n.getContentDescription(); if ((t != null && t.toString().toLowerCase().contains(q)) || (d != null && d.toString().toLowerCase().contains(q))) { AccessibilityNodeInfo tg = n; while (tg != null && !tg.isClickable()) tg = tg.getParent(); if (tg != null) return tg.performAction(AccessibilityNodeInfo.ACTION_CLICK); } for (int i = 0; i < n.getChildCount(); i++) if (clickMatch(n.getChild(i), q)) return true; return false; }
}