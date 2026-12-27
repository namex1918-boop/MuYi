package com.mark.screenlingo;

import android.app.*;
import android.content.*;
import android.content.pm.ServiceInfo;
import android.content.res.Configuration;
import android.graphics.*;
import android.graphics.drawable.GradientDrawable;
import android.hardware.display.DisplayManager;
import android.hardware.display.VirtualDisplay;
import android.media.Image;
import android.media.ImageReader;
import android.media.projection.*;
import android.os.*;
import android.provider.Settings;
import android.text.TextUtils;
import android.util.DisplayMetrics;
import android.view.*;
import android.widget.TextView;
import com.google.mlkit.common.model.DownloadConditions;
import com.google.mlkit.nl.translate.*;
import com.google.mlkit.vision.common.InputImage;
import com.google.mlkit.vision.text.*;
import java.util.*;
import java.util.concurrent.atomic.AtomicBoolean;

public final class CaptureService extends Service {
    static volatile boolean running;
    static volatile String status = "尚未开启屏幕翻译";
    private static final String CHANNEL = "screenlingo_capture";
    private static final String STOP = "com.mark.screenlingo.STOP";
    private static final int NOTICE = 100;
    private final AtomicBoolean busy = new AtomicBoolean(false);
    private final Handler main = new Handler(Looper.getMainLooper());
    private HandlerThread captureThread;
    private Handler capture;
    private volatile boolean ended, modelReady;
    private MediaProjection projection;
    private VirtualDisplay display;
    private ImageReader reader;
    private WindowManager windowManager;
    private TextView overlay;
    private WindowManager.LayoutParams overlayParams;
    private SharedPreferences prefs;
    private TextRecognizer ocr;
    private Translator translator;
    private volatile SourceLanguage activeLanguage = SourceLanguage.JAPANESE;
    private long modelEpoch;
    private final SharedPreferences.OnSharedPreferenceChangeListener languageListener = (settings, key) -> {
        if (SourceLanguage.PREF.equals(key) && running && !ended) scheduleLanguageSwitch();
    };
    private final Runnable applyLanguage = new Runnable() {
        @Override public void run() {
            if (ended) return;
            if (!busy.compareAndSet(false, true)) {
                main.postDelayed(this, 100);
                return;
            }
            try {
                loadLanguage(SourceLanguage.selected(prefs), modelEpoch);
            } catch (Exception e) {
                terminate("翻译语言切换失败，请重新启动翻译");
            } finally {
                busy.set(false);
            }
        }
    };
    private volatile long lastScan = 0;
    private long lastSuccess = 0;
    private int blankCount = 0;
    private String lastSource = "";
    private String lastTranslated = "";
    private int captureW, captureH;
    private final LinkedHashMap<String, String> recent = new LinkedHashMap<String, String>(32, 0.75f, true) {
        @Override protected boolean removeEldestEntry(Map.Entry<String, String> eldest) { return size() > 24; }
    };
    private final Runnable pollFrames = new Runnable() {
        @Override public void run() {
            if (ended) return;
            int speed = Math.max(0, Math.min(2, prefs.getInt("speed", 1)));
            long interval = new long[]{700L, 1400L, 2200L}[speed];
            if (modelReady && reader != null && !busy.get() && SystemClock.elapsedRealtime() - lastScan >= interval) {
                onFrame(reader);
            }
            if (!ended) capture.postDelayed(this, 150);
        }
    };
    private final MediaProjection.Callback projectionCallback = new MediaProjection.Callback() {
        @Override public void onStop() { main.post(() -> terminate("系统已停止屏幕共享")); }
        @Override public void onCapturedContentResize(int width, int height) {
            if (!ended && display != null && width > 0 && height > 0) resizeCapture(width, height);
        }
    };

