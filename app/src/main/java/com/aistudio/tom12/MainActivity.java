package com.aistudio.tom12;
import android.Manifest;
import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.hardware.camera2.CameraManager;
import android.net.Uri;
import android.os.Bundle;
import android.provider.Settings;
import android.speech.RecognizerIntent;
import android.telephony.SmsManager;
import android.webkit.JavascriptInterface;
import android.webkit.PermissionRequest;
import android.webkit.WebChromeClient;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.Toast;
import java.util.ArrayList;
import java.util.List;

public class MainActivity extends Activity {
    private WebView webView;
    @Override protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        webView = new WebView(this);
        WebSettings ws = webView.getSettings();
        ws.setJavaScriptEnabled(true); ws.setDomStorageEnabled(true); ws.setMediaPlaybackRequiresUserGesture(false);
        webView.setWebViewClient(new WebViewClient());
        webView.setWebChromeClient(new WebChromeClient() {
            @Override public void onPermissionRequest(final PermissionRequest r) { runOnUiThread(() -> r.grant(r.getResources())); }
        });
        webView.addJavascriptInterface(new AndroidBridge(), "AndroidBridge");
        setContentView(webView);
        requestAllRuntimePermissions();
        webView.loadUrl("file:///android_asset/index.html");
    }
    private void requestAllRuntimePermissions() {
        ArrayList<String> list = new ArrayList<>();
        String[] wanted = { Manifest.permission.RECORD_AUDIO, Manifest.permission.CAMERA, Manifest.permission.READ_SMS, Manifest.permission.SEND_SMS };
        for (String p : wanted) if (checkSelfPermission(p) != PackageManager.PERMISSION_GRANTED) list.add(p);
        if (!list.isEmpty()) requestPermissions(list.toArray(new String[0]), 101);
    }
    @Override protected void onActivityResult(int req, int res, Intent data) {
        super.onActivityResult(req, res, data);
        if (req == 202 && res == RESULT_OK && data != null) {
            ArrayList<String> matches = data.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS);
            if (matches != null && !matches.isEmpty()) {
                String safe = matches.get(0).replace("\\", "\\\\").replace("'", "\\'");
                webView.evaluateJavascript("window.onNativeVoiceResult && window.onNativeVoiceResult('" + safe + "')", null);
            }
        }
    }
    public class AndroidBridge {
        @JavascriptInterface public void toast(String msg) { runOnUiThread(() -> Toast.makeText(MainActivity.this, msg, Toast.LENGTH_SHORT).show()); }
        @JavascriptInterface public void requestOverlay() {
            if (!Settings.canDrawOverlays(MainActivity.this)) startActivity(new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:" + getPackageName())));
            else toast("Overlay permission granted!");
        }
        @JavascriptInterface public void startBubble() {
            if (!Settings.canDrawOverlays(MainActivity.this)) { requestOverlay(); return; }
            startService(new Intent(MainActivity.this, FloatingBubbleService.class));
        }
        @JavascriptInterface public void stopBubble() { stopService(new Intent(MainActivity.this, FloatingBubbleService.class)); }
        @JavascriptInterface public void openAccessibility() { startActivity(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)); }
        @JavascriptInterface public void sendSms(String phone, String msg) { SmsManager.getDefault().sendTextMessage(phone, null, msg, null, null); toast("SMS Sent!"); }
        @JavascriptInterface public void toggleFlashlight(boolean on) {
            try {
                CameraManager cm = (CameraManager) getSystemService(Context.CAMERA_SERVICE);
                cm.setTorchMode(cm.getCameraIdList()[0], on);
            } catch (Exception e) { toast("Torch error: " + e.getMessage()); }
        }
        @JavascriptInterface public void launchAppByName(String appName) {
            PackageManager pm = getPackageManager();
            List<ApplicationInfo> apps = pm.getInstalledApplications(0);
            for (ApplicationInfo info : apps) {
                String label = pm.getApplicationLabel(info).toString().toLowerCase();
                if (label.contains(appName.toLowerCase())) {
                    Intent launch = pm.getLaunchIntentForPackage(info.packageName);
                    if (launch != null) { startActivity(launch); return; }
                }
            }
            toast("App not found: " + appName);
        }
        @JavascriptInterface public void startVoiceInput(String lang) {
            Intent i = new Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH);
            i.putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM);
            i.putExtra(RecognizerIntent.EXTRA_LANGUAGE, lang != null ? lang : "bn-BD");
            startActivityForResult(i, 202);
        }
    }
}