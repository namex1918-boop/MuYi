package com.mark.screenlingo;

import android.Manifest;
import androidx.appcompat.app.AlertDialog;
import com.google.android.material.bottomsheet.BottomSheetDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.view.WindowCompat;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import android.graphics.*;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.view.MotionEvent;
import java.io.*;
import java.util.List;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.content.res.ColorStateList;
import android.media.projection.MediaProjectionManager;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.provider.OpenableColumns;
import android.view.Gravity;
import android.view.View;
import android.widget.*;
import android.text.InputType;
import android.text.TextWatcher;
import android.text.Editable;
import com.google.mlkit.common.model.DownloadConditions;
import com.google.mlkit.nl.translate.*;

public final class MainActivity extends AppCompatActivity {
    static final String PREFS = "settings";
    static final int OVERLAY = 10, PROJECTION = 11, NOTIFY = 12, AUDIO = 13, IMPORT_MODEL = 14, IMPORT_BACKGROUND = 15;
    private static final int HOME=0, TRANSLATE=1, SETTINGS=2, API_LIST=3, API_EDIT=4, ABOUT=5, SET_LANGUAGE=6, SET_APPEARANCE=7, SET_SUBTITLE=8, SET_MODELS=9, SET_AUDIO=10, SET_PRIVACY=11;
    static volatile boolean ownUiVisible;
    private final Handler ui = new Handler(Looper.getMainLooper());
    private TextView status, homeSummary, screenResult, voiceResult, engineSummary;
    private LinearLayout page, body;
    private FrameLayout root,contentHost;
    private View modelSettingsAnchor, speechSettingsAnchor;
    private NavigationChrome navigation;
    private boolean dark;
    private LinearLayout shellColumn;
    private Button manualSourceButton,manualTargetButton,sourceButton,targetButton;
    private TextView manualOriginalView;
    private ScrollView scroll;
    private int currentPage=HOME;
    private boolean importing, downloadingSpeech, testing, testingLocal, importingBackground, starting;
    private Button start, stop;
    private Switch screenMode, voiceMode;
    private RadioGroup engineGroup, languageGroup, targetGroup, manualSourceGroup,manualTargetGroup;
    private TextView manualResultView,manualStatusView;
    private EditText manualInput;
    private Button manualButton;
    private Translator manualTranslator;
    private boolean manualBusy;
    private String manualDraft="",manualResult="",manualStatus="";
    private Spinner languagePicker,modelPicker,apiPicker;
    private SharedPreferences prefs;
    private Translator prepareTranslator;
    private boolean downloading, resumed, askingCapture;
    private SourceLanguage preparingLanguage;
    private Bitmap customBackground,blurredBackground;
    private View backgroundPreview;
    private WallpaperAppearance palette=WallpaperAppearance.blue();
    private final java.util.concurrent.ExecutorService wallpaperWorker=java.util.concurrent.Executors.newSingleThreadExecutor();
    private java.util.concurrent.Future<?> blurJob;
    private int blurGeneration,secureGeneration;
    private boolean checkingUpdate;
    private String updateStatus="";