    @Override public IBinder onBind(Intent i) { return null; }
    @Override public void onCreate() {
        super.onCreate();
        prefs = getSharedPreferences(MainActivity.PREFS, MODE_PRIVATE);
        windowManager = getSystemService(WindowManager.class);
    }
    @Override public int onStartCommand(Intent intent, int flags, int startId) {
        if (intent != null && STOP.equals(intent.getAction())) {
            terminate("已停止翻译");
            return START_NOT_STICKY;
        }
        if (running) return START_NOT_STICKY;
        if (intent == null || !Settings.canDrawOverlays(this)) {
            terminate("需要重新授予悬浮窗和录屏权限");
            return START_NOT_STICKY;
        }
        int code = intent.getIntExtra("projectionCode", Activity.RESULT_CANCELED);
        Intent token = Build.VERSION.SDK_INT >= 33
                ? intent.getParcelableExtra("projectionData", Intent.class)
                : intent.getParcelableExtra("projectionData");
        if (token == null || code != Activity.RESULT_OK) {
            terminate("未获得录屏授权");
            return START_NOT_STICKY;
        }
        try {
            createChannel();
            Notification n = notification("正在初始化屏幕翻译");
            if (Build.VERSION.SDK_INT >= 29) startForeground(NOTICE, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION);
            else startForeground(NOTICE, n);
            running = true;
            status = "正在初始化翻译";
            captureThread = new HandlerThread("screenlingo-capture", android.os.Process.THREAD_PRIORITY_BACKGROUND);
            captureThread.start();
            capture = new Handler(captureThread.getLooper());
            createOverlay();
            MediaProjectionManager manager = getSystemService(MediaProjectionManager.class);
            projection = manager.getMediaProjection(code, token);
            if (projection == null) throw new IllegalStateException("MediaProjection unavailable");
            projection.registerCallback(projectionCallback, capture);
            int[] dims = screenSize();
            capture.post(() -> {
                try {
                    if (!ended) initializeDisplay(dims[0], dims[1]);
                } catch (Exception e) {
                    main.post(() -> terminate("屏幕捕获启动失败，请重新授权"));
                }
            });
            prefs.registerOnSharedPreferenceChangeListener(languageListener);
            scheduleLanguageSwitch();
        } catch (Exception e) {
            terminate("启动失败，请检查权限后重试");
        }
        return START_NOT_STICKY;
    }

    private void scheduleLanguageSwitch() {
        modelReady = false;
        modelEpoch++;
        main.removeCallbacks(applyLanguage);
        lastSource = "";
        lastTranslated = "";
        recent.clear();
        hideOverlay();
        SourceLanguage selected = SourceLanguage.selected(prefs);
        status = "翻译运行中 · 正在准备" + selected.nameChinese + "翻译模型";
        updateNotice("正在准备" + selected.nameChinese + "翻译模型");
        show("正在准备" + selected.nameChinese + "翻译模型…");
        main.post(applyLanguage);
    }

    private void loadLanguage(SourceLanguage selected, long epoch) {
        if (ocr != null) ocr.close();
        if (translator != null) translator.close();
        ocr = selected.newRecognizer();
        activeLanguage = selected;
        translator = Translation.getClient(new TranslatorOptions.Builder()
                .setSourceLanguage(selected.mlCode)
                .setTargetLanguage(TranslateLanguage.CHINESE).build());
        lastScan = 0;
        lastSuccess = 0;
        blankCount = 0;
        lastSource = "";
        lastTranslated = "";
        recent.clear();
        translator.downloadModelIfNeeded(new DownloadConditions.Builder().build())
                .addOnSuccessListener(unused -> {
                    if (ended || epoch != modelEpoch) return;
                    modelReady = true;
                    status = "翻译运行中 · 等待" + selected.scriptChinese;
                    updateNotice(selected.nameChinese + " → 中文 · 点击停止可结束");
                    show("正在识别" + selected.scriptChinese + "…");
                    main.postDelayed(() -> {
                        if (!ended && epoch == modelEpoch && lastTranslated.isEmpty()) hideOverlay();
                    }, 1800);
                })
                .addOnFailureListener(e -> {
                    if (!ended && epoch == modelEpoch) {
                        terminate(selected.nameChinese + "模型准备失败，请检查网络后重试");
                    }
                });
    }

    private void createOverlay() {
        overlay = new TextView(this);
        overlay.setGravity(Gravity.CENTER);
        overlay.setTextColor(Color.WHITE);
        overlay.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        overlay.setPadding(dp(14), dp(10), dp(14), dp(10));
        overlay.setMaxLines(5);
        overlay.setEllipsize(TextUtils.TruncateAt.END);
        overlay.setTextSize(fontSize());
        overlay.setShadowLayer(dp(1), 0, dp(1), Color.BLACK);
        GradientDrawable background = new GradientDrawable();
        background.setColor(Color.rgb(13, 21, 20));
        background.setCornerRadius(dp(14));
        overlay.setBackground(background);
        overlayParams = new WindowManager.LayoutParams(
                Math.max(dp(100), screenSize()[0] - dp(24)),
                WindowManager.LayoutParams.WRAP_CONTENT,
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE |
                        WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE |
                        WindowManager.LayoutParams.FLAG_SECURE,
                PixelFormat.TRANSLUCENT);
        overlayParams.gravity = Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL;
        overlayParams.y = dp(10);
        // Android 12+ allows touches through untrusted overlays when opacity is under its limit.
        overlayParams.alpha = Build.VERSION.SDK_INT >= 31
                ? Math.min(0.78f, getSystemService(android.hardware.input.InputManager.class)
                    .getMaximumObscuringOpacityForTouch()) : 0.78f;
        windowManager.addView(overlay, overlayParams);
    }

    private int fontSize() { return new int[]{15, 18, 22}[Math.max(0, Math.min(2, prefs.getInt("font", 1)))]; }
    private void show(String text) {
        if (ended || overlay == null) return;
        try {
            overlay.setTextSize(fontSize());
            overlay.setText(text);
            overlay.setVisibility(View.VISIBLE);
        } catch (Exception e) { terminate("字幕悬浮窗不可用"); }
    }
    private void hideOverlay() {
        if (overlay != null) overlay.setVisibility(View.GONE);
    }

    private int[] screenSize() {
        if (Build.VERSION.SDK_INT >= 30) {
            Rect bounds = windowManager.getMaximumWindowMetrics().getBounds();
            return new int[]{bounds.width(), bounds.height()};
        }
        DisplayMetrics m = new DisplayMetrics();
        windowManager.getDefaultDisplay().getRealMetrics(m);
        return new int[]{m.widthPixels, m.heightPixels};
    }

    private int[] scaledSize(int width, int height) {
        float scale = Math.min(1f, 1600f / Math.max(width, height));
        return new int[]{Math.max(1, Math.round(width * scale)), Math.max(1, Math.round(height * scale))};
    }
    private void initializeDisplay(int width, int height) {
        int[] dims = scaledSize(width, height);
        captureW = dims[0]; captureH = dims[1];
        reader = newReader(captureW, captureH);
        display = projection.createVirtualDisplay("ScreenLingo", captureW, captureH,
                getResources().getDisplayMetrics().densityDpi, DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR,
                reader.getSurface(), null, capture);
        capture.post(pollFrames);
    }
    private ImageReader newReader(int width, int height) {
        return ImageReader.newInstance(width, height, PixelFormat.RGBA_8888, 3);
    }
    private void resizeCapture(int width, int height) {
        int[] dims = scaledSize(width, height);
        if (ended || display == null || (dims[0] == captureW && dims[1] == captureH)) return;
        ImageReader old = reader;
        ImageReader next = null;
        try {
            next = newReader(dims[0], dims[1]);
            display.resize(dims[0], dims[1], getResources().getDisplayMetrics().densityDpi);
            display.setSurface(next.getSurface());
            reader = next;
            captureW = dims[0]; captureH = dims[1];
            lastScan = 0;
            if (old != null) old.close();
        } catch (Exception e) {
            if (next != null) next.close();
            main.post(() -> terminate("画面尺寸变化，请重新启动翻译"));
        }
    }
    @Override public void onConfigurationChanged(Configuration config) {
        super.onConfigurationChanged(config);
        if (!running || ended) return;
        int[] dims = screenSize();
        if (overlay != null) {
            overlayParams.width = Math.max(dp(100), dims[0] - dp(24));
            try { windowManager.updateViewLayout(overlay, overlayParams); } catch (Exception ignored) {}
        }
        if (Build.VERSION.SDK_INT < 34 && capture != null) capture.post(() -> resizeCapture(dims[0], dims[1]));
    }

    private void onFrame(ImageReader source) {
        Image image = null;
        Bitmap bitmap = null;
        boolean acquired = false;
        try {
            image = source.acquireLatestImage();
            if (image == null || ended || !modelReady || source != reader) return;
            int speed = Math.max(0, Math.min(2, prefs.getInt("speed", 1)));
            long interval = new long[]{700L, 1400L, 2200L}[speed];
            long now = SystemClock.elapsedRealtime();
            if (now - lastScan < interval || !busy.compareAndSet(false, true)) return;
            acquired = true;
            if (!modelReady || ended) {
                busy.set(false);
                acquired = false;
                return;
            }
            lastScan = now;
            Image.Plane plane = image.getPlanes()[0];
            int width = image.getWidth(), height = image.getHeight();
            int padded = plane.getRowStride() / plane.getPixelStride();
            Bitmap raw = Bitmap.createBitmap(padded, height, Bitmap.Config.ARGB_8888);
            try {
                java.nio.ByteBuffer buffer = plane.getBuffer();
                if (buffer.remaining() >= raw.getByteCount()) {
                    raw.copyPixelsFromBuffer(buffer);
                } else {
                    // Some drivers omit the final row's padding bytes.
                    raw.recycle();
                    raw = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888);
                    java.nio.ByteBuffer packed = java.nio.ByteBuffer.allocateDirect(width * height * 4);
                    for (int row = 0; row < height; row++) {
                        java.nio.ByteBuffer line = buffer.duplicate();
                        line.position(row * plane.getRowStride());
                        line.limit(row * plane.getRowStride() + width * 4);
                        packed.put(line);
                    }
                    packed.rewind();
                    raw.copyPixelsFromBuffer(packed);
                }
                int cutY = prefs.getInt("region", 0) == 1 ? height / 2 : 0;
                bitmap = Bitmap.createBitmap(raw, 0, cutY, width, height - cutY);
                if (bitmap == raw) raw = null;
            } finally {
                if (raw != null) raw.recycle();
            }
            final Bitmap frame = bitmap;
            // The frame remains in memory until the OCR task completes. No screenshot file is created.
            ocr.process(InputImage.fromBitmap(frame, 0))
                    .addOnSuccessListener(result -> {
                        if (ended || !modelReady) { busy.set(false); return; }
                        handleRecognized(result);
                    })
                    .addOnFailureListener(e -> {
                        busy.set(false);
                        if (!ended && modelReady) {
                            lastSource = "";
                            lastTranslated = "";
                            hideOverlay();
                            status = "翻译运行中 · 识别暂时失败";
                        }
                    })
                    .addOnCompleteListener(task -> frame.recycle());
            bitmap = null;
            acquired = false;
        } catch (Exception e) {
            if (acquired) busy.set(false);
            if (!ended) main.post(() -> { if (modelReady) status = "翻译运行中 · 等待下一帧"; });
        } finally {
            if (bitmap != null) bitmap.recycle();
            if (image != null) image.close();
        }
    }

    private void handleRecognized(Text result) {
        String source = selectSourceText(result);
        if (source.isEmpty()) {
            blankCount++;
            if (blankCount >= 2 || SystemClock.elapsedRealtime() - lastSuccess > 4000) {
                hideOverlay();
                lastSource = "";
                lastTranslated = "";
                status = "翻译运行中 · 未检测到" + activeLanguage.scriptChinese;
            }
            busy.set(false);
            return;
        }
        blankCount = 0;
        if (source.equals(lastSource) && !lastTranslated.isEmpty()) {
            show(lastTranslated);
            lastSuccess = SystemClock.elapsedRealtime();
            busy.set(false);
            return;
        }
        String cached = recent.get(source);
        if (cached != null) {
            publish(source, cached);
            busy.set(false);
            return;
        }
        try {
            translator.translate(source)
                    .addOnSuccessListener(translated -> {
                        if (!ended && modelReady) {
                            recent.put(source, translated);
                            publish(source, translated);
                        }
                    })
                    .addOnFailureListener(e -> {
                        if (!ended && modelReady) {
                            hideOverlay();
                            lastSource = "";
                            lastTranslated = "";
                            status = "翻译运行中 · 翻译暂时失败";
                        }
                    })
                    .addOnCompleteListener(task -> busy.set(false));
        } catch (Exception e) {
            busy.set(false);
        }
    }

    private String selectSourceText(Text result) {
        // Use the selected language script; English and German share Latin script.
        // Blocks are sorted visually; preserve multi-line context where possible.
        ArrayList<Text.TextBlock> blocks = new ArrayList<>(result.getTextBlocks());
        blocks.sort((a, b) -> {
            Rect ar = a.getBoundingBox(), br = b.getBoundingBox();
            if (ar == null) return br == null ? 0 : 1;
            if (br == null) return -1;
            int c = Integer.compare(ar.top / 24, br.top / 24);
            return c == 0 ? Integer.compare(ar.left, br.left) : c;
        });
        StringBuilder out = new StringBuilder();
        HashSet<String> seen = new HashSet<>();
        for (Text.TextBlock block : blocks) {
            String line = block.getText().trim();
            if (!activeLanguage.matchesScript(line) || !seen.add(line)) continue;
            if (out.length() > 0) out.append("\n");
            int room = 360 - out.length();
            if (room <= 0) break;
            out.append(line, 0, Math.min(room, line.length()));
            if (out.length() >= 360) break;
        }
        return out.toString().trim();
    }

    private void publish(String source, String translated) {
        if (ended || translated == null || translated.trim().isEmpty()) return;
        lastSource = source;
        lastTranslated = translated.trim();
        lastSuccess = SystemClock.elapsedRealtime();
        show(lastTranslated);
        status = "翻译运行中 · " + activeLanguage.nameChinese + " → 中文";
    }

    private void createChannel() {
        NotificationManager manager = getSystemService(NotificationManager.class);
        NotificationChannel channel = new NotificationChannel(CHANNEL, "屏幕翻译", NotificationManager.IMPORTANCE_LOW);
        channel.setDescription("屏幕共享进行中时持续显示，可随时停止");
        manager.createNotificationChannel(channel);
    }
    private Notification notification(String description) {
        PendingIntent open = PendingIntent.getActivity(this, 1, new Intent(this, MainActivity.class), PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        PendingIntent stop = PendingIntent.getService(this, 2, new Intent(this, CaptureService.class).setAction(STOP), PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        return new Notification.Builder(this, CHANNEL)
                .setSmallIcon(com.mark.screenlingo.R.drawable.ic_notification)
                .setContentTitle("幕译 · 屏幕翻译")
                .setContentText(description)
                .setContentIntent(open)
                .setOngoing(true)
                .setOnlyAlertOnce(true)
                .setVisibility(Notification.VISIBILITY_PRIVATE)
                .addAction(new Notification.Action.Builder(null, "停止翻译", stop).build()).build();
    }
    private void updateNotice(String description) {
        getSystemService(NotificationManager.class).notify(NOTICE, notification(description));
    }
    private int dp(float n) { return Math.round(n * getResources().getDisplayMetrics().density); }
    private void terminate(String reason) {
        if (ended) return;
        status = reason;
        stopSelf();
    }
    @Override public void onDestroy() {
        ended = true;
        running = false;
        modelReady = false;
        if (prefs != null) prefs.unregisterOnSharedPreferenceChangeListener(languageListener);
        if (status.startsWith("翻译运行中") || status.startsWith("正在初始化")) status = "已停止翻译";
        main.removeCallbacksAndMessages(null);
        if (overlay != null) {
            try { windowManager.removeViewImmediate(overlay); } catch (Exception ignored) {}
            overlay = null;
        }
        if (capture != null) capture.post(() -> {
            if (display != null) { try { display.release(); } catch (Exception ignored) {} display = null; }
            if (reader != null) { try { reader.close(); } catch (Exception ignored) {} reader = null; }
            if (projection != null) {
                try { projection.unregisterCallback(projectionCallback); projection.stop(); } catch (Exception ignored) {}
                projection = null;
            }
            captureThread.quitSafely();
        });
        else if (projection != null) { try { projection.stop(); } catch (Exception ignored) {} }
        if (ocr != null) ocr.close();
        if (translator != null) translator.close();
        recent.clear();
        stopForeground(STOP_FOREGROUND_REMOVE);
        super.onDestroy();
    }
}
