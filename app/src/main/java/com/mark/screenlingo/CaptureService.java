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
import com.google.mlkit.nl.translate.*;
import com.google.mlkit.vision.common.InputImage;
import com.google.mlkit.vision.text.*;
import java.util.*;
import java.util.concurrent.atomic.AtomicBoolean;

public final class CaptureService extends Service {
    static volatile boolean running;
    static volatile String status = "尚未开启翻译";
    static volatile String latestTranslation = "", latestScreenTranslation="", latestVoiceTranslation="";
    private static final String CHANNEL = "screenlingo_capture";
    private static final String STOP = "com.mark.screenlingo.STOP";
    private static final int NOTICE = 100;
    private static final long API_RETRY_DELAY_MS = 15_000;
    private final AtomicBoolean busy = new AtomicBoolean(false);
    private final Handler main = new Handler(Looper.getMainLooper());
    private HandlerThread captureThread;
    private Handler capture;
    private volatile boolean ended, modelReady;
    private boolean screenEnabled, voiceEnabled, microphone;
    private CaptureMode captureMode = CaptureMode.SCREEN;
    private MediaProjection projection;
    private VirtualDisplay display;
    private ImageReader reader;
    private WindowManager windowManager;
    private TextView overlay;
    private WindowManager.LayoutParams overlayParams;
    private SharedPreferences prefs;
    private TextRecognizer ocr;
    private Translator translator;
    private AiTranslator aiTranslator;
    private PlaybackSpeech playbackSpeech;
    private LocalModelTranslator localModel;
    private boolean voiceBusy, mlReady;
    private long subtitleGeneration;
    private String voiceText = "";
    private String latestVoiceSource = "", queuedVoice = "";
    private long latestVoiceAt, queuedVoiceAt;
    private long voiceGeneration;
    private String displayedScreenText = "";
    private volatile SourceLanguage activeLanguage = SourceLanguage.JAPANESE;
    private long modelEpoch;
    private volatile long captureEpoch;
    private volatile TargetLanguage activeTarget=TargetLanguage.SIMPLIFIED;
    private final SharedPreferences.OnSharedPreferenceChangeListener languageListener = (settings, key) -> {
        if (key != null && (key.startsWith("ai_")||key.equals("local_llm"))) clearTranslationCache();
        if (("ai_enabled".equals(key)||"local_llm".equals(key)) && running && !ended) scheduleLanguageSwitch();
        if ((SourceLanguage.PREF.equals(key)||TargetLanguage.PREF.equals(key)) && running && !ended) scheduleLanguageSwitch();
        if (key != null && key.startsWith("overlay_") && running && !ended) main.post(this::applyOverlayPosition);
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
    private final LinkedHashMap<String, Long> recentApiFailures = new LinkedHashMap<String, Long>() {
        @Override protected boolean removeEldestEntry(Map.Entry<String, Long> eldest) { return size() > 24; }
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
        if (intent == null) {
            terminate("请重新开始翻译");
            return START_NOT_STICKY;
        }
        int code = intent.getIntExtra("projectionCode", Activity.RESULT_CANCELED);
        Intent token = Build.VERSION.SDK_INT >= 33
                ? intent.getParcelableExtra("projectionData", Intent.class)
                : intent.getParcelableExtra("projectionData");
        CaptureMode mode = CaptureMode.selected(prefs);
        CapturePlan plan = mode.plan(prefs);
        if (!mode.requestKey(plan).equals(intent.getStringExtra(CaptureMode.START_REQUEST))) {
            terminate("翻译模式已变化，请重新开始");
            return START_NOT_STICKY;
        }
        if (plan.screen && !Settings.canDrawOverlays(this)) {
            terminate("需要悬浮窗权限才能显示屏幕字幕");
            return START_NOT_STICKY;
        }
        if(!plan.valid() || (plan.voice && !SourceLanguage.selected(prefs).supportsVoice())) {terminate("未选择有效翻译模式");return START_NOT_STICKY;}
        if (plan.voice && !SpeechModels.ready(this, prefs, SourceLanguage.selected(prefs))) {
            terminate("请先安装当前语言所选的语音模型");
            return START_NOT_STICKY;
        }
        if(plan.voice && checkSelfPermission(android.Manifest.permission.RECORD_AUDIO)!=android.content.pm.PackageManager.PERMISSION_GRANTED){terminate("音频权限未授权");return START_NOT_STICKY;}
        if (plan.needsProjection() && (token == null || code != Activity.RESULT_OK)) {
            terminate("未获得录屏授权");
            return START_NOT_STICKY;
        }
        try {
            captureMode = mode;
            createChannel();
            Notification n = notification("正在初始化翻译");
            int type=plan.needsProjection()?ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION:0;
            if(plan.microphone && Build.VERSION.SDK_INT>=30)type|=ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE;
            startForeground(NOTICE,n,type);
            screenEnabled=plan.screen;voiceEnabled=plan.voice;microphone=plan.microphone;
            running = true;Diagnostics.record(this,"CAPTURE_STARTED");
            status = "正在初始化翻译";
            if(plan.needsProjection()){captureThread = new HandlerThread("screenlingo-capture", android.os.Process.THREAD_PRIORITY_BACKGROUND);
            captureThread.start();
            capture = new Handler(captureThread.getLooper());}
            if (plan.screen) createOverlay();

            if(plan.needsProjection()){MediaProjectionManager manager = getSystemService(MediaProjectionManager.class);
            projection = manager.getMediaProjection(code, token);
            if (projection == null) throw new IllegalStateException("MediaProjection unavailable");
            projection.registerCallback(projectionCallback, capture);
            if (screenEnabled) {
                int[] dims = screenSize();
                capture.post(() -> {
                    try {
                        if (!ended) initializeDisplay(dims[0], dims[1]);
                    } catch (Exception e) {
                        main.post(() -> terminate("屏幕捕获启动失败，请重新授权"));
                    }
                });
            }
            }
            prefs.registerOnSharedPreferenceChangeListener(languageListener);
            scheduleLanguageSwitch();
        } catch (Exception e) {
            Diagnostics.record(this,"CAPTURE_START_FAILED");terminate("启动失败，请检查权限后重试");
        }
        return START_NOT_STICKY;
    }

    private void clearTranslationCache() {
        recent.clear();
        recentApiFailures.clear();
        lastSource = "";
        lastTranslated = "";
    }

    private void scheduleLanguageSwitch() {
        modelReady = false;
        mlReady = false;
        stopVoiceRecognition();
        modelEpoch++;
        main.removeCallbacks(applyLanguage);
        clearTranslationCache();latestScreenTranslation="";latestVoiceTranslation="";latestTranslation="";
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
        ocr = screenEnabled?selected.newRecognizer():null;
        activeLanguage = selected;activeTarget=TargetLanguage.selected(prefs);
        translator = (selected.isChineseScript()||prefs.getBoolean("ai_enabled",false)||prefs.getBoolean("local_llm",false))?null:Translation.getClient(new TranslatorOptions.Builder()
                .setSourceLanguage(selected.mlCode)
                .setTargetLanguage(TranslateLanguage.CHINESE).build());
        lastScan = 0;
        lastSuccess = 0;
        blankCount = 0;
        clearTranslationCache();
        if (selected.isChineseScript()||prefs.getBoolean("ai_enabled",false)||prefs.getBoolean("local_llm",false)) {
            activateLanguage(selected,epoch);
        } else {
            com.google.mlkit.common.model.RemoteModelManager.getInstance()
                    .getDownloadedModels(com.google.mlkit.nl.translate.TranslateRemoteModel.class)
                    .addOnSuccessListener(models -> {
                        if (ended || epoch != modelEpoch) return;
                        Set<String> packs = new HashSet<>();
                        for (com.google.mlkit.nl.translate.TranslateRemoteModel model : models) packs.add(model.getLanguage());
                        if (!OfflineModelCatalog.ready(packs, selected.ordinal())) {
                            terminate("请先安装当前语言的 Google 离线翻译包");
                            return;
                        }
                        mlReady = true;
                        activateLanguage(selected, epoch);
                    }).addOnFailureListener(error -> {
                        if (!ended && epoch == modelEpoch) terminate("无法读取 Google 离线翻译包状态");
                    });
        }
    }
    private void activateLanguage(SourceLanguage selected,long epoch){
        if(ended||epoch!=modelEpoch)return;
        modelReady=true;Diagnostics.record(this,"MODEL_READY");
        status="翻译运行中 · "+(screenEnabled?"等待"+selected.scriptChinese:"等待语音");
        updateNotice(selected.nameChinese+" → "+activeTarget.label+" · 点击停止可结束");
        show("正在识别"+(screenEnabled?selected.scriptChinese:"语音")+"…");
        if(voiceEnabled)startVoiceRecognition();
        main.postDelayed(()->{if(!ended&&epoch==modelEpoch&&lastTranslated.isEmpty())hideOverlay();},1800);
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
        overlayParams.gravity = Gravity.getAbsoluteGravity(Gravity.TOP | Gravity.START, View.LAYOUT_DIRECTION_LTR);
        if(Build.VERSION.SDK_INT>=30){
            overlayParams.setFitInsetsTypes(WindowInsets.Type.systemBars()|WindowInsets.Type.displayCutout());
            overlayParams.setFitInsetsIgnoringVisibility(true);
        }
        overlay.addOnLayoutChangeListener((v,l,t,r,b,ol,ot,or,ob)->{if(b-t!=ob-ot)applyOverlayPosition();});
        applyOverlayPosition();
        // Android 12+ allows touches through untrusted overlays when opacity is under its limit.
        overlayParams.alpha = Build.VERSION.SDK_INT >= 31
                ? Math.min(0.78f, getSystemService(android.hardware.input.InputManager.class)
                    .getMaximumObscuringOpacityForTouch()) : 0.78f;
        windowManager.addView(overlay, overlayParams);
    }

    private void applyOverlayPosition() {
        if(overlayParams==null||overlay==null||ended)return;
        int[] dims=screenSize();boolean landscape=dims[0]>dims[1];
        int safeW=dims[0],safeH=dims[1];
        if(Build.VERSION.SDK_INT>=30){
            WindowMetrics metrics=windowManager.getMaximumWindowMetrics();
            Insets safe=metrics.getWindowInsets().getInsetsIgnoringVisibility(WindowInsets.Type.systemBars()|WindowInsets.Type.displayCutout());
            safeW=Math.max(1,metrics.getBounds().width()-safe.left-safe.right);
            safeH=Math.max(1,metrics.getBounds().height()-safe.top-safe.bottom);
        }else{
            DisplayMetrics usable=new DisplayMetrics();windowManager.getDefaultDisplay().getMetrics(usable);
            safeW=usable.widthPixels;safeH=usable.heightPixels;
        }
        String prefix=landscape?"overlay_landscape_":"overlay_";
        int width=prefs.getInt(prefix+"width",landscape?35:60);
        int x=prefs.getInt(prefix+"x",50),y=prefs.getInt(prefix+"y",landscape?100:prefs.getInt("overlay_position",2)*50);
        int maxLines=landscape?3:5;
        if(overlay.getMaxLines()!=maxLines)overlay.setMaxLines(maxLines);
        OverlayGeometry geo=OverlayGeometry.place(safeW,safeH,dp(12),dp(100),Math.max(dp(44),overlay.getHeight()),40+width,x,y);
        boolean changed=overlayParams.width!=geo.width||overlayParams.x!=geo.x||overlayParams.y!=geo.y;
        overlayParams.gravity=Gravity.getAbsoluteGravity(Gravity.TOP|Gravity.START, View.LAYOUT_DIRECTION_LTR);overlayParams.width=geo.width;overlayParams.x=geo.x;overlayParams.y=geo.y;
        if(changed&&overlay.isAttachedToWindow())try{windowManager.updateViewLayout(overlay,overlayParams);}catch(Exception ignored){}
    }

    private int fontSize() { return new int[]{15, 18, 22}[Math.max(0, Math.min(2, prefs.getInt("font", 1)))]; }
    private void show(String text) {
        if (ended || overlay == null) return;
        try {
            overlay.setTextSize(fontSize());
            displayedScreenText = text;
            overlay.setText(voiceText.isEmpty() ? text : (text.isEmpty() ? "语音：" + voiceText : text + "\n语音：" + voiceText));
            overlay.setVisibility(View.VISIBLE);
            overlay.post(this::applyOverlayPosition);
        } catch (Exception e) { terminate("字幕悬浮窗不可用"); }
    }
    private void hideOverlay() {
        displayedScreenText = "";latestScreenTranslation="";latestTranslation=voiceText;
        if (overlay != null) { if (voiceText.isEmpty()) overlay.setVisibility(View.GONE); else show(""); }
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
        display = projection.createVirtualDisplay("MuYi", captureW, captureH,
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
            captureEpoch++;lastScan = 0;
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
            applyOverlayPosition();main.postDelayed(this::applyOverlayPosition,180);
        }
        if (Build.VERSION.SDK_INT < 34 && capture != null) capture.post(() -> resizeCapture(dims[0], dims[1]));
    }

    private void onFrame(ImageReader source) {
        Image image = null;
        Bitmap bitmap = null;
        boolean acquired = false;
        try {
            image = source.acquireLatestImage();
            if (image == null || ended || !modelReady || source != reader || MainActivity.ownUiVisible) return;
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
            final Bitmap frame = bitmap;final long frameEpoch=captureEpoch;
            // The frame remains in memory until the OCR task completes. No screenshot file is created.
            ocr.process(InputImage.fromBitmap(frame, 0))
                    .addOnSuccessListener(result -> {
                        if (ended || !modelReady || frameEpoch!=captureEpoch || MainActivity.ownUiVisible) { busy.set(false); return; }
                        handleRecognized(result);
                    })
                    .addOnFailureListener(e -> {
                        Diagnostics.record(this,"OCR_FAILED");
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
            publish(source,lastTranslated);
            busy.set(false);
            return;
        }
        String cached = recent.get(source);
        if (cached != null) {
            publish(source, cached);
            busy.set(false);
            return;
        }
        Long lastApiFailure = recentApiFailures.get(source);
        if (lastApiFailure != null && SystemClock.elapsedRealtime() - lastApiFailure < API_RETRY_DELAY_MS) {
            busy.set(false);
            return;
        }
        translateSource(source, true);
    }

    private void translateSource(String source,boolean releaseBusy) {
        if(source==null||source.trim().isEmpty()||ended||!modelReady){if(releaseBusy)busy.set(false);return;}
        final long epoch=modelEpoch,frameEpoch=captureEpoch;
        boolean usingApi = !activeLanguage.isChineseScript() && prefs.getBoolean("ai_enabled", false);
        translateWithEngine(source,new AiTranslator.Callback(){
            public void success(String value) {
                if (!ended && modelReady && epoch == modelEpoch && frameEpoch == captureEpoch) {
                    recentApiFailures.remove(source);
                    recent.put(source, value);
                    publish(source, value);
                }
                if (releaseBusy) busy.set(false);
            }
            public void failure(Exception error) {
                Diagnostics.record(CaptureService.this, "TRANSLATION_FAILED");
                if (!ended && epoch == modelEpoch && frameEpoch == captureEpoch) {
                    if (usingApi) recentApiFailures.put(source, SystemClock.elapsedRealtime());
                    status = "翻译运行中 · " + translationFailureMessage(error);
                    updateNotice(status);
                    hideOverlay();
                }
                if (releaseBusy) busy.set(false);
            }
        });
    }

    private String translationFailureMessage(Exception error) {
        // These exceptions carry app-defined messages, never response bodies or network details.
        if (error instanceof AiTranslator.InvalidReply || error instanceof LocalTranslation.Problem) return error.getMessage();
        return prefs.getBoolean("ai_enabled", false) ? "第三方翻译失败，请检查服务设置和网络" : "翻译失败，请检查所选模型";
    }

    private void translateWithEngine(String source,AiTranslator.Callback cb){
        if(activeLanguage.isChineseScript()){try{cb.success(activeTarget.convert(source));}catch(Exception ex){cb.failure(new IllegalStateException("繁简转换失败",ex));}return;}
        if(prefs.getBoolean("ai_enabled",false)){
            String key=ApiKeys.read(prefs.getString("ai_key",""));
            if(key.trim().isEmpty()){cb.failure(new IllegalStateException("API Key 未配置"));return;}
            if(aiTranslator==null)aiTranslator=new AiTranslator(main);
            aiTranslator.translate(source,activeLanguage.nameChinese,prefs.getString("ai_endpoint",""),key,prefs.getString("ai_model","gpt-4o-mini"),false,false,activeTarget,cb);
        }else if(prefs.getBoolean("local_llm",false)){
            if(localModel==null)localModel=new LocalModelTranslator(this,main);
            localModel.translate(source,activeLanguage.nameChinese,activeTarget,cb);
        }else if(mlReady){
            try{TargetLanguage target=activeTarget;translator.translate(source).addOnSuccessListener(value->{try{cb.success(target.convert(value));}catch(Exception e){cb.failure(new IllegalStateException("中文转换失败",e));}}).addOnFailureListener(cb::failure);}catch(Exception e){cb.failure(e);}
        }else cb.failure(new IllegalStateException("请重新启动翻译以准备模型"));
    }
    private void startVoiceRecognition(){
        if(ended||!modelReady||!voiceEnabled||!activeLanguage.supportsVoice()||(!microphone&&projection==null))return;
        stopVoiceRecognition();
        if(checkSelfPermission(android.Manifest.permission.RECORD_AUDIO)!=android.content.pm.PackageManager.PERMISSION_GRANTED){
            updateNotice("系统音频识别未授权，请重新启动");return;
        }
        final PlaybackSpeech speech=new PlaybackSpeech();playbackSpeech=speech;
        speech.start(this, projection, microphone, SpeechModels.selected(prefs, activeLanguage), activeLanguage,
                text -> main.post(() -> { if (playbackSpeech == speech && !ended) translateVoice(text); }),
                error -> main.post(() -> {
                    if (playbackSpeech != speech || ended) return;
                    Diagnostics.record(this, "ASR_FAILED");
                    stopVoiceRecognition();
                    if (!screenEnabled) terminate(error);
                    else {
                        if (displayedScreenText.isEmpty()) hideOverlay(); else show(displayedScreenText);
                        status = "翻译运行中 · " + error;
                        updateNotice(error);
                    }
                }));
    }
    private void translateVoice(String source){
        if(ended||!modelReady||source.trim().isEmpty())return;
        long now = SystemClock.elapsedRealtime();
        if (source.equals(latestVoiceSource) && now - latestVoiceAt < 2200) return;
        if (voiceBusy) {
            queuedVoice = source;
            queuedVoiceAt = now;
            return;
        }
        latestVoiceSource = source;
        latestVoiceAt = now;
        voiceBusy=true;final long epoch=modelEpoch;final long generation=++voiceGeneration;
        translateWithEngine(source,new AiTranslator.Callback(){
            public void success(String value){
                if(ended||epoch!=modelEpoch||generation!=voiceGeneration)return;
                voiceBusy=false;
                voiceText=value.trim();latestVoiceTranslation=voiceText;show(displayedScreenText);latestTranslation=voiceText.isEmpty()?latestScreenTranslation:(displayedScreenText.isEmpty()?"语音："+voiceText:displayedScreenText+"\n语音："+voiceText);
                if (!screenEnabled) {
                    String translated = "翻译运行中 · " + activeLanguage.nameChinese + " → " + activeTarget.label;
                    if (!translated.equals(status)) {
                        status = translated;
                        updateNotice(status);
                    }
                }
                final long subtitle=++subtitleGeneration;
                main.postDelayed(()->{if(ended||subtitle!=subtitleGeneration)return;voiceText="";latestVoiceTranslation="";latestTranslation=latestScreenTranslation;if(displayedScreenText.isEmpty())hideOverlay();else show(displayedScreenText);},6500);
                drainVoice();
            }
            public void failure(Exception error) {
                Diagnostics.record(CaptureService.this, "TRANSLATION_FAILED");
                if (ended || epoch != modelEpoch || generation != voiceGeneration) return;
                voiceBusy = false;
                String message = "语音翻译失败：" + translationFailureMessage(error);
                if (!screenEnabled) status = "翻译运行中 · " + message;
                updateNotice(message);
                drainVoice();
            }
        });
    }
    private void drainVoice() {
        String next = queuedVoice;
        queuedVoice = "";
        if (SystemClock.elapsedRealtime() - queuedVoiceAt < 4500) translateVoice(next);
    }

    private void stopVoiceRecognition(){
        if(playbackSpeech!=null){playbackSpeech.close();playbackSpeech=null;}
        voiceText="";latestVoiceTranslation="";latestTranslation=latestScreenTranslation;voiceGeneration++;subtitleGeneration++;voiceBusy=false;
        queuedVoice = latestVoiceSource = "";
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
            int limit=Math.min(room,line.length());
            if(limit<line.length()&&limit>0&&Character.isHighSurrogate(line.charAt(limit-1)))limit--;
            if(limit<=0)break;out.append(line,0,limit);
            if (out.length() >= 360) break;
        }
        return out.toString().trim();
    }

    private void publish(String source, String translated) {
        if (ended || translated == null || translated.trim().isEmpty()) return;
        lastSource = source;
        lastTranslated = translated.trim();
        latestScreenTranslation=lastTranslated;latestTranslation=voiceText.isEmpty()?lastTranslated:lastTranslated+"\n语音："+voiceText;
        lastSuccess = SystemClock.elapsedRealtime();
        show(lastTranslated);
        status = "翻译运行中 · " + activeLanguage.nameChinese + " → "+activeTarget.label;
    }

    private void createChannel() {
        NotificationManager manager = getSystemService(NotificationManager.class);
        NotificationChannel channel = new NotificationChannel(CHANNEL, "实时翻译", NotificationManager.IMPORTANCE_LOW);
        channel.setDescription("实时翻译期间持续显示，可随时停止");
        manager.createNotificationChannel(channel);
    }
    private Notification notification(String description) {
        PendingIntent open = PendingIntent.getActivity(this, 1, new Intent(this, MainActivity.class), PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        PendingIntent stop = PendingIntent.getService(this, 2, new Intent(this, CaptureService.class).setAction(STOP), PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        return new Notification.Builder(this, CHANNEL)
                .setSmallIcon(com.mark.screenlingo.R.drawable.ic_notification)
                .setContentTitle("MuYi · " + captureMode.label)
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
        Diagnostics.record(this,"CAPTURE_STOPPED");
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
        stopVoiceRecognition();
        if (aiTranslator != null) aiTranslator.close();
        if(localModel!=null)localModel.close();
        latestTranslation="";latestScreenTranslation="";latestVoiceTranslation="";
        clearTranslationCache();
        stopForeground(STOP_FOREGROUND_REMOVE);
        super.onDestroy();
    }
}