    private String idleStatus="";
    private int ink=0xff171b24, muted=0xff5f6775, green=0xff2457d6, paper=0xfff6f7f9, cardColor=Color.WHITE, soft=0xffeef0f4, primaryInk=Color.WHITE;
    private final String[] providerNames={"自定义 / OpenAI 兼容","OpenAI","DeepSeek","Gemini（兼容接口）","通义千问（DashScope）","硅基流动"};
    private final String[] providerEndpoints={"https://api.openai.com/v1/chat/completions","https://api.openai.com/v1/chat/completions","https://api.deepseek.com/chat/completions","https://generativelanguage.googleapis.com/v1beta/openai/chat/completions","https://dashscope.aliyuncs.com/compatible-mode/v1/chat/completions","https://api.siliconflow.cn/v1/chat/completions"};
    private final String[] providerModels={"gpt-4o-mini","gpt-4o-mini","deepseek-chat","gemini-2.5-flash","qwen-plus","Qwen/Qwen3-8B"};
    private final Runnable refresh = new Runnable() {
        @Override public void run() { refreshState(); ui.postDelayed(this, 500); }
    };

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        WindowCompat.setDecorFitsSystemWindows(getWindow(),false);
        getWindow().setStatusBarColor(Color.TRANSPARENT);
        getWindow().setNavigationBarColor(Color.TRANSPARENT);
        if(Build.VERSION.SDK_INT>=29)getWindow().setNavigationBarContrastEnforced(false);
        androidx.core.view.WindowInsetsControllerCompat ctl=WindowCompat.getInsetsController(getWindow(),getWindow().getDecorView());
        ctl.setAppearanceLightStatusBars(true);ctl.setAppearanceLightNavigationBars(true);
        getWindow().setSoftInputMode(android.view.WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
        prefs = getSharedPreferences(PREFS, MODE_PRIVATE);
        if (!prefs.getBoolean("migrated_v13", false)) prefs.edit().putBoolean("voice_enabled", false).putBoolean("migrated_v13", true).apply();
        if(!prefs.getBoolean("api_profiles_migrated",false)){saveApiProfile(providerIndex());prefs.edit().putBoolean("api_profiles_migrated",true).apply();}
        if(!ApiKeys.migrate(prefs))Toast.makeText(this,"旧密钥加密未完成，已保留原配置，请重启重试",Toast.LENGTH_LONG).show();
        customBackground=BitmapFactory.decodeFile(backgroundFile().getAbsolutePath());
        if(state!=null){manualDraft=state.getString("draft","");manualResult=state.getString("result","");manualStatus=state.getString("manualStatus","");}
        updatePalette();showPage(state==null?HOME:state.getInt("page",HOME));scheduleBlur();
    }
    @Override protected void onSaveInstanceState(Bundle state){state.putInt("page",currentPage);state.putString("draft",manualDraft);state.putString("result",manualResult);state.putString("manualStatus",manualBusy?"":manualStatus);super.onSaveInstanceState(state);}
    private void showPage(int index){
        if(index==TRANSLATE)showTranslate();else if(index==SETTINGS)showSettings();else if(index==API_LIST||index==API_EDIT)apiPage();else if(index==ABOUT)aboutPage();else if(index>=SET_LANGUAGE&&index<=SET_PRIVACY)showSettingsDetail(index);else showHome();
    }
    private void ensureShell(int index){
        if(root!=null)return;
        root=new FrameLayout(this);root.setBackground(backgroundDrawable());
        shellColumn=column();root.addView(shellColumn,new FrameLayout.LayoutParams(-1,-1));
        contentHost=new FrameLayout(this);shellColumn.addView(contentHost,new LinearLayout.LayoutParams(-1,0,1));
        navigation=new NavigationChrome(this,root,shellColumn,contentHost,Math.min(index,2),i->{
            if(currentPage==i)return;
            ((android.view.inputmethod.InputMethodManager)getSystemService(INPUT_METHOD_SERVICE)).hideSoftInputFromWindow(root.getWindowToken(),0);
            showPage(i);
        },this::updatePagePadding);
        ViewCompat.setOnApplyWindowInsetsListener(root,(v,insets)->{
            navigation.setInsets(insets.getInsets(WindowInsetsCompat.Type.systemBars()|WindowInsetsCompat.Type.displayCutout()),
                insets.getInsets(WindowInsetsCompat.Type.ime()),insets.isVisible(WindowInsetsCompat.Type.ime()));
            return WindowInsetsCompat.CONSUMED;
        });
        setContentView(root);ViewCompat.requestApplyInsets(root);
    }
    private int interfaceStyle(){return prefs.getInt("interface_style",NavigationChrome.MATERIAL)==NavigationChrome.GLASS?NavigationChrome.GLASS:NavigationChrome.MATERIAL;}
    private void updatePagePadding(){
        if(page==null||scroll==null||navigation==null)return;
        int width=scroll.getWidth();
        int pad=Math.max(dp(16),(width-dp(720))/2);
        int bottom=dp(16)+navigation.scrollClearance();
        if(page.getPaddingLeft()!=pad||page.getPaddingBottom()!=bottom)page.setPadding(pad,dp(8),pad,bottom);
    }
    private void themeNavigation(){
        if(navigation==null)return;
        navigation.apply(interfaceStyle(),prefs.getBoolean("navigation_floating",false),
            prefs.getBoolean("glass_reduce_transparency",false),dark,cardColor,green,muted,ink);
        androidx.core.view.WindowInsetsControllerCompat ctl=WindowCompat.getInsetsController(getWindow(),getWindow().getDecorView());
        ctl.setAppearanceLightStatusBars(!dark);ctl.setAppearanceLightNavigationBars(!dark);
    }
    private LinearLayout shell(String heading,int index){
        int previous=currentPage,oldScroll=scroll==null?0:scroll.getScrollY();
        boolean oldSensitive=isSensitive(previous),newSensitive=isSensitive(index);
        final int transition=++secureGeneration;
        if(newSensitive||oldSensitive)getWindow().addFlags(android.view.WindowManager.LayoutParams.FLAG_SECURE);
        currentPage=index;backgroundPreview=null;
        status=null;homeSummary=null;screenResult=null;voiceResult=null;engineSummary=null;start=null;stop=null;
        screenMode=null;voiceMode=null;engineGroup=null;languageGroup=null;targetGroup=null;manualSourceGroup=null;manualTargetGroup=null;manualInput=null;manualButton=null;manualResultView=null;manualStatusView=null;manualOriginalView=null;manualSourceButton=null;manualTargetButton=null;sourceButton=null;targetButton=null;languagePicker=null;modelPicker=null;apiPicker=null;
        ensureShell(index);navigation.setSensitive(newSensitive||oldSensitive||((getWindow().getAttributes().flags&android.view.WindowManager.LayoutParams.FLAG_SECURE)!=0));themeNavigation();root.setBackground(backgroundDrawable());
        contentHost.removeAllViews();
        body=column();body.setBackground(backgroundDrawable());body.setFocusableInTouchMode(true);body.setDescendantFocusability(android.view.ViewGroup.FOCUS_BEFORE_DESCENDANTS);
        LinearLayout header=column();header.setPadding(dp(16),dp(8),dp(16),dp(8));
        header.addView(text(heading,24,ink,true));body.addView(header,new LinearLayout.LayoutParams(-1,-2));
        scroll=new ScrollView(this);scroll.setFillViewport(true);scroll.setVerticalScrollBarEnabled(false);
        page=column();page.setPadding(dp(16),dp(8),dp(16),dp(16)+navigation.scrollClearance());
        scroll.addView(page,new ScrollView.LayoutParams(-1,-2));body.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));
        final ScrollView nextScroll=scroll;final LinearLayout incoming=body,contentPage=page;
        scroll.addOnLayoutChangeListener((v,l,t,r,b,ol,ot,or,ob)->{if(scroll==v)updatePagePadding();navigation.refresh();});
        scroll.setOnScrollChangeListener((v,x,y,ox,oy)->navigation.refresh());
        contentHost.addView(incoming,new FrameLayout.LayoutParams(-1,-1));
        navigation.setSelected(Math.min(index,2));navigation.refresh();
        if(previous==index&&oldScroll>0)nextScroll.post(()->nextScroll.scrollTo(0,oldScroll));
        incoming.post(()->applyControlTheme(incoming));
        if(!newSensitive)incoming.postOnAnimation(()->incoming.postOnAnimation(()->{
            if(secureGeneration==transition&&!isSensitive(currentPage)){getWindow().clearFlags(android.view.WindowManager.LayoutParams.FLAG_SECURE);navigation.setSensitive(false);}
        }));
        return page;
    }
    private static boolean isSensitive(int page){return page==API_LIST||page==API_EDIT;}
    private AlertDialog.Builder secureDialog(){
        return new AlertDialog.Builder(this){
            @Override public AlertDialog show(){AlertDialog dialog=create();if(dialog.getWindow()!=null)dialog.getWindow().addFlags(android.view.WindowManager.LayoutParams.FLAG_SECURE);dialog.show();return dialog;}
        };
    }

    private int providerIndex(){return Math.max(0,Math.min(providerNames.length-1,prefs.getInt("api_preset",0)));}
    private void saveApiProfile(int i){
        String prefix="api_profile_"+i+"_";
        prefs.edit().putString(prefix+"endpoint",prefs.getString("ai_endpoint",providerEndpoints[i]))
            .putString(prefix+"key",prefs.getString("ai_key",""))
            .putString(prefix+"model",prefs.getString("ai_model",providerModels[i])).apply();
    }
    private void selectApiProfile(int pos){
        if(pos==providerIndex()||pos<0||pos>=providerNames.length||locked())return;
        saveApiProfile(providerIndex());String prefix="api_profile_"+pos+"_";
        prefs.edit().putInt("api_preset",pos).putString("ai_endpoint",prefs.getString(prefix+"endpoint",providerEndpoints[pos]))
            .putString("ai_key",prefs.getString(prefix+"key","")).putString("ai_model",prefs.getString(prefix+"model",providerModels[pos])).apply();
    }
    private int selectedEngine(){return prefs.getBoolean("ai_enabled",false)?2:prefs.getBoolean("local_llm",false)?1:0;}
    private String engineName(){
        if(SourceLanguage.selected(prefs).isChineseScript())return "本机繁简转换";
        if(selectedEngine()==1){LocalModels.Entry e=LocalModels.selected(this);return e==null?"本地模型 · 未导入":e.label;}
        if(selectedEngine()==2)return providerNames[providerIndex()]+" · "+prefs.getString("ai_model",providerModels[providerIndex()]);
        return "Google ML Kit";
    }
    private static final String[] SOURCE_LABELS={"日语","英语","德语","繁体中文"};
    private static final String[] TARGET_LABELS={"简体中文","繁体中文"};
    /** Compact two-column direct-child RadioGroup keeps normal checked-state/accessibility semantics. */
    private final class ChoiceGrid extends RadioGroup {
        private int rowHeight,cellWidth,horizontalGap;
        ChoiceGrid(){super(MainActivity.this);setOrientation(VERTICAL);}
        @Override protected void onMeasure(int widthSpec,int heightSpec){
            int width=MeasureSpec.getSize(widthSpec);horizontalGap=dp(8);
            cellWidth=Math.max(1,(width-horizontalGap)/2);rowHeight=dp(48);
            for(int i=0;i<getChildCount();i++){
                View child=getChildAt(i);child.measure(MeasureSpec.makeMeasureSpec(cellWidth,MeasureSpec.EXACTLY),MeasureSpec.makeMeasureSpec(0,MeasureSpec.UNSPECIFIED));
                rowHeight=Math.max(rowHeight,child.getMeasuredHeight());
            }
            for(int i=0;i<getChildCount();i++)getChildAt(i).measure(MeasureSpec.makeMeasureSpec(cellWidth,MeasureSpec.EXACTLY),MeasureSpec.makeMeasureSpec(rowHeight,MeasureSpec.EXACTLY));
            int rows=(getChildCount()+1)/2;setMeasuredDimension(width,rows*rowHeight+Math.max(0,rows-1)*dp(8)+dp(12));
        }
        @Override protected void onLayout(boolean changed,int l,int t,int r,int b){
            for(int i=0;i<getChildCount();i++){
                int x=(i%2)*(cellWidth+horizontalGap),y=dp(6)+(i/2)*(rowHeight+dp(8));
                getChildAt(i).layout(x,y,x+cellWidth,y+rowHeight);
            }
        }
    }
    private int colorMix(int from,int to,float amount){
        return Color.rgb(Math.round(Color.red(from)*(1-amount)+Color.red(to)*amount),Math.round(Color.green(from)*(1-amount)+Color.green(to)*amount),Math.round(Color.blue(from)*(1-amount)+Color.blue(to)*amount));
    }
    private void styleChoice(RadioButton r,boolean centered){
        r.setTextSize(14);r.setMinHeight(dp(48));r.setMinimumHeight(dp(48));
        r.setButtonDrawable(null);
        r.setGravity(centered?Gravity.CENTER:Gravity.START|Gravity.CENTER_VERTICAL);
        r.setPadding(dp(12),dp(8),dp(12),dp(8));
        r.setTextColor(new ColorStateList(new int[][]{new int[]{-android.R.attr.state_enabled},new int[]{android.R.attr.state_checked},new int[]{}},new int[]{muted,green,ink}));
        android.graphics.drawable.StateListDrawable states=new android.graphics.drawable.StateListDrawable();
        states.addState(new int[]{-android.R.attr.state_enabled},outline(soft,12,0));
        states.addState(new int[]{android.R.attr.state_checked},outline(colorMix(cardColor,green,.14f),12,0));
        states.addState(new int[]{},outline(soft,12,0));
        r.setBackground(new RippleDrawable(ColorStateList.valueOf(0x227394bf),states,null));
    }
    private RadioGroup choices(LinearLayout host,String[] labels,int selected,int base,java.util.function.IntConsumer listener){
        RadioGroup group=new ChoiceGrid();
        for(int i=0;i<labels.length;i++){
            RadioButton r=new RadioButton(this);r.setId(base+i);r.setText(labels[i]);styleChoice(r,true);
            group.addView(r,new RadioGroup.LayoutParams(-1,-2));
        }
        group.check(base+Math.max(0,Math.min(labels.length-1,selected)));host.addView(group,new LinearLayout.LayoutParams(-1,-2));
        group.setOnCheckedChangeListener((g,id)->{int i=id-base;if(i>=0&&i<labels.length)listener.accept(i);});return group;
    }
    private void enableChoices(RadioGroup group,boolean enabled){
        if(group!=null)for(int i=0;i<group.getChildCount();i++)group.getChildAt(i).setEnabled(enabled);
    }
    private void divider(LinearLayout host){
        View line=new View(this);line.setBackgroundColor(colorMix(cardColor,muted,.16f));
        host.addView(line,new LinearLayout.LayoutParams(-1,Math.max(1,dp(.5f))));
    }
    private void detail(LinearLayout host,String title,String summary,String full){
        menuRow(host,title,summary,()->new AlertDialog.Builder(this).setTitle(title).setMessage(full).setPositiveButton("关闭",null).show());
    }
    private LinearLayout languageRow(boolean manual){
        LinearLayout row=new LinearLayout(this);row.setGravity(Gravity.CENTER_VERTICAL);
        int source=manual?manualSource():SourceLanguage.selected(prefs).ordinal(),target=manual?manualTarget():TargetLanguage.selected(prefs).ordinal();
        Button a=button(SOURCE_LABELS[source]+" ▾",false),b=button(TARGET_LABELS[target]+" ▾",false);
        row.addView(a,new LinearLayout.LayoutParams(0,-2,1));
        TextView arrow=text("⇄",20,muted,false);arrow.setGravity(Gravity.CENTER);arrow.setContentDescription("翻译方向");row.addView(arrow,new LinearLayout.LayoutParams(dp(32),-2));
        row.addView(b,new LinearLayout.LayoutParams(0,-2,1));
        if(manual){manualSourceButton=a;manualTargetButton=b;}else{sourceButton=a;targetButton=b;}
        a.setEnabled(manual?!manualBusy:!locked());b.setEnabled(a.isEnabled());
        a.setOnClickListener(v->languageSheet(manual,true));b.setOnClickListener(v->languageSheet(manual,false));
        return row;
    }
    private void languageSheet(boolean manual,boolean source){
        if(manual?manualBusy:locked())return;
        BottomSheetDialog dialog=new BottomSheetDialog(this);
        LinearLayout list=column();list.setPadding(dp(16),dp(16),dp(16),dp(24));list.setBackgroundColor(cardColor);
        list.addView(text(source?"原文语言":"译文语言",20,ink,true));gap(list,8);
        String[] labels=source?SOURCE_LABELS:TARGET_LABELS;
        int current=source?(manual?manualSource():SourceLanguage.selected(prefs).ordinal()):(manual?manualTarget():TargetLanguage.selected(prefs).ordinal());
        for(int i=0;i<labels.length;i++){
            final int chosen=i;Button item=button(labels[i]+(i==current?"  ✓":""),false);
            item.setGravity(Gravity.START|Gravity.CENTER_VERTICAL);
            if(i==current){item.setTextColor(green);item.setSelected(true);}
            item.setOnClickListener(v->{
                dialog.dismiss();if(manual?manualBusy:locked())return;
                if(chosen==current)return;
                if(manual){prefs.edit().putInt(source?"manual_source":"manual_target",chosen).apply();
                    (source?manualSourceButton:manualTargetButton).setText(labels[chosen]+" ▾");clearManualResult();
                }else{
                    prefs.edit().putInt(source?SourceLanguage.PREF:TargetLanguage.PREF,chosen).apply();
                    setStatus((source?"原文语言：":"译文语言：")+labels[chosen]);showPage(currentPage);
                }
            });list.addView(item,new LinearLayout.LayoutParams(-1,-2));gap(list,8);
        }
        ScrollView container=new ScrollView(this);container.setFillViewport(true);container.addView(list);dialog.setContentView(container);dialog.show();
    }
    private void addCaptureLanguageCard(LinearLayout content){
        LinearLayout lang=card();content.addView(lang);lang.addView(text("翻译语言",16,ink,true));gap(lang,8);lang.addView(languageRow(false));
    }
    private int manualSource(){return Math.max(0,Math.min(SourceLanguage.values().length-1,prefs.getInt("manual_source",SourceLanguage.selected(prefs).ordinal())));}
    private int manualTarget(){return Math.max(0,Math.min(1,prefs.getInt("manual_target",TargetLanguage.selected(prefs).ordinal())));}
    private void showHome(){
        LinearLayout content=shell("幕译",HOME);
        if(!prefs.contains("manual_source")||!prefs.contains("manual_target"))prefs.edit().putInt("manual_source",manualSource()).putInt("manual_target",manualTarget()).apply();
        LinearLayout panel=card();content.addView(panel);panel.addView(languageRow(true));gap(panel,8);
        manualInput=new EditText(this);manualInput.setTextSize(16);manualInput.setTextColor(ink);manualInput.setHintTextColor(muted);
        manualInput.setHint("输入或粘贴原文");manualInput.setGravity(Gravity.TOP|Gravity.START);
        manualInput.setInputType(InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_FLAG_MULTI_LINE);
        manualInput.setMinLines(2);manualInput.setMaxLines(4);manualInput.setPadding(dp(8),dp(8),dp(8),dp(8));
        manualInput.setFilters(new android.text.InputFilter[]{new android.text.InputFilter.LengthFilter(3000)});
        manualInput.setSaveEnabled(false);manualInput.setBackgroundColor(Color.TRANSPARENT);manualInput.setText(manualDraft);
        panel.addView(manualInput,new LinearLayout.LayoutParams(-1,-2));
        manualInput.addTextChangedListener(new TextWatcher(){
            public void beforeTextChanged(CharSequence s,int st,int count,int after){}
            public void onTextChanged(CharSequence s,int st,int before,int count){manualDraft=s.toString();if(!manualBusy)clearManualResult();}
            public void afterTextChanged(Editable e){}
        });
        gap(panel,8);manualButton=button("翻译",true);panel.addView(manualButton,new LinearLayout.LayoutParams(-1,-2));
        manualButton.setOnClickListener(v->translateManual());gap(panel,12);divider(panel);gap(panel,12);
        manualOriginalView=text("译文",13,muted,false);manualOriginalView.setTextIsSelectable(true);panel.addView(manualOriginalView);
        gap(panel,8);manualResultView=text("等待翻译",22,ink,false);manualResultView.setTextIsSelectable(true);manualResultView.setMinHeight(dp(32));panel.addView(manualResultView);
        gap(panel,8);manualStatusView=text("",12,muted,false);panel.addView(manualStatusView);
        updateManualUi();gap(content,12);
        LinearLayout live=column();live.setBackground(outline(0xff242b38,16,0));live.setPadding(dp(16),dp(12),dp(16),dp(12));content.addView(live);
        LinearLayout title=new LinearLayout(this);title.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout subtitle=column();title.addView(subtitle,new LinearLayout.LayoutParams(0,-2,1));
        subtitle.addView(text("Screen translation",12,0xffb9c2d0,false));subtitle.addView(text("屏幕翻译",20,Color.WHITE,true));
        title.addView(text("›",24,Color.WHITE,false));live.addView(title);gap(live,8);
        status=text("",12,0xffc4ccd7,false);homeSummary=text("",12,0xffc4ccd7,false);homeSummary.setMaxLines(1);homeSummary.setEllipsize(android.text.TextUtils.TruncateAt.END);
        screenResult=text("",16,Color.WHITE,false);screenResult.setMaxLines(2);
        live.addView(status);live.addView(homeSummary);live.addView(screenResult);
        live.setFocusable(true);live.setOnClickListener(v->showTranslate());refreshState();
    }
    private String manualEngineLabel(){return SourceLanguage.values()[manualSource()].isChineseScript()?"本机繁简转换 · 无需下载模型":"Google ML Kit · 端侧翻译";}
    private void clearManualResult(){manualResult="";manualStatus=manualEngineLabel();updateManualUi();}
    private void updateManualUi(){
        if(manualInput!=null)manualInput.setEnabled(!manualBusy);
        if(manualButton!=null){manualButton.setEnabled(!manualBusy&&!manualDraft.trim().isEmpty());manualButton.setText(manualBusy?"翻译中…":"翻译");}
        if(manualSourceButton!=null)manualSourceButton.setEnabled(!manualBusy);if(manualTargetButton!=null)manualTargetButton.setEnabled(!manualBusy);
        if(manualOriginalView!=null)setText(manualOriginalView,manualResult.isEmpty()?"译文":manualDraft.trim());
        if(manualResultView!=null)setText(manualResultView,manualResult.isEmpty()?"等待翻译":manualResult);
        if(manualStatusView!=null)setText(manualStatusView,manualStatus.isEmpty()?manualEngineLabel():manualStatus);
    }
    private void translateManual(){
        if(manualBusy||manualDraft.trim().isEmpty())return;
        final String original=manualDraft.trim();
        final SourceLanguage source=SourceLanguage.values()[manualSource()];
        final TargetLanguage target=TargetLanguage.at(manualTarget());
        // Ordinary text translation deliberately uses ML Kit without sending text to a third-party API.
        ((android.view.inputmethod.InputMethodManager)getSystemService(INPUT_METHOD_SERVICE)).hideSoftInputFromWindow(root.getWindowToken(),0);
        if(manualInput!=null)manualInput.clearFocus();
        manualBusy=true;manualResult="";manualStatus="正在准备离线翻译模型…";updateManualUi();
        if(source.isChineseScript()){
            manualStatus="正在本机转换…";updateManualUi();
            new Thread(()->{String value="",message;try{value=target.convert(original);message="本机繁简转换 · 已完成";}catch(Exception ex){message="中文书写形式转换失败";}
                final String result=value,feedback=message;ui.post(()->{if(isDestroyed())return;manualResult=result;manualStatus=feedback;manualBusy=false;updateManualUi();});
            },"script-conversion").start();return;
        }
        final Translator client;
        try{client=Translation.getClient(new TranslatorOptions.Builder().setSourceLanguage(source.mlCode)
                .setTargetLanguage(TranslateLanguage.CHINESE).build());manualTranslator=client;}
        catch(Exception e){manualBusy=false;manualStatus="无法初始化翻译";updateManualUi();return;}
        client.downloadModelIfNeeded(new DownloadConditions.Builder().build())
            .addOnSuccessListener(v->{
                if(isDestroyed()||manualTranslator!=client)return;
                manualStatus="正在本机翻译…";updateManualUi();
                client.translate(original).addOnSuccessListener(value->{
                    if(isDestroyed()||manualTranslator!=client)return;
                    try{manualResult=target.convert(value);manualStatus=source.nameChinese+" → "+target.label+" · 已完成";}
                    catch(Exception ex){manualResult="";manualStatus="中文书写形式转换失败";}
                    finishManual(client);
                }).addOnFailureListener(e->{if(manualTranslator==client){manualStatus="翻译失败，请重试";finishManual(client);}});
            }).addOnFailureListener(e->{if(manualTranslator==client){manualStatus="离线模型下载失败，请检查网络后重试";finishManual(client);}});
    }
    private void finishManual(Translator client){
        if(manualTranslator!=client)return;manualTranslator=null;client.close();manualBusy=false;updateManualUi();
    }
    private void showTranslate() {
        LinearLayout content=shell("翻译",TRANSLATE);
        LinearLayout controls=card();content.addView(controls);
        status=text("",14,muted,true);controls.addView(status);gap(controls,8);
        LinearLayout actions=new LinearLayout(this);
        start=button("开始翻译",true);actions.addView(start,new LinearLayout.LayoutParams(0,dp(48),1));start.setOnClickListener(v->begin());
        stop=button("停止",false);LinearLayout.LayoutParams stopParams=new LinearLayout.LayoutParams(0,dp(48),1);stopParams.leftMargin=dp(8);actions.addView(stop,stopParams);
        stop.setOnClickListener(v->{stopService(new Intent(this,CaptureService.class));starting=false;setStatus("已停止翻译");});controls.addView(actions);gap(content,12);

        LinearLayout models=card();content.addView(models);models.addView(text("翻译引擎",18,ink,true));
        boolean chinese=SourceLanguage.selected(prefs).isChineseScript();
        if(chinese){models.addView(text("本机繁简转换 · 中文专用 OCR，无需下载翻译模型或上传文字。",14,muted,false));}
        else {
        RadioGroup engines=new RadioGroup(this);engineGroup=engines;
        String[] names={"Google ML Kit · 离线","本地下载模型 · 离线","第三方 API · 在线"};
        for(int i=0;i<names.length;i++){RadioButton r=new RadioButton(this);r.setId(200+i);r.setText(names[i]);styleChoice(r,false);RadioGroup.LayoutParams lp=new RadioGroup.LayoutParams(-1,-2);lp.topMargin=dp(8);engines.addView(r,lp);}
        engines.check(200+selectedEngine());models.addView(engines);
        engineSummary=text(engineName(),13,muted,false);models.addView(engineSummary);
        List<LocalModels.Entry> entries=LocalModels.entries(this);
        if(selectedEngine()==1&&!entries.isEmpty()){
            Spinner picker=new Spinner(this);modelPicker=picker;ArrayAdapter<LocalModels.Entry> adapter=new ArrayAdapter<>(this,android.R.layout.simple_spinner_dropdown_item,entries);
            picker.setAdapter(adapter);LocalModels.Entry chosen=LocalModels.selected(this);for(int i=0;i<entries.size();i++)if(chosen!=null&&entries.get(i).id.equals(chosen.id))picker.setSelection(i);
            picker.setEnabled(!locked());
            picker.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener(){
                public void onNothingSelected(AdapterView<?> p){}
                public void onItemSelected(AdapterView<?> p,View v,int pos,long id){
                    if(currentPage!=TRANSLATE||modelPicker!=picker)return;if(!locked()){LocalModels.select(MainActivity.this,entries.get(pos));setText(engineSummary,engineName());}
                    else {LocalModels.Entry current=LocalModels.selected(MainActivity.this);if(current!=null)for(int i=0;i<entries.size();i++)if(entries.get(i).id.equals(current.id)&&i!=pos)picker.setSelection(i);}
                }
            });models.addView(picker,new LinearLayout.LayoutParams(-1,dp(48)));
        }
        gap(models,8);Button manage=button(selectedEngine()==2?"配置第三方 API":"管理本地模型",false);models.addView(manage);manage.setOnClickListener(v->{if(selectedEngine()==2)apiPage();else openSettingsSection(false);});
        engines.setOnCheckedChangeListener((g,id)->{
            int chosen=id-200;if(chosen<0||chosen>2||chosen==selectedEngine())return;
            if(locked()){g.check(200+selectedEngine());Toast.makeText(this,"请先停止翻译",Toast.LENGTH_SHORT).show();return;}
            if(chosen==2){
                g.check(200+selectedEngine());
                new AlertDialog.Builder(this).setTitle("开启第三方 API？").setMessage("识别出的屏幕文字和语音转写将发送到所配置的第三方服务商，可能产生费用。请勿翻译敏感内容；不会上传截图或原始音频。").setNegativeButton("取消",null).setPositiveButton("确认",(d,w)->{if(!locked())selectEngine(2);}).show();
            }else selectEngine(chosen);
        });
        }
        gap(content,12);
        addCaptureLanguageCard(content);gap(content,12);
        LinearLayout screen=card();content.addView(screen);
        screenMode=toggle("屏幕文字翻译",prefs.getBoolean("screen_enabled",true));screen.addView(screenMode);gap(screen,8);
        detail(screen,"识别说明","屏幕文字 → 悬浮字幕","识别屏幕中的文字，并显示悬浮字幕。");gap(screen,8);
        screenResult=text("等待屏幕译文",16,ink,false);screen.addView(screenResult);
        screenMode.setOnCheckedChangeListener((b,checked)->{if(locked())return;prefs.edit().putBoolean("screen_enabled",checked).apply();refreshState();});
        gap(content,12);
        LinearLayout speech=card();content.addView(speech);
        voiceMode=toggle("系统语音翻译",!chinese&&prefs.getBoolean("voice_enabled",false));speech.addView(voiceMode);gap(speech,8);
        detail(speech,"识别说明","设备播放声音 · 不读取麦克风","识别设备播放的声音，不读取麦克风。仅支持系统允许捕获的音频。");
        TextView speechReady=text(speechModelDescription(),13,muted,false);gap(speech,8);
        voiceResult=text("等待语音译文",16,ink,false);speech.addView(voiceResult);
        voiceMode.setOnCheckedChangeListener((b,checked)->{
            if(locked()||chinese){return;}
            if(checked&&Build.VERSION.SDK_INT<29){voiceMode.setChecked(false);Toast.makeText(this,"需要 Android 10+",Toast.LENGTH_LONG).show();return;}
            if(checked&&!prefs.getBoolean("voice_enabled",false)){
                new AlertDialog.Builder(this).setTitle("启用系统语音翻译？").setMessage("通过系统共享许可读取允许捕获的媒体声音，使用离线 Vosk 转写。第三方 API 模式可能上传转写文字。").setPositiveButton("开启",(d,w)->{prefs.edit().putBoolean("voice_enabled",true).apply();refreshState();}).setNegativeButton("取消",(d,w)->voiceMode.setChecked(false)).setOnCancelListener(d->voiceMode.setChecked(false)).show();
            }else if(!checked)prefs.edit().putBoolean("voice_enabled",false).apply();
            refreshState();
        });
        LinearLayout speechRow=new LinearLayout(this);speechRow.setGravity(Gravity.CENTER_VERTICAL);speechRow.addView(speechReady,new LinearLayout.LayoutParams(0,-2,1));Button speechSettings=button(PlaybackSpeech.ready(this,SourceLanguage.selected(prefs))?"管理":"下载",false);speechRow.addView(speechSettings);speech.addView(speechRow);speechSettings.setEnabled(!chinese);speechSettings.setOnClickListener(v->openSettingsSection(true));
        refreshState();
    }
    private void selectEngine(int index){
        prefs.edit().putBoolean("ai_enabled",index==2).putBoolean("local_llm",index==1).putBoolean("ai_thinking",false).putBoolean("ai_web_search",false).apply();
        idleStatus="";showTranslate();
    }
    private boolean locked(){return CaptureService.running||starting||downloading||askingCapture||importing||testingLocal;}
    private String speechModelDescription(){
        SourceLanguage lang=SourceLanguage.selected(prefs);
        if(!lang.supportsVoice())return "繁简转换仅处理文字。语音翻译请选择日语、英语或德语。";
        return PlaybackSpeech.ready(this,lang)?"已安装 "+lang.nameChinese+" 语音模型":"尚未安装 "+lang.nameChinese+" 语音模型";
    }
    private void openSettingsSection(boolean speech){showSettingsDetail(speech?SET_AUDIO:SET_MODELS);}
    private void showSettings(){
        LinearLayout content=shell("设置",SETTINGS);
        content.addView(text("翻译",13,muted,true));gap(content,8);LinearLayout group=card();content.addView(group);group.setPadding(dp(12),0,dp(12),0);
        menuRow(group,"翻译语言",languageSubtitle(),()->showSettingsDetail(SET_LANGUAGE));divider(group);
        menuRow(group,"字幕与识别","位置、字号与扫描频率",()->showSettingsDetail(SET_SUBTITLE));divider(group);
        menuRow(group,"本地模型","导入、下载与测试",()->showSettingsDetail(SET_MODELS));divider(group);
        menuRow(group,"系统音频识别",speechModelDescription(),()->showSettingsDetail(SET_AUDIO));
        gap(content,16);content.addView(text("应用",13,muted,true));gap(content,8);LinearLayout app=card();content.addView(app);app.setPadding(dp(12),0,dp(12),0);
        menuRow(app,"个性化","底栏、壁纸与主题取色",()->showSettingsDetail(SET_APPEARANCE));divider(app);
        menuRow(app,"隐私与权限","屏幕共享与悬浮窗",()->showSettingsDetail(SET_PRIVACY));divider(app);
        menuRow(app,"第三方 API","服务商与密钥管理",()->apiPage());divider(app);
        menuRow(app,"关于","MuYi "+ReleaseCheck.CURRENT,()->aboutPage());
    }
    private void showSettingsDetail(int section){
        String[] titles={"翻译语言","个性化","字幕与识别","本地模型","系统音频识别","隐私与权限"};
        LinearLayout content=shell(titles[section-SET_LANGUAGE],section);
        Button back=button("‹ 返回设置",false);content.addView(back);back.setOnClickListener(v->showSettings());gap(content,12);
        if(section==SET_LANGUAGE){addCaptureLanguageCard(content);return;}
        if(section==SET_APPEARANCE){addBackgroundSettings(content);return;}
        if(section==SET_SUBTITLE){
        LinearLayout display=card();content.addView(display);
        display.addView(text("字幕与识别",20,ink,true));gap(display,8);
        display.addView(text("横屏和竖屏分别保存字幕位置与宽度。",14,muted,false));
        boolean landscape=getResources().getConfiguration().orientation==android.content.res.Configuration.ORIENTATION_LANDSCAPE;
        PositionPreview preview=new PositionPreview(landscape);
        SeekBar width=new SeekBar(this);width.setMax(60);
        choices(display,new String[]{"竖屏","横屏"},landscape?1:0,550,i->{
            preview.landscape=i==1;width.setProgress(prefs.getInt(preview.key("width"),preview.defaultWidth()));preview.invalidate();
        });
        display.addView(preview,new LinearLayout.LayoutParams(-1,dp(245)));
        display.addView(text("拖动蓝色字幕卡片 · 字幕宽度",13,muted,false));
        width.setProgress(prefs.getInt(preview.key("width"),preview.defaultWidth()));display.addView(width);
        width.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){
            public void onProgressChanged(SeekBar b,int v,boolean user){if(user){prefs.edit().putInt(preview.key("width"),v).apply();preview.invalidate();}}
            public void onStartTrackingTouch(SeekBar b){} public void onStopTrackingTouch(SeekBar b){}
        });
        Button reset=button("恢复当前方向底部居中",false);display.addView(reset);
        reset.setOnClickListener(v->{prefs.edit().putInt(preview.key("x"),50).putInt(preview.key("y"),100).putInt(preview.key("width"),preview.defaultWidth()).apply();
            width.setProgress(preview.defaultWidth());preview.invalidate();});
        gap(display,12);display.addView(text("字幕字号",14,ink,true));addOptions(display,"font",new String[]{"小","标准","大"},1);
        display.addView(text("识别区域",14,ink,true));addOptions(display,"region",new String[]{"整个画面","画面下半部"},0);
        display.addView(text("扫描频率",14,ink,true));addOptions(display,"speed",new String[]{"快速 · 0.7 秒","均衡 · 1.4 秒","省电 · 2.2 秒"},1);
            return;
        }
        if(section==SET_MODELS){addAiSettings(content);return;}
        if(section==SET_AUDIO){
        LinearLayout audio=card();speechSettingsAnchor=audio;content.addView(audio);audio.addView(text("系统音频识别",20,ink,true));gap(audio,8);
        detail(audio,"识别说明","Vosk · 离线模型约 40–50 MB","为当前原文语言安装模型，再到翻译页开启系统语音。视频、音乐和游戏可由系统捕获时才有效；通话和受保护内容不支持。");
        SourceLanguage lang=SourceLanguage.selected(prefs);
        if(!lang.supportsVoice())audio.addView(text("繁体中文为文字转换模式；系统语音请选择日语、英语或德语。",14,muted,false));
        else {
        TextView speechStatus=text(PlaybackSpeech.ready(this,lang)?"已安装 "+lang.nameChinese+"语音模型":"尚未安装 "+lang.nameChinese+"语音模型",14,muted,false);
        if(downloadingSpeech)speechStatus.setText("正在下载…");
        LinearLayout row=new LinearLayout(this);row.setGravity(Gravity.CENTER_VERTICAL);row.addView(speechStatus,new LinearLayout.LayoutParams(0,-2,1));
        Button download=button("下载",false);row.addView(download,new LinearLayout.LayoutParams(-2,-2));audio.addView(row);
        download.setEnabled(!downloadingSpeech&&!PlaybackSpeech.ready(this,lang));download.setOnClickListener(v->{
            if(downloadingSpeech)return;downloadingSpeech=true;download.setEnabled(false);speechStatus.setText("正在下载…");
            new Thread(()->{try{PlaybackSpeech.download(getApplicationContext(),lang,msg->ui.post(()->speechStatus.setText(msg)));ui.post(()->{downloadingSpeech=false;speechStatus.setText("已安装；重新开始翻译即可");if(!isDestroyed()&&currentPage==SET_AUDIO&&!isInCurrentBody(speechStatus))showSettingsDetail(SET_AUDIO);else if(!isDestroyed()&&(currentPage==SETTINGS||currentPage==TRANSLATE))showPage(currentPage);});}
                catch(Exception e){ui.post(()->{downloadingSpeech=false;download.setEnabled(true);speechStatus.setText("下载失败："+e.getClass().getSimpleName()+"，请重试");if(!isDestroyed()&&currentPage==SET_AUDIO&&!isInCurrentBody(speechStatus))showSettingsDetail(SET_AUDIO);else if(!isDestroyed()&&(currentPage==SETTINGS||currentPage==TRANSLATE))showPage(currentPage);});}},"model-download").start();
        });
        }
            return;
        }
        LinearLayout privacy=card();content.addView(privacy);privacy.addView(text("隐私与权限",20,ink,true));gap(privacy,8);
        detail(privacy,"隐私说明","默认端侧处理，不上传识别文字","截图和系统音频在内存中处理，不保存。默认使用端侧翻译，不上传识别文字。开启第三方 AI 后才向指定服务发送文字。受系统保护的内容不会被绕过。");
        Button permission=button("管理悬浮窗权限",false);privacy.addView(permission);permission.setOnClickListener(v->openOverlay());
    }
    private void menuRow(LinearLayout host,String title,Runnable action){menuRow(host,title,"",action);}
    private void menuRow(LinearLayout host,String title,String summary,Runnable action){
        LinearLayout row=new LinearLayout(this);row.setGravity(Gravity.CENTER_VERTICAL);row.setPadding(dp(8),dp(12),dp(8),dp(12));row.setMinimumHeight(dp(56));
        row.setBackground(new RippleDrawable(ColorStateList.valueOf(0x14777777),outline(Color.TRANSPARENT,12,0),null));
        LinearLayout labels=column();row.addView(labels,new LinearLayout.LayoutParams(0,-2,1));labels.addView(text(title,16,ink,true));
        if(!summary.isEmpty()){TextView sub=text(summary,13,muted,false);sub.setMaxLines(1);sub.setEllipsize(android.text.TextUtils.TruncateAt.END);labels.addView(sub);}
        TextView arrow=text("›",24,muted,false);arrow.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);row.addView(arrow);
        row.setFocusable(true);row.setContentDescription(title+(summary.isEmpty()?"":"，"+summary));row.setOnClickListener(v->action.run());host.addView(row,new LinearLayout.LayoutParams(-1,-2));
    }
    private void aboutPage(){
        LinearLayout content=shell("关于",ABOUT);
        Button back=button("‹  返回设置",false);content.addView(back);back.setOnClickListener(v->showSettings());gap(content,12);
        LinearLayout product=card();content.addView(product);
        product.addView(text("MuYi",24,ink,true));product.addView(text("当前版本 "+ReleaseCheck.CURRENT,14,muted,false));gap(product,12);
        product.addView(text("更新内容",18,ink,true));gap(product,8);
        try(java.io.BufferedReader log=new java.io.BufferedReader(new InputStreamReader(getAssets().open("changelog.txt"),java.nio.charset.StandardCharsets.UTF_8))){
            String line;
            while((line=log.readLine())!=null){
                if(line.isEmpty()){gap(product,12);continue;}
                boolean heading=line.startsWith("1.");
                product.addView(text(line,heading?16:14,heading?ink:muted,heading));
            }
        }catch(IOException missing){product.addView(text("请到项目仓库查看更新记录",14,muted,false));}
        gap(content,12);
        LinearLayout links=card();content.addView(links);links.addView(text("项目仓库",18,ink,true));gap(links,8);
        TextView address=text(ReleaseCheck.REPO,13,muted,false);address.setTextIsSelectable(true);links.addView(address);gap(links,8);
        Button repo=button("打开 GitHub 仓库",false);links.addView(repo);repo.setOnClickListener(v->openWeb(ReleaseCheck.REPO));
        Button releases=button("查看发行版",false);links.addView(releases);releases.setOnClickListener(v->openWeb(ReleaseCheck.RELEASES));
        gap(links,12);Button check=button("检查更新",true);links.addView(check);check.setEnabled(!checkingUpdate);
        TextView state=text(checkingUpdate?"正在查询 GitHub…":updateStatus,13,muted,false);links.addView(state);
        check.setOnClickListener(v->{
            if(checkingUpdate)return;checkingUpdate=true;check.setEnabled(false);state.setText("正在查询 GitHub…");
            new Thread(()->{
                String result;
                try{String tag=ReleaseCheck.latest();try{int c=ReleaseCheck.compare(tag,ReleaseCheck.CURRENT);
                    result=c>0?"发现新版本 "+tag+"，可在发行版页面下载。":c==0?"已是最新公开正式版。":"当前版本领先于 GitHub 正式发行版 "+tag+"。";
                }catch(IllegalArgumentException e){result="GitHub 最新发行版："+tag+"；请手动比较版本。";}}
                catch(Exception ex){result="检查失败："+(ex.getMessage()==null?"网络异常":ex.getMessage())+"。可手动查看发行版。";}
                final String message=result;ui.post(()->{checkingUpdate=false;updateStatus=message;if(isDestroyed())return;if(currentPage==ABOUT){if(state.isAttachedToWindow()&&state.getParent()!=null&&isInCurrentBody(state)){check.setEnabled(true);state.setText(message);}else aboutPage();}});
            },"github-release-check").start();
        });
        links.addView(text("仅查询公开 GitHub 发行信息，不读取密钥，不自动下载安装包。",12,muted,false));
    }
    private boolean isInCurrentBody(View v){android.view.ViewParent parent=v.getParent();while(parent instanceof View){if(parent==body)return true;parent=parent.getParent();}return false;}
    private void openWeb(String url){try{startActivity(new Intent(Intent.ACTION_VIEW,Uri.parse(url)));}catch(Exception e){Toast.makeText(this,"无法打开浏览器",Toast.LENGTH_SHORT).show();}}
    private File backgroundFile(){return new File(getFilesDir(),"custom-background.jpg");}
    private Drawable backgroundDrawable(){return new Drawable(){
        private final Paint brush=new Paint(Paint.ANTI_ALIAS_FLAG|Paint.FILTER_BITMAP_FLAG);
        @Override public void draw(Canvas c){
            Rect b=getBounds();brush.setColor(paper);
            c.drawRect(b,brush);brush.setShader(null);
            Bitmap image=blurredBackground!=null?blurredBackground:customBackground;
            if(image!=null&&!image.isRecycled()){
                float scale=Math.max(b.width()/(float)image.getWidth(),b.height()/(float)image.getHeight());
                float w=image.getWidth()*scale,h=image.getHeight()*scale;
                RectF target=new RectF(b.exactCenterX()-w/2,b.exactCenterY()-h/2,b.exactCenterX()+w/2,b.exactCenterY()+h/2);
                int saved=c.save();c.clipRect(b);brush.setAlpha(255);c.drawBitmap(image,null,target,brush);
                int strength=Math.max(0,Math.min(100,prefs.getInt("background_strength",65)));
                brush.setColor((paper&0xffffff)|((255-strength*255/100)<<24));c.drawRect(b,brush);c.restoreToCount(saved);brush.setAlpha(255);
            }
        }
        @Override public void setAlpha(int alpha){brush.setAlpha(alpha);}
        @Override public void setColorFilter(ColorFilter filter){brush.setColorFilter(filter);}
        @Override public int getOpacity(){return PixelFormat.OPAQUE;}
    };}
    private void updatePalette(){
        int seed=0xff0864dc;
        if(Build.VERSION.SDK_INT>=31){int id=getResources().getIdentifier("system_accent1_600","color","android");if(id!=0)seed=getColor(id);}
        palette=prefs.getBoolean("wallpaper_monet",false)?WallpaperAppearance.from(customBackground,seed):WallpaperAppearance.blue();
        dark=(getResources().getConfiguration().uiMode&android.content.res.Configuration.UI_MODE_NIGHT_MASK)==android.content.res.Configuration.UI_MODE_NIGHT_YES;
        ink=dark?0xffeef1f6:0xff171b24;muted=dark?0xffaeb6c5:0xff5f6775;
        paper=dark?0xff12151b:0xfff6f7f9;cardColor=dark?0xff1d222c:Color.WHITE;soft=dark?0xff292f3a:0xffeef0f4;
        green=prefs.getBoolean("wallpaper_monet",false)?(dark?colorMix(palette.accent,Color.WHITE,.5f):palette.accent):(dark?0xff9bb4ff:0xff2457d6);primaryInk=dark?0xff12151b:Color.WHITE;
        themeNavigation();
    }
    private void scheduleBlur(){
        final int generation=++blurGeneration,level=prefs.getInt("background_blur",0);
        final Bitmap input=customBackground;
        if(blurJob!=null)blurJob.cancel(true);
        if(input==null||level<=0){blurredBackground=null;repaintBackground();return;}
        blurJob=wallpaperWorker.submit(()->{
            try{
                Bitmap result=WallpaperAppearance.gaussian(input,level);
                ui.post(()->{if(!isDestroyed()&&generation==blurGeneration){blurredBackground=result;repaintBackground();}
                    else if(result!=input)result.recycle();});
            }catch(java.util.concurrent.CancellationException ignored){}
            catch(RuntimeException|OutOfMemoryError ex){ui.post(()->{if(!isDestroyed()&&generation==blurGeneration){blurredBackground=null;repaintBackground();Toast.makeText(this,"壁纸模糊失败",Toast.LENGTH_SHORT).show();}});}
        });
    }
    private void repaintBackground(){
        if(root!=null)root.setBackground(backgroundDrawable());
        if(body!=null)body.setBackground(backgroundDrawable());
        if(backgroundPreview!=null)backgroundPreview.setBackground(backgroundDrawable());
        if(navigation!=null)navigation.refresh();
    }
    private void addBackgroundSettings(LinearLayout content){
        LinearLayout appearance=card();content.addView(appearance);appearance.addView(text("个性化",20,ink,true));gap(appearance,8);
        appearance.addView(text("界面风格",15,ink,true));gap(appearance,8);
        Switch floating=toggle("悬浮底部导航（Material）",prefs.getBoolean("navigation_floating",false));
        Switch reduce=toggle("降低透明度",prefs.getBoolean("glass_reduce_transparency",false));
        choices(appearance,new String[]{"Material","iOS 液态玻璃"},interfaceStyle(),780,style->{
            prefs.edit().putInt("interface_style",style).apply();
            floating.setVisibility(style==NavigationChrome.MATERIAL?View.VISIBLE:View.GONE);
            reduce.setVisibility(style==NavigationChrome.GLASS?View.VISIBLE:View.GONE);
            themeNavigation();
        });
        appearance.addView(floating);appearance.addView(reduce);
        floating.setVisibility(interfaceStyle()==NavigationChrome.MATERIAL?View.VISIBLE:View.GONE);
        reduce.setVisibility(interfaceStyle()==NavigationChrome.GLASS?View.VISIBLE:View.GONE);
        floating.setOnCheckedChangeListener((b,checked)->{prefs.edit().putBoolean("navigation_floating",checked).apply();themeNavigation();});
        reduce.setOnCheckedChangeListener((b,checked)->{prefs.edit().putBoolean("glass_reduce_transparency",checked).apply();themeNavigation();});
        gap(appearance,8);divider(appearance);gap(appearance,12);
        appearance.addView(text("应用背景",15,ink,true));gap(appearance,8);
        FrameLayout preview=new FrameLayout(this);backgroundPreview=preview;preview.setBackground(backgroundDrawable());preview.setMinimumHeight(dp(108));
        TextView previewLabel=text("背景预览",14,ink,true);previewLabel.setGravity(Gravity.CENTER);
        previewLabel.setBackground(outline(cardColor,12,0));FrameLayout.LayoutParams pl=new FrameLayout.LayoutParams(dp(116),dp(42),Gravity.CENTER);preview.addView(previewLabel,pl);
        appearance.addView(preview,new LinearLayout.LayoutParams(-1,dp(112)));gap(appearance,8);
        Button choose=button("选择图片",false);appearance.addView(choose);choose.setOnClickListener(v->{if(!importingBackground)startActivityForResult(new Intent(Intent.ACTION_OPEN_DOCUMENT).setType("image/*").addCategory(Intent.CATEGORY_OPENABLE),IMPORT_BACKGROUND);});
        gap(appearance,8);
        TextView strength=text("图片显示强度 · "+prefs.getInt("background_strength",65)+"%",13,muted,false);appearance.addView(strength);
        SeekBar intensity=new SeekBar(this);intensity.setMax(100);intensity.setProgress(prefs.getInt("background_strength",65));intensity.setEnabled(customBackground!=null);appearance.addView(intensity);
        intensity.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){
            public void onProgressChanged(SeekBar bar,int value,boolean user){if(user){prefs.edit().putInt("background_strength",value).apply();strength.setText("图片显示强度 · "+value+"%");preview.invalidate();repaintBackground();}}
            public void onStartTrackingTouch(SeekBar bar){}public void onStopTrackingTouch(SeekBar bar){}
        });
        TextView opacity=text("界面卡片不透明度 · "+prefs.getInt("card_opacity",92)+"%",13,muted,false);appearance.addView(opacity);
        SeekBar opacityBar=new SeekBar(this);opacityBar.setMax(100);opacityBar.setProgress(prefs.getInt("card_opacity",92));appearance.addView(opacityBar);
        opacityBar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){
            public void onProgressChanged(SeekBar bar,int value,boolean user){if(user){prefs.edit().putInt("card_opacity",value).apply();opacity.setText("界面卡片不透明度 · "+value+"%");refreshCards(body);if(navigation!=null)navigation.refresh();}}
            public void onStartTrackingTouch(SeekBar bar){}public void onStopTrackingTouch(SeekBar bar){}
        });
        TextView blurLabel=text("壁纸高斯模糊 · "+prefs.getInt("background_blur",0)+"%",13,muted,false);appearance.addView(blurLabel);
        SeekBar blur=new SeekBar(this);blur.setMax(100);blur.setProgress(prefs.getInt("background_blur",0));appearance.addView(blur);
        blur.setEnabled(customBackground!=null);blur.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){
            public void onProgressChanged(SeekBar bar,int value,boolean user){if(user){prefs.edit().putInt("background_blur",value).apply();blurLabel.setText("壁纸高斯模糊 · "+value+"%");}}
            public void onStartTrackingTouch(SeekBar bar){}public void onStopTrackingTouch(SeekBar bar){scheduleBlur();}
        });
        Switch monet=toggle("壁纸主题取色（莫奈风格）",prefs.getBoolean("wallpaper_monet",false));appearance.addView(monet);
        monet.setOnCheckedChangeListener((b,checked)->{prefs.edit().putBoolean("wallpaper_monet",checked).apply();updatePalette();showSettingsDetail(SET_APPEARANCE);});
        appearance.addView(text("启用后，按钮、底栏选中项和界面配色随壁纸变化；未导入图片时使用系统主题色。",12,muted,false));
        Button reset=button("恢复默认背景",false);appearance.addView(reset);reset.setEnabled(customBackground!=null&&!importingBackground);
        reset.setOnClickListener(v->{if(importingBackground)return;if(backgroundFile().exists()&&!backgroundFile().delete()){Toast.makeText(this,"未能移除图片",Toast.LENGTH_SHORT).show();return;}customBackground=null;blurredBackground=null;prefs.edit().putInt("background_blur",0).putInt("background_strength",65).putInt("card_opacity",92).putBoolean("wallpaper_monet",false).apply();updatePalette();scheduleBlur();showSettingsDetail(SET_APPEARANCE);});
        appearance.addView(text("图片仅保存在本机应用目录，不会随 API 请求上传。",12,muted,false));
    }
    private String displayName(Uri uri){
        try(android.database.Cursor cursor=getContentResolver().query(uri,new String[]{OpenableColumns.DISPLAY_NAME},null,null,null)){
            if(cursor!=null&&cursor.moveToFirst()&&cursor.getString(0)!=null)return cursor.getString(0);
        }catch(Exception ignored){}
        return "local-model.task";
    }
    private void importBackground(Uri uri){
        if(importingBackground)return;importingBackground=true;
        new Thread(()->{
            File temp=new File(getFilesDir(),"background.partial");Bitmap image=null;
            try{
                if(Build.VERSION.SDK_INT>=28){
                    image=ImageDecoder.decodeBitmap(ImageDecoder.createSource(getContentResolver(),uri),(decoder,info,src)->{
                        decoder.setAllocator(ImageDecoder.ALLOCATOR_SOFTWARE);
                        int w=info.getSize().getWidth(),h=info.getSize().getHeight();float factor=Math.min(1f,1600f/Math.max(w,h));
                        decoder.setTargetSize(Math.max(1,Math.round(w*factor)),Math.max(1,Math.round(h*factor)));
                    });
                }else{
                    BitmapFactory.Options options=new BitmapFactory.Options();options.inJustDecodeBounds=true;
                    try(InputStream input=getContentResolver().openInputStream(uri)){BitmapFactory.decodeStream(input,null,options);}
                    if(options.outWidth<1||options.outHeight<1)throw new IOException("无法解码图片");
                    int sample=1;while(Math.max(options.outWidth,options.outHeight)/sample>1600)sample*=2;
                    options.inJustDecodeBounds=false;options.inSampleSize=sample;
                    try(InputStream input=getContentResolver().openInputStream(uri)){image=BitmapFactory.decodeStream(input,null,options);}
                }
                if(image==null)throw new IOException("图片无法解码");
                try(OutputStream out=new FileOutputStream(temp)){if(!image.compress(Bitmap.CompressFormat.JPEG,90,out))throw new IOException("保存失败");}
                if(!temp.renameTo(backgroundFile()))throw new IOException("保存失败");
                final Bitmap result=image;
                ui.post(()->{importingBackground=false;customBackground=result;blurredBackground=null;if(!isDestroyed()){updatePalette();showPage(currentPage);scheduleBlur();}});
            }catch(Exception|OutOfMemoryError e){temp.delete();if(image!=null)image.recycle();ui.post(()->{importingBackground=false;Toast.makeText(this,"图片导入失败，请尝试其他图片",Toast.LENGTH_LONG).show();});}
        },"background-import").start();
    }
    private final class PositionPreview extends View {
        private final Paint brush=new Paint(Paint.ANTI_ALIAS_FLAG);
        private final RectF frame=new RectF(),box=new RectF();
        private float dx,dy;
        boolean landscape;
        PositionPreview(boolean landscape){super(MainActivity.this);this.landscape=landscape;setContentDescription("拖动字幕选择屏幕位置");setFocusable(true);}
        String key(String name){return (landscape?"overlay_landscape_":"overlay_")+name;}
        int defaultWidth(){return landscape?35:60;}
        private void geometry(){
            float h=Math.max(dp(70),getHeight()-dp(20));float w=Math.max(dp(70),getWidth()-dp(20));
            float ratio=landscape?1.85f:.57f;
            if(w/h>ratio)w=h*ratio;else h=w/ratio;
            frame.set((getWidth()-w)/2,(getHeight()-h)/2,(getWidth()+w)/2,(getHeight()+h)/2);
            float inner=Math.max(1,frame.width()-dp(12)),bw=inner*(40+prefs.getInt(key("width"),defaultWidth()))/100f;
            float bh=Math.min(dp(40),frame.height()*.30f);
            float left=frame.left+dp(6)+(inner-bw)*prefs.getInt(key("x"),50)/100f;
            float top=frame.top+dp(6)+Math.max(0,frame.height()-dp(12)-bh)*prefs.getInt(key("y"),100)/100f;
            box.set(left,top,left+bw,top+bh);
        }
        @Override protected void onDraw(Canvas c){
            super.onDraw(c);geometry();brush.setColor(soft);c.drawRoundRect(frame,dp(16),dp(16),brush);
            brush.setColor(colorMix(soft,muted,.25f));
            if(landscape){
                float y=frame.top+frame.height()*.25f;c.drawRoundRect(frame.left+dp(14),y,frame.right-dp(14),y+frame.height()*.33f,dp(5),dp(5),brush);
            }else for(int i=0;i<5;i++){float y=frame.top+dp(20)+i*frame.height()*.15f;c.drawRoundRect(frame.left+dp(14),y,frame.right-dp(14),y+dp(8),dp(5),dp(5),brush);}
            brush.setColor(green);c.drawRoundRect(box,dp(8),dp(8),brush);brush.setColor(primaryInk);brush.setTextSize(Math.min(dp(12),box.height()*.42f));brush.setTextAlign(Paint.Align.CENTER);
            c.drawText("中文字幕",box.centerX(),box.centerY()+brush.getTextSize()*.34f,brush);
        }
        @Override public boolean onTouchEvent(MotionEvent e){
            geometry();
            if(e.getActionMasked()==MotionEvent.ACTION_DOWN){if(!frame.contains(e.getX(),e.getY()))return false;getParent().requestDisallowInterceptTouchEvent(true);dx=box.contains(e.getX(),e.getY())?e.getX()-box.left:box.width()/2;dy=box.contains(e.getX(),e.getY())?e.getY()-box.top:box.height()/2;}
            if(e.getActionMasked()==MotionEvent.ACTION_DOWN||e.getActionMasked()==MotionEvent.ACTION_MOVE){
                float xx=(e.getX()-dx-frame.left-dp(6))/Math.max(1,frame.width()-dp(12)-box.width());
                float yy=(e.getY()-dy-frame.top-dp(6))/Math.max(1,frame.height()-dp(12)-box.height());
                int x=Math.round(Math.max(0,Math.min(1,xx))*100),y=Math.round(Math.max(0,Math.min(1,yy))*100);
                prefs.edit().putInt(key("x"),x).putInt(key("y"),y).apply();invalidate();return true;
            }
            if(e.getActionMasked()==MotionEvent.ACTION_UP||e.getActionMasked()==MotionEvent.ACTION_CANCEL){getParent().requestDisallowInterceptTouchEvent(false);performClick();return true;}return true;
        }
        public boolean performClick(){super.performClick();return true;}
    }
    private void addAiSettings(LinearLayout content){
        LinearLayout ai=card();modelSettingsAnchor=ai;content.addView(ai);ai.addView(text("本地模型管理",18,ink,true));gap(ai,8);
        LinearLayout local=column();ai.addView(local);
        detail(local,"兼容格式与说明","MediaPipe .task · 不支持 GGUF","可导入并保存多个兼容 MediaPipe 的 .task 模型。在翻译页切换。推荐 Gemma3-1B-IT Q4 block128 ekv1280（约 689 MB）；下载后导入并测试。模型的许可证、使用条件和兼容性请以发布页为准。");
        divider(local);
        menuRow(local,"ModelScope","国内模型平台",()->confirmExternalDownload("ModelScope","https://www.modelscope.cn/models/litert-community/Gemma3-1B-IT"));
        divider(local);
        menuRow(local,"Hugging Face","开放模型平台",()->confirmExternalDownload("Hugging Face","https://huggingface.co/litert-community/Gemma3-1B-IT"));
        LocalModels.Entry chosenModel=LocalModels.selected(this);
        List<LocalModels.Entry> localEntries=LocalModels.entries(this);
        if(localEntries.isEmpty()){
            LinearLayout downloadRow=new LinearLayout(this);downloadRow.setGravity(Gravity.CENTER_VERTICAL);
            downloadRow.addView(text("尚未安装",14,muted,false),new LinearLayout.LayoutParams(0,-2,1));
            Button download=button("下载",false);downloadRow.addView(download);local.addView(downloadRow);
            download.setOnClickListener(v->new AlertDialog.Builder(this).setTitle("选择模型下载网站").setItems(new String[]{"ModelScope","Hugging Face"},(d,i)->{
                if(i==0)confirmExternalDownload("ModelScope","https://www.modelscope.cn/models/litert-community/Gemma3-1B-IT");
                else confirmExternalDownload("Hugging Face","https://huggingface.co/litert-community/Gemma3-1B-IT");
            }).setNegativeButton("取消",null).show());gap(local,8);
        }
        for(LocalModels.Entry e:localEntries){
            gap(local,8);
            LinearLayout row=new LinearLayout(this);row.setGravity(Gravity.CENTER_VERTICAL);
            TextView modelName=text(e.label+"\n"+(e.file.length()/1048576)+" MB"+(chosenModel!=null&&e.id.equals(chosenModel.id)?" · 当前模型":""),13,ink,false);
            row.addView(modelName,new LinearLayout.LayoutParams(0,-2,1));
            Button remove=button("删除",false);row.addView(remove,new LinearLayout.LayoutParams(dp(78),dp(48)));local.addView(row);
            remove.setOnClickListener(v->{if(locked()){Toast.makeText(this,"请先停止翻译和测试",Toast.LENGTH_SHORT).show();return;}
                new AlertDialog.Builder(this).setTitle("删除模型？").setMessage(e.label+" 将从 MuYi 中删除，原下载文件不受影响。").setNegativeButton("取消",null).setPositiveButton("删除",(d,w)->{if(!locked()){if(LocalModels.remove(this,e))showSettingsDetail(SET_MODELS);else Toast.makeText(this,"删除失败",Toast.LENGTH_SHORT).show();}}).show();});
        }
        Button importFile=button("导入本地模型",false);local.addView(importFile);
        Button testLocal=button("测试本地模型",false);local.addView(testLocal);TextView localResult=text("",13,muted,false);local.addView(localResult);
        testLocal.setOnClickListener(v->{if(locked()){localResult.setText("请先停止翻译和导入");return;}if(!LocalModelTranslator.ready(this)){localResult.setText("请先导入模型");return;}testingLocal=true;testLocal.setEnabled(false);localResult.setText("正在端侧推理…");
            LocalModelTranslator probe=new LocalModelTranslator(getApplicationContext(),ui);long t=android.os.SystemClock.elapsedRealtime();
            probe.translate("Hello, how are you?","英语",TargetLanguage.selected(prefs),new AiTranslator.Callback(){public void success(String value){testingLocal=false;testLocal.setEnabled(true);localResult.setText("成功 · "+(android.os.SystemClock.elapsedRealtime()-t)+" ms\n"+value);probe.close();}public void failure(Exception error){testingLocal=false;testLocal.setEnabled(true);localResult.setText(error.getMessage());probe.close();}});
        });
        importFile.setOnClickListener(v->{if(locked()){Toast.makeText(this,"请先停止翻译",Toast.LENGTH_SHORT).show();return;}new AlertDialog.Builder(this).setTitle("导入本地模型？")
            .setMessage("本地生成式翻译会增加 CPU/GPU 和内存负载，大模型可能显著增加耗电、发热和存储占用。较长时间翻译时建议优先使用 Google ML Kit，或者降低扫描频率。导入后可随时切回其他引擎。")
            .setNegativeButton("取消",null).setPositiveButton("继续导入",(d,w)->{if(locked())return;Intent intent=new Intent(Intent.ACTION_OPEN_DOCUMENT).setType("*/*").addCategory(Intent.CATEGORY_OPENABLE);startActivityForResult(intent,IMPORT_MODEL);}).show();});
    }
    private void confirmExternalDownload(String name,String url){
        new AlertDialog.Builder(this).setTitle("前往第三方网站？")
            .setMessage("即将离开幕译，前往 "+name+" 下载模型。下载、登录和文件安全由第三方网站负责；请核实模型来源、许可证及 .task 格式。本应用不会向该网站发送识别文字或 API 密钥。")
            .setNegativeButton("取消",null).setPositiveButton("继续前往",(d,w)->openWeb(url)).show();
    }
    private void apiPage(){
        LinearLayout content=shell("第三方 API",3);
        Button back=button("‹  返回设置",false);content.addView(back);back.setOnClickListener(v->showSettings());gap(content,12);
        if(locked()){content.addView(text("请先停止翻译或等待任务完成",16,ink,false));return;}
        for(int n=0;n<providerNames.length;n++){
            final int i=n;
            Button row=button(providerNames[i]+(providerIndex()==i?"   ✓":""),false);
            row.setGravity(Gravity.START|Gravity.CENTER_VERTICAL);content.addView(row,new LinearLayout.LayoutParams(-1,dp(52)));gap(content,8);
            row.setOnClickListener(v->editApi(i));
        }
    }
    private String profile(int i,String field,String fallback){
        return prefs.getString(providerIndex()==i?"ai_"+field:"api_profile_"+i+"_"+field,fallback);
    }
    private void editApi(int i){
        LinearLayout content=shell(providerNames[i],4);
        Button cancel=button("‹  放弃修改并返回",false);content.addView(cancel);cancel.setOnClickListener(v->apiPage());gap(content,12);
        LinearLayout api=card();content.addView(api);
        String stored=profile(i,"key",""),old=ApiKeys.read(stored),url=profile(i,"endpoint",providerEndpoints[i]);
        EditText endpoint=apiField(api,"API 地址","ai_endpoint","https://api.openai.com/v1/chat/completions",false);
        EditText key=apiField(api,"API Key","ai_key","",true);
        EditText model=apiField(api,"模型名称","ai_model","gpt-4o-mini",false);
        endpoint.setText(url);model.setText(profile(i,"model",providerModels[i]));key.setText("");
        key.setHint(!stored.isEmpty()&&old.isEmpty()?"密钥不可用，请重新输入":old.isEmpty()?"未配置":"已保存 · 留空保留原密钥");
        key.setImportantForAutofill(View.IMPORTANT_FOR_AUTOFILL_NO);key.setSaveEnabled(false);
        Button save=button("保存并选用此服务",true);api.addView(save);gap(api,8);
        save.setOnClickListener(v->{
            String dest=endpoint.getText().toString().trim(),name=model.getText().toString().trim(),token=key.getText().toString().trim();
            if(locked()||!validEndpoint(dest)||name.isEmpty()||(token.isEmpty()&&(!dest.equals(url)||old.isEmpty()))){
                Toast.makeText(this,"请检查 HTTPS 地址和模型名。更改地址须重新输入密钥",Toast.LENGTH_LONG).show();return;}
            secureDialog().setTitle("保存并选用 "+providerNames[i]+"？").setMessage(dest+"\n"+(token.isEmpty()?"保留现有密钥":old.isEmpty()?"保存新密钥":"将替换已保存的密钥")).setNegativeButton("取消",null).setPositiveButton("保存",(d,w)->{
                if(locked())return;
                String sealed;
                try{sealed=ApiKeys.seal(token.isEmpty()?old:token);}
                catch(Exception failed){Toast.makeText(this,"密钥加密失败，未修改配置",Toast.LENGTH_LONG).show();return;}
                saveApiProfile(providerIndex());
                SharedPreferences.Editor edit=prefs.edit().putInt("api_preset",i);
                for(String prefix:new String[]{"ai_","api_profile_"+i+"_"})edit.putString(prefix+"endpoint",dest).putString(prefix+"model",name).putString(prefix+"key",sealed);
                edit.apply();apiPage();
            }).show();
        });
        if(!stored.isEmpty()){
            Button delete=button("删除已保存的密钥",false);api.addView(delete);
            delete.setOnClickListener(v->secureDialog().setTitle("删除 "+providerNames[i]+" 的密钥？").setMessage("删除后需重新输入。其他服务商不受影响。").setNegativeButton("取消",null).setPositiveButton("确认删除",(d,w)->{
                if(locked())return;
                SharedPreferences.Editor edit=prefs.edit().remove("api_profile_"+i+"_key");if(i==providerIndex())edit.remove("ai_key");edit.apply();apiPage();
            }).show());
        }
        api.addView(text("模型名称为示例，可自行修改。默认不请求思考，不提供联网工具；服务商实际支持的思考参数各不相同。",12,muted,false));
        Button test=button("测试 API 服务",false);api.addView(test);TextView result=text("",13,muted,false);api.addView(result);
        test.setOnClickListener(v->{if(testing)return;String testKey=key.getText().toString().trim();final String dest=endpoint.getText().toString().trim(),modelName=model.getText().toString().trim();final String token=testKey.isEmpty()&&dest.equals(url)?old:testKey;if(token.isEmpty()||modelName.isEmpty()){result.setText("请填写 Key 和模型");return;}try{AiTranslator.completionUrl(dest);}catch(Exception e){result.setText("请填写有效的 HTTPS API 地址");return;}
            secureDialog().setTitle("测试 API？").setMessage("仅发送固定测试句子 Hello, how are you?，不读取屏幕。服务商可能计费。").setNegativeButton("取消",null).setPositiveButton("测试",(d,w)->{
                testing=true;test.setEnabled(false);long begin=android.os.SystemClock.elapsedRealtime();result.setText("正在测试…");AiTranslator client=new AiTranslator(ui);
                client.translate("Hello, how are you?","英语",dest,token,modelName,false,false,TargetLanguage.selected(prefs),new AiTranslator.Callback(){
                    public void success(String value){testing=false;test.setEnabled(true);result.setText("成功 · "+(android.os.SystemClock.elapsedRealtime()-begin)+" ms\n译文："+value);client.close();}
                    public void failure(Exception error){testing=false;test.setEnabled(true);result.setText("失败："+error.getMessage());client.close();}
                });
            }).show();});
    }
    private boolean validEndpoint(String url){try{AiTranslator.completionUrl(url);return true;}catch(Exception e){return false;}}
    private EditText apiField(LinearLayout host,String label,String key,String fallback,boolean secret){
        host.addView(text(label,13,muted,true));gap(host,8);
        EditText field=new EditText(this);field.setSingleLine(true);field.setTextSize(15);
        field.setEnabled(!locked());field.setTextColor(ink);field.setPadding(dp(12),dp(10),dp(12),dp(10));field.setBackground(outline(soft,12,0));
        field.setInputType(secret?InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_VARIATION_PASSWORD:InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        host.addView(field,new LinearLayout.LayoutParams(-1,dp(48)));gap(host,12);
        return field;
    }
    @Override public void onBackPressed(){if(currentPage==API_EDIT)apiPage();else if(currentPage==API_LIST||currentPage==ABOUT||currentPage>=SET_LANGUAGE)showSettings();else if(currentPage!=HOME)showHome();else super.onBackPressed();}
    private RadioGroup addOptions(LinearLayout host, String key, String[] options, int defaultIndex) {
        RadioGroup group = new RadioGroup(this);
        group.setOrientation(RadioGroup.VERTICAL);
        int ind = Math.max(0,Math.min(options.length-1,prefs.getInt(key, defaultIndex)));
        for (int i = 0; i < options.length; i++) {
            RadioButton rb = new RadioButton(this);
            rb.setId(View.generateViewId());
            rb.setText(options[i]);
            styleChoice(rb,false);RadioGroup.LayoutParams row=new RadioGroup.LayoutParams(-1,-2);row.topMargin=dp(8);group.addView(rb,row);
            if (i == ind) group.check(rb.getId());
        }
        group.setOnCheckedChangeListener((g, id) -> {
            for (int i = 0; i < g.getChildCount(); i++) if (g.getChildAt(i).getId() == id) {
                prefs.edit().putInt(key, i).apply();
                if (SourceLanguage.PREF.equals(key)) {
                    setStatus("当前原文语言："+SourceLanguage.selected(prefs).nameChinese);
                    if(currentPage==TRANSLATE)showTranslate();
                }
                break;
            }
        });
        host.addView(group);return group;
    }
    private String languageSubtitle() {
        return SourceLanguage.selected(prefs).nameChinese + " → "+TargetLanguage.selected(prefs).label+" · 屏幕实时翻译";
    }
    private int fontSp() { return new int[]{15, 18, 22}[Math.max(0, Math.min(2, prefs.getInt("font", 1)))]; }
    private void begin() {
        boolean chinese=SourceLanguage.selected(prefs).isChineseScript();
        boolean voice=!chinese&&prefs.getBoolean("voice_enabled",false);
        if(!chinese&&prefs.getBoolean("ai_enabled",false)&&ApiKeys.read(prefs.getString("ai_key","")).trim().isEmpty()){setStatus("请在设置中填写 API Key");return;}
        if (locked()) return;
        if(!prefs.getBoolean("screen_enabled",true)&&!voice){setStatus(chinese?"繁简转换需要开启屏幕文字翻译":"请至少选择一种翻译方式");return;}
        if(voice&&!PlaybackSpeech.ready(this,SourceLanguage.selected(prefs))){setStatus("请先安装当前语言的语音模型");return;}
        if(!chinese&&prefs.getBoolean("local_llm",false)&&!LocalModelTranslator.ready(this)){setStatus("请在设置中导入本地模型");return;}
        if (!Settings.canDrawOverlays(this)) {
            openOverlay();
            return;
        }
        if (voice && Build.VERSION.SDK_INT >= 29 && checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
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
            setStatus("请在系统设置中为 MuYi 允许悬浮窗");
        }
    }
    @Override public void onRequestPermissionsResult(int request, String[] permissions, int[] results) {
        super.onRequestPermissionsResult(request, permissions, results);
        if (request == AUDIO) { if(results.length>0&&results[0]==PackageManager.PERMISSION_GRANTED)begin();else setStatus("系统语音识别未授权");return; }
        if (request == NOTIFY) beginAfterNotify();
    }
    private void beginAfterNotify(){if(!locked())prepareModel();}
    private void prepareModel() {
        if (downloading || askingCapture || CaptureService.running) return;
        if(SourceLanguage.selected(prefs).isChineseScript()||prefs.getBoolean("ai_enabled",false)||prefs.getBoolean("local_llm",false)){requestCapture();return;}
        downloading = true;
        preparingLanguage = SourceLanguage.selected(prefs);
        refreshState();
        try {prepareTranslator = Translation.getClient(new TranslatorOptions.Builder()
                .setSourceLanguage(preparingLanguage.mlCode)
                .setTargetLanguage(TranslateLanguage.CHINESE).build());}
        catch(RuntimeException ex){finishPrepare();setStatus("无法初始化离线翻译模型，请重试");return;}
        prepareTranslator.downloadModelIfNeeded(new DownloadConditions.Builder().build())
                .addOnSuccessListener(unused -> {
                    if (isDestroyed()) return;
                    SourceLanguage prepared = preparingLanguage;
                    finishPrepare();
                    if (SourceLanguage.selected(prefs) != prepared) {
                        if (resumed) prepareModel();
                        else setStatus("语言已切换，请重新点击开始翻译");
                        return;
                    }
                    setStatus(prepared.nameChinese + "翻译模型已就绪");
                    if (resumed) requestCapture();
                    else setStatus("模型已就绪，请重新点击开始翻译");
                })
                .addOnFailureListener(e -> {
                    if (isDestroyed()) return;
                    finishPrepare();
                    setStatus("模型下载失败，请检查网络后重试");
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
            setStatus("无法打开系统录屏授权");
        }
    }
    @Override protected void onActivityResult(int request, int result, Intent data) {
        super.onActivityResult(request, result, data);
        if(request==IMPORT_BACKGROUND&&result==RESULT_OK&&data!=null&&data.getData()!=null){importBackground(data.getData());return;}
        if(request==IMPORT_MODEL&&result==RESULT_OK&&data!=null&&data.getData()!=null){
            if(locked())return;importing=true;Uri uri=data.getData();
            String label=displayName(uri);
            if(!label.toLowerCase(java.util.Locale.ROOT).endsWith(".task")){importing=false;Toast.makeText(this,"请选择 .task 模型文件",Toast.LENGTH_LONG).show();return;}
            Toast.makeText(this,"正在导入模型，请稍候",Toast.LENGTH_LONG).show();
            String id=java.util.UUID.randomUUID().toString();
            new Thread(()->{File dir=LocalModels.directory(this);dir.mkdirs();File dest=new File(dir,id+".task"),tmp=new File(dir,id+".partial");
                try(InputStream in=getContentResolver().openInputStream(uri);OutputStream out=new FileOutputStream(tmp)){
                    if(in==null)throw new IOException("无法读取");byte[] b=new byte[65536];long count=0;int n;
                    while((n=in.read(b))!=-1){count+=n;if(count>6L*1024*1024*1024)throw new IOException("模型超过 6 GB");out.write(b,0,n);}
                    if(count<=1024*1024)throw new IOException("模型文件过小");out.flush();
                    if(!tmp.renameTo(dest))throw new IOException("保存失败");
                    prefs.edit().putString("model_name_"+id,label).putString(LocalModels.SELECTED,id).apply();
                    ui.post(()->{importing=false;Toast.makeText(this,"模型已导入",Toast.LENGTH_LONG).show();if(!isDestroyed())showPage(currentPage);});
                }catch(Exception e){tmp.delete();ui.post(()->{importing=false;Toast.makeText(this,"导入失败："+e.getMessage(),Toast.LENGTH_LONG).show();});}
            },"local-model-import").start();return;
        }
        if (request == OVERLAY) {
            setStatus(Settings.canDrawOverlays(this) ? "悬浮窗已授权，请点击开始翻译" : "需要悬浮窗权限才能显示字幕");
        } else if (request == PROJECTION) {
            askingCapture = false;
            if (result != RESULT_OK || data == null) {
                refreshState();
                setStatus("你未授权屏幕读取");
                return;
            }
            if (!Settings.canDrawOverlays(this)) {
                setStatus("悬浮窗权限已关闭");
                return;
            }
            Intent service = new Intent(this, CaptureService.class)
                    .putExtra("projectionCode", result)
                    .putExtra("projectionData", data);
            try {
                starting=true;startForegroundService(service);ui.postDelayed(()->{starting=false;refreshState();},3500);
                idleStatus="";setText(status,"正在启动…");
                // Keep this activity available; the user can immediately switch to the desired app.
            } catch (Exception e) {
                starting=false;setStatus("启动失败，请重新授权后重试");
            }
        }
    }
    private void setText(TextView target,String value){if(target!=null&&!value.contentEquals(target.getText())){target.setText(value);if(navigation!=null)navigation.refresh();}}
    private void setStatus(String value){idleStatus=value;setText(status,value);}
    private void refreshState() {
        boolean running=CaptureService.running;if(running){starting=false;idleStatus="";}
        boolean busy=locked();
        if(homeSummary!=null)setText(homeSummary,SourceLanguage.selected(prefs).nameChinese+" → "+TargetLanguage.selected(prefs).label+" · "+engineName());
        if(screenResult!=null)setText(screenResult,currentPage==HOME?(CaptureService.latestTranslation.isEmpty()?"":CaptureService.latestTranslation):(CaptureService.latestScreenTranslation.isEmpty()?"等待屏幕译文":CaptureService.latestScreenTranslation));
        if(voiceResult!=null)setText(voiceResult,CaptureService.latestVoiceTranslation.isEmpty()?"等待语音译文":CaptureService.latestVoiceTranslation);
        if(start!=null)start.setEnabled(!busy);
        if(stop!=null)stop.setEnabled(running||starting);
        if(screenMode!=null)screenMode.setEnabled(!busy);
        if(voiceMode!=null)voiceMode.setEnabled(!busy&&SourceLanguage.selected(prefs).supportsVoice());
        if(engineGroup!=null)for(int i=0;i<engineGroup.getChildCount();i++)engineGroup.getChildAt(i).setEnabled(!busy);
        if(sourceButton!=null)sourceButton.setEnabled(!busy);if(targetButton!=null)targetButton.setEnabled(!busy);
        if(currentPage==HOME&&screenResult!=null)screenResult.setVisibility(screenResult.getText().length()==0?View.GONE:View.VISIBLE);
        if(languagePicker!=null)languagePicker.setEnabled(!busy);if(modelPicker!=null)modelPicker.setEnabled(!busy);if(apiPicker!=null)apiPicker.setEnabled(!busy);
        if(running)setText(status,CaptureService.status);
        else if(downloading)setText(status,"正在准备"+preparingLanguage.nameChinese+"翻译模型…");
        else if(askingCapture)setText(status,"等待系统共享授权…");
        else if(starting)setText(status,"正在启动…");
        else setText(status,idleStatus.isEmpty()?CaptureService.status:idleStatus);
    }
    @Override protected void onResume() {
        super.onResume(); ownUiVisible=true; resumed = true; ui.removeCallbacks(refresh); ui.post(refresh);
    }
    @Override protected void onPause() { ownUiVisible=false; resumed = false; ui.removeCallbacks(refresh); super.onPause(); }
    @Override protected void onDestroy() {
        ui.removeCallbacks(refresh);++blurGeneration;if(blurJob!=null)blurJob.cancel(true);wallpaperWorker.shutdownNow();
        if (prepareTranslator != null) prepareTranslator.close();
        if(manualTranslator!=null){manualTranslator.close();manualTranslator=null;}
        super.onDestroy();
    }
    private LinearLayout column() { LinearLayout l = new LinearLayout(this); l.setOrientation(LinearLayout.VERTICAL); return l; }
    private android.graphics.drawable.Drawable cardBackground(){
        int alpha=customBackground==null?255:Math.round(Math.max(0,Math.min(100,prefs.getInt("card_opacity",92)))*2.55f);
        return outline((alpha<<24)|(cardColor&0xffffff),16,0);
    }
    private LinearLayout card() {
        LinearLayout l=column();l.setPadding(dp(16),dp(16),dp(16),dp(16));l.setTag("wallpaper-card");l.setBackground(cardBackground());return l;
    }
    private void refreshCards(View v){
        if(v==null)return;if("wallpaper-card".equals(v.getTag()))v.setBackground(cardBackground());
        if(v instanceof android.view.ViewGroup){android.view.ViewGroup g=(android.view.ViewGroup)v;for(int i=0;i<g.getChildCount();i++)refreshCards(g.getChildAt(i));}
    }
    private void applyControlTheme(View v){
        ColorStateList colors=ColorStateList.valueOf(green);
        if(v instanceof RadioButton&&((RadioButton)v).getButtonDrawable()!=null)((RadioButton)v).setButtonTintList(colors);
        if(v instanceof SeekBar){((SeekBar)v).setThumbTintList(colors);((SeekBar)v).setProgressTintList(colors);}
        if(v instanceof Switch){Switch sw=(Switch)v;sw.setThumbTintList(new ColorStateList(new int[][]{new int[]{android.R.attr.state_checked},new int[]{}},new int[]{green,0xfff5f5f5}));sw.setTrackTintList(new ColorStateList(new int[][]{new int[]{android.R.attr.state_checked},new int[]{}},new int[]{(green&0xffffff)|0x70000000,0xffb9c0c9}));}
        if(v instanceof android.view.ViewGroup){android.view.ViewGroup g=(android.view.ViewGroup)v;for(int i=0;i<g.getChildCount();i++)applyControlTheme(g.getChildAt(i));}
    }
    private TextView text(String value,int size,int color,boolean bold){
        TextView v=new TextView(this);v.setText(value);v.setTextSize(size);v.setTextColor(color);
        if(bold)v.setTypeface(Typeface.DEFAULT,Typeface.BOLD);v.setLineSpacing(dp(2),1f);return v;
    }
    private Switch toggle(String name,boolean checked){
        Switch s=new Switch(this);s.setText(name);s.setTextColor(ink);s.setTextSize(18);s.setTypeface(Typeface.DEFAULT,Typeface.BOLD);s.setMinHeight(dp(48));s.setChecked(checked);return s;
    }
    private Button button(String label,boolean primary){
        Button b=new Button(this);b.setText(label);b.setTextSize(14);b.setAllCaps(false);b.setMinHeight(dp(48));b.setMinimumHeight(dp(48));
        b.setTextColor(new ColorStateList(new int[][]{new int[]{-android.R.attr.state_enabled},new int[]{}},new int[]{muted,primary?primaryInk:ink}));
        b.setPadding(dp(12),dp(8),dp(12),dp(8));b.setStateListAnimator(null);
        android.graphics.drawable.StateListDrawable states=new android.graphics.drawable.StateListDrawable();
        states.addState(new int[]{-android.R.attr.state_enabled},outline(colorMix(cardColor,muted,.13f),12,0));
        states.addState(new int[]{},outline(primary?green:soft,12,0));
        b.setBackgroundTintList(null);b.setBackground(new RippleDrawable(ColorStateList.valueOf(0x22777777),states,null));return b;
    }
    private GradientDrawable outline(int fill,int radius,int border){
        GradientDrawable d=new GradientDrawable();d.setColor(fill);d.setCornerRadius(dp(radius));if(Color.alpha(border)>0)d.setStroke(Math.max(1,dp(1)),border);return d;
    }
    private void gap(LinearLayout parent, int height) { parent.addView(new View(this), new LinearLayout.LayoutParams(1, dp(height))); }
    private int dp(float n) { return Math.round(n * getResources().getDisplayMetrics().density); }
}
