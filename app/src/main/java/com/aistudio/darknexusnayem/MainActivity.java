package com.aistudio.darknexusnayem;
import android.Manifest; import android.app.Activity; import android.content.Context; import android.content.Intent;
import android.content.pm.ApplicationInfo; import android.content.pm.PackageManager; import android.hardware.camera2.CameraManager;
import android.net.Uri; import android.os.Bundle; import android.provider.Settings; import android.speech.*;
import android.speech.tts.TextToSpeech; import android.telephony.SmsManager; import android.webkit.*; import android.widget.Toast; import java.util.*;
public class MainActivity extends Activity {
    private WebView webView; private ValueCallback<Uri[]> filePathCallback; private TextToSpeech tts; private SpeechRecognizer sr;
    @Override protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        tts = new TextToSpeech(this, s -> { if (s == TextToSpeech.SUCCESS) tts.setLanguage(new Locale("bn", "BD")); });
        sr = SpeechRecognizer.createSpeechRecognizer(this);
        sr.setRecognitionListener(new RecognitionListener() {
            @Override public void onReadyForSpeech(Bundle b) {}
            @Override public void onBeginningOfSpeech() {}
            @Override public void onRmsChanged(float v) {}
            @Override public void onBufferReceived(byte[] b) {}
            @Override public void onEndOfSpeech() {}
            @Override public void onPartialResults(Bundle b) {}
            @Override public void onEvent(int t, Bundle b) {}
            @Override public void onError(int e) { runOnUiThread(() -> webView.evaluateJavascript("window.onNativeVoiceError && window.onNativeVoiceError()", null)); }
            @Override public void onResults(Bundle r) {
                ArrayList<String> m = r.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION);
                if (m != null && !m.isEmpty()) {
                    String safe = m.get(0).replace("\\", "\\\\").replace("'", "\\'");
                    runOnUiThread(() -> webView.evaluateJavascript("window.onNativeVoiceResult && window.onNativeVoiceResult('" + safe + "')", null));
                }
            }
        });
        webView = new WebView(this); WebSettings ws = webView.getSettings();
        ws.setJavaScriptEnabled(true); ws.setDomStorageEnabled(true); ws.setMediaPlaybackRequiresUserGesture(false); ws.setAllowFileAccess(true);
        webView.setWebViewClient(new WebViewClient());
        webView.setWebChromeClient(new WebChromeClient() {
            @Override public void onPermissionRequest(final PermissionRequest r) { runOnUiThread(() -> r.grant(r.getResources())); }
            @Override public boolean onShowFileChooser(WebView wv, ValueCallback<Uri[]> cb, FileChooserParams p) { filePathCallback = cb; startActivityForResult(p.createIntent(), 303); return true; }
        });
        webView.addJavascriptInterface(new AndroidBridge(), "AndroidBridge"); setContentView(webView);
        requestAllRuntimePermissions(); webView.loadUrl("file:///android_asset/index.html");
    }
    private void requestAllRuntimePermissions() {
        ArrayList<String> list = new ArrayList<>();
        String[] wanted = { Manifest.permission.RECORD_AUDIO, Manifest.permission.CAMERA, Manifest.permission.READ_SMS, Manifest.permission.SEND_SMS };
        for (String p : wanted) if (checkSelfPermission(p) != PackageManager.PERMISSION_GRANTED) list.add(p);
        if (!list.isEmpty()) requestPermissions(list.toArray(new String[0]), 101);
    }
    @Override protected void onActivityResult(int req, int res, Intent data) {
        super.onActivityResult(req, res, data);
        if (req == 303 && filePathCallback != null) { filePathCallback.onReceiveValue(WebChromeClient.FileChooserParams.parseResult(res, data)); filePathCallback = null; }
    }
    @Override protected void onDestroy() { super.onDestroy(); if (sr != null) sr.destroy(); if (tts != null) tts.shutdown(); }
    public class AndroidBridge {
        @JavascriptInterface public void toast(String msg) { runOnUiThread(() -> Toast.makeText(MainActivity.this, msg, Toast.LENGTH_SHORT).show()); }
        @JavascriptInterface public void speakText(String txt, String lang) { if (tts != null) { tts.setLanguage(lang != null && lang.startsWith("en") ? Locale.US : new Locale("bn", "BD")); tts.speak(txt, TextToSpeech.QUEUE_FLUSH, null, "tts1"); } }
        @JavascriptInterface public void stopSpeak() { if (tts != null) tts.stop(); }
        @JavascriptInterface public void requestOverlay() { if (!Settings.canDrawOverlays(MainActivity.this)) startActivity(new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:" + getPackageName()))); else toast("Overlay permission granted!"); }
        @JavascriptInterface public void startBubble() { if (!Settings.canDrawOverlays(MainActivity.this)) { requestOverlay(); return; } startService(new Intent(MainActivity.this, FloatingBubbleService.class)); }
        @JavascriptInterface public void stopBubble() { stopService(new Intent(MainActivity.this, FloatingBubbleService.class)); }
        @JavascriptInterface public void openAccessibility() { startActivity(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)); }
        @JavascriptInterface public void doGlobalAction(int code) { if (AssistantAccessibilityService.instance != null) AssistantAccessibilityService.instance.runGlobal(code); else openAccessibility(); }
        @JavascriptInterface public void dialPhone(String num) { startActivity(new Intent(Intent.ACTION_DIAL, Uri.parse("tel:" + num))); }
        @JavascriptInterface public void sendSms(String phone, String msg) { SmsManager.getDefault().sendTextMessage(phone, null, msg, null, null); toast("SMS Sent!"); }
        @JavascriptInterface public void toggleFlashlight(boolean on) { try { CameraManager cm = (CameraManager) getSystemService(Context.CAMERA_SERVICE); cm.setTorchMode(cm.getCameraIdList()[0], on); } catch (Exception e) { toast("Torch error: " + e.getMessage()); } }
        @JavascriptInterface public void launchAppByName(String appName) { PackageManager pm = getPackageManager(); for (ApplicationInfo info : pm.getInstalledApplications(0)) { if (pm.getApplicationLabel(info).toString().toLowerCase().contains(appName.toLowerCase())) { Intent l = pm.getLaunchIntentForPackage(info.packageName); if (l != null) { startActivity(l); return; } } } toast("App not found: " + appName); }
        @JavascriptInterface public void startVoiceInput(String lang) {
            runOnUiThread(() -> {
                Intent i = new Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH);
                i.putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM);
                i.putExtra(RecognizerIntent.EXTRA_LANGUAGE, lang != null ? lang : "bn-BD");
                sr.startListening(i);
            });
        }
    }
}