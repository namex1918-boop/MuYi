package com.mark.screenlingo;

import android.Manifest;
import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.media.projection.MediaProjectionManager;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.view.Gravity;
import android.view.View;
import android.view.WindowInsets;
import android.widget.*;
import android.text.InputType;
import android.text.TextWatcher;
import android.text.Editable;
import com.google.mlkit.common.model.DownloadConditions;
import com.google.mlkit.nl.translate.*;

public final class MainActivity extends Activity {
    static final String PREFS = "settings";
    static final int OVERLAY = 10, PROJECTION = 11, NOTIFY = 12, AUDIO = 13;
    private final Handler ui = new Handler(Looper.getMainLooper());
    private TextView status, subtitleDemo, sourceDemo, intro;
    private Button start, stop;
    private SharedPreferences prefs;
    private Translator prepareTranslator;
    private boolean downloading, resumed, askingCapture;
    private SourceLanguage preparingLanguage;
    private final int ink = Color.rgb(22, 40, 37);
    private final int muted = Color.rgb(78, 101, 95);
    private final int green = Color.rgb(23, 109, 100);
    private final int paper = Color.rgb(244, 246, 245);
    private final Runnable refresh = new Runnable() {
        @Override public void run() {
            refreshState();
            ui.postDelayed(this, 500);
        }
    };

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        getWindow().addFlags(android.view.WindowManager.LayoutParams.FLAG_SECURE);
        prefs = getSharedPreferences(PREFS, MODE_PRIVATE);
        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        scroll.setBackgroundColor(paper);
        if (Build.VERSION.SDK_INT >= 30) {
            scroll.setOnApplyWindowInsetsListener((v, i) -> {
                android.graphics.Insets bars = i.getInsets(WindowInsets.Type.systemBars() | WindowInsets.Type.displayCutout());
                v.setPadding(bars.left, bars.top, bars.right, bars.bottom);
                return WindowInsets.CONSUMED;
            });
        }
        LinearLayout content = column();
        content.setPadding(dp(22), dp(24), dp(22), dp(28));
        scroll.addView(content, new ScrollView.LayoutParams(-1, -2));
        setContentView(scroll);

        TextView brand = text("幕译", 35, ink, true);
        content.addView(brand);
        intro = text(languageSubtitle(), 15, muted, false);
        content.addView(intro);
        gap(content, 22);

        LinearLayout main = card();
        content.addView(main);
        status = text("尚未开启屏幕翻译", 15, green, true);
        main.addView(status);
        gap(main, 14);
        start = button("开始翻译", true);
        main.addView(start, new LinearLayout.LayoutParams(-1, dp(54)));
        start.setOnClickListener(v -> begin());
        gap(main, 8);
        stop = button("停止翻译", false);
        main.addView(stop, new LinearLayout.LayoutParams(-1, dp(48)));
        stop.setOnClickListener(v -> {
            stopService(new Intent(this, CaptureService.class));
            status.setText("已停止");
            refreshState();
        });
        gap(main, 10);
        main.addView(text("首次使用需下载语言模型（可能消耗数十 MB）。录屏和悬浮窗均需你亲自授权。", 13, muted, false));

