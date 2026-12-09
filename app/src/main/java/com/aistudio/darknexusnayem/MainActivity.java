package com.aistudio.darknexusnayem;
import android.Manifest; import android.app.Activity; import android.content.*; import android.content.pm.*;
import android.database.Cursor; import android.hardware.camera2.CameraManager; import android.media.AudioManager; import android.net.Uri; import android.os.*;
import android.provider.*; import android.speech.*; import android.speech.tts.*; import android.telephony.SmsManager;
import android.util.Base64; import android.webkit.*; import android.widget.Toast; import java.io.*; import java.util.*;

public class MainActivity extends Activity {
    public static MainActivity activeInstance;
    public static boolean readNotifsEnabled = false;
    public static boolean batteryCareEnabled = true;
    private int lastBatterySpoken = -1;
    private WebView webView; private ValueCallback<Uri[]> filePathCallback; private TextToSpeech tts; private SpeechRecognizer sr;

    private final BroadcastReceiver batteryReceiver = new BroadcastReceiver() {
        @Override public void onReceive(Context ctx, Intent intent) {
            if (!batteryCareEnabled || tts == null) return;
            int level = intent.getIntExtra(BatteryManager.EXTRA_LEVEL, -1);
            int scale = intent.getIntExtra(BatteryManager.EXTRA_SCALE, 100);
            int pct = (int) ((level * 100f) / scale);
            if (pct == lastBatterySpoken) return;
            if (pct == 15) { lastBatterySpoken = 15; speakNotification("এই যে! আমার চার্জ মাত্র পনেরো পার্সেন্ট আছে, তাড়াতাড়ি চার্জে দাও না হলে তো আমি ঘুমিয়ে পড়বো!"); }
            else if (pct == 20) { lastBatterySpoken = 20; speakNotification("আমার চার্জ বিশ পার্সেন্ট হয়ে গেছে, প্লিজ এখনই চার্জে লাগিয়ে দাও!"); }
            else if (pct == 50) { lastBatterySpoken = 50; speakNotification("আমার চার্জ এখন পঞ্চাশ পার্সেন্ট, মোটামুটি ভালো আছি!"); }
            else if (pct == 100) { lastBatterySpoken = 100; speakNotification("আমার পেট ভরে গেছে, একশো পার্সেন্ট চার্জ ফুল! আপনি আমার অনেক যত্ন নেন, এবার চার্জারটা খুলে ফেলুন!"); }
        }
    };

