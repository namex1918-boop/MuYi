package com.mark.screenlingo;

import android.Manifest;
import android.app.Activity;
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
import com.google.mlkit.common.model.DownloadConditions;
import com.google.mlkit.nl.translate.*;

public final class MainActivity extends Activity {
    static final String PREFS = "settings";
    static final int OVERLAY = 10, PROJECTION = 11, NOTIFY = 12;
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
        gap(settings, 8);
        settings.addView(text("扫描间隔不等于翻译延迟；复杂画面可能更慢。设置将在下一次扫描时生效。", 12, muted, false));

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
        content.addView(text("截图仅在内存中处理，不保存、不上传，也不录制声音。停止翻译后立即停止屏幕捕获。请勿翻译密码、私密聊天或其他敏感内容；系统禁止录屏的界面不会被强行读取。", 14, muted, false));
        gap(content, 10);
        Button permission = button("管理悬浮窗权限", false);
        permission.setOnClickListener(v -> openOverlay());
        content.addView(permission, new LinearLayout.LayoutParams(-1, dp(48)));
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