        gap(content, 18);
        content.addView(text("翻译设置", 20, ink, true));
        gap(content, 8);
        LinearLayout settings = card();
        content.addView(settings);
        settings.addView(text("原文语言", 15, ink, true));
        addOptions(settings, SourceLanguage.PREF, new String[]{"日语 · 日本語", "英语 · English", "德语 · Deutsch"}, 0);
        gap(settings, 4);
        settings.addView(text("译文固定为简体中文。运行中可切换，首次使用新语言需联网下载模型。", 12, muted, false));
        gap(settings, 12);
        settings.addView(text("识别区域", 15, ink, true));
        addOptions(settings, "region", new String[]{"整个画面", "画面下半部（适合字幕）"}, 0);
        gap(settings, 12);
        settings.addView(text("刷新频率", 15, ink, true));
        addOptions(settings, "speed", new String[]{"快速 · 约 0.7 秒扫描", "均衡 · 约 1.4 秒扫描", "省电 · 约 2.2 秒扫描"}, 1);
        gap(settings, 12);
        settings.addView(text("中文字幕字号", 15, ink, true));
        addOptions(settings, "font", new String[]{"小", "标准", "大"}, 1);
        gap(settings, 12);
        settings.addView(text("字幕弹窗位置", 15, ink, true));
        addSlider(settings, "垂直位置（顶部 → 底部）", "overlay_y", 100, prefs.getInt("overlay_position", 2) * 50);
        addSlider(settings, "水平位置（左 → 右）", "overlay_x", 100, 50);
        addSlider(settings, "字幕宽度（窄 → 宽）", "overlay_width", 60, 60);
        gap(settings, 8);
        settings.addView(text("扫描间隔不等于翻译延迟；复杂画面可能更慢。设置将在下一次扫描时生效。", 12, muted, false));

        gap(content, 18);
        content.addView(text("AI 与语音增强", 20, ink, true));
        gap(content, 8);
        addAiSettings(content);

        gap(content, 20);
        content.addView(text("字幕效果预览", 20, ink, true));
        gap(content, 8);
        LinearLayout preview = column();
        preview.setPadding(dp(14), dp(18), dp(14), dp(12));
        preview.setBackground(round(Color.rgb(218, 231, 225), 20));
        sourceDemo = text(SourceLanguage.selected(prefs).preview, 19, ink, true);
        sourceDemo.setGravity(Gravity.CENTER);
        preview.addView(sourceDemo);
        gap(preview, 30);
        subtitleDemo = text("明天一定会是个好日子。", fontSp(), Color.WHITE, true);
        subtitleDemo.setGravity(Gravity.CENTER);
        subtitleDemo.setPadding(dp(10), dp(12), dp(10), dp(12));
        subtitleDemo.setBackground(round(Color.rgb(25, 36, 34), 12));
        preview.addView(subtitleDemo, new LinearLayout.LayoutParams(-1, -2));
        content.addView(preview);

        gap(content, 18);
        TextView privacy = text("隐私与权限", 18, ink, true);
        content.addView(privacy);
        gap(content, 6);
        content.addView(text("截图仅在内存中处理，不保存、不上传。默认不使用麦克风或第三方 AI。启用第三方 AI 后识别出的文字可能上传；停止翻译后停止屏幕捕获和语音识别。请勿翻译密码、私密聊天或其他敏感内容；系统禁止录屏的界面不会被强行读取。", 14, muted, false));
        gap(content, 10);
        Button permission = button("管理悬浮窗权限", false);
        permission.setOnClickListener(v -> openOverlay());
        content.addView(permission, new LinearLayout.LayoutParams(-1, dp(48)));
    }

    private void addSlider(LinearLayout host, String label, String key, int max, int fallback) {
        host.addView(text(label, 13, muted, false));
        SeekBar slider = new SeekBar(this);
        slider.setMax(max);
        slider.setProgress(Math.max(0, Math.min(max, prefs.getInt(key, fallback))));
        host.addView(slider);
        slider.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(SeekBar bar, int value, boolean fromUser) {
                if (fromUser) prefs.edit().putInt(key, value).apply();
            }
            @Override public void onStartTrackingTouch(SeekBar bar) {}
            @Override public void onStopTrackingTouch(SeekBar bar) {}
        });
    }

    private void addAiSettings(LinearLayout content) {
        LinearLayout ai = card();
        content.addView(ai);
        CheckBox useApi = new CheckBox(this);
        useApi.setText("使用第三方 AI API 翻译"); useApi.setTextSize(15); useApi.setTextColor(ink);
        useApi.setChecked(prefs.getBoolean("ai_enabled", false)); ai.addView(useApi);
        TextView warning = text("开启后，屏幕识别文字或语音转写内容会发送到你填写的第三方服务。请勿翻译密码、私密聊天或敏感信息；API 费用、隐私政策和数据保留由服务商决定。", 12, Color.rgb(174, 91, 35), false);
        ai.addView(warning);
        LinearLayout apiFields = column(); ai.addView(apiFields);
        addApiField(apiFields, "API 地址", "ai_endpoint", "https://api.openai.com/v1/chat/completions", false);
        addApiField(apiFields, "API Key", "ai_key", "", true);
        addApiField(apiFields, "模型名称", "ai_model", "gpt-4o-mini", false);
        apiFields.addView(text("默认提示词：把屏幕中的语言翻译成简单、自然、易懂的简体中文，只输出译文。额外思考和联网搜索默认不请求；模型实际支持情况取决于 API 服务商。", 12, muted, false));
        CheckBox thinking = new CheckBox(this); thinking.setText("允许模型进行额外思考（默认关闭）"); thinking.setTextColor(ink);
        thinking.setChecked(prefs.getBoolean("ai_thinking", false)); apiFields.addView(thinking);
        CheckBox webSearch = new CheckBox(this); webSearch.setText("允许联网搜索（默认关闭）"); webSearch.setTextColor(ink);
        webSearch.setChecked(prefs.getBoolean("ai_web_search", false)); apiFields.addView(webSearch);
        CheckBox voice = new CheckBox(this); voice.setText("同时识别麦克风语音"); voice.setTextColor(ink);
        voice.setChecked(prefs.getBoolean("voice_enabled", false)); ai.addView(voice);
        ai.addView(text("仅使用 Android 12 及以上系统提供的设备端语音识别，需要对应语言包。开启后请重新启动翻译；不会回退到云端语音识别。", 12, muted, false));
        Runnable visibility = () -> apiFields.setVisibility(useApi.isChecked() ? View.VISIBLE : View.GONE);
        visibility.run();
        useApi.setOnCheckedChangeListener((button, checked) -> {
            if (checked) {
                new AlertDialog.Builder(this).setTitle("开启第三方 AI 翻译？")
                        .setMessage("开启后，幕译会把识别到的文字或语音转写内容上传到你填写的 API 服务商。服务商可能记录、处理或保留这些内容；请先确认你信任该服务，并不要翻译密码或敏感信息。")
                        .setNegativeButton("取消", (d, w) -> useApi.setChecked(false))
                        .setOnCancelListener(d -> useApi.setChecked(false))
                        .setPositiveButton("我了解，继续", (d, w) -> { prefs.edit().putBoolean("ai_enabled", true).putBoolean("ai_warning_shown", true).apply(); visibility.run(); })
                        .show();
            } else { prefs.edit().putBoolean("ai_enabled", checked).apply(); visibility.run(); }
        });
        thinking.setOnCheckedChangeListener((b, checked) -> prefs.edit().putBoolean("ai_thinking", checked).apply());
        webSearch.setOnCheckedChangeListener((b, checked) -> prefs.edit().putBoolean("ai_web_search", checked).apply());
        voice.setOnCheckedChangeListener((b, checked) -> prefs.edit().putBoolean("voice_enabled", checked).apply());
    }

    private void addApiField(LinearLayout host, String label, String key, String defaultValue, boolean secret) {
        host.addView(text(label, 13, muted, false));
        EditText field = new EditText(this); field.setText(prefs.getString(key, defaultValue)); field.setTextSize(14); field.setSingleLine(true);
        field.setHint(defaultValue); field.setPadding(dp(12), dp(4), dp(12), dp(4));
        field.setInputType(secret ? InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD : InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_URI);
        field.setBackground(round(Color.rgb(239, 244, 242), 10)); host.addView(field, new LinearLayout.LayoutParams(-1, dp(48)));
        field.addTextChangedListener(new TextWatcher() {
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            public void onTextChanged(CharSequence s, int start, int before, int count) { prefs.edit().putString(key, s.toString().trim()).apply(); }
            public void afterTextChanged(Editable e) {}
        });
    }

    private void addOptions(LinearLayout host, String key, String[] options, int defaultIndex) {
        RadioGroup group = new RadioGroup(this);
        group.setOrientation(RadioGroup.VERTICAL);
        int ind = prefs.getInt(key, defaultIndex);
        for (int i = 0; i < options.length; i++) {
            RadioButton rb = new RadioButton(this);
            rb.setId(View.generateViewId());
            rb.setText(options[i]);
            rb.setTextColor(ink);
            rb.setTextSize(14);
            rb.setMinHeight(dp(42));
            group.addView(rb);
            if (i == ind) group.check(rb.getId());
        }
        group.setOnCheckedChangeListener((g, id) -> {
            for (int i = 0; i < g.getChildCount(); i++) if (g.getChildAt(i).getId() == id) {
                prefs.edit().putInt(key, i).apply();
                if (subtitleDemo != null) subtitleDemo.setTextSize(fontSp());
                if (SourceLanguage.PREF.equals(key)) {
                    if (sourceDemo != null) sourceDemo.setText(SourceLanguage.selected(prefs).preview);
                    if (intro != null) intro.setText(languageSubtitle());
                    if (!CaptureService.running && !downloading) status.setText("尚未开启屏幕翻译 · " + SourceLanguage.selected(prefs).nameChinese);
                }
                break;
            }
        });
        host.addView(group);
    }
    private String languageSubtitle() {
        return SourceLanguage.selected(prefs).nameChinese + " → 简体中文 · 屏幕实时翻译";
    }
    private int fontSp() { return new int[]{15, 18, 22}[Math.max(0, Math.min(2, prefs.getInt("font", 1)))]; }
    private void begin() {
        if (downloading || askingCapture || CaptureService.running) return;
        if (!Settings.canDrawOverlays(this)) {
            openOverlay();
            return;
        }
        if (prefs.getBoolean("voice_enabled", false) && checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{Manifest.permission.RECORD_AUDIO}, AUDIO);
            return;
        }
        if (Build.VERSION.SDK_INT >= 33 && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED &&
                !prefs.getBoolean("notificationAsked", false)) {
            prefs.edit().putBoolean("notificationAsked", true).apply();
            requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS}, NOTIFY);
            return;
        }
        prepareModel();
    }
    private void openOverlay() {
        try {
            startActivityForResult(new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:" + getPackageName())), OVERLAY);
        } catch (Exception e) {
            status.setText("请在系统设置中为幕译允许悬浮窗");
        }
    }
    @Override public void onRequestPermissionsResult(int request, String[] permissions, int[] results) {
        super.onRequestPermissionsResult(request, permissions, results);
        if (request == AUDIO && results.length > 0 && results[0] == PackageManager.PERMISSION_GRANTED) { begin(); return; }
        if (request == NOTIFY) prepareModel();
    }
    private void prepareModel() {
        if (downloading || askingCapture || CaptureService.running) return;
        downloading = true;
        preparingLanguage = SourceLanguage.selected(prefs);
        refreshState();
        prepareTranslator = Translation.getClient(new TranslatorOptions.Builder()
                .setSourceLanguage(preparingLanguage.mlCode)
                .setTargetLanguage(TranslateLanguage.CHINESE).build());
        prepareTranslator.downloadModelIfNeeded(new DownloadConditions.Builder().build())
                .addOnSuccessListener(unused -> {
                    if (isDestroyed()) return;
                    SourceLanguage prepared = preparingLanguage;
                    finishPrepare();
                    if (SourceLanguage.selected(prefs) != prepared) {
                        if (resumed) prepareModel();
                        else status.setText("语言已切换，请重新点击开始翻译");
                        return;
                    }
                    status.setText(prepared.nameChinese + "翻译模型已就绪");
                    if (resumed) requestCapture();
                })
                .addOnFailureListener(e -> {
                    if (isDestroyed()) return;
                    finishPrepare();
                    status.setText("模型下载失败，请检查网络后重试");
                });
    }
    private void finishPrepare() {
        downloading = false;
        if (prepareTranslator != null) { prepareTranslator.close(); prepareTranslator = null; }
        refreshState();
    }
    private void requestCapture() {
        try {
            MediaProjectionManager manager = getSystemService(MediaProjectionManager.class);
            askingCapture = true;
            startActivityForResult(manager.createScreenCaptureIntent(), PROJECTION);
            refreshState();
        } catch (Exception e) {
            askingCapture = false;
            refreshState();
            status.setText("无法打开系统录屏授权");
        }
    }
    @Override protected void onActivityResult(int request, int result, Intent data) {
        super.onActivityResult(request, result, data);
        if (request == OVERLAY) {
            status.setText(Settings.canDrawOverlays(this) ? "悬浮窗已授权，请点击开始翻译" : "需要悬浮窗权限才能显示字幕");
        } else if (request == PROJECTION) {
            askingCapture = false;
            if (result != RESULT_OK || data == null) {
                refreshState();
                status.setText("你未授权屏幕读取");
                return;
            }
            if (!Settings.canDrawOverlays(this)) {
                status.setText("悬浮窗权限已关闭");
                return;
            }
            Intent service = new Intent(this, CaptureService.class)
                    .putExtra("projectionCode", result)
                    .putExtra("projectionData", data);
            try {
                startForegroundService(service);
                status.setText("正在启动…");
                // Keep this activity available; the user can immediately switch to the desired app.
            } catch (Exception e) {
                status.setText("启动失败，请重新授权后重试");
            }
        }
    }
    private void refreshState() {
        if (start == null) return;
        boolean running = CaptureService.running;
        start.setEnabled(!running && !downloading && !askingCapture);
        stop.setEnabled(running);
        if (running) status.setText(CaptureService.status);
        else if (downloading) status.setText("正在准备" + preparingLanguage.nameChinese + "翻译模型…");
        else if (askingCapture) status.setText("等待系统屏幕共享授权…");
        else if (status.getText().toString().equals("正在启动…") || status.getText().toString().startsWith("翻译运行中") ||
                status.getText().toString().startsWith("正在初始化")) status.setText(CaptureService.status);
    }
    @Override protected void onResume() {
        super.onResume(); resumed = true; ui.removeCallbacks(refresh); ui.post(refresh);
    }
    @Override protected void onPause() { resumed = false; ui.removeCallbacks(refresh); super.onPause(); }
    @Override protected void onDestroy() {
        ui.removeCallbacks(refresh);
        if (prepareTranslator != null) prepareTranslator.close();
        super.onDestroy();
    }
    private LinearLayout column() { LinearLayout l = new LinearLayout(this); l.setOrientation(LinearLayout.VERTICAL); return l; }
    private LinearLayout card() {
        LinearLayout l = column(); l.setPadding(dp(16), dp(16), dp(16), dp(16)); l.setBackground(round(Color.WHITE, 20)); return l;
    }
    private TextView text(String value, int size, int color, boolean bold) {
        TextView v = new TextView(this); v.setText(value); v.setTextSize(size); v.setTextColor(color);
        if (bold) v.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        v.setLineSpacing(dp(2), 1f); return v;
    }
    private Button button(String label, boolean primary) {
        Button b = new Button(this); b.setText(label); b.setTextSize(16); b.setAllCaps(false);
        b.setTextColor(primary ? Color.WHITE : green);
        b.setBackgroundTintList(null);
        b.setBackground(round(primary ? green : Color.rgb(228, 239, 235), 13));
        b.setStateListAnimator(null);
        return b;
    }
    private GradientDrawable round(int fill, int radius) {
        GradientDrawable d = new GradientDrawable(); d.setColor(fill); d.setCornerRadius(dp(radius)); return d;
    }
    private void gap(LinearLayout parent, int height) { parent.addView(new View(this), new LinearLayout.LayoutParams(1, dp(height))); }
    private int dp(float n) { return Math.round(n * getResources().getDisplayMetrics().density); }
}