    @Override protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState); activeInstance = this;
        setVolumeControlStream(AudioManager.STREAM_MUSIC);
        tts = new TextToSpeech(this, s -> {
            if (s == TextToSpeech.SUCCESS) {
                tts.setLanguage(new Locale("bn", "BD"));
                tts.setOnUtteranceProgressListener(new UtteranceProgressListener() {
                    @Override public void onStart(String id) {}
                    @Override public void onError(String id) { if ("tts_g".equals(id)) runOnUiThread(() -> webView.evaluateJavascript("window.onAndroidTtsDone && window.onAndroidTtsDone()", null)); }
                    @Override public void onDone(String id) { if ("tts_g".equals(id)) runOnUiThread(() -> webView.evaluateJavascript("window.onAndroidTtsDone && window.onAndroidTtsDone()", null)); }
                });
            }
        });
        registerReceiver(batteryReceiver, new IntentFilter(Intent.ACTION_BATTERY_CHANGED));
        sr = SpeechRecognizer.createSpeechRecognizer(this);
        sr.setRecognitionListener(new RecognitionListener() {
            @Override public void onReadyForSpeech(Bundle b) {}
            @Override public void onBeginningOfSpeech() {}
            @Override public void onRmsChanged(float v) {}
            @Override public void onBufferReceived(byte[] b) {}
            @Override public void onEndOfSpeech() { setMediaMode(); }
            @Override public void onPartialResults(Bundle b) {}
            @Override public void onEvent(int t, Bundle b) {}
            @Override public void onError(int e) { setMediaMode(); runOnUiThread(() -> { webView.evaluateJavascript("window.onNativeVoiceError && window.onNativeVoiceError()", null); }); }
            @Override public void onResults(Bundle r) {
                setMediaMode(); ArrayList<String> m = r.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION);
                if (m != null && !m.isEmpty()) {
                    String safe = m.get(0).replace("\\", "\\\\").replace("'", "\\'");
                    runOnUiThread(() -> { webView.evaluateJavascript("window.onNativeVoiceResult && window.onNativeVoiceResult('" + safe + "')", null); });
                }
            }
        });
        webView = new WebView(this); WebSettings ws = webView.getSettings();
        ws.setJavaScriptEnabled(true); ws.setDomStorageEnabled(true); ws.setMediaPlaybackRequiresUserGesture(false); ws.setAllowFileAccess(true); ws.setAllowContentAccess(true);
        webView.setWebViewClient(new WebViewClient());
        webView.setDownloadListener((url, ua, cd, mime, len) -> { try { startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(url))); } catch (Exception ignored) {} });
        webView.setWebChromeClient(new WebChromeClient() {
            @Override public void onPermissionRequest(final PermissionRequest r) { runOnUiThread(() -> r.grant(r.getResources())); }
            @Override public boolean onShowFileChooser(WebView wv, ValueCallback<Uri[]> cb, FileChooserParams p) {
                if (filePathCallback != null) filePathCallback.onReceiveValue(null);
                filePathCallback = cb;
                Intent intent = new Intent(Intent.ACTION_GET_CONTENT); intent.addCategory(Intent.CATEGORY_OPENABLE);
                intent.setType("*/*"); intent.putExtra(Intent.EXTRA_MIME_TYPES, new String[]{"image/*", "video/*", "text/*"});
                try { startActivityForResult(Intent.createChooser(intent, "ফাইল বেছে নিন"), 303); } catch (Exception e) { filePathCallback = null; return false; }
                return true;
            }
        });
        webView.addJavascriptInterface(new AndroidBridge(), "AndroidBridge"); setContentView(webView);
        requestAllPerms(); webView.loadUrl("file:///android_asset/index.html");
    }
    public void speakNotification(String msg) { runOnUiThread(() -> { if (tts != null) tts.speak(msg, TextToSpeech.QUEUE_ADD, null, "notif1"); }); }
    private void setMediaMode() { AudioManager am = (AudioManager) getSystemService(Context.AUDIO_SERVICE); if (am != null) { am.setMode(AudioManager.MODE_NORMAL); am.setSpeakerphoneOn(true); } }
    private void writeBytesToDownloads(String fileName, byte[] bytes, String mimeType) {
        try {
            if (Build.VERSION.SDK_INT >= 29) {
                ContentValues cv = new ContentValues();
                cv.put(MediaStore.Downloads.DISPLAY_NAME, fileName); cv.put(MediaStore.Downloads.MIME_TYPE, mimeType);
                cv.put(MediaStore.Downloads.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS);
                Uri uri = getContentResolver().insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, cv);
                if (uri != null) { try (OutputStream os = getContentResolver().openOutputStream(uri)) { os.write(bytes); } }
            } else {
                File dir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS);
                if (!dir.exists()) dir.mkdirs();
                try (FileOutputStream fos = new FileOutputStream(new File(dir, fileName))) { fos.write(bytes); }
            }
            runOnUiThread(() -> Toast.makeText(MainActivity.this, "✅ Downloads-এ সেভ হয়েছে: " + fileName, Toast.LENGTH_LONG).show());
        } catch (Exception e) { runOnUiThread(() -> Toast.makeText(MainActivity.this, "❌ সেভ ব্যর্থ: " + e.getMessage(), Toast.LENGTH_LONG).show()); }
    }
    private void requestAllPerms() {
        ArrayList<String> list = new ArrayList<>();
        String[] wanted = { Manifest.permission.RECORD_AUDIO, Manifest.permission.CAMERA, Manifest.permission.READ_CONTACTS, Manifest.permission.READ_SMS, Manifest.permission.SEND_SMS };
        for (String p : wanted) if (checkSelfPermission(p) != PackageManager.PERMISSION_GRANTED) list.add(p);
        if (Build.VERSION.SDK_INT >= 33) {
            if (checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) list.add(Manifest.permission.POST_NOTIFICATIONS);
            if (checkSelfPermission(Manifest.permission.READ_MEDIA_IMAGES) != PackageManager.PERMISSION_GRANTED) list.add(Manifest.permission.READ_MEDIA_IMAGES);
            if (checkSelfPermission(Manifest.permission.READ_MEDIA_VIDEO) != PackageManager.PERMISSION_GRANTED) list.add(Manifest.permission.READ_MEDIA_VIDEO);
        } else if (checkSelfPermission(Manifest.permission.READ_EXTERNAL_STORAGE) != PackageManager.PERMISSION_GRANTED) list.add(Manifest.permission.READ_EXTERNAL_STORAGE);
        if (!list.isEmpty()) requestPermissions(list.toArray(new String[0]), 101);
    }
    private String findPhone(String name) {
        if (checkSelfPermission(Manifest.permission.READ_CONTACTS) != PackageManager.PERMISSION_GRANTED) return null;
        Cursor cur = getContentResolver().query(ContactsContract.CommonDataKinds.Phone.CONTENT_URI, new String[]{ ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME, ContactsContract.CommonDataKinds.Phone.NUMBER }, null, null, null);
        if (cur == null) return null;
        while (cur.moveToNext()) { String dn = cur.getString(0), num = cur.getString(1); if (dn != null && dn.toLowerCase().contains(name.toLowerCase())) { cur.close(); return num; } }
        cur.close(); return null;
    }
    @Override protected void onActivityResult(int req, int res, Intent data) {
        super.onActivityResult(req, res, data);
        if (req == 303 && filePathCallback != null) {
            Uri[] result = (res == RESULT_OK && data != null && data.getData() != null) ? new Uri[]{ data.getData() } : null;
            filePathCallback.onReceiveValue(result); filePathCallback = null;
        }
    }
    @Override protected void onDestroy() { super.onDestroy(); activeInstance = null; try { unregisterReceiver(batteryReceiver); } catch (Exception ignored) {} if (sr != null) sr.destroy(); if (tts != null) tts.shutdown(); }
    public class AndroidBridge {
        @JavascriptInterface public void saveTextToDownloads(String fileName, String content, String mimeType) { writeBytesToDownloads(fileName, content.getBytes(java.nio.charset.StandardCharsets.UTF_8), mimeType); }
        @JavascriptInterface public void saveBase64ToDownloads(String fileName, String b64, String mimeType) { writeBytesToDownloads(fileName, Base64.decode(b64, Base64.DEFAULT), mimeType); }
        @JavascriptInterface public void toast(String msg) { runOnUiThread(() -> Toast.makeText(MainActivity.this, msg, Toast.LENGTH_SHORT).show()); }
        @JavascriptInterface public void setReadNotifs(boolean on) { readNotifsEnabled = on; }
        @JavascriptInterface public void setBatteryCare(boolean on) { batteryCareEnabled = on; }
        @JavascriptInterface public void requestAllPermsNow() { runOnUiThread(() -> requestAllPerms()); }
        @JavascriptInterface public void requestIgnoreBattery() { startActivity(new Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, Uri.parse("package:" + getPackageName()))); }
        @JavascriptInterface public void openNotifListenerSettings() { startActivity(new Intent("android.settings.ACTION_NOTIFICATION_LISTENER_SETTINGS")); }
        @JavascriptInterface public void speakGender(String txt, String gender) {
            if (tts == null) return;
            tts.setLanguage(new Locale("bn", "BD")); boolean isMale = "male".equalsIgnoreCase(gender);
            try {
                for (Voice v : tts.getVoices()) {
                    if (v.getLocale().getLanguage().equals("bn")) {
                        String vn = v.getName().toLowerCase();
                        if (isMale && (vn.contains("bdb") || vn.contains("male") || vn.contains("-m"))) { tts.setVoice(v); break; }
                        if (!isMale && (vn.contains("ban") || vn.contains("female") || vn.contains("-f"))) { tts.setVoice(v); break; }
                    }
                }
            } catch (Exception ignored) {}
            tts.setPitch(isMale ? 0.88f : 1.12f); tts.speak(txt, TextToSpeech.QUEUE_FLUSH, null, "tts_g");
        }
        @JavascriptInterface public void speakText(String txt, String lang) { speakGender(txt, "female"); }
        @JavascriptInterface public void stopSpeak() { if (tts != null) tts.stop(); }
        @JavascriptInterface public void startVoiceInput(String lang) { runOnUiThread(() -> { try { sr.cancel(); } catch (Exception ignored) {} Intent i = new Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH); i.putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM); i.putExtra(RecognizerIntent.EXTRA_LANGUAGE, lang != null ? lang : "bn-BD"); i.putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, "bn-BD"); i.putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_COMPLETE_SILENCE_LENGTH_MILLIS, 550L); sr.startListening(i); }); }
        @JavascriptInterface public void goHome() { Intent home = new Intent(Intent.ACTION_MAIN); home.addCategory(Intent.CATEGORY_HOME); home.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK); startActivity(home); }
        @JavascriptInterface public void startBubble() { if (!Settings.canDrawOverlays(MainActivity.this)) startActivity(new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:" + getPackageName()))); else startService(new Intent(MainActivity.this, FloatingBubbleService.class)); }
        @JavascriptInterface public void openAccessibility() { startActivity(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)); }
        @JavascriptInterface public void doGlobalAction(int code) { if (AssistantAccessibilityService.instance != null) AssistantAccessibilityService.instance.runGlobal(code); else openAccessibility(); }
        @JavascriptInterface public void dialPhone(String num) { startActivity(new Intent(Intent.ACTION_DIAL, Uri.parse("tel:" + num))); }
        @JavascriptInterface public void toggleFlashlight(boolean on) { try { CameraManager cm = (CameraManager) getSystemService(Context.CAMERA_SERVICE); cm.setTorchMode(cm.getCameraIdList()[0], on); } catch (Exception ignored) {} }
        @JavascriptInterface public void launchAppByName(String rawName) {
            String q = rawName.toLowerCase().trim();
            if (q.contains("গ্যালারি") || q.contains("gallery") || q.contains("photo") || q.contains("ছবি")) { try { startActivity(new Intent(Intent.ACTION_VIEW, MediaStore.Images.Media.EXTERNAL_CONTENT_URI).setFlags(Intent.FLAG_ACTIVITY_NEW_TASK)); return; } catch (Exception ignored) { q = "photos"; } }
            if (q.contains("ক্যামেরা") || q.contains("camera")) { try { startActivity(new Intent(MediaStore.ACTION_IMAGE_CAPTURE).setFlags(Intent.FLAG_ACTIVITY_NEW_TASK)); return; } catch (Exception ignored) { q = "camera"; } }
            if (q.contains("ইউটিউব")) q = "youtube"; else if (q.contains("ফেসবুক")) q = "facebook"; else if (q.contains("টিকটক")) q = "tiktok";
            else if (q.contains("হোয়াটসঅ্যাপ") || q.contains("হোয়াটসঅ্যাপ")) q = "whatsapp"; else if (q.contains("সেটিংস")) { startActivity(new Intent(Settings.ACTION_SETTINGS)); return; }
            PackageManager pm = getPackageManager();
            for (ApplicationInfo info : pm.getInstalledApplications(0)) { if (pm.getApplicationLabel(info).toString().toLowerCase().contains(q)) { Intent l = pm.getLaunchIntentForPackage(info.packageName); if (l != null) { l.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK); startActivity(l); return; } } }
        }
    }
}