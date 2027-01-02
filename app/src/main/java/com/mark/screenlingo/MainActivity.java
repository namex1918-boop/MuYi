package com.mark.screenlingo;

import android.Manifest;
import androidx.appcompat.app.AlertDialog;
import com.google.android.material.bottomsheet.BottomSheetDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.SwitchCompat;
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
    static final int OVERLAY = 10, PROJECTION = 11, NOTIFY = 12, AUDIO = 13, IMPORT_MODEL = 14, IMPORT_BACKGROUND = 15, EXPORT_LOG=16;
    private static final int HOME=0, TRANSLATE=1, SETTINGS=2, API_LIST=3, API_EDIT=4, ABOUT=5, SET_LANGUAGE=6, SET_APPEARANCE=7, SET_SUBTITLE=8, SET_MODELS=9, SET_AUDIO=10, SET_PRIVACY=11, WELCOME=12, LOCAL_CHAT=13, DIAGNOSTICS=14, SET_TTS=15;
    private static final int BENCH = 16;
    static volatile boolean ownUiVisible;
    private final Handler ui = new Handler(Looper.getMainLooper());
    private TextView status, homeSummary, screenResult, voiceResult, engineSummary;
    private LinearLayout page, body;
    private FrameLayout root,backdropHost,contentHost;
    private View modelSettingsAnchor;
    private PageTransition pageTransition;
    private boolean dark;
    private LinearLayout shellColumn;
    private Button sourceButton,targetButton;
    private ScrollView scroll;
    private int currentPage=HOME, detailReturnPage=SETTINGS;
    private final java.util.ArrayDeque<Integer> backPages=new java.util.ArrayDeque<>();
    private boolean poppingPage;
    private int welcomeStep=0,modelDownload=-1,modelQueryGeneration=0;
    private boolean modelInventoryKnown,modelQueryInFlight;
    private final java.util.Set<String> installedPacks=new java.util.HashSet<>();
    private final TextView[] packStatus=new TextView[3];
    private final Button[] packButton=new Button[3];
    private final ProgressBar[] packProgress=new ProgressBar[3];
    private TextView packSummary;
    private Button welcomeNext;
    private com.example.liquidglass.LiquidGlassView newChatGlass;
    private boolean importing, testing, testingLocal, importingBackground, starting;
    private BenchPanel benchPanel;
    private SpeechModels.Download speechDownload;
    private SpeechModels.Pack downloadingPack;
    private int speechProgress;
    private boolean removingSpeechModel;
    private String speechNotice = "";
    private TextView speechDownloadStatus;
    private ProgressBar speechProgressBar;
    private final android.util.SparseIntArray detailScroll = new android.util.SparseIntArray();
    private final android.util.SparseArray<String[]> apiDrafts = new android.util.SparseArray<>();
    private int apiEditor = -1;
    private Button start;
    private boolean stoppingCapture;
    private int captureStartGeneration;
    private String permissionRequest;
    private boolean permissionReady;
    private RadioGroup engineGroup, languageGroup, targetGroup, manualSourceGroup,manualTargetGroup,modeGroup,audioSourceGroup;
    private EditText manualInput;
    private ImageButton manualButton;
    private Translator manualTranslator;
    private boolean manualBusy;
    private String manualDraft="",manualResult="",manualStatus="";
    private Spinner languagePicker,modelPicker,apiPicker;
    private SharedPreferences prefs;
    private boolean resumed, askingCapture;
    private Bitmap customBackground,blurredBackground;
    private View backgroundPreview;
    private WallpaperAppearance palette=WallpaperAppearance.blue();
    private final java.util.concurrent.ExecutorService wallpaperWorker=java.util.concurrent.Executors.newSingleThreadExecutor();
    private java.util.concurrent.Future<?> blurJob;
    private int blurGeneration,secureGeneration;
    private FrameLayout homeOverlay,drawerLayer;
    private FrameLayout drawerSurface;
    private com.example.liquidglass.LiquidGlassView drawerGlass;
    private TextView homeTitle;
    private ChatPage chatPage;
    private java.util.ArrayList<String> savedLocalChat;
    private String savedLocalChatModel="";
    private String savedLocalChatDraft="";
    private OfflineSpeech tts;
    private OfflineSpeech speech(){if(tts==null)tts=new OfflineSpeech(this);return tts;}
    private boolean localAvailable, apiAvailable;
    
    private boolean drawerClosing;
    private LinearLayout chatStream;
    private TextView greeting, composerStatus;
    private Button composerLanguage;

    private FrameLayout optionLayer;
    private GlassOptionSheet optionSheet;
    private com.example.liquidglass.LiquidGlassView optionGlass;
    private int optionGeneration;
    private boolean optionWaiting,optionClosing,optionRestoreIme,imeAnimating;
    private TranslationHistory history=new TranslationHistory();
    private String[] pendingRetry;
    private ComposerGlow composerGlow;
    private com.example.liquidglass.LiquidGlassView homeGlass,menuGlass;
    private androidx.core.graphics.Insets homeSafe=androidx.core.graphics.Insets.NONE,homeIme=androidx.core.graphics.Insets.NONE;
    private final java.util.ArrayList<String[]> conversation=new java.util.ArrayList<>();
    private String pendingOriginal="";
    private int pendingSource=-1,pendingTarget=-1;
    private LocalModelTranslator manualLocal;
    private AiTranslator manualAi;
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
        Diagnostics.install(this);Diagnostics.record(this,"APP_START");
        WindowCompat.setDecorFitsSystemWindows(getWindow(),false);
        getWindow().setStatusBarColor(Color.TRANSPARENT);
        getWindow().setNavigationBarColor(Color.TRANSPARENT);
        getWindow().setNavigationBarContrastEnforced(false);
        androidx.core.view.WindowInsetsControllerCompat ctl=WindowCompat.getInsetsController(getWindow(),getWindow().getDecorView());
        ctl.setAppearanceLightStatusBars(true);ctl.setAppearanceLightNavigationBars(true);
        getWindow().setSoftInputMode(android.view.WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
        prefs = getSharedPreferences(PREFS, MODE_PRIVATE);
        welcomeStep=Math.max(0,Math.min(2,prefs.getInt("welcome_step",0)));
        if (state != null) {
            apiEditor = state.getInt("api_editor", -1);
            int[] offsets = state.getIntArray("detail_scroll");
            if (offsets != null) for (int i = 0; i < offsets.length; i++) detailScroll.put(i, offsets[i]);
        }
        if(state!=null){detailReturnPage=Math.max(HOME,Math.min(SETTINGS,state.getInt("detail_return",SETTINGS)));int[] stack=state.getIntArray("back_pages");if(stack!=null)for(int p:stack)if(p>=HOME&&p<=SET_TTS&&p!=LOCAL_CHAT&&p!=WELCOME)backPages.addLast(p);}
        if(prefs.contains("glass_debug_blur")||prefs.contains("glass_debug_refraction")||prefs.contains("glass_debug_tint"))
            prefs.edit().remove("glass_debug_blur").remove("glass_debug_refraction").remove("glass_debug_tint").apply();
        CaptureMode.selected(prefs);
        if(!prefs.getBoolean("api_profiles_migrated",false)){saveApiProfile(providerIndex());prefs.edit().putBoolean("api_profiles_migrated",true).apply();}
        if(!ApiKeys.migrate(prefs))Toast.makeText(this,"旧密钥加密未完成，已保留原配置，请重启重试",Toast.LENGTH_LONG).show();
        customBackground=BitmapFactory.decodeFile(backgroundFile().getAbsolutePath());
        // One-time upgrade: previously imported wallpaper with the old zero default.
        if(!prefs.getBoolean("wallpaper_blur_v1481_migrated",false)){
            SharedPreferences.Editor edit=prefs.edit().putBoolean("wallpaper_blur_v1481_migrated",true);
            if(customBackground!=null&&prefs.getInt("background_blur",0)==0)edit.putInt("background_blur",25);
            edit.apply();
        }
        try{history=TranslationHistory.load(historyFile());}catch(IOException e){Toast.makeText(this,"无法读取翻译历史",Toast.LENGTH_SHORT).show();}
        if(state==null)history.fresh();else if(state.containsKey("active_history"))history.open(state.getString("active_history",""));
        syncConversation();
        if(state!=null){manualDraft=state.getString("draft","");manualResult=state.getString("result","");manualStatus=state.getString("manualStatus","");savedLocalChat=state.getStringArrayList("local_chat");savedLocalChatModel=state.getString("local_chat_model","");savedLocalChatDraft=state.getString("local_chat_draft","");java.util.ArrayList<String> saved=state.getStringArrayList("conversation");if(saved!=null&&history.sessions.isEmpty()){for(int i=0;i+1<saved.size();i+=2)history.append(saved.get(i),saved.get(i+1));syncConversation();saveHistory();}}
        updatePalette();showPage(!prefs.getBoolean("welcome_completed",false)?WELCOME:(state==null?HOME:state.getInt("page",HOME)));scheduleBlur();
    }
    @Override protected void onSaveInstanceState(Bundle state){state.putInt("page",currentPage);state.putInt("detail_return",detailReturnPage);
        state.putInt("api_editor", apiEditor);
        if (scroll != null && settingsSurface(currentPage)) detailScroll.put(currentPage, scroll.getScrollY());
        int[] offsets = new int[BENCH + 1];
        for (int i = 0; i < offsets.length; i++) offsets[i] = detailScroll.get(i);
        state.putIntArray("detail_scroll", offsets);state.putIntArray("back_pages",backPages.stream().mapToInt(Integer::intValue).toArray());state.putString("active_history",history.active);state.putString("draft",manualBusy&&pendingRetry==null?pendingOriginal:manualDraft);state.putString("local_chat_draft",chatPage==null?"":chatPage.input.getText().toString());state.putString("manualStatus",manualBusy?"":manualStatus);
        if(chatPage!=null&&chatPage.session!=null){java.util.ArrayList<String> saved=new java.util.ArrayList<>();for(LocalChatSession.Turn turn:chatPage.session.historySnapshot()){saved.add(turn.question);saved.add(turn.answer);}state.putStringArrayList("local_chat",saved);state.putString("local_chat_model",chatPage.model==null?"":chatPage.model.id);}
        super.onSaveInstanceState(state);}
    private File historyFile(){return new File(getFilesDir(),"translation_history.bin");}
    private void syncConversation(){conversation.clear();TranslationHistory.Session current=history.current();if(current!=null)conversation.addAll(current.rows);}
    private void saveHistory(){try{history.save(historyFile());}catch(IOException e){Toast.makeText(this,"历史保存失败，请检查存储空间",Toast.LENGTH_LONG).show();}}
    private boolean historyAvailable(){if(!manualBusy)return true;Toast.makeText(this,"请等待当前翻译完成",Toast.LENGTH_SHORT).show();return false;}
    private void switchSession(String id){if(!historyAvailable())return;history.open(id);syncConversation();manualDraft="";manualStatus="";manualResult="";saveHistory();showHome();}
    private void showPage(int index){
        if (index == BENCH) { showBench(); return; }
        if(index==WELCOME)showWelcome();else if(index==TRANSLATE)showTranslate();else if(index==SETTINGS)showSettings();else if(index==API_EDIT&&apiEditor>=0&&apiEditor<providerNames.length)editApi(apiEditor);else if(index==API_LIST||index==API_EDIT)apiPage();else if(index==ABOUT)aboutPage();else if(index>=SET_LANGUAGE&&index<=SET_PRIVACY)showSettingsDetail(index);else if(index==SET_TTS)showTtsSettings();else if(index==DIAGNOSTICS)showDiagnostics();else if(index==LOCAL_CHAT)showLocalChatPage();else showHome();
    }
    private void ensureShell(int index){
        if(root!=null)return;
        root=new FrameLayout(this);
        // One full-window wallpaper plane, independent of page and navigation sizes.
        backdropHost=new FrameLayout(this);backdropHost.setBackground(backgroundDrawable());
        root.addView(backdropHost,new FrameLayout.LayoutParams(-1,-1));
        shellColumn=column();backdropHost.addView(shellColumn,new FrameLayout.LayoutParams(-1,-1));
        contentHost=new FrameLayout(this);shellColumn.addView(contentHost,new LinearLayout.LayoutParams(-1,0,1));
        pageTransition=new PageTransition(contentHost);
        ViewCompat.setOnApplyWindowInsetsListener(root,(v,insets)->{
            homeSafe=insets.getInsets(WindowInsetsCompat.Type.systemBars()|WindowInsetsCompat.Type.displayCutout());
            homeIme=insets.getInsets(WindowInsetsCompat.Type.ime());
            shellColumn.setPadding(homeSafe.left,homeSafe.top,homeSafe.right,Math.max(homeSafe.bottom,homeIme.bottom));updatePagePadding();
            layoutHomeOverlay();
            return WindowInsetsCompat.CONSUMED;
        });
        ViewCompat.setWindowInsetsAnimationCallback(root,new androidx.core.view.WindowInsetsAnimationCompat.Callback(androidx.core.view.WindowInsetsAnimationCompat.Callback.DISPATCH_MODE_STOP){
            @Override public void onPrepare(androidx.core.view.WindowInsetsAnimationCompat animation){if((animation.getTypeMask()&WindowInsetsCompat.Type.ime())!=0)imeAnimating=true;}
            @Override public void onEnd(androidx.core.view.WindowInsetsAnimationCompat animation){if((animation.getTypeMask()&WindowInsetsCompat.Type.ime())!=0){imeAnimating=false;WindowInsetsCompat latest=ViewCompat.getRootWindowInsets(root);if(latest!=null){homeIme=latest.getInsets(WindowInsetsCompat.Type.ime());layoutHomeOverlay();}}}
            @Override public WindowInsetsCompat onProgress(WindowInsetsCompat insets,java.util.List<androidx.core.view.WindowInsetsAnimationCompat> animations){
                homeIme=insets.getInsets(WindowInsetsCompat.Type.ime());layoutHomeOverlay();if(settingsSurface(currentPage))updatePagePadding();return insets;
            }
        });
        setContentView(root);ViewCompat.requestApplyInsets(root);
    }
    private int interfaceStyle(){return prefs.getInt("interface_style",NavigationChrome.GLASS)==NavigationChrome.GLASS?NavigationChrome.GLASS:NavigationChrome.MATERIAL;}
    private void updatePagePadding(){
        if(page==null||scroll==null)return;
        int width=scroll.getWidth();
        int pad=Math.max(dp(16),(width-dp(720))/2);
        int bottom=settingsSurface(currentPage)?dp(24)+Math.max(0,homeIme.bottom-homeSafe.bottom):dp(16); if((currentPage==HOME||currentPage==LOCAL_CHAT)&&homeOverlay!=null){View composer=homeOverlay.findViewWithTag("composer-wrap");bottom+=composer==null?dp(100):Math.max(dp(88),composer.getHeight());}
        if(page.getPaddingLeft()!=pad||page.getPaddingBottom()!=bottom)page.setPadding(pad,dp(8),pad,bottom);
    }
    private void themeNavigation(){
        if(root==null)return;
        androidx.core.view.WindowInsetsControllerCompat ctl=WindowCompat.getInsetsController(getWindow(),getWindow().getDecorView());
        ctl.setAppearanceLightStatusBars(!dark);ctl.setAppearanceLightNavigationBars(!dark);
    }
    private LinearLayout shell(String heading,int index){
        if(tts!=null)tts.stop();
        if (currentPage == BENCH && index != BENCH && benchPanel != null) {
            benchPanel.detach();
            benchPanel = null;
        }
        int previous=currentPage,oldScroll=scroll==null?0:scroll.getScrollY();
        if (scroll != null && settingsSurface(previous)) detailScroll.put(previous, oldScroll);
        if(root!=null&&!poppingPage&&previous!=index){
            if(index<=SETTINGS||index==WELCOME)backPages.clear();
            else if(previous!=WELCOME){if(backPages.size()>=12)backPages.removeFirst();backPages.addLast(previous);}
            if(index>SETTINGS&&previous<=SETTINGS)detailReturnPage=previous;
        }
        java.util.Arrays.fill(packStatus,null);java.util.Arrays.fill(packButton,null);java.util.Arrays.fill(packProgress,null);packSummary=null;welcomeNext=null;
        boolean oldSensitive=isSensitive(previous),newSensitive=isSensitive(index);
        final int transition=++secureGeneration;
        if(newSensitive||oldSensitive)getWindow().addFlags(android.view.WindowManager.LayoutParams.FLAG_SECURE);
        boolean preserveChat = chatPage != null && index != HOME;
        detachHomeOverlay(!preserveChat);currentPage=index;backgroundPreview=null;
        speechDownloadStatus=null;speechProgressBar=null;
        status=null;homeSummary=null;screenResult=null;voiceResult=null;engineSummary=null;start=null;
        modeGroup=null;audioSourceGroup=null;engineGroup=null;languageGroup=null;targetGroup=null;manualSourceGroup=null;manualTargetGroup=null;manualInput=null;manualButton=null;sourceButton=null;targetButton=null;languagePicker=null;modelPicker=null;apiPicker=null;
        ensureShell(index);
        themeNavigation();backdropHost.setBackground(backgroundDrawable());
        body=column();body.setFocusableInTouchMode(true);body.setDescendantFocusability(android.view.ViewGroup.FOCUS_BEFORE_DESCENDANTS);
        LinearLayout header=column();header.setPadding(dp(76),dp(8),dp(76),dp(8));
        TextView title=text(index==HOME?"MuYi":heading,index==HOME?18:settingsSurface(index)?24:22,ink,true);
        title.setGravity(settingsSurface(index)?Gravity.START|Gravity.CENTER_VERTICAL:Gravity.CENTER);
        title.setMinHeight(dp(48));
        if (settingsSurface(index)) {
            header.setPaddingRelative(dp(78), dp(8), dp(20), dp(12));
            ViewCompat.setAccessibilityHeading(title, true);
        }
        LinearLayout.LayoutParams titleParams = new LinearLayout.LayoutParams(-1,-2);
        if(index==HOME){
            homeTitle=title;
            titleParams.width=dp(104);
            titleParams.gravity=Gravity.CENTER_HORIZONTAL;
            title.setContentDescription("MuYi");
        }
        header.addView(title,titleParams);body.addView(header,new LinearLayout.LayoutParams(-1,-2));
        scroll=new ScrollView(this);scroll.setFillViewport(true);scroll.setVerticalScrollBarEnabled(false);
        page=column();page.setPadding(dp(16),dp(8),dp(16),dp(16));
        scroll.addView(page,new ScrollView.LayoutParams(-1,-2));body.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));
        final ScrollView nextScroll=scroll;final LinearLayout incoming=body,contentPage=page;
        scroll.addOnLayoutChangeListener((v,l,t,r,b,ol,ot,or,ob)->{if(scroll==v)updatePagePadding();});
        int direction=MotionSpec.direction(Math.min(previous,SETTINGS),pageDepth(previous),Math.min(index,SETTINGS),pageDepth(index));
        pageTransition.replace(incoming,previous,index,direction,MotionSpec.preserveOutgoing(oldSensitive,newSensitive));
        if(index!=WELCOME)attachNavigationOverlay();
        int restoreScroll = settingsSurface(index) ? detailScroll.get(index) : previous == index ? oldScroll : 0;
        if (restoreScroll > 0) nextScroll.post(() -> {
            if (scroll == nextScroll) nextScroll.scrollTo(0, restoreScroll);
        });
        incoming.post(()->applyControlTheme(incoming));
        if(!newSensitive)incoming.postOnAnimation(()->incoming.postOnAnimation(()->{
            if(secureGeneration==transition&&!isSensitive(currentPage)){getWindow().clearFlags(android.view.WindowManager.LayoutParams.FLAG_SECURE);}
        }));
        return page;
    }
    private static int pageDepth(int page){return page==API_EDIT?2:page>SETTINGS?1:0;}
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
            RadioButton r=new PressFeedback.AnimatedRadioButton(this);r.setId(base+i);r.setText(labels[i]);styleChoice(r,true);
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
        host.addView(line,new LinearLayout.LayoutParams(-1,1));
    }
    private void detail(LinearLayout host,String title,String summary,String full){
        menuRow(host,title,summary,()->new AlertDialog.Builder(this).setTitle(title).setMessage(full).setPositiveButton("关闭",null).show());
    }
    private LinearLayout languageRow(){
        LinearLayout row=new LinearLayout(this);row.setGravity(Gravity.CENTER_VERTICAL);
        int source=SourceLanguage.selected(prefs).ordinal(),target=TargetLanguage.selected(prefs).ordinal();
        Button a=button(SOURCE_LABELS[source]+" ▾",false),b=button(TARGET_LABELS[target]+" ▾",false);
        row.addView(a,new LinearLayout.LayoutParams(0,-2,1));
        TextView arrow=text("⇄",20,muted,false);arrow.setGravity(Gravity.CENTER);arrow.setContentDescription("翻译方向");row.addView(arrow,new LinearLayout.LayoutParams(dp(32),-2));
        row.addView(b,new LinearLayout.LayoutParams(0,-2,1));
        sourceButton=a;targetButton=b;
        a.setEnabled(!locked());b.setEnabled(a.isEnabled());
        a.setOnClickListener(v->languageSheet(true));b.setOnClickListener(v->languageSheet(false));
        return row;
    }
    private void languageSheet(boolean source){
        if(locked())return;
        BottomSheetDialog dialog=new BottomSheetDialog(this);
        LinearLayout list=column();list.setPadding(dp(16),dp(16),dp(16),dp(24));list.setBackground(settingsBackground());
        LinearLayout sheetHeader = new LinearLayout(this);
        sheetHeader.setGravity(Gravity.CENTER_VERTICAL);
        ImageButton back = iconButton(R.drawable.ic_muyi_back, "返回上一界面", ink);
        sheetHeader.addView(back, new LinearLayout.LayoutParams(dp(48), dp(48)));
        back.setOnClickListener(v -> dialog.dismiss());
        sheetHeader.addView(text(source?"原文语言":"译文语言",20,ink,true));
        list.addView(sheetHeader);gap(list,8);
        String[] labels=source?SOURCE_LABELS:TARGET_LABELS;
        int current=source?SourceLanguage.selected(prefs).ordinal():TargetLanguage.selected(prefs).ordinal();
        for(int i=0;i<labels.length;i++){
            final int chosen=i;Button item=button(labels[i]+(i==current?"  ✓":""),false);
            item.setGravity(Gravity.START|Gravity.CENTER_VERTICAL);
            if(i==current){item.setTextColor(green);item.setSelected(true);}
            item.setOnClickListener(v->{
                dialog.dismiss();if(locked())return;
                if(chosen==current)return;
                {
                    prefs.edit().putInt(source?SourceLanguage.PREF:TargetLanguage.PREF,chosen).apply();
                    setStatus((source?"原文语言：":"译文语言：")+labels[chosen]);showPage(currentPage);
                }
            });list.addView(item,new LinearLayout.LayoutParams(-1,-2));gap(list,8);
        }
        ScrollView container=new ScrollView(this);container.setFillViewport(true);container.addView(list);dialog.setContentView(container);dialog.show();
    }
    private void addCaptureLanguageCard(LinearLayout content){
        LinearLayout lang=card();content.addView(lang);lang.addView(text("翻译语言",16,ink,true));gap(lang,8);lang.addView(languageRow());
    }
    private int manualSource(){return ManualLanguagePair.source(prefs.getInt("manual_source",SourceLanguage.selected(prefs).ordinal()));}
    private int manualTarget(){return ManualLanguagePair.target(prefs.getInt("home_target_v1491",0));}
    @Override public boolean dispatchTouchEvent(MotionEvent event) {
        return super.dispatchTouchEvent(event);
    }

    private void detachHomeOverlay(){ detachHomeOverlay(true); }
    private void detachHomeOverlay(boolean closeChat){
        homeTitle=null;
        if(closeChat && chatPage!=null){if(chatPage.session!=null)chatPage.session.close();chatPage=null;}
        removeOptionsImmediately();removeDrawerImmediately();
        if(homeGlass!=null){homeGlass.setEnableDynamicBackground(false);homeGlass.setBackdropSource(null);}
        if(menuGlass!=null){menuGlass.setEnableDynamicBackground(false);menuGlass.setBackdropSource(null);}
        if(newChatGlass!=null){newChatGlass.setEnableDynamicBackground(false);newChatGlass.setBackdropSource(null);newChatGlass=null;}
        if(homeOverlay!=null&&root!=null)root.removeView(homeOverlay);
        homeOverlay=null;homeGlass=null;menuGlass=null;composerGlow=null;chatStream=null;greeting=null;composerStatus=null;composerLanguage=null;
    }
    private void layoutHomeOverlay(){
        if(homeOverlay!=null)homeOverlay.setPadding(homeSafe.left,homeSafe.top,homeSafe.right,Math.max(homeSafe.bottom,homeIme.bottom));
    }
    private FrameLayout glassSurface(int radius){
        if(interfaceStyle()!=NavigationChrome.GLASS||isSensitive(currentPage)){FrameLayout plain=new FrameLayout(this);plain.setBackground(outline(cardColor,radius,0));return plain;}
        com.example.liquidglass.LiquidGlassView glass=new com.example.liquidglass.LiquidGlassView(this);
        boolean reduced=prefs.getBoolean("glass_reduce_transparency",false)||com.example.liquidglass.GlassAccessibility.INSTANCE.prefersReducedTransparency(this);
        glass.setMaterial(com.example.liquidglass.GlassMaterial.CLEAR);
        glass.setEnableAdaptiveTint(false);glass.setOverLight(!dark&&reduced);
        glass.setGlassTint(dark?0x55232A35:0x4DFFFFFF);glass.setEnableEdgeHighlight(true);glass.setEnableShadow(false);
        glass.setCornerRadius(dp(radius));glass.setEnablePressEffect(false);
        glass.setAccessibilityMode(reduced?com.example.liquidglass.GlassAccessibilityMode.FORCE_OPAQUE:com.example.liquidglass.GlassAccessibilityMode.AUTO);
        glass.setBackdropSource(backdropHost);glass.setEnableDynamicBackground(!reduced);
        return glass;
    }
    private ImageButton iconButton(int res,String description,int foreground){
        ImageButton icon=new androidx.appcompat.widget.AppCompatImageButton(this);
        icon.setImageResource(res);icon.setContentDescription(description);icon.setColorFilter(foreground);
        icon.setBackground(outline(Color.TRANSPARENT,24,0));
        icon.setPadding(dp(10),dp(10),dp(10),dp(10));icon.setScaleType(ImageView.ScaleType.FIT_CENTER);
        return icon;
    }
    private void attachNavigationOverlay(){
        homeOverlay=new FrameLayout(this);homeOverlay.setClipChildren(false);homeOverlay.setClipToPadding(false);
        root.addView(homeOverlay,new FrameLayout.LayoutParams(-1,-1));layoutHomeOverlay();
        FrameLayout menu=glassSurface(24);
        if(menu instanceof com.example.liquidglass.LiquidGlassView)menuGlass=(com.example.liquidglass.LiquidGlassView)menu;
        boolean home=currentPage==HOME,detail=currentPage>SETTINGS;
        ImageButton icon=iconButton(home?R.drawable.ic_muyi_menu:detail?R.drawable.ic_muyi_back:R.drawable.ic_nav_home,home?"打开导航菜单":detail?"返回上一界面":"返回首页",ink);
        menu.addView(icon,new FrameLayout.LayoutParams(-1,-1));
        FrameLayout.LayoutParams ml=new FrameLayout.LayoutParams(dp(48),dp(48),Gravity.TOP|Gravity.START);ml.leftMargin=dp(16);ml.topMargin=dp(8);homeOverlay.addView(menu,ml);
        icon.setOnClickListener(v->{if(currentPage==HOME)openDrawer();else{WindowCompat.getInsetsController(getWindow(),root).hide(WindowInsetsCompat.Type.ime());if(currentPage>SETTINGS)navigateBack();else showHome();}});
        if(home){
            FrameLayout add=glassSurface(24);if(add instanceof com.example.liquidglass.LiquidGlassView)newChatGlass=(com.example.liquidglass.LiquidGlassView)add;
            ImageButton plus=iconButton(R.drawable.ic_muyi_plus,home?"新建翻译":"新建本地对话",ink);add.addView(plus,new FrameLayout.LayoutParams(-1,-1));
            FrameLayout.LayoutParams right=new FrameLayout.LayoutParams(dp(48),dp(48),Gravity.TOP|Gravity.END);right.rightMargin=dp(16);right.topMargin=dp(8);homeOverlay.addView(add,right);
            plus.setOnClickListener(v->{
                if(currentPage==HOME && historyAvailable()){WindowCompat.getInsetsController(getWindow(),root).hide(WindowInsetsCompat.Type.ime());switchSession("");}
            });
        } else if (currentPage == LOCAL_CHAT) {
            FrameLayout report = glassSurface(24);
            ImageButton reportButton = iconButton(R.drawable.ic_nav_settings, "打开当前模型诊断报告", ink);
            report.addView(reportButton, new FrameLayout.LayoutParams(-1, -1));
            FrameLayout.LayoutParams right = new FrameLayout.LayoutParams(dp(48), dp(48), Gravity.TOP|Gravity.END);
            right.rightMargin = dp(16); right.topMargin = dp(8); homeOverlay.addView(report, right);
            reportButton.setOnClickListener(v -> showModelReport());
        }
    }
    private void openDrawer(){
        if(drawerLayer!=null||optionLayer!=null||optionWaiting)return;
        if(manualInput!=null)manualInput.clearFocus();
        ((android.view.inputmethod.InputMethodManager)getSystemService(INPUT_METHOD_SERVICE)).hideSoftInputFromWindow(root.getWindowToken(),0);
        drawerLayer=new FrameLayout(this);drawerLayer.setClipChildren(false);drawerLayer.setClickable(true);
        drawerLayer.setPadding(homeSafe.left,homeSafe.top,homeSafe.right,homeSafe.bottom);
        root.addView(drawerLayer,new FrameLayout.LayoutParams(-1,-1));
        View scrim=new View(this);scrim.setBackgroundColor(dark?0x99000000:0x550D182D);scrim.setAlpha(0);scrim.setContentDescription("关闭导航菜单");scrim.setOnClickListener(v->closeDrawer(null));drawerLayer.addView(scrim,new FrameLayout.LayoutParams(-1,-1));
        drawerSurface=glassSurface(28);drawerSurface.setClickable(true);
        if(drawerSurface instanceof com.example.liquidglass.LiquidGlassView){
            drawerGlass=(com.example.liquidglass.LiquidGlassView)drawerSurface;
            // Non-refracting frosted sidebar. Keep the optical library only as a blur sampler.
            drawerGlass.setMaterial(com.example.liquidglass.GlassMaterial.REGULAR);
            drawerGlass.setRefractionHeight(0f);drawerGlass.setAdaptiveLensScale(false);
            drawerGlass.setEnableChromaticDispersion(false);drawerGlass.setEnableEdgeHighlight(false);
            drawerGlass.setEnableSensorHighlight(false);drawerGlass.setEnableBackdropBlur(true);
            drawerGlass.setBlurAmount(18f);drawerGlass.setGlassTint(dark?0xC01C222D:0xC8FFFFFF);
            drawerGlass.setCornerRadius(dp(28));
        }
        int width=Math.min(dp(344),Math.round(Math.max(dp(200),root.getWidth()-homeSafe.left-homeSafe.right)*.82f));
        FrameLayout.LayoutParams dl=new FrameLayout.LayoutParams(width,-1,Gravity.START|Gravity.TOP);dl.setMargins(dp(8),dp(8),0,dp(8));drawerLayer.addView(drawerSurface,dl);
        LinearLayout drawer=column();drawer.setPadding(dp(18),dp(18),dp(18),dp(12));drawerSurface.addView(drawer,new FrameLayout.LayoutParams(-1,-1));
        LinearLayout top=new LinearLayout(this);top.setGravity(Gravity.CENTER_VERTICAL);drawer.addView(top);
        ImageView symbol=new ImageView(this);symbol.setImageResource(R.drawable.ic_muyi_mark);symbol.setColorFilter(green);top.addView(symbol,new LinearLayout.LayoutParams(dp(38),dp(38)));
        TextView brand=text("MuYi",27,ink,true);brand.setPadding(dp(10),0,0,0);top.addView(brand,new LinearLayout.LayoutParams(0,-2,1));
        ImageButton close=iconButton(R.drawable.ic_muyi_menu,"关闭导航菜单",ink);top.addView(close,new LinearLayout.LayoutParams(dp(44),dp(44)));close.setOnClickListener(v->closeDrawer(null));
        close.setOnLongClickListener(v->{if(!manualBusy&&!locked()&&!importingBackground&&!LocalInference.busy()&&LocalModels.chatVerified(this,LocalModels.selected(this)))closeDrawer(this::openLocalChat);return true;});
        gap(drawer,16);

        TextView label=text("翻译历史",13,muted,true);label.setPadding(dp(8),0,0,dp(8));drawer.addView(label);
        ScrollView recent=new ScrollView(this);recent.setVerticalScrollBarEnabled(false);
        LinearLayout list=column();recent.addView(list,new ScrollView.LayoutParams(-1,-2));drawer.addView(recent,new LinearLayout.LayoutParams(-1,0,1));
        if(history.sessions.isEmpty()){TextView empty=text("暂无翻译历史",14,muted,false);empty.setPadding(dp(8),dp(12),dp(8),dp(12));list.addView(empty);}
        for(TranslationHistory.Session session:history.sessions){
            Button item=composerTextButton();item.setText(session.title);item.setGravity(Gravity.START|Gravity.CENTER_VERTICAL);item.setTextSize(15);item.setPadding(dp(12),0,dp(8),0);
            if(session.id.equals(history.active)){item.setTextColor(green);item.setBackground(outline(colorMix(cardColor,green,.13f),14,0));}
            list.addView(item,new LinearLayout.LayoutParams(-1,dp(48)));gap(list,4);
            item.setOnClickListener(v->{if(historyAvailable())closeDrawer(()->switchSession(session.id));});
            item.setOnLongClickListener(v->{if(historyAvailable())confirmDeleteHistory(session);return true;});
        }
        divider(drawer);gap(drawer,8);
        LinearLayout footer=new LinearLayout(this);drawer.addView(footer,new LinearLayout.LayoutParams(-1,-2));
        drawerFooter(footer,R.drawable.ic_nav_settings,"设置",SETTINGS);
        drawerFooter(footer,R.drawable.ic_nav_translate,"屏幕翻译",TRANSLATE);
        backdropHost.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);if(homeOverlay!=null)homeOverlay.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);
        if(android.animation.ValueAnimator.areAnimatorsEnabled()){
            drawerSurface.setTranslationX(-width-dp(8));drawerSurface.animate().translationX(0).setDuration(280).setInterpolator(new android.view.animation.DecelerateInterpolator(1.5f)).start();
            scrim.animate().alpha(1).setDuration(200).start();
        }else scrim.setAlpha(1);
    }
    private void confirmDeleteHistory(TranslationHistory.Session session){
        LinearLayout panel=column();panel.setPadding(dp(22),dp(20),dp(22),dp(16));panel.setBackground(outline(cardColor,28,0));
        panel.addView(text("删除翻译历史？",20,ink,true));gap(panel,8);TextView detail=text(session.title,15,muted,false);detail.setMaxLines(3);panel.addView(detail);gap(panel,20);
        LinearLayout actions=new LinearLayout(this);actions.setGravity(Gravity.CENTER_VERTICAL);panel.addView(actions,new LinearLayout.LayoutParams(-1,-2));
        Button cancel=button("取消",false),delete=button("删除",false);delete.setTextColor(dark?0xffff8585:0xffb3261e);
        actions.addView(cancel,new LinearLayout.LayoutParams(0,dp(48),1));LinearLayout.LayoutParams dl=new LinearLayout.LayoutParams(0,dp(48),1);dl.leftMargin=dp(8);actions.addView(delete,dl);
        AlertDialog dialog=new AlertDialog.Builder(this).setView(panel).create();dialog.show();
        if(dialog.getWindow()!=null){dialog.getWindow().setBackgroundDrawableResource(android.R.color.transparent);dialog.getWindow().setLayout(Math.min(root.getWidth()-dp(40),dp(380)),-2);}
        cancel.setOnClickListener(v->dialog.dismiss());
        delete.setOnClickListener(v->{
            dialog.dismiss();if(!historyAvailable())return;
            boolean active=session.id.equals(history.active);history.delete(session.id);saveHistory();
            Runnable after=()->{if(active){syncConversation();manualDraft="";manualStatus="";showHome();}};if(drawerLayer==null)after.run();else closeDrawer(after);
        });
    }
    private void drawerFooter(LinearLayout host,int resource,String title,int target){
        LinearLayout row=column();row.setGravity(Gravity.CENTER);row.setPadding(dp(4),dp(8),dp(4),dp(8));
        row.setBackground(new RippleDrawable(ColorStateList.valueOf(0x24777777),outline(Color.TRANSPARENT,18,0),null));
        ImageView icon=new ImageView(this);icon.setImageResource(resource);icon.setColorFilter(ink);row.addView(icon,new LinearLayout.LayoutParams(dp(26),dp(26)));
        TextView label=text(title,13,ink,false);label.setGravity(Gravity.CENTER);row.addView(label);
        row.setContentDescription(title);row.setFocusable(true);row.setOnClickListener(v->closeDrawer(()->showPage(target)));
        host.addView(row,new LinearLayout.LayoutParams(0,dp(68),1));
    }
    private void closeDrawer(Runnable next){
        if(drawerLayer==null||drawerClosing)return;drawerClosing=true;
        FrameLayout panel=drawerSurface;FrameLayout layer=drawerLayer;
        Runnable done=()->{if(drawerLayer!=layer)return;removeDrawerImmediately();if(next!=null)next.run();};
        if(android.animation.ValueAnimator.areAnimatorsEnabled()&&panel!=null){
            panel.animate().cancel();panel.animate().translationX(-panel.getWidth()-dp(16)).setDuration(220).withEndAction(done).start();
            layer.getChildAt(0).animate().alpha(0).setDuration(180).start();
        }else done.run();
    }
    private void removeDrawerImmediately(){
        FrameLayout layer=drawerLayer;drawerLayer=null;drawerClosing=false;
        if(drawerSurface!=null)drawerSurface.animate().cancel();
        if(drawerGlass!=null){drawerGlass.setEnableDynamicBackground(false);drawerGlass.setBackdropSource(null);drawerGlass=null;}
        if(layer!=null&&root!=null)root.removeView(layer);drawerSurface=null;
        if(backdropHost!=null)backdropHost.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_AUTO);
        if(homeOverlay!=null)homeOverlay.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_AUTO);
    }
    private Button composerTextButton(){
        Button b=new PressFeedback.AnimatedButton(this);b.setAllCaps(false);b.setTextSize(13);b.setTextColor(ink);
        b.setMinWidth(0);b.setMinimumWidth(0);b.setMinHeight(0);b.setMinimumHeight(0);
        b.setPadding(dp(6),0,dp(6),0);b.setSingleLine();b.setEllipsize(android.text.TextUtils.TruncateAt.END);
        b.setStateListAnimator(null);b.setBackgroundTintList(null);
        b.setBackground(new RippleDrawable(ColorStateList.valueOf(0x24777777),outline(Color.TRANSPARENT,20,0),null));
        return b;
    }
    private String nickname(){return GreetingDisplay.nickname(prefs.getString("nickname",""));}
    private String personalGreeting(){return GreetingDisplay.format(Greeting.now(),nickname());}
    private EditText nicknameInput(){
        EditText input=new EditText(this);input.setSingleLine(true);input.setTextColor(ink);input.setHintTextColor(muted);input.setTextSize(18);
        input.setHint("输入昵称");input.setText(nickname());input.setFilters(new android.text.InputFilter[]{new android.text.InputFilter.LengthFilter(48)});
        input.setInputType(InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_FLAG_CAP_WORDS);input.setPadding(dp(16),dp(12),dp(16),dp(12));input.setBackground(outline(soft,16,0));return input;
    }
    private void showWelcome(){
        LinearLayout content=shell("欢迎 · "+(welcomeStep+1)+"/3",WELCOME);
        if(welcomeStep==0){
            LinearLayout center=column();center.setGravity(Gravity.CENTER_HORIZONTAL|Gravity.CENTER_VERTICAL);center.setPadding(dp(8),dp(24),dp(8),dp(24));content.addView(center,new LinearLayout.LayoutParams(-1,0,1));
            ImageView logo=new ImageView(this);logo.setImageResource(R.drawable.ic_muyi_mark);logo.setColorFilter(green);center.addView(logo,new LinearLayout.LayoutParams(dp(68),dp(68)));gap(center,24);
            TextView title=text("欢迎使用幕译",28,ink,true);title.setGravity(Gravity.CENTER);center.addView(title);gap(center,8);
            TextView desc=text("给自己取一个昵称，让首页问候更自然。",15,muted,false);desc.setGravity(Gravity.CENTER);center.addView(desc);gap(center,24);
            EditText input=nicknameInput();center.addView(input,new LinearLayout.LayoutParams(-1,dp(56)));gap(center,12);
            Button go=button("下一步",true);center.addView(go,new LinearLayout.LayoutParams(-1,dp(52)));
            go.setOnClickListener(v->{String name=GreetingDisplay.nickname(input.getText().toString());if(name.isEmpty()){input.setError("请输入昵称");return;}prefs.edit().putString("nickname",name).apply();WindowCompat.getInsetsController(getWindow(),root).hide(WindowInsetsCompat.Type.ime());setWelcomeStep(1);});
            body.requestFocus();return;
        }
        if(welcomeStep==1){
            content.addView(text("选择离线翻译模型",25,ink,true));gap(content,8);
            content.addView(text("下载你需要的语言。未安装的 Google 语言包将在首页禁用；其余模型可稍后在设置中管理。",14,muted,false));gap(content,16);
            addOfflineModelCard(content);gap(content,16);
            welcomeNext=button("下一步",true);content.addView(welcomeNext,new LinearLayout.LayoutParams(-1,dp(52)));welcomeNext.setOnClickListener(v->{if(modelDownload<0)setWelcomeStep(2);});
            Button back=composerTextButton();back.setText("上一步");content.addView(back,new LinearLayout.LayoutParams(-1,dp(48)));back.setOnClickListener(v->setWelcomeStep(0));updateOfflineRows();return;
        }
        content.addView(text("选择背景",25,ink,true));gap(content,8);content.addView(text("可使用默认背景，也可选择手机里的图片。之后在「设置 → 个性化」随时更换，调整模糊和透明度。图片仅保存在本机。",14,muted,false));gap(content,16);
        FrameLayout preview=new FrameLayout(this);backgroundPreview=preview;preview.setBackground(backgroundDrawable());preview.setClipToOutline(true);preview.setOutlineProvider(new android.view.ViewOutlineProvider(){public void getOutline(View v,android.graphics.Outline o){o.setRoundRect(0,0,v.getWidth(),v.getHeight(),dp(24));}});content.addView(preview,new LinearLayout.LayoutParams(-1,dp(210)));gap(content,12);
        Button choose=button(importingBackground?"正在导入图片…":"选择自定义图片",false);choose.setEnabled(!importingBackground);content.addView(choose,new LinearLayout.LayoutParams(-1,dp(48)));choose.setOnClickListener(v->{if(!importingBackground)startActivityForResult(backgroundPickerIntent(),IMPORT_BACKGROUND);});
        gap(content,8);Button defaults=button(customBackground==null?"默认背景 · 已选中":"使用默认背景",false);content.addView(defaults,new LinearLayout.LayoutParams(-1,dp(48)));defaults.setEnabled(!importingBackground);defaults.setOnClickListener(v->{if(importingBackground)return;if(backgroundFile().exists()&&!backgroundFile().delete()){Toast.makeText(this,"未能移除图片",Toast.LENGTH_SHORT).show();return;}customBackground=null;blurredBackground=null;prefs.edit().putInt("background_blur",0).putBoolean("wallpaper_monet",false).apply();updatePalette();scheduleBlur();showWelcome();});
        gap(content,16);Button go=button("开始使用",true);content.addView(go,new LinearLayout.LayoutParams(-1,dp(52)));go.setEnabled(!importingBackground);go.setOnClickListener(v->{if(!importingBackground)finishWelcome();});
        Button back=composerTextButton();back.setText("上一步");content.addView(back,new LinearLayout.LayoutParams(-1,dp(48)));back.setOnClickListener(v->{if(!importingBackground)setWelcomeStep(1);});
    }
    private void setWelcomeStep(int step){welcomeStep=Math.max(0,Math.min(2,step));prefs.edit().putInt("welcome_step",welcomeStep).apply();showWelcome();ScrollView target=scroll;target.post(()->target.scrollTo(0,0));}
    private void finishWelcome(){
        prefs.edit().putBoolean("welcome_completed",true).remove("welcome_step").apply();
        WindowCompat.getInsetsController(getWindow(),root).hide(WindowInsetsCompat.Type.ime());history.fresh();syncConversation();
        // Prefer an installed language if the previous default isn't available.
        if(manualEngine()==0&&!ManualLanguagePair.chinese(manualSource())&&!OfflineModelCatalog.ready(installedPacks,manualSource()))for(int i=0;i<3;i++)if(OfflineModelCatalog.ready(installedPacks,i)){prefs.edit().putInt("manual_source",i).apply();break;}
        showHome();
    }
    private void editNickname(){
        EditText input=nicknameInput();LinearLayout form=column();form.setPadding(dp(20),dp(20),dp(20),dp(16));form.setBackground(outline(cardColor,28,0));form.addView(text("修改昵称",20,ink,true));gap(form,12);form.addView(input,new LinearLayout.LayoutParams(-1,dp(56)));gap(form,16);
        LinearLayout actions=new LinearLayout(this);form.addView(actions);Button cancel=button("取消",false),save=button("保存",true);actions.addView(cancel,new LinearLayout.LayoutParams(0,dp(48),1));LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(0,dp(48),1);lp.leftMargin=dp(8);actions.addView(save,lp);
        AlertDialog dialog=new AlertDialog.Builder(this).setView(form).create();dialog.show();if(dialog.getWindow()!=null){dialog.getWindow().setBackgroundDrawableResource(android.R.color.transparent);dialog.getWindow().setLayout(Math.min(root.getWidth()-dp(40),dp(380)),-2);}
        cancel.setOnClickListener(v->dialog.dismiss());save.setOnClickListener(v->{String name=GreetingDisplay.nickname(input.getText().toString());if(name.isEmpty()){input.setError("请输入昵称");return;}prefs.edit().putString("nickname",name).apply();dialog.dismiss();showSettingsDetail(SET_APPEARANCE);});
    }
    private void addOfflineModelCard(LinearLayout content){
        LinearLayout group=card();content.addView(group);group.addView(text("Google 离线语言包",18,ink,true));gap(group,8);
        packSummary=text("",13,muted,false);group.addView(packSummary);gap(group,8);
        for(int i=0;i<3;i++){
            if(i>0){gap(group,8);divider(group);gap(group,8);}
            final int index=i;LinearLayout row=new LinearLayout(this);row.setGravity(Gravity.CENTER_VERTICAL);group.addView(row,new LinearLayout.LayoutParams(-1,-2));
            LinearLayout labels=column();row.addView(labels,new LinearLayout.LayoutParams(0,-2,1));labels.addView(text(SOURCE_LABELS[i]+" → 中文",16,ink,true));
            packStatus[i]=text("",13,muted,false);labels.addView(packStatus[i]);
            packButton[i]=button("下载",false);row.addView(packButton[i],new LinearLayout.LayoutParams(dp(86),dp(44)));packButton[i].setOnClickListener(v->startPackDownload(index));
            ProgressBar progress=new ProgressBar(this,null,android.R.attr.progressBarStyleHorizontal);progress.setMax(OfflineModelCatalog.PACKS[i].length);progress.setProgressTintList(ColorStateList.valueOf(green));progress.setIndeterminateTintList(ColorStateList.valueOf(green));group.addView(progress,new LinearLayout.LayoutParams(-1,dp(5)));packProgress[i]=progress;
        }
        gap(group,8);Button check=composerTextButton();check.setText("刷新下载状态");group.addView(check,new LinearLayout.LayoutParams(-1,dp(42)));check.setOnClickListener(v->refreshOfflineModels());updateOfflineRows();refreshOfflineModels();
    }
    private void updateOfflineRows(){
        int ready=0;for(int i=0;i<3;i++){
            boolean available=modelInventoryKnown&&OfflineModelCatalog.ready(installedPacks,i);if(available)ready++;
            int completed=OfflineModelCatalog.completed(installedPacks,i),total=OfflineModelCatalog.PACKS[i].length;
            if(packStatus[i]!=null)packStatus[i].setText(available?"可使用 · "+total+"/"+total+" 个语言包":modelDownload==i?"下载中 · 已完成 "+completed+"/"+total+" 个语言包":!modelInventoryKnown?(modelQueryInFlight?"检查中…":"状态未确认 · 请刷新"):"不可用 · "+completed+"/"+total+" 个语言包");
            if(packButton[i]!=null){packButton[i].setText(available?"已安装":modelDownload==i?"下载中":"下载");packButton[i].setEnabled(modelInventoryKnown&&!available&&modelDownload<0&&!locked());}
            if(packProgress[i]!=null){packProgress[i].setIndeterminate(modelDownload==i);if(modelDownload!=i)packProgress[i].setProgress(completed);}
        }
        if(packSummary!=null)packSummary.setText(modelInventoryKnown?"已就绪 "+ready+"/3 种翻译语言 · 下载中显示实际已完成语言包数":modelQueryInFlight?"正在检查本机模型，未确认前不会启用离线翻译":"无法确认本机模型，请刷新");
        if(welcomeNext!=null)welcomeNext.setEnabled(modelDownload<0);
        if(currentPage==HOME)updateManualUi();
    }
    private void refreshOfflineModels(){
        if(modelDownload>=0||modelQueryInFlight||isDestroyed())return;modelQueryInFlight=true;int gen=++modelQueryGeneration;updateOfflineRows();
        com.google.mlkit.common.model.RemoteModelManager.getInstance().getDownloadedModels(TranslateRemoteModel.class)
            .addOnSuccessListener(models->{if(isDestroyed()||gen!=modelQueryGeneration)return;modelQueryInFlight=false;installedPacks.clear();for(TranslateRemoteModel model:models)installedPacks.add(model.getLanguage());modelInventoryKnown=true;updateOfflineRows();})
            .addOnFailureListener(e->{if(isDestroyed()||gen!=modelQueryGeneration)return;modelQueryInFlight=false;modelInventoryKnown=false;installedPacks.clear();updateOfflineRows();});
    }
    private void startPackDownload(int index){
        if(modelDownload>=0||!modelInventoryKnown||locked()||OfflineModelCatalog.ready(installedPacks,index))return;
        modelDownload=index;++modelQueryGeneration;modelQueryInFlight=false;updateOfflineRows();downloadNextPack(index);
    }
    private void downloadNextPack(int index){
        if(isDestroyed()||modelDownload!=index)return;
        String missing=null;for(String code:OfflineModelCatalog.PACKS[index])if(!installedPacks.contains(code)){missing=code;break;}
        if(missing==null){modelDownload=-1;updateOfflineRows();refreshOfflineModels();return;}
        final String pack=missing;
        com.google.mlkit.common.model.RemoteModelManager.getInstance().download(new TranslateRemoteModel.Builder(pack).build(),new DownloadConditions.Builder().build())
            .addOnSuccessListener(v->{if(isDestroyed()||modelDownload!=index)return;installedPacks.add(pack);updateOfflineRows();downloadNextPack(index);})
            .addOnFailureListener(e->{if(isDestroyed()||modelDownload!=index)return;modelDownload=-1;updateOfflineRows();Toast.makeText(this,"语言包下载失败，请检查网络后重试",Toast.LENGTH_LONG).show();refreshOfflineModels();});
    }
    private boolean manualReady(int engine){
        if(ManualLanguagePair.chinese(manualSource()))return true;
        if(engine==0)return offlineReady(manualSource());
        if(engine==1)return localAvailable;
        return apiAvailable;
    }
    private boolean offlineReady(int source) {
        return modelInventoryKnown&&!modelQueryInFlight&&OfflineModelCatalog.ready(installedPacks,source);
    }
    private String offlineUnavailable() {
        return modelQueryInFlight?"正在检查离线模型":"当前语言包不可用，请在设置 → 本地模型下载";
    }
    private String manualUnavailable(){
        if(manualReady(manualEngine()))return "";
        if(manualEngine()==0)return offlineUnavailable();
        return manualEngine()==1?"尚未导入本地模型":"尚未配置第三方 API";
    }
    private void showHome(){
        LinearLayout content=shell("幕译",HOME);
        // Never touch the filesystem or Android Keystore for every keystroke.
        localAvailable=LocalModelTranslator.ready(this);
        apiAvailable=manualEngine()==2 && !ManualLanguagePair.chinese(manualSource()) && configuredManualApi();
        if(!prefs.contains("manual_source"))prefs.edit().putInt("manual_source",manualSource()).apply();
        chatStream=column();content.addView(chatStream,new LinearLayout.LayoutParams(-1,-2));
        LinearLayout welcome=column();welcome.setGravity(Gravity.CENTER);
        ImageView logo=new ImageView(this);logo.setImageResource(R.drawable.ic_muyi_mark);logo.setColorFilter(green);welcome.addView(logo,new LinearLayout.LayoutParams(dp(56),dp(56)));
        greeting=text(personalGreeting(),26,ink,true);greeting.setGravity(Gravity.CENTER);greeting.setPadding(dp(8),dp(16),dp(8),dp(8));welcome.addView(greeting,new LinearLayout.LayoutParams(-1,-2));
        TextView hint=text("粘贴一段原文，选择语言和模型后发送。",14,muted,false);hint.setGravity(Gravity.CENTER);hint.setPadding(dp(12),0,dp(12),0);welcome.addView(hint);
        content.addView(welcome,new LinearLayout.LayoutParams(-1,0,1));welcome.setTag("welcome");
        manualInput=new EditText(this);
        composerLanguage=composerTextButton();
        composerLanguage.setBackgroundColor(Color.TRANSPARENT);
        composerLanguage.setOnClickListener(v->requestOptions());
        manualButton=iconButton(R.drawable.ic_muyi_send,"发送翻译",primaryInk);
        manualButton.setOnClickListener(v->translateManual());
        composerStatus=text("",12,muted,false);
        ComposerContainer wrap=attachComposer(manualInput,composerLanguage,manualButton,composerStatus,"输入或粘贴原文");
        manualInput.setText(manualDraft);
        manualInput.addTextChangedListener(new TextWatcher(){
            public void beforeTextChanged(CharSequence s,int st,int count,int after){}
            public void onTextChanged(CharSequence s,int st,int before,int count){manualDraft=s.toString();if(!manualBusy){manualStatus="";updateManualUi();}}
            public void afterTextChanged(Editable e){}
        });
        manualInput.setOnFocusChangeListener((v,focused)->{if(composerGlow!=null)composerGlow.state(focused,manualBusy);});
        wrap.addOnLayoutChangeListener((v,l,t,r,b,ol,ot,or,ob)->{if(b-t!=ob-ot){updatePagePadding();if(manualBusy||!conversation.isEmpty())scrollToChatEnd();}});
        updateManualUi();renderConversation();updatePagePadding();refreshOfflineModels();
        body.requestFocus();
    }
    /** Same glass, insets and layout in both modes. Each owner supplies unrelated controls. */
    private ComposerContainer attachComposer(EditText input, Button choice, ImageButton send,
                                             TextView info, String hint) {
        composerGlow=new ComposerGlow(this);
        FrameLayout surface=glassSurface(29);
        if(surface instanceof com.example.liquidglass.LiquidGlassView)homeGlass=(com.example.liquidglass.LiquidGlassView)surface;
        LinearLayout panel=column();
        panel.setPadding(dp(10),dp(6),dp(10),dp(6));
        input.setTextSize(16);
        input.setTextColor(ink);
        input.setHintTextColor(muted);
        input.setHint(hint);
        input.setGravity(Gravity.CENTER_VERTICAL|Gravity.START);
        input.setInputType(InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_FLAG_MULTI_LINE);
        input.setMinLines(1);
        input.setMaxLines(getResources().getConfiguration().orientation==android.content.res.Configuration.ORIENTATION_LANDSCAPE?2:5);
        input.setPadding(dp(10),dp(10),dp(8),dp(10));
        input.setFilters(new android.text.InputFilter[]{new android.text.InputFilter.LengthFilter(3000)});
        input.setSaveEnabled(false);
        input.setBackgroundColor(Color.TRANSPARENT);
        panel.addView(input,new LinearLayout.LayoutParams(-1,-2));
        LinearLayout actions=new LinearLayout(this);
        actions.setGravity(Gravity.CENTER_VERTICAL);
        panel.addView(actions,new LinearLayout.LayoutParams(-1,-2));
        choice.setPadding(dp(12),0,dp(12),0);
        choice.setGravity(Gravity.START|Gravity.CENTER_VERTICAL);
        actions.addView(choice,new LinearLayout.LayoutParams(currentPage==LOCAL_CHAT?0:-2,dp(42),currentPage==LOCAL_CHAT?1:0));
        if(currentPage==HOME)actions.addView(new View(this),new LinearLayout.LayoutParams(0,1,1));
        actions.addView(send,new LinearLayout.LayoutParams(dp(42),dp(42)));
        info.setVisibility(View.GONE);
        info.setPadding(dp(8),0,dp(8),dp(4));
        info.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        panel.addView(info);
        ComposerContainer wrap=new ComposerContainer(this,composerGlow,surface,panel,dp(16),dp(18));
        wrap.setTag("composer-wrap");
        homeOverlay.addView(wrap,new FrameLayout.LayoutParams(-1,-2,Gravity.BOTTOM|Gravity.CENTER_HORIZONTAL));
        return wrap;
    }

    private void openLocalChat() {
        if(currentPage!=HOME||!resumed||optionLayer!=null||optionWaiting||drawerLayer!=null||manualBusy||locked()||importingBackground)return;
        if (LocalInference.busy()) { Toast.makeText(this,"本地引擎正忙，请等待当前任务完成",Toast.LENGTH_SHORT).show(); return; }
        showLocalChatPage();
    }
    private void showLocalChatPage() {
        LocalModels.Entry selected=LocalModels.selected(this);
        WindowCompat.getInsetsController(getWindow(),root).hide(WindowInsetsCompat.Type.ime());
        if(manualInput!=null)manualInput.clearFocus();
        shell("本地聊天", LOCAL_CHAT);
        if (chatPage == null) chatPage = new ChatPage();
        chatPage.mount(selected);
        if (savedLocalChat != null && chatPage.session != null
                && (savedLocalChatModel.isEmpty() || chatPage.model.id.equals(savedLocalChatModel))) {
            java.util.ArrayList<LocalChatSession.Turn> restored = new java.util.ArrayList<>();
            for (int i=0;i+1<savedLocalChat.size();i+=2) restored.add(new LocalChatSession.Turn(savedLocalChat.get(i),savedLocalChat.get(i+1)));
            chatPage.session.restoreHistory(restored);
            chatPage.input.setText(savedLocalChatDraft);
            chatPage.restoreTurns();
            savedLocalChat = null;
        }
    }

    /** The chat controls have no connection to manualDraft, API selection or TranslationHistory. */
    private final class ChatPage implements LocalChatSession.Listener {
        private final EditText input = new EditText(MainActivity.this);
        private final Button chooser = composerTextButton();
        private final ImageButton action = iconButton(R.drawable.ic_muyi_send, "发送消息", primaryInk);
        private final TextView info = text("", 13, muted, false);
        private final LinearLayout intro = column();
        private LocalModels.Entry model;
        private LocalChatSession session;
        private TextView answer;
        private TranslationActivityIndicator dots;
        private int controlState = -1;
        private String detachedPreview = "";

        void mount(LocalModels.Entry selected) {
            boolean reuse = session != null && model != null && selected != null && model.id.equals(selected.id);
            chatStream = column();
            page.addView(chatStream, new LinearLayout.LayoutParams(-1, -2));
            intro.setGravity(Gravity.CENTER);
            TextView welcome = text("想聊点什么？", 25, ink, true);
            welcome.setGravity(Gravity.CENTER);
            intro.addView(welcome);
            gap(intro, 12);
            TextView privacy = text("仅在本机处理，返回首页后清空对话。", 14, muted, false);
            privacy.setGravity(Gravity.CENTER);
            intro.addView(privacy);
            page.addView(intro, new LinearLayout.LayoutParams(-1, 0, 1));

            ComposerContainer wrap = attachComposer(input, chooser, action, info, "发送消息给本地模型");
            input.setImeOptions(input.getImeOptions() | android.view.inputmethod.EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING);
            input.setImportantForAutofill(View.IMPORTANT_FOR_AUTOFILL_NO_EXCLUDE_DESCENDANTS);
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                input.setImportantForContentCapture(View.IMPORTANT_FOR_CONTENT_CAPTURE_NO_EXCLUDE_DESCENDANTS);
                chatStream.setImportantForContentCapture(View.IMPORTANT_FOR_CONTENT_CAPTURE_NO_EXCLUDE_DESCENDANTS);
            }
            chooser.setOnClickListener(v -> pickModel());
            action.setOnClickListener(v -> sendOrStop());
            input.addTextChangedListener(new TextWatcher() {
                public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
                public void afterTextChanged(Editable s) {}
                public void onTextChanged(CharSequence s, int start, int before, int count) {
                    if (chatPage != ChatPage.this) return;
                    info.setVisibility(View.GONE);
                    updateControls();
                }
            });
            input.setOnFocusChangeListener((v, focused) -> {
                if (chatPage == this && composerGlow != null && session != null) composerGlow.state(focused, session.busy());
            });
            wrap.addOnLayoutChangeListener((v,l,t,r,b,ol,ot,or,ob) -> {
                if (chatPage != this || b - t == ob - ot) return;
                updatePagePadding();
                if (session != null && (session.busy() || session.hasTurns())) scrollToChatEnd();
            });
            scroll.addOnLayoutChangeListener((v,l,t,r,b,ol,ot,or,ob) -> {
                if (chatPage == this && b - t < ob - ot && input.hasFocus()) scrollToChatEnd();
            });
            if (!reuse) reset(selected);
            else {
                chooser.setText(getString(R.string.chat_model_name, model.label));
                chooser.setContentDescription("本地模型 " + model.label + "，选择聊天模型");
                restoreTurns();
            }
            updatePagePadding();
            body.requestFocus();
        }

        private void restoreTurns() {
            chatStream.removeAllViews();
            for (LocalChatSession.Turn turn : session.historySnapshot()) addConversationRow(turn.question, turn.answer, 0);
            if (session.busy()) {
                addConversationRow("正在生成…", detachedPreview, 0);
                answer = (TextView) chatStream.getChildAt(chatStream.getChildCount() - 1);
                if (detachedPreview.isEmpty()) {
                    dots = new TranslationActivityIndicator(MainActivity.this, green);
                    chatStream.addView(dots, new LinearLayout.LayoutParams(dp(56), dp(48)));
                }
            }
            intro.setVisibility(session.hasTurns() || session.busy() ? View.GONE : View.VISIBLE);
        }

        private void reset(LocalModels.Entry next) {
            if (chatPage != this) return;
            if (session != null) { Diagnostics.record(MainActivity.this,"CANCEL_REQUESTED",-1,"model_switch"); session.close(); }
            model = next;
            LocalChatSession.Generator generator = next == null ? null
                    : LocalModelFormat.isLiteRt(next.file)
                    ? new LiteRtLmChatModel(MainActivity.this, next.file, next.label)
                    : new LocalChatModel(MainActivity.this, next.file, next.label);
            session = next == null ? null : new LocalChatSession(generator,
                    LocalInference.WORKER, ui::post, this);
            chatStream.removeAllViews();
            answer = null;
            dots = null;
            detachedPreview = "";
            intro.setVisibility(View.VISIBLE);
            info.setVisibility(View.GONE);
            input.setText("");
            chooser.setText(next == null ? "管理本地模型" : getString(R.string.chat_model_name, next.label));
            chooser.setContentDescription(next == null ? "尚未导入本地模型，打开模型管理" : "本地模型 " + next.label + "，选择聊天模型");
            updateControls();
            scroll.scrollTo(0, 0);
        }

        private void confirmReset(LocalModels.Entry next) {
            if (chatPage != this) return;
            if (session != null && !session.busy() && !session.hasTurns() && input.length() == 0) {
                reset(next);
                return;
            }
            boolean switching = model == null || !model.id.equals(next.id);
            new com.google.android.material.dialog.MaterialAlertDialogBuilder(MainActivity.this)
                    .setTitle(switching ? "切换聊天模型？" : "新建本地对话？")
                    .setMessage("继续会清空本次聊天和草稿。翻译记录会保留。")
                    .setNegativeButton("取消", null)
                    .setPositiveButton(switching ? "切换" : "新建", (dialog, which) -> reset(next)).show();
        }

        private void pickModel() {
            if (chatPage != this || session != null && session.busy()) return;
            List<LocalModels.Entry> models = LocalModels.entries(MainActivity.this);
            if (models.isEmpty()) { showSettingsDetail(SET_MODELS); return; }
            String[] labels = new String[models.size()];
            int selected = -1;
            for (int i = 0; i < labels.length; i++) {
                LocalModels.Entry item = models.get(i);
                labels[i] = item.label;
                if (model != null && model.id.equals(item.id)) selected = i;
            }
            new com.google.android.material.dialog.MaterialAlertDialogBuilder(MainActivity.this)
                    .setTitle("选择聊天模型")
                    .setSingleChoiceItems(labels, selected, (dialog, index) -> {
                        dialog.dismiss();
                        LocalModels.Entry item = models.get(index);
                        if (model == null || !model.id.equals(item.id)) confirmReset(item);
                    })
                    .setNegativeButton("取消", null).show();
        }

        private void updateControls() {
            boolean busy = session != null && session.busy();
            boolean enabled = busy || !input.getText().toString().trim().isEmpty();
            int next = busy ? 2 : enabled ? 1 : 0;
            if (controlState == next) return;
            controlState = next;
            input.setEnabled(!busy);
            chooser.setEnabled(!busy);
            action.setEnabled(enabled);
            action.setImageResource(busy ? R.drawable.ic_muyi_stop : R.drawable.ic_muyi_send);
            action.setColorFilter(enabled ? primaryInk : muted);
            action.setBackground(outline(enabled ? green : soft, 24, 0));
            action.setContentDescription(busy ? "停止生成" : "发送消息");
            composerGlow.state(input.hasFocus(), busy);
        }

        private void sendOrStop() {
            if (chatPage != this) return;
            if (session == null) {
                info.setText("尚未导入本地模型，请先打开模型管理。");
                info.setVisibility(View.VISIBLE);
                return;
            }
            if (session.busy()) {
                Diagnostics.record(MainActivity.this,"CANCEL_REQUESTED",-1,"user_stop");
                session.stop();
                return;
            }
            String question = input.getText().toString().trim();
            if (!session.send(question)) return;
            LocalModels.setState(MainActivity.this, model, "推理中");
            WindowCompat.getInsetsController(getWindow(), root).hide(WindowInsetsCompat.Type.ime());
            input.clearFocus();
            input.setText("");
            intro.setVisibility(View.GONE);
            addConversationRow(question, "", 1);
            answer = (TextView) chatStream.getChildAt(chatStream.getChildCount() - 1);
            answer.animate().cancel();
            answer.setTranslationY(0);
            answer.setAlpha(1);
            answer.setVisibility(View.GONE);
            dots = new TranslationActivityIndicator(MainActivity.this, green);
            dots.setContentDescription("本地模型正在生成回复");
            chatStream.addView(dots, new LinearLayout.LayoutParams(dp(56), dp(48)));
            animateMessage(dots, dp(8));
            updateControls();
            scrollToChatEnd();
        }

        private void removeDots() {
            if (dots != null) chatStream.removeView(dots);
            dots = null;
        }

        @Override public void preview(String value) {
            detachedPreview = value;
            if (chatPage != this || answer == null) return;
            boolean first = dots != null;
            boolean follow = page.getHeight() - scroll.getHeight() - scroll.getScrollY() <= dp(56);
            removeDots();
            answer.setText(value);
            if (first) {
                answer.setVisibility(View.VISIBLE);
                animateMessage(answer, dp(8));
            }
            if (first || follow) {
                ScrollView current = scroll;
                current.postOnAnimation(() -> {
                    if (scroll == current && chatPage == this) current.scrollTo(0, page.getHeight());
                });
            }
        }

        @Override public void success(String value) {
            detachedPreview = "";
            LocalModels.setState(MainActivity.this, model, "检测通过");
            preview(value);
            answer = null;
            while (chatStream.getChildCount() > LocalChatSession.DISPLAY_TURNS * 2) chatStream.removeViews(0, 2);
            updateControls();
        }

        @Override public void failure(String question, String reason) {
            detachedPreview = "";
            LocalModels.setState(MainActivity.this, model, reason.contains("超时") ? "推理超时" : "检测失败");
            removeDots();
            chatStream.removeViews(chatStream.getChildCount() - 2, 2);
            answer = null;
            if (!session.hasTurns()) intro.setVisibility(View.VISIBLE);
            input.setText(question);
            input.setSelection(input.length());
            info.setText(reason);
            info.setVisibility(View.VISIBLE);
            updateControls();
        }
    }

    private int manualEngine(){return Math.max(0,Math.min(2,prefs.getInt("manual_engine",0)));}
    private final String[] manualEngines={"Google 离线","已下载模型","第三方 API"};
    private boolean keyboardVisible(){
        WindowInsetsCompat insets=ViewCompat.getRootWindowInsets(root);
        return homeIme.bottom>homeSafe.bottom+dp(8)||(insets!=null&&insets.isVisible(WindowInsetsCompat.Type.ime()));
    }
    private void requestOptions(){
        if(manualBusy||optionWaiting||optionLayer!=null||currentPage!=HOME)return;
        optionRestoreIme=keyboardVisible()&&manualInput!=null&&manualInput.hasFocus();
        optionWaiting=true;final int generation=++optionGeneration;
        if(manualInput!=null)manualInput.clearFocus();body.requestFocus();
        WindowCompat.getInsetsController(getWindow(),root).hide(WindowInsetsCompat.Type.ime());
        awaitOptions(generation,android.os.SystemClock.uptimeMillis()+1200);
    }
    private void awaitOptions(int generation,long deadline){
        if(generation!=optionGeneration||currentPage!=HOME||isDestroyed()||!optionWaiting)return;
        if(keyboardVisible()||imeAnimating){
            if(android.os.SystemClock.uptimeMillis()<deadline){ui.postDelayed(()->awaitOptions(generation,deadline),40);return;}
            if(keyboardVisible()){removeOptionsImmediately();Toast.makeText(this,"请先收起输入法再选择",Toast.LENGTH_SHORT).show();return;}
        }
        // Wait for the final post-IME layout before sampling the background.
        root.postOnAnimation(()->root.postOnAnimation(()->{
            if(generation!=optionGeneration||currentPage!=HOME||!optionWaiting)return;
            if(keyboardVisible()){awaitOptions(generation,deadline);return;}
            optionWaiting=false;showOptions();
        }));
    }
    private int optionHeightLimit(){return Math.max(dp(80),Math.min((int)(root.getHeight()*.70f),root.getHeight()-homeSafe.top-homeSafe.bottom-dp(16)));}
    private void showOptions(){
        if(currentPage!=HOME||optionLayer!=null)return;
        optionLayer=new FrameLayout(this);optionLayer.setClipChildren(false);optionLayer.setClickable(true);
        root.addView(optionLayer,new FrameLayout.LayoutParams(-1,-1));
        View scrim=new View(this);scrim.setBackgroundColor(dark?0x26000000:0x18000000);scrim.setContentDescription("关闭选择面板");scrim.setOnClickListener(v->closeOptions(true,null));optionLayer.addView(scrim,new FrameLayout.LayoutParams(-1,-1));
        FrameLayout surface=glassSurface(32);
        if(surface instanceof com.example.liquidglass.LiquidGlassView){
            optionGlass=(com.example.liquidglass.LiquidGlassView)surface;optionGlass.setGlassTint(dark?0x80212630:0x66FFFFFF);
        }
        ScrollView container=new ScrollView(this);container.setFillViewport(false);container.setVerticalScrollBarEnabled(false);
        LinearLayout list=column();list.setPadding(dp(16),dp(12),dp(16),dp(16));container.addView(list,new ScrollView.LayoutParams(-1,-2));
        View handle=new View(this);handle.setBackground(outline(colorMix(muted,cardColor,.35f),3,0));LinearLayout.LayoutParams hl=new LinearLayout.LayoutParams(dp(36),dp(4));hl.gravity=Gravity.CENTER_HORIZONTAL;list.addView(handle,hl);gap(list,12);
        buildCombinedOptions(list);
        optionSheet=new GlassOptionSheet(this,surface,container,optionHeightLimit(),()->closeOptions(true,null));
        FrameLayout.LayoutParams lp=new FrameLayout.LayoutParams(-1,-2,Gravity.BOTTOM);lp.leftMargin=homeSafe.left+dp(8);lp.rightMargin=homeSafe.right+dp(8);lp.bottomMargin=homeSafe.bottom+dp(8);optionLayer.addView(optionSheet,lp);
        final GlassOptionSheet panel=optionSheet;
        optionLayer.addOnLayoutChangeListener((v,l,t,r,b,ol,ot,or,ob)->{if(optionSheet==panel)panel.setHeightLimit(optionHeightLimit());});
        // Do not sample or duplicate the composer underneath this modal plane.
        if(homeOverlay!=null){View composer=homeOverlay.findViewWithTag("composer-wrap");if(composer!=null)composer.setVisibility(View.INVISIBLE);homeOverlay.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);}
        backdropHost.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);
        if(android.animation.ValueAnimator.areAnimatorsEnabled()){scrim.setAlpha(0);scrim.animate().alpha(1).setDuration(180).start();panel.setAlpha(0);panel.post(()->{if(optionSheet==panel&&!optionClosing){panel.setAlpha(1);panel.open();}});}
    }
    private void closeOptions(boolean restore,Runnable next){
        if(optionWaiting){removeOptionsImmediately();if(next!=null)next.run();return;}
        if(optionLayer==null||optionClosing)return;optionClosing=true;
        final FrameLayout layer=optionLayer;final boolean reopen=restore&&optionRestoreIme;
        final EditText input=manualInput;
        if(android.animation.ValueAnimator.areAnimatorsEnabled())layer.getChildAt(0).animate().alpha(0).setDuration(150).start();
        optionSheet.close(()->{
            if(optionLayer!=layer)return;removeOptionsImmediately();
            if(next!=null){next.run();return;}
            if(reopen&&input!=null&&input==manualInput&&currentPage==HOME&&!manualBusy){
                input.requestFocus();input.post(()->{if(input==manualInput&&input.hasFocus()&&optionLayer==null&&!optionWaiting)WindowCompat.getInsetsController(getWindow(),input).show(WindowInsetsCompat.Type.ime());});
            }
        });
    }
    private void removeOptionsImmediately(){
        ++optionGeneration;optionWaiting=false;optionClosing=false;optionRestoreIme=false;
        if(optionSheet!=null)optionSheet.dispose();
        if(optionGlass!=null){optionGlass.setEnableDynamicBackground(false);optionGlass.setBackdropSource(null);}
        if(optionLayer!=null&&root!=null)root.removeView(optionLayer);
        optionLayer=null;optionSheet=null;optionGlass=null;
        if(homeOverlay!=null){View composer=homeOverlay.findViewWithTag("composer-wrap");if(composer!=null)composer.setVisibility(View.VISIBLE);homeOverlay.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_AUTO);}
        if(backdropHost!=null&&drawerLayer==null)backdropHost.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_AUTO);
    }
    private LinearLayout optionGroup(LinearLayout parent){
        LinearLayout group=column();group.setBackground(outline(dark?0xe6262d38:0xeefafafa,20,0));group.setClipToOutline(true);parent.addView(group,new LinearLayout.LayoutParams(-1,-2));return group;
    }
    private void optionLine(LinearLayout group){
        View line=new View(this);line.setBackgroundColor(colorMix(cardColor,muted,.24f));LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,1);lp.leftMargin=dp(16);lp.rightMargin=dp(16);group.addView(line,lp);
    }
    private void choiceRow(LinearLayout group,String title,String subtitle,boolean chosen,Runnable click){
        if(group.getChildCount()>0)optionLine(group);
        LinearLayout row=new LinearLayout(this);row.setGravity(Gravity.CENTER_VERTICAL);row.setMinimumHeight(dp(52));row.setPadding(dp(16),dp(6),dp(16),dp(6));
        row.setBackground(new RippleDrawable(ColorStateList.valueOf(0x24777777),null,outline(Color.WHITE,0,0)));
        LinearLayout labels=column();TextView name=text(title,16,chosen?green:ink,false);labels.addView(name);
        if(!subtitle.isEmpty()){TextView state=text(subtitle,12,muted,false);state.setMaxLines(2);state.setEllipsize(android.text.TextUtils.TruncateAt.END);labels.addView(state);}
        row.addView(labels,new LinearLayout.LayoutParams(0,-2,1));
        TextView check=text(chosen?"✓":"",21,green,true);check.setGravity(Gravity.END|Gravity.CENTER_VERTICAL);row.addView(check,new LinearLayout.LayoutParams(dp(30),-1));
        row.setSelected(chosen);row.setFocusable(true);row.setOnClickListener(v->click.run());group.addView(row,new LinearLayout.LayoutParams(-1,-2));
    }
    private View optionSegments(String[] labels,int selected,java.util.function.IntConsumer change){
        if(interfaceStyle()==NavigationChrome.GLASS&&android.animation.ValueAnimator.areAnimatorsEnabled()){
            NavigationChrome.StyledGlassTabBar tabs=new NavigationChrome.StyledGlassTabBar(this);
            tabs.setTabTitles(java.util.Arrays.asList(labels));
            tabs.setSegmentMode(true);
            tabs.setSelectedIndex(selected);
            boolean reduce=prefs.getBoolean("glass_reduce_transparency",false)||com.example.liquidglass.GlassAccessibility.INSTANCE.prefersReducedTransparency(this);
            tabs.applyAppearance(dark,reduce,green,ink);
            tabs.setOnTabSelected(index->{tabs.applyForeground();change.accept(index);return kotlin.Unit.INSTANCE;});
            tabs.addOnAttachStateChangeListener(new View.OnAttachStateChangeListener(){
                @Override public void onViewAttachedToWindow(View v){tabs.setBackdropSource(backdropHost);tabs.setEnableDynamicBackground(!reduce);tabs.applyForeground();}
                @Override public void onViewDetachedFromWindow(View v){tabs.setEnableDynamicBackground(false);tabs.setBackdropSource(null);}
            });
            return tabs;
        }
        // Static selection for Material and system-disabled animations.
        LinearLayout row=new LinearLayout(this);row.setPadding(dp(4),dp(4),dp(4),dp(4));row.setBackground(outline(soft,24,0));
        Button[] buttons=new Button[labels.length];
        java.util.function.IntConsumer style=chosen->{for(int i=0;i<buttons.length;i++){buttons[i].setBackground(outline(i==chosen?cardColor:Color.TRANSPARENT,20,0));buttons[i].setTextColor(i==chosen?green:ink);buttons[i].setSelected(i==chosen);}};
        for(int i=0;i<labels.length;i++){final int index=i;Button b=composerTextButton();b.setText(labels[i]);buttons[i]=b;row.addView(b,new LinearLayout.LayoutParams(0,dp(44),1));b.setOnClickListener(v->{style.accept(index);change.accept(index);});}
        style.accept(selected);return row;
    }
    private void buildCombinedOptions(LinearLayout list){
        OptionSwitchContent content=new OptionSwitchContent(this);
        java.util.function.IntConsumer refresh=index->{
            LinearLayout next=column();if(index==0)buildLanguageOptions(next);else buildModelOptions(next);
            content.replace(next,index);
        };
        list.addView(optionSegments(new String[]{"语言","模型"},0,refresh),new LinearLayout.LayoutParams(-1,-2));gap(list,12);
        list.addView(content,new LinearLayout.LayoutParams(-1,-2));refresh.accept(0);
    }
    private void buildLanguageOptions(LinearLayout list){
        list.addView(text("翻译语言",20,ink,true));gap(list,12);
        OptionSwitchContent rows=new OptionSwitchContent(this);
        java.util.function.IntConsumer refresh=side->{
            LinearLayout group=column();group.setBackground(outline(dark?0xe6262d38:0xeefafafa,20,0));group.setClipToOutline(true);
            boolean choosingSource=side==0;String[] labels=choosingSource?ManualLanguagePair.SOURCES:TARGET_LABELS;
            for(int i=0;i<labels.length;i++){final int chosen=i;choiceRow(group,labels[i],"",i==(choosingSource?manualSource():manualTarget()),()->{
                prefs.edit().putInt(choosingSource?"manual_source":"home_target_v1491",chosen).apply();
                if(choosingSource&&manualEngine()==2&&!ManualLanguagePair.chinese(chosen))apiAvailable=configuredManualApi();
                updateManualUi();closeOptions(true,null);
            });}
            rows.replace(group,side);
        };
        list.addView(optionSegments(new String[]{"原文 · "+ManualLanguagePair.SOURCES[manualSource()],"译文 · "+TARGET_LABELS[manualTarget()]},0,refresh),new LinearLayout.LayoutParams(-1,-2));
        gap(list,8);list.addView(rows,new LinearLayout.LayoutParams(-1,-2));refresh.accept(0);
    }
    private boolean configuredManualApi(){
        try{return !ApiKeys.read(prefs.getString("ai_key","")).trim().isEmpty()&&!prefs.getString("ai_model","").trim().isEmpty()&&AiTranslator.completionUrl(prefs.getString("ai_endpoint",""))!=null;}catch(Exception e){return false;}
    }
    private void buildModelOptions(LinearLayout list){
        list.addView(text("翻译模型",20,ink,true));gap(list,12);
        LinearLayout group=optionGroup(list);LocalModels.Entry local=LocalModels.selected(this);boolean configured=configuredManualApi();
        localAvailable=local!=null;
        apiAvailable=configured;
        String[] statuses={ManualLanguagePair.chinese(manualSource())?"繁简转换无需模型":manualReady(0)?"可离线使用":modelQueryInFlight?"检查中":"未下载 · 前往管理语言包",local==null?"未下载 · 前往管理模型":local.label,configured?"在线 · "+prefs.getString("ai_model",""):"未配置 · 前往第三方 API"};
        for(int i=0;i<manualEngines.length;i++){final int chosen=i;choiceRow(group,manualEngines[i],statuses[i],i==manualEngine()&&!ManualLanguagePair.chinese(manualSource())&&manualReady(i),()->{
            if(chosen==0&&!manualReady(0)){closeOptions(false,()->showSettingsDetail(SET_MODELS));return;}
            if(chosen==1&&!LocalModelTranslator.ready(this)){closeOptions(false,()->showSettingsDetail(SET_MODELS));return;}
            if(chosen==2&&!configuredManualApi()){closeOptions(false,this::apiPage);return;}
            if(chosen==2&&manualEngine()!=2){closeOptions(false,()->new AlertDialog.Builder(this).setTitle("使用第三方 API？").setMessage("发送翻译时，输入的原文会发送给已配置的第三方服务。请不要输入敏感信息。").setNegativeButton("取消",null).setPositiveButton("同意",(x,y)->{prefs.edit().putInt("manual_engine",2).apply();updateManualUi();}).show());return;}
            prefs.edit().putInt("manual_engine",chosen).apply();updateManualUi();closeOptions(true,null);
        });}
        if(ManualLanguagePair.chinese(manualSource())){gap(list,8);TextView hint=text("繁简转换仍在设备本地完成。",12,muted,false);list.addView(hint);}
    }
    private void renderConversation(){renderConversation(true,false);}
    private void renderConversation(boolean followLatest, boolean animateLatest) {
        if(currentPage!=HOME||chatStream==null)return;
        chatStream.removeAllViews();
        for(int i=0;i<conversation.size();i++){
            String[] pair=conversation.get(i);
            addConversationRow(pair[0],pair[1],animateLatest&&i==conversation.size()-1?2:0);
            addTranslationActions(pair);
        }
        if(manualBusy&&pendingRetry==null&&!pendingOriginal.isEmpty())addPendingRow(false);
        View welcome=page.findViewWithTag("welcome");
        if(welcome!=null)welcome.setVisibility(conversation.isEmpty()&&!manualBusy?View.VISIBLE:View.GONE);
        if(followLatest&&(!conversation.isEmpty()||manualBusy))scrollToChatEnd();
    }
    private void addPendingRow(boolean animate){
        if(currentPage!=HOME||chatStream==null)return;
        View welcome=page.findViewWithTag("welcome");if(welcome!=null)welcome.setVisibility(View.GONE);
        addConversationRow(pendingOriginal,"",animate?1:0);
        TranslationActivityIndicator indicator=new TranslationActivityIndicator(this,green);
        LinearLayout.LayoutParams params=new LinearLayout.LayoutParams(dp(56),dp(48));
        params.leftMargin=dp(4);
        chatStream.addView(indicator,params);
        if(animate)animateMessage(indicator,dp(8));
        scrollToChatEnd();
    }
    private void addConversationRow(String original,String translated,int animation){
        TextView source=text(original,16,ink,false);source.setTextIsSelectable(true);source.setPadding(dp(16),dp(12),dp(16),dp(12));source.setBackground(outline(soft,20,0));
        LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-2,-2);lp.gravity=Gravity.END;lp.leftMargin=dp(32);lp.topMargin=dp(16);chatStream.addView(source,lp);
        if(animation==1)animateMessage(source,dp(12));
        if(currentPage==HOME&&translated.isEmpty())return;
        TextView result=text(translated,currentPage==LOCAL_CHAT?17:23,ink,false);
        result.setTextIsSelectable(true);
        result.setPadding(dp(4),dp(16),dp(4),dp(currentPage==HOME?4:12));
        chatStream.addView(result,new LinearLayout.LayoutParams(-1,-2));
        if(animation==1||animation==2)animateMessage(result,dp(8));
    }
    private void addTranslationActions(String[] pair) {
        LinearLayout actions=new LinearLayout(this);
        actions.setGravity(Gravity.CENTER_VERTICAL);
        chatStream.addView(actions,new LinearLayout.LayoutParams(-1,-2));

        int source=ManualLanguagePair.historySource(pair,manualSource());
        if(!ManualLanguagePair.chinese(source)){
            ImageButton listen=translationAction(actions,R.drawable.ic_muyi_speak,"朗读或停止朗读原文");
            listen.setOnClickListener(v->{
                java.util.Locale locale=switch(source){
                    case 0 -> java.util.Locale.JAPANESE;
                    case 2 -> java.util.Locale.GERMAN;
                    default -> java.util.Locale.ENGLISH;
                };
                speech().speak(pair[0],locale,prefs,msg->{
                    Diagnostics.record(this,"TTS_FAILED");
                    Toast.makeText(this,msg,Toast.LENGTH_SHORT).show();
                });
            });
        }
        ImageButton retry=translationAction(actions,R.drawable.ic_muyi_retry,"重试翻译");
        retry.setEnabled(!manualBusy);
        retry.setOnClickListener(v->{
            if(!historyAvailable())return;
            int retrySource=ManualLanguagePair.historySource(pair,manualSource());
            int retryTarget=ManualLanguagePair.historyTarget(pair,manualTarget());
            Runnable translate=()->startManualTranslation(pair[0],retrySource,retryTarget,pair);
            if(ManualLanguagePair.historyHasLanguagePair(pair)){
                translate.run();
            }else{
                new AlertDialog.Builder(this).setTitle("重试旧译文？")
                        .setMessage("这条记录的语种信息不完整。将按"
                                +ManualLanguagePair.SOURCES[retrySource]+" → "+TARGET_LABELS[retryTarget]
                                +"重新翻译，成功后替换旧译文。")
                        .setNegativeButton("取消",null).setPositiveButton("确认重试",(dialog,which)->translate.run()).show();
            }
        });
        ImageButton copy=translationAction(actions,R.drawable.ic_muyi_copy,"复制译文");
        copy.setOnClickListener(v->{
            android.content.ClipData clip=android.content.ClipData.newPlainText("译文",pair[1]);
            android.os.PersistableBundle extras=new android.os.PersistableBundle();
            extras.putBoolean("android.content.extra.IS_SENSITIVE",true);
            clip.getDescription().setExtras(extras);
            getSystemService(android.content.ClipboardManager.class).setPrimaryClip(clip);
            if(Build.VERSION.SDK_INT<33)Toast.makeText(this,"已复制译文",Toast.LENGTH_SHORT).show();
        });
        if(pendingRetry==pair){
            TranslationActivityIndicator indicator=new TranslationActivityIndicator(this,green);
            actions.addView(indicator,new LinearLayout.LayoutParams(dp(56),dp(48)));
        }
    }
    private ImageButton translationAction(LinearLayout actions,int icon,String label) {
        ImageButton action=iconButton(icon,label,muted);
        action.setPadding(dp(14),dp(14),dp(14),dp(14));
        actions.addView(action,new LinearLayout.LayoutParams(dp(48),dp(48)));
        return action;
    }
    private void animateMessage(View view,int offset){
        if(!android.animation.ValueAnimator.areAnimatorsEnabled())return;
        view.animate().cancel();view.setAlpha(0f);view.setTranslationY(offset);view.animate().alpha(1f).translationY(0).setDuration(220).setInterpolator(new android.view.animation.DecelerateInterpolator()).start();
    }
    private void scrollToChatEnd(){final ScrollView target=scroll;if(target!=null)target.post(()->{if((currentPage==HOME||currentPage==LOCAL_CHAT)&&scroll==target){int y=Math.max(0,target.getChildAt(0).getHeight()-target.getHeight());if(android.animation.ValueAnimator.areAnimatorsEnabled())target.smoothScrollTo(0,y);else target.scrollTo(0,y);}});}
    private void updateManualUi(){
        if(manualInput!=null)manualInput.setEnabled(!manualBusy);
        if(manualButton!=null){
            boolean enabled=!manualBusy&&!manualDraft.trim().isEmpty()&&manualReady(manualEngine());manualButton.setEnabled(enabled);
            manualButton.setBackground(outline(enabled?green:soft,24,0));manualButton.setColorFilter(enabled?primaryInk:muted);
            manualButton.setAlpha(enabled?1f:.72f);manualButton.setContentDescription(manualBusy?"正在翻译":"发送翻译");
        }
        if(composerLanguage!=null){composerLanguage.setText(ManualLanguagePair.SOURCES[manualSource()]);composerLanguage.setContentDescription("原文 "+ManualLanguagePair.SOURCES[manualSource()]+"，译文 "+TARGET_LABELS[manualTarget()]+"，模型 "+manualEngines[manualEngine()]+"，打开语言和模型选项");composerLanguage.setEnabled(!manualBusy);}
        if(composerStatus!=null){String message=manualStatus.isEmpty()?manualUnavailable():manualStatus;composerStatus.setText(message);composerStatus.setVisibility(message.isEmpty()||manualBusy?View.GONE:View.VISIBLE);}
        if(composerGlow!=null)composerGlow.state(manualInput!=null&&manualInput.hasFocus(),manualBusy);
    }
    private void completeManual(String result,String message){
        if(isDestroyed())return;
        String[] retry=pendingRetry;
        pendingRetry=null;
        manualBusy=false;
        boolean success=result!=null&&!result.trim().isEmpty();
        if(!success)Diagnostics.record(this,"TRANSLATION_FAILED");
        if(retry!=null){
            if(success&&history.replaceResult(retry,result,pendingSource,pendingTarget)){
                syncConversation();
                saveHistory();
            }else if(currentPage==HOME){
                Toast.makeText(this,message.isEmpty()?"重试失败":message,Toast.LENGTH_SHORT).show();
            }
        }else if(success){
            history.append(pendingOriginal,result,pendingSource,pendingTarget);syncConversation();saveHistory();
            manualDraft="";manualStatus="";if(manualInput!=null)manualInput.setText("");
        }else{
            manualDraft=pendingOriginal;if(manualInput!=null)manualInput.setText(manualDraft);manualStatus=message;
        }
        pendingOriginal="";
        updateManualUi();
        renderConversation(retry==null,retry==null&&success);
    }
    private void translateManual(){
        String command = manualDraft == null ? "" : manualDraft.trim();
        if (LocalChatCommand.isHelp(command)) {
            manualDraft = "";
            if (manualInput != null) manualInput.setText("");
            if (manualInput != null) manualInput.clearFocus();
            WindowCompat.getInsetsController(getWindow(), root).hide(WindowInsetsCompat.Type.ime());
            openLocalChat();
            return;
        }
        startManualTranslation(command,manualSource(),manualTarget(),null);
    }
    private void startManualTranslation(String original,int sourceIndex,int targetIndex,String[] retry){
        if(currentPage!=HOME||manualBusy||optionWaiting||optionLayer!=null||original.isEmpty())return;
        if(retry!=null&&!conversation.contains(retry))return;
        SourceLanguage source=SourceLanguage.values()[Math.min(sourceIndex,SourceLanguage.TRADITIONAL_CHINESE.ordinal())];
        TargetLanguage target=TargetLanguage.at(targetIndex);
        int engine=manualEngine();
        if(!source.isChineseScript()&&engine==0&&!offlineReady(sourceIndex)){
            manualStatus=offlineUnavailable();updateManualUi();return;
        }
        if(!source.isChineseScript()&&engine==1&&(testingLocal||importing||BenchRunner.active()||(CaptureService.running&&selectedEngine()==1))){
            manualStatus="本地模型正忙，请先停止屏幕翻译或等待模型任务完成";updateManualUi();return;
        }
        String key=!source.isChineseScript()&&engine==2?ApiKeys.read(prefs.getString("ai_key","")):"";
        if(!source.isChineseScript()&&engine==2&&key.trim().isEmpty()){manualStatus="请先在设置 → 第三方 API 中配置密钥";updateManualUi();return;}
        if(!source.isChineseScript()&&engine==1&&!LocalModelTranslator.ready(this)){manualStatus="请先导入本地模型";updateManualUi();return;}
        ((android.view.inputmethod.InputMethodManager)getSystemService(INPUT_METHOD_SERVICE)).hideSoftInputFromWindow(root.getWindowToken(),0);
        if(manualInput!=null)manualInput.clearFocus();
        manualBusy=true;
        pendingOriginal=original;
        pendingSource=sourceIndex;
        pendingTarget=targetIndex;
        pendingRetry=retry;
        if(retry==null){
            manualDraft="";if(manualInput!=null)manualInput.setText("");
        }
        manualStatus="";
        updateManualUi();
        if(retry==null)addPendingRow(true);
        else renderConversation(false,false);
        if(source.isChineseScript()){
            new Thread(()->{try{String value=target.convert(original);ui.post(()->completeManual(value,""));}catch(Exception e){ui.post(()->completeManual(null,"中文转换失败"));}},"script-conversion").start();return;
        }
        if(engine==1||engine==2){
            AiTranslator.Callback cb=new AiTranslator.Callback(){
                public void success(String value){closeManualEngines();completeManual(value,"");}
                public void failure(Exception e){
                    closeManualEngines();
                    String message=engine==1||e instanceof AiTranslator.InvalidReply
                            ? e.getMessage() : "API 翻译失败，请检查配置和网络";
                    completeManual(null,message);
                }
            };
            try{
                if(engine==1){manualLocal=new LocalModelTranslator(this,ui);manualLocal.translate(original,source.nameChinese,target,cb);}
                else{manualAi=new AiTranslator(ui);manualAi.translate(original,source.nameChinese,prefs.getString("ai_endpoint",""),key,prefs.getString("ai_model","gpt-4o-mini"),false,false,target,cb);}
            }catch(Exception e){closeManualEngines();completeManual(null,"无法初始化翻译引擎");}return;
        }
        final Translator client;
        try{client=Translation.getClient(new TranslatorOptions.Builder().setSourceLanguage(source.mlCode).setTargetLanguage(TranslateLanguage.CHINESE).build());manualTranslator=client;}
        catch(Exception e){completeManual(null,"无法初始化翻译");return;}
        // Homepage never starts an implicit model download: only explicit management can do so.
        client.translate(original).addOnSuccessListener(value->{if(manualTranslator!=client||isDestroyed())return;try{finishManual(client,target.convert(value),"");}catch(Exception e){finishManual(client,null,"中文转换失败");}})
          .addOnFailureListener(e->{finishManual(client,null,"翻译失败，请检查已安装模型");refreshOfflineModels();});
    }
    private void closeManualEngines(){if(manualLocal!=null){manualLocal.close();manualLocal=null;}if(manualAi!=null){manualAi.close();manualAi=null;}}
    private void finishManual(Translator client,String result,String message){
        if(manualTranslator!=client)return;manualTranslator=null;client.close();completeManual(result,message);
    }
    private void showTranslate() {
        LinearLayout content=shell("翻译",TRANSLATE);
        addCaptureLanguageCard(content);gap(content,12);
        CaptureMode mode = CaptureMode.selected(prefs);
        start=button(mode.startLabel,true);content.addView(start,new LinearLayout.LayoutParams(-1,-2));
        start.setOnClickListener(v->{
            if(CaptureService.running||starting){
                stopCapture();
            }else if(!locked())begin();
            refreshState();
        });
        status=text("",13,muted,false);status.setGravity(Gravity.CENTER);gap(content,8);content.addView(status);gap(content,12);

        LinearLayout models=card();content.addView(models);models.setPadding(dp(12),dp(12),dp(12),0);models.addView(text("翻译引擎",16,ink,true));gap(models,8);
        boolean chinese=SourceLanguage.selected(prefs).isChineseScript();
        if(chinese){models.addView(text("本机繁简转换 · 中文专用 OCR，无需下载翻译模型或上传文字。",14,muted,false));gap(models,12);}
        else {
        RadioGroup engines=new RadioGroup(this);engineGroup=engines;
        String[] names={"Google 离线翻译","本地模型 · 离线","第三方 API · 在线"};
        for(int i=0;i<names.length;i++){
            RadioButton r=new PressFeedback.AnimatedRadioButton(this);r.setId(200+i);r.setText(names[i]);
            styleEngineRow(r);engines.addView(r,new RadioGroup.LayoutParams(-1,-2));if(i<names.length-1)divider(engines);
        }
        engines.check(200+selectedEngine());models.addView(engines);
        engineSummary=text(selectedEngine()==0?"":engineName(),13,muted,false);
        engineSummary.setPadding(dp(8),0,dp(8),dp(8));engineSummary.setVisibility(selectedEngine()==0?View.GONE:View.VISIBLE);models.addView(engineSummary);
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
        divider(models);menuRow(models,"管理本地模型",()->openSettingsSection(false));
        if(selectedEngine()==2){divider(models);menuRow(models,"配置第三方 API",()->apiPage());}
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
        LinearLayout screen=card();content.addView(screen);
        screen.addView(text("翻译模式",16,ink,true));gap(screen,8);
        RadioGroup modes = new RadioGroup(this);
        modeGroup = modes;
        modes.setSaveFromParentEnabled(false);
        CaptureMode[] available = CaptureMode.values();
        for (int i = 0; i < available.length; i++) {
            RadioButton item = new PressFeedback.AnimatedRadioButton(this);
            item.setId(330 + i);
            item.setText(available[i].label);
            styleEngineRow(item);
            modes.addView(item);
        }
        modes.check(330 + mode.ordinal());
        screen.addView(modes);
        modes.setOnCheckedChangeListener((group, id) -> {
            int index = id - 330;
            if (modeGroup != group || index < 0 || index >= available.length || available[index] == mode) return;
            if (!canSwitchCaptureMode()) return;
            stopCapture();
            CaptureMode.save(prefs, available[index]);
            if (!stoppingCapture) setStatus("已选择" + available[index].label);
            showTranslate();
        });
        if (mode.screen) {
            gap(screen, 8);
            divider(screen);
            detail(screen, "屏幕识别", "屏幕文字 → 悬浮字幕", "识别屏幕中的文字，并显示悬浮字幕。");
            screenResult = text("等待屏幕译文", 16, ink, false);
            screen.addView(screenResult);
        }
        if (mode.voice) {
            gap(screen, 12);
            divider(screen);
            if (chinese) {
                screen.addView(text("当前原文语言仅支持文字转换，请改选语音支持的语言。", 14, muted, false));
            } else {
                screen.addView(text("音频来源", 14, ink, true));
                audioSourceGroup = choices(screen, new String[]{"内部音频", "麦克风"},
                        prefs.getBoolean(CaptureMode.AUDIO_SOURCE, false) ? 1 : 0, 560,
                        i -> { if (!locked()) prefs.edit().putBoolean(CaptureMode.AUDIO_SOURCE, i == 1).apply(); });
                audioSourceGroup.setSaveFromParentEnabled(false);
                detail(screen, "语音识别", mode.screen ? "离线识别所选音频" : "离线识别 · 在本页显示译文",
                        "内部音频需要 Android 系统共享授权。麦克风模式只需要录音权限。");
                LinearLayout modelsRow = new LinearLayout(this);
                modelsRow.setGravity(Gravity.CENTER_VERTICAL);
                modelsRow.addView(text(speechModelDescription(), 13, muted, false), new LinearLayout.LayoutParams(0, -2, 1));
                Button manageSpeech = button("管理语音模型", false);
                manageSpeech.setOnClickListener(v -> openSettingsSection(true));
                modelsRow.addView(manageSpeech);
                screen.addView(modelsRow);
                voiceResult = text("等待语音译文", 16, ink, false);
                screen.addView(voiceResult);
            }
        }
        refreshState();
    }
    private void styleEngineRow(RadioButton row){
        row.setButtonDrawable(null);row.setMinHeight(dp(52));row.setMinimumHeight(dp(52));
        row.setGravity(Gravity.CENTER_VERTICAL|Gravity.START);row.setTextSize(16);
        row.setPadding(dp(8),dp(12),dp(8),dp(12));
        row.setTextColor(new ColorStateList(new int[][]{new int[]{-android.R.attr.state_enabled},new int[]{android.R.attr.state_checked},new int[]{}},new int[]{muted,green,ink}));
        Drawable check=new Drawable(){
            final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG);
            @Override public void draw(Canvas c){Rect b=getBounds();paint.setColor(green);paint.setStrokeWidth(dp(2));paint.setStrokeCap(Paint.Cap.ROUND);paint.setStrokeJoin(Paint.Join.ROUND);paint.setStyle(Paint.Style.STROKE);
                Path p=new Path();p.moveTo(b.left+dp(4),b.top+dp(12));p.lineTo(b.left+dp(9),b.top+dp(17));p.lineTo(b.left+dp(20),b.top+dp(6));c.drawPath(p,paint);}
            @Override public void setAlpha(int a){paint.setAlpha(a);}
            @Override public void setColorFilter(ColorFilter f){paint.setColorFilter(f);}
            @Override public int getOpacity(){return PixelFormat.TRANSLUCENT;}
        };
        android.graphics.drawable.StateListDrawable mark=new android.graphics.drawable.StateListDrawable();
        mark.addState(new int[]{android.R.attr.state_checked},check);mark.addState(new int[]{},new android.graphics.drawable.ColorDrawable(Color.TRANSPARENT));
        mark.setBounds(0,0,dp(24),dp(24));row.setCompoundDrawablesRelative(null,null,mark,null);row.setCompoundDrawablePadding(dp(8));
        row.setBackground(new RippleDrawable(ColorStateList.valueOf(0x14777777),outline(Color.TRANSPARENT,14,0),null));
    }
    private void selectEngine(int index){
        prefs.edit().putBoolean("ai_enabled",index==2).putBoolean("local_llm",index==1).putBoolean("ai_thinking",false).putBoolean("ai_web_search",false).apply();
        idleStatus="";showTranslate();
    }
    private boolean locked(){return CaptureService.running||starting||stoppingCapture||askingCapture||otherTaskLocked();}
    private boolean otherTaskLocked(){return importing||testingLocal||manualLocal!=null||modelDownload>=0||removingSpeechModel||BenchRunner.active();}
    private boolean canSwitchCaptureMode(){return !askingCapture && !stoppingCapture && !otherTaskLocked();}

    private void stopCapture() {
        if (!CaptureService.running && !starting) return;
        captureStartGeneration++;
        starting = false;
        stoppingCapture = CaptureService.running;
        stopService(new Intent(this, CaptureService.class));
        setStatus(stoppingCapture ? "正在停止翻译…" : "已停止翻译");
    }
    private String speechModelDescription(){
        SourceLanguage lang=SourceLanguage.selected(prefs);
        if(!lang.supportsVoice())return "繁简转换仅处理文字。语音翻译请选择日语、英语或德语。";
        SpeechModels.Pack pack = SpeechModels.current(prefs, lang);
        return (SpeechModels.ready(this, prefs, lang) ? "已安装 · " : "需安装 · ") + pack.label();
    }
    private void openSettingsSection(boolean speech){showSettingsDetail(speech?SET_AUDIO:SET_MODELS);}
    private void showDiagnostics(){
        LinearLayout content=shell("诊断日志",DIAGNOSTICS);LinearLayout c=card();content.addView(c);
        c.addView(text("仅记录固定事件代码和时间，不记录密钥、原文、截图或音频。上限 128 KiB。",14,muted,false));gap(c,12);
        String log=Diagnostics.read(this);TextView lines=text(log.isEmpty()?"暂无日志":log,13,ink,false);lines.setTextIsSelectable(true);
        lines.setTypeface(Typeface.MONOSPACE);
        lines.setPadding(dp(12), dp(12), dp(12), dp(12));
        lines.setBackground(outline(soft, 14, 0));
        c.addView(lines);gap(c,12);
        Button copy=button("复制",false);c.addView(copy);copy.setOnClickListener(v->{((android.content.ClipboardManager)getSystemService(CLIPBOARD_SERVICE)).setPrimaryClip(android.content.ClipData.newPlainText("MuYi diagnostics",Diagnostics.read(this)));});
        Button export=button("导出",false);c.addView(export);export.setOnClickListener(v->startActivityForResult(new Intent(Intent.ACTION_CREATE_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("text/plain").putExtra(Intent.EXTRA_TITLE,"MuYi-diagnostics.txt"),EXPORT_LOG));
        Button clear=button("清除",false);c.addView(clear);clear.setOnClickListener(v->new com.google.android.material.dialog.MaterialAlertDialogBuilder(this).setTitle("清除诊断日志？").setNegativeButton("取消",null).setPositiveButton("清除",(dialog,w)->{Diagnostics.clear(this);showDiagnostics();}).show());
    }
    @android.annotation.SuppressLint("SetTextI18n")
    private void showModelReport(){
        LinearLayout content=shell("模型诊断报告",DIAGNOSTICS);LinearLayout c=card();content.addView(c);
        LocalModels.Entry entry=LocalModels.selected(this);
        if(entry==null){
            c.addView(text("当前没有导入模型",18,ink,true));
            c.addView(text("可从设置 → 本地模型导入 .task 文件后再运行诊断。",14,muted,false));
            return;
        }
        c.addView(text(entry.label,18,ink,true));
        LocalModelProfile profile=LocalModelProfile.fromLabel(entry.label);
        String backend = LocalModelFormat.isLiteRt(entry.file) ? LiteRtLmChatModel.backendDescription()
                : "MediaPipe Tasks GenAI 0.10.27（实际 CPU/GPU 后端由 MediaPipe 选择）";
        c.addView(text("状态："+LocalModels.state(this,entry)+"\n文件大小："+(entry.file.length()/1048576)+" MB\n模型指纹："+LocalModels.fingerprint(entry)
                +"\n推理 SDK："+backend+"\n模型架构元数据：运行时未公开时标记不可用"
                +"\n非思考控制："+(profile.noThinkSupported?"已按模型原生能力启用":"当前后端未暴露可靠切换接口，未伪造关闭状态"),14,muted,false));
        gap(c,12);
        TextView live=text("运行状态读取中…",14,ink,false);c.addView(live);
        Runnable refreshReport=new Runnable(){public void run(){
            if(currentPage!=DIAGNOSTICS||isDestroyed())return;
            LocalModelRuntime.Report r=LocalModelRuntime.forFile(entry.file);
            String first=r.firstTokenMs<0?"不可用":r.firstTokenMs+" ms";
            String total=r.totalMs<0?"进行中":r.totalMs+" ms";
            String memory=(Runtime.getRuntime().totalMemory()-Runtime.getRuntime().freeMemory())/1048576+" MB";
            live.setText("推理状态："+r.state+"\n首 Token 延迟："+first+"\n生成 Token：不可用（后端未提供可靠 Token 数）"
                    +"\n生成速度：不可用（后端未提供可靠 Token 数）\n总耗时："+total
                    +"\n思考模式："+(profile.noThinkSupported?"默认关闭（按模型原生控制）":"未确认支持")
                    +"\n结束原因："+(r.endReason.isEmpty()?"进行中":r.endReason)+"\n进程内存："+memory+" MB\n设备热状态：不可用");
            ui.postDelayed(this,500);
        }};ui.post(refreshReport);
        Button run=button("重新运行独立诊断",true);c.addView(run);
        TextView result=text("诊断不会计入 MuYi Bench。",14,muted,false);c.addView(result);
        run.setOnClickListener(v->{
            if(LocalInference.busy()){result.setText("本地引擎正忙，请等待当前任务完成。");return;}
            run.setEnabled(false);result.setText("正在检查文件、加载模型并等待首次输出…");LocalModels.setState(this,entry,"检测中");
            LocalInference.WORKER.execute(()->{LocalModelDiagnostic.Result report=LocalModelDiagnostic.run(getApplicationContext(),entry);ui.post(()->{
                run.setEnabled(true);LocalModels.setState(this,entry,report.status);
                result.setText("状态："+report.status+"\n失败阶段："+(report.failureStage.isEmpty()?"无":report.failureStage)
                        +"\n错误类型："+(report.errorType.isEmpty()?"无":report.errorType)+"\n后端："+report.backend
                        +"\n上下文："+report.contextTokens+" Tokens · 首次输出："+report.firstOutputMs+" ms · 总耗时："+report.inferenceMs+" ms"
                        +"\n资源释放："+(report.released?"已完成":"等待原生任务安全结束")+"\n输出："+(report.output.isEmpty()?"（无输出）":report.output));
            });});
        });
        gap(c,12);Button logs=button("查看完整诊断日志",false);c.addView(logs);logs.setOnClickListener(v->showDiagnostics());
    }
    private void showTtsSettings(){
        LinearLayout content=shell("文字朗读",SET_TTS);LinearLayout c=card();content.addView(c);
        c.addView(text("仅使用已安装且不依赖网络的系统语音。点击译文下方的朗读图标可播放非中文原文，再次点击可停止。",14,muted,false));gap(c,12);
        int currentRate = prefs.getInt("tts_rate",100);
        TextView rateLabel = text(ttsRateLabel(currentRate),16,ink,true);
        c.addView(rateLabel);
        GlassSlider rate = slider("语速");
        rate.setMax(150);
        rate.setProgress(currentRate-50);
        c.addView(rate,new LinearLayout.LayoutParams(-1,dp(48)));
        rate.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){
            public void onProgressChanged(SeekBar b,int value,boolean user){
                int chosen = value + 50;
                rateLabel.setText(ttsRateLabel(chosen));
                if(user)prefs.edit().putInt("tts_rate",chosen).apply();
            }
            public void onStartTrackingTouch(SeekBar b){}
            public void onStopTrackingTouch(SeekBar b){}
        });
        gap(c,12);
        Button engine=button("语音引擎",false);c.addView(engine);engine.setOnClickListener(v->speech().prepare("",ok->{if(!ok||currentPage!=SET_TTS)return;List<android.speech.tts.TextToSpeech.EngineInfo> list=speech().engines();String[] labels=new String[list.size()+1];labels[0]="系统默认";for(int i=0;i<list.size();i++)labels[i+1]=list.get(i).label;new com.google.android.material.dialog.MaterialAlertDialogBuilder(this).setTitle("选择语音引擎").setItems(labels,(dialog,i)->prefs.edit().putString("tts_engine",i==0?"":list.get(i-1).name).remove("tts_voice").apply()).show();}));
        gap(c,12);
        Button voice=button("离线音色",false);c.addView(voice);voice.setOnClickListener(v->speech().prepare(prefs.getString("tts_engine",""),ok->{if(!ok||currentPage!=SET_TTS)return;List<android.speech.tts.Voice> list=speech().voices();String[] labels=new String[list.size()+1];labels[0]="按语言自动选择";for(int i=0;i<list.size();i++)labels[i+1]=list.get(i).getLocale().getDisplayName()+" · "+list.get(i).getName();new com.google.android.material.dialog.MaterialAlertDialogBuilder(this).setTitle("选择离线音色").setItems(labels,(dialog,i)->prefs.edit().putString("tts_voice",i==0?"":list.get(i-1).getName()).apply()).show();}));
        gap(c,12);
        Button stop=button("停止朗读",false);c.addView(stop);stop.setOnClickListener(v->{if(tts!=null)tts.stop();});
    }
    private String ttsRateLabel(int percent) {
        return String.format(java.util.Locale.ROOT, "语速 · %s×",
                percent % 10 == 0 ? String.format(java.util.Locale.ROOT,"%.1f",percent/100.0)
                        : String.format(java.util.Locale.ROOT,"%.2f",percent/100.0));
    }
    private GlassSlider slider(String label) {
        int blue = getColor(R.color.mu_primary);
        return new GlassSlider(this,label,blue,colorMix(cardColor,muted,.40f),cardColor,
                prefs.getBoolean("glass_reduce_transparency",false));
    }
    private void showSettings(){
        LinearLayout content=shell("设置",SETTINGS);
        content.addView(text("翻译",13,muted,true));gap(content,8);LinearLayout group=card();content.addView(group);group.setPadding(dp(12),0,dp(12),0);
        menuRow(group,"翻译语言",languageSubtitle(),()->showSettingsDetail(SET_LANGUAGE));divider(group);
        menuRow(group,"字幕与识别","位置、字号与扫描频率",()->showSettingsDetail(SET_SUBTITLE));divider(group);
        menuRow(group,"本地模型","文本翻译 · 导入、下载与测试",()->showSettingsDetail(SET_MODELS));divider(group);
        menuRow(group,"语音识别",speechModelDescription(),()->showSettingsDetail(SET_AUDIO));divider(group);
        menuRow(group,"文字朗读","离线语音、语速与引擎",this::showTtsSettings);
        gap(content,16);content.addView(text("应用",13,muted,true));gap(content,8);LinearLayout app=card();content.addView(app);app.setPadding(dp(12),0,dp(12),0);
        menuRow(app,"个性化","界面风格、壁纸与主题取色",()->showSettingsDetail(SET_APPEARANCE));divider(app);
        menuRow(app,"隐私与权限","屏幕共享与悬浮窗",()->showSettingsDetail(SET_PRIVACY));divider(app);
        menuRow(app,"第三方 API","服务商与密钥管理",()->apiPage());divider(app);
        menuRow(app,"关于","MuYi "+ReleaseCheck.CURRENT,()->aboutPage());
    }
    private void showSettingsDetail(int section){
        String[] titles={"翻译语言","个性化","字幕与识别","文本翻译模型","离线语音模型","隐私与权限"};
        LinearLayout content=shell(titles[section-SET_LANGUAGE],section);
        if(section==SET_LANGUAGE){addCaptureLanguageCard(content);return;}
        if(section==SET_APPEARANCE){addBackgroundSettings(content);return;}
        if(section==SET_SUBTITLE){
        LinearLayout display=card();content.addView(display);
        display.addView(text("字幕与识别",20,ink,true));gap(display,8);
        display.addView(text("横屏和竖屏分别保存字幕位置与宽度。",14,muted,false));
        boolean landscape=getResources().getConfiguration().orientation==android.content.res.Configuration.ORIENTATION_LANDSCAPE;
        PositionPreview preview=new PositionPreview(landscape);
        GlassSlider width=slider("字幕宽度");width.setMax(60);
        choices(display,new String[]{"竖屏","横屏"},landscape?1:0,550,i->{
            preview.landscape=i==1;width.setProgress(prefs.getInt(preview.key("width"),preview.defaultWidth()));preview.invalidate();
        });
        display.addView(preview,new LinearLayout.LayoutParams(-1,dp(245)));
        display.addView(text("拖动蓝色字幕卡片 · 字幕宽度",13,muted,false));
        width.setProgress(prefs.getInt(preview.key("width"),preview.defaultWidth()));display.addView(width,new LinearLayout.LayoutParams(-1,dp(48)));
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
        if(section==SET_MODELS){addOfflineModelCard(content);gap(content,12);addAiSettings(content);return;}
        if(section==SET_AUDIO){showSpeechModels(content);return;}
        LinearLayout privacy=card();
        content.addView(privacy);
        privacy.addView(text("采集与数据", 16, ink, true));
        gap(privacy, 8);
        privacy.addView(text("截图和音频只在内存中处理。语音识别在本机运行；仅在主动选用第三方翻译 API 后，待译文字会发往该服务。", 14, muted, false));
        gap(privacy, 12);
        divider(privacy);
        menuRow(privacy, "悬浮窗", Settings.canDrawOverlays(this) ? "已允许 · 用于显示实时字幕" : "未允许 · 开始实时翻译时按需授权", this::openOverlay);
        divider(privacy);
        detail(privacy, "录音", checkSelfPermission(Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
                ? "已授权 · 仅语音模式使用" : "未授权 · 仅语音模式需要",
                "选用内部音频或麦克风时，Android 会根据设备权限提供该音频来源。");
        divider(privacy);
        detail(privacy, "系统共享", "逐次授权 · 纯麦克风无需共享", "屏幕和内部音频由 Android 在每次启动时授权，受保护内容仍由系统保护。");
    }
    private void showSpeechModels(LinearLayout content) {
        SourceLanguage language = SourceLanguage.selected(prefs);
        SpeechModels.Pack selected = SpeechModels.current(prefs, language);
        content.addView(text("识别模型与翻译引擎可分别选择。语音仅在设备上识别。", 14, muted, false));
        gap(content, 16);
        LinearLayout group = card();
        content.addView(group);
        group.addView(text("当前原文 · " + language.nameChinese, 16, ink, true));
        for (SpeechModels.Pack pack : SpeechModels.PACKS) {
            gap(group, 10); divider(group); gap(group, 10);
            boolean installed = SpeechModels.ready(this, pack);
            boolean compatible = pack.compatible() && pack.supports(language);
            group.addView(text(pack.label() + (pack == selected ? " · 当前选择" : ""), 16, ink, true));
            String languages = pack == SpeechModels.SENSE
                    ? "模型覆盖普通话、粤语、英、日、韩语 · 幕译支持英、日语"
                    : "支持" + pack.label().substring(pack.label().indexOf('·') + 2);
            String scenario = pack == SpeechModels.SENSE ? "分段识别 · 长句与游戏对白" : "流式引擎 · 连续语音";
            TextView description = text(languages + "\n离线 · " + scenario + "\n下载 "
                    + modelSize(pack.downloadBytes) + " · " + (installed ? "已占用 " : "安装约 ")
                    + modelSize(pack.installedBytes) + "\n" + (!pack.compatible() ? "需要 ARM64"
                    : compatible ? (installed ? "可用于当前语言" : "安装后可用于当前语言") : "与当前原文语言不匹配"), 13, muted, false);
            group.addView(description);
            LinearLayout actions = new LinearLayout(this);
            actions.setGravity(Gravity.END | Gravity.CENTER_VERTICAL);
            group.addView(actions);
            boolean downloadingThis = downloadingPack == pack;
            if (downloadingThis) {
                speechDownloadStatus = text("", 13, muted, false);
                speechProgressBar = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
                speechProgressBar.setMax(100);
                group.addView(speechDownloadStatus);
                group.addView(speechProgressBar, new LinearLayout.LayoutParams(-1, dp(6)));
                showSpeechProgress();
                Button cancel = button("取消下载", false);
                actions.addView(cancel);
                cancel.setOnClickListener(v -> {
                    SpeechModels.Download job = speechDownload;
                    if (job != null) job.cancel();
                    cancel.setEnabled(false);
                    if (speechDownloadStatus != null) speechDownloadStatus.setText("正在取消…");
                });
            } else if (!installed) {
                Button install = button("下载", compatible);
                install.setEnabled(pack.compatible() && speechDownload == null && !removingSpeechModel);
                actions.addView(install);
                install.setOnClickListener(v -> new com.google.android.material.dialog.MaterialAlertDialogBuilder(this)
                        .setTitle("下载 " + pack.label() + "？")
                        .setMessage("将联网下载 " + modelSize(pack.downloadBytes) + "，安装后占用约 "
                                + modelSize(pack.installedBytes) + "。识别时可离线使用。")
                        .setNegativeButton("取消", null)
                        .setPositiveButton("下载", (dialog, which) -> downloadSpeech(pack)).show());
            } else {
                Button use = button(pack == selected && compatible ? "使用中" : "选用", compatible && pack != selected);
                use.setEnabled(compatible && pack != selected && !locked());
                actions.addView(use);
                use.setOnClickListener(v -> {
                    if (locked() || !SpeechModels.ready(this, pack)) return;
                    prefs.edit().putString(SpeechModels.key(language), pack.engine.name()).apply();
                    showSettingsDetail(SET_AUDIO);
                });
                Button delete = button("删除", false);
                delete.setEnabled(speechDownload == null && !locked());
                actions.addView(delete);
                delete.setOnClickListener(v -> new com.google.android.material.dialog.MaterialAlertDialogBuilder(this)
                        .setTitle("删除 " + pack.label() + "？")
                        .setMessage("删除后须重新下载才能继续使用。")
                        .setNegativeButton("取消", null)
                        .setPositiveButton("删除", (dialog, which) -> removeSpeech(pack)).show());
            }
        }
        if (!speechNotice.isEmpty()) { gap(content, 12); content.addView(text(speechNotice, 14, muted, false)); }
    }

    private String modelSize(long bytes) {
        return String.format(java.util.Locale.ROOT, "%.1f MiB", bytes / 1048576.0);
    }

    private void showSpeechProgress() {
        if (currentPage != SET_AUDIO || speechDownloadStatus == null || speechProgressBar == null) return;
        if (speechDownload != null && speechDownload.cancelled()) return;
        speechDownloadStatus.setText(speechProgress < 0 ? "正在校验并安装…" : "已下载 " + speechProgress + "%");
        speechProgressBar.setIndeterminate(speechProgress < 0);
        if (speechProgress >= 0) speechProgressBar.setProgress(speechProgress);
    }

    private void downloadSpeech(SpeechModels.Pack pack) {
        if (speechDownload != null || removingSpeechModel || SpeechModels.ready(this, pack)) return;
        SpeechModels.Download job = new SpeechModels.Download();
        speechDownload = job;
        downloadingPack = pack;
        speechProgress = 0;
        speechNotice = "";
        showSettingsDetail(SET_AUDIO);
        new Thread(() -> {
            String message;
            try {
                SpeechModels.download(getApplicationContext(), pack, job, value -> ui.post(() -> {
                    if (speechDownload == job) { speechProgress = value; showSpeechProgress(); }
                }));
                message = pack.label() + " 已安装";
            } catch (Exception failure) {
                message = job.cancelled() ? "已取消下载" : "模型安装失败，请检查网络或存储空间后重试。";
            }
            String result = message;
            ui.post(() -> {
                speechDownload = null;
                downloadingPack = null;
                speechNotice = result;
                if (!isDestroyed() && currentPage == SET_AUDIO) showSettingsDetail(SET_AUDIO);
            });
        }, "muyi-speech-download").start();
    }

    private void removeSpeech(SpeechModels.Pack pack) {
        if (speechDownload != null || locked()) return;
        removingSpeechModel = true;
        showSettingsDetail(SET_AUDIO);
        new Thread(() -> {
            String result;
            try {
                SpeechModels.remove(getApplicationContext(), pack);
                result = pack.label() + " 已删除";
            } catch (IOException failure) {
                result = "模型删除失败，请重试。";
            }
            String message = result;
            ui.post(() -> {
                removingSpeechModel = false;
                speechNotice = message;
                if (!isDestroyed() && currentPage == SET_AUDIO) showSettingsDetail(SET_AUDIO);
            });
        }, "muyi-speech-delete").start();
    }

    private void menuRow(LinearLayout host,String title,Runnable action){menuRow(host,title,"",action);}
    private void menuRow(LinearLayout host,String title,String summary,Runnable action){
        LinearLayout row=new PressFeedback.AnimatedRow(this);row.setGravity(Gravity.CENTER_VERTICAL);row.setPadding(dp(8),dp(12),dp(8),dp(12));row.setMinimumHeight(dp(56));
        row.setBackground(new RippleDrawable(ColorStateList.valueOf(0x14777777),outline(Color.TRANSPARENT,12,0),null));
        LinearLayout labels=column();row.addView(labels,new LinearLayout.LayoutParams(0,-2,1));labels.addView(text(title,16,ink,true));
        if(!summary.isEmpty()){TextView sub=text(summary,13,muted,false);sub.setMaxLines(1);sub.setEllipsize(android.text.TextUtils.TruncateAt.END);labels.addView(sub);}
        if (settingsSurface(currentPage)) {
            ImageView arrow = new ImageView(this);
            arrow.setImageResource(R.drawable.ic_settings_chevron);
            arrow.setColorFilter(muted);
            arrow.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
            row.addView(arrow, new LinearLayout.LayoutParams(dp(20), dp(20)));
        } else {
            TextView arrow=text("›",24,muted,false);arrow.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);row.addView(arrow);
        }
        row.setFocusable(true);row.setContentDescription(title+(summary.isEmpty()?"":"，"+summary));row.setOnClickListener(v->action.run());host.addView(row,new LinearLayout.LayoutParams(-1,-2));
    }
    private void aboutPage(){
        LinearLayout content=shell("关于",ABOUT);
        LinearLayout product=card();content.addView(product);
        product.addView(text("MuYi",24,ink,true));product.addView(text("当前版本 "+ReleaseCheck.CURRENT,14,muted,false));gap(product,12);
        product.addView(text("更新内容",18,ink,true));gap(product,8);
        try(java.io.Reader log=new InputStreamReader(getAssets().open("changelog.txt"),java.nio.charset.StandardCharsets.UTF_8)){
            List<ChangeHistory.Entry> entries=ChangeHistory.read(log);
            if(entries.isEmpty())product.addView(text(getString(R.string.history_missing),14,muted,false));
            else{
                ChangeHistory.Entry latest=entries.get(0);
                product.addView(text(latest.title,16,ink,true));gap(product,8);
                product.addView(text(latest.details,14,muted,false));
                if(entries.size()>1){
                    gap(content,12);
                    LinearLayout history=card();history.setPadding(dp(12),0,dp(12),0);content.addView(history);
                    LinearLayout old=column();old.setVisibility(View.GONE);
                    expandableHeader(history,getString(R.string.previous_versions,entries.size()-1),old);
                    history.addView(old,new LinearLayout.LayoutParams(-1,-2));
                    for(int i=1;i<entries.size();i++){
                        ChangeHistory.Entry entry=entries.get(i);divider(old);
                        TextView details=text(entry.details,14,muted,false);details.setPadding(dp(8),0,dp(8),dp(12));details.setVisibility(View.GONE);
                        expandableHeader(old,entry.title,details);old.addView(details,new LinearLayout.LayoutParams(-1,-2));
                    }
                }
            }
        }catch(IOException missing){product.addView(text(getString(R.string.history_missing),14,muted,false));}
        gap(content,12);
        LinearLayout links=card();links.setPadding(dp(12),0,dp(12),0);content.addView(links);
        menuRow(links,"GitHub 仓库","namex1918-boop/MuYi",()->openWeb(ReleaseCheck.REPO));divider(links);
        menuRow(links,"发行版","查看历史安装包",()->openWeb(ReleaseCheck.RELEASES));divider(links);
        menuRow(links, "语音模型与许可证", "SenseVoiceSmall、Vosk 和 sherpa-onnx", this::showSpeechLicenses);
        gap(content,12);Button check=button("检查更新",true);content.addView(check);check.setEnabled(!checkingUpdate);
        TextView state=text(checkingUpdate?getString(R.string.checking_github):updateStatus,13,muted,false);content.addView(state);
        check.setOnClickListener(v->{
            if(checkingUpdate)return;checkingUpdate=true;check.setEnabled(false);state.setText(getString(R.string.checking_github));
            new Thread(()->{
                String result;
                try{String tag=ReleaseCheck.latest();try{int c=ReleaseCheck.compare(tag,ReleaseCheck.CURRENT);
                    result=c>0?"发现新版本 "+tag+"，可在发行版页面下载。":c==0?"已是最新公开正式版。":"当前版本领先于 GitHub 正式发行版 "+tag+"。";
                }catch(IllegalArgumentException e){result="GitHub 最新发行版："+tag+"；请手动比较版本。";}}
                catch(Exception ex){result="检查失败："+(ex.getMessage()==null?"网络异常":ex.getMessage())+"。可手动查看发行版。";}
                final String message=result;ui.post(()->{checkingUpdate=false;updateStatus=message;if(isDestroyed())return;if(currentPage==ABOUT){if(state.isAttachedToWindow()&&state.getParent()!=null&&isInCurrentBody(state)){check.setEnabled(true);state.setText(message);}else aboutPage();}});
            },"github-release-check").start();
        });
        content.addView(text("仅查询公开 GitHub 发行信息，不读取密钥，不自动下载安装包。",12,muted,false));
    }
    private void showSpeechLicenses() {
        String[] labels = {"SenseVoiceSmall 原始模型", "FunASR 模型协议与说明", "sherpa-onnx 运行库", "Vosk 模型目录"};
        String[] addresses = {
                "https://huggingface.co/FunAudioLLM/SenseVoiceSmall",
                "https://github.com/QwenAudio/SenseVoice/blob/main/MODEL_LICENSE.md",
                "https://github.com/k2-fsa/sherpa-onnx/releases/tag/v2.0.4",
                "https://alphacephei.com/vosk/models"
        };
        new com.google.android.material.dialog.MaterialAlertDialogBuilder(this)
                .setTitle("语音模型与许可证")
                .setMessage("SenseVoiceSmall 由阿里巴巴集团 FunAudioLLM / FunASR 团队提供（模型协议 v1.1）。"
                        + "INT8 ONNX 由 sherpa-onnx 转换。运行库采用 Apache-2.0，ONNX Runtime 采用 MIT。"
                        + "幕译内三个 Vosk 小模型采用 Apache-2.0。")
                .setNegativeButton("关闭", null)
                .setPositiveButton("查看来源…", (dialog, which) ->
                        new com.google.android.material.dialog.MaterialAlertDialogBuilder(this)
                                .setTitle("查看来源")
                                .setItems(labels, (sourceDialog, i) -> openWeb(addresses[i]))
                                .setNegativeButton("取消", null).show())
                .show();
    }

    private void expandableHeader(LinearLayout host,String title,View details){
        LinearLayout row=new PressFeedback.AnimatedRow(this);row.setGravity(Gravity.CENTER_VERTICAL);row.setMinimumHeight(dp(52));row.setPadding(dp(8),dp(12),dp(8),dp(12));
        row.setBackground(new RippleDrawable(ColorStateList.valueOf(0x14777777),outline(Color.TRANSPARENT,14,0),null));
        row.addView(text(title,15,ink,true),new LinearLayout.LayoutParams(0,-2,1));
        ImageView arrow = new ImageView(this);
        arrow.setImageResource(R.drawable.ic_settings_chevron);
        arrow.setColorFilter(muted);
        arrow.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        row.addView(arrow, new LinearLayout.LayoutParams(dp(20), dp(20)));
        row.setFocusable(true);row.setContentDescription(getString(R.string.expand_state,title));row.setOnClickListener(v->{
            boolean expanded=details.getVisibility()!=View.VISIBLE;details.setVisibility(expanded?View.VISIBLE:View.GONE);
            arrow.setRotation(expanded?90f:0f);row.setContentDescription(getString(expanded?R.string.collapse_state:R.string.expand_state,title));

        });host.addView(row,new LinearLayout.LayoutParams(-1,-2));
    }
    private boolean isInCurrentBody(View v){android.view.ViewParent parent=v.getParent();while(parent instanceof View){if(parent==body)return true;parent=parent.getParent();}return false;}
    private void openWeb(String url){try{startActivity(new Intent(Intent.ACTION_VIEW,Uri.parse(url)));}catch(Exception e){Toast.makeText(this,"无法打开浏览器",Toast.LENGTH_SHORT).show();}}
    private File backgroundFile(){return new File(getFilesDir(),"custom-background.jpg");}
    private Drawable backgroundDrawable(){return new Drawable(){
        private Shader gradient;private int gw,gh;
        private final Paint brush=new Paint(Paint.ANTI_ALIAS_FLAG|Paint.FILTER_BITMAP_FLAG);
        @Override public void draw(Canvas c){
            Rect b=getBounds();brush.setColor(paper);
            if(interfaceStyle()==NavigationChrome.GLASS&&customBackground==null&&b.width()>0){
                if(gradient==null||gw!=b.width()||gh!=b.height()){
                    gw=b.width();gh=b.height();
                    gradient=new LinearGradient(0,gh*.68f,gw,gh,
                        dark?new int[]{paper,0xff17212c,0xff20212c,0xff18282a}:new int[]{paper,0xffedf3fa,0xfff1edf8,0xffeaf5f3},
                        new float[]{0,.30f,.68f,1},Shader.TileMode.CLAMP);
                }
                brush.setShader(gradient);
            }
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
        if(Build.VERSION.SDK_INT>=31)seed=getColor(android.R.color.system_accent1_600);
        palette=prefs.getBoolean("wallpaper_monet",false)?WallpaperAppearance.from(customBackground,seed):WallpaperAppearance.blue();
        dark=(getResources().getConfiguration().uiMode&android.content.res.Configuration.UI_MODE_NIGHT_MASK)==android.content.res.Configuration.UI_MODE_NIGHT_YES;
        ink=dark?0xffeef1f6:0xff171b24;muted=dark?0xffaeb6c5:0xff5f6775;
        paper=dark?0xff12151b:0xfff6f7f9;cardColor=dark?0xff1d222c:Color.WHITE;soft=dark?0xff292f3a:0xffeef0f4;
        green=prefs.getBoolean("wallpaper_monet",false)?(dark?colorMix(palette.accent,Color.WHITE,.5f):palette.accent):(dark?0xff9bb4ff:0xff2457d6);primaryInk=dark?0xff12151b:Color.WHITE;
        themeNavigation();
    }
    private void scheduleBlur(){
        final int generation=++blurGeneration,level=prefs.getInt("background_blur",customBackground==null?0:25);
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
        if(backdropHost!=null)backdropHost.setBackground(backgroundDrawable());
        if(backgroundPreview!=null)backgroundPreview.setBackground(backgroundDrawable());

    }
    private void addBackgroundSettings(LinearLayout content){
        LinearLayout appearance=card();content.addView(appearance);appearance.addView(text("个性化",20,ink,true));gap(appearance,8);
        menuRow(appearance,"昵称",nickname().isEmpty()?"未设置":nickname(),this::editNickname);divider(appearance);
        menuRow(appearance,"欢迎引导","重新查看模型与背景设置",()->{prefs.edit().putBoolean("welcome_completed",false).remove("welcome_intro_seen").apply();setWelcomeStep(0);});divider(appearance);gap(appearance,12);
        appearance.addView(text("界面风格",15,ink,true));gap(appearance,8);
        SwitchCompat reduce=toggle("降低透明度",prefs.getBoolean("glass_reduce_transparency",false));
        choices(appearance,new String[]{"Material","iOS 液态玻璃"},interfaceStyle(),780,style->{
            prefs.edit().putInt("interface_style",style).apply();
            reduce.setVisibility(style==NavigationChrome.GLASS?View.VISIBLE:View.GONE);
            showSettingsDetail(SET_APPEARANCE);
        });
        appearance.addView(reduce);
        reduce.setVisibility(interfaceStyle()==NavigationChrome.GLASS?View.VISIBLE:View.GONE);
        reduce.setOnCheckedChangeListener((b,checked)->{prefs.edit().putBoolean("glass_reduce_transparency",checked).apply();showSettingsDetail(SET_APPEARANCE);});
        gap(appearance,8);divider(appearance);gap(appearance,12);
        appearance.addView(text("应用背景",15,ink,true));gap(appearance,8);
        FrameLayout preview=new FrameLayout(this);backgroundPreview=preview;preview.setBackground(backgroundDrawable());preview.setMinimumHeight(dp(108));
        TextView previewLabel=text("背景预览",14,ink,true);previewLabel.setGravity(Gravity.CENTER);
        previewLabel.setBackground(outline(cardColor,12,0));FrameLayout.LayoutParams pl=new FrameLayout.LayoutParams(dp(116),dp(42),Gravity.CENTER);preview.addView(previewLabel,pl);
        appearance.addView(preview,new LinearLayout.LayoutParams(-1,dp(112)));gap(appearance,8);
        Button choose=button("选择图片",false);appearance.addView(choose);choose.setOnClickListener(v->{if(!importingBackground)startActivityForResult(backgroundPickerIntent(),IMPORT_BACKGROUND);});
        gap(appearance,8);
        TextView strength=text("图片显示强度 · "+prefs.getInt("background_strength",65)+"%",13,muted,false);appearance.addView(strength);
        GlassSlider intensity=slider("图片显示强度");intensity.setMax(100);intensity.setProgress(prefs.getInt("background_strength",65));intensity.setEnabled(customBackground!=null);appearance.addView(intensity,new LinearLayout.LayoutParams(-1,dp(48)));
        intensity.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){
            public void onProgressChanged(SeekBar bar,int value,boolean user){if(user){prefs.edit().putInt("background_strength",value).apply();strength.setText(getString(R.string.wallpaper_strength,value));preview.invalidate();repaintBackground();}}
            public void onStartTrackingTouch(SeekBar bar){}public void onStopTrackingTouch(SeekBar bar){}
        });
        TextView opacity=text("界面卡片不透明度 · "+prefs.getInt("card_opacity",92)+"%",13,muted,false);appearance.addView(opacity);
        GlassSlider opacityBar=slider("卡片不透明度");opacityBar.setMax(100);opacityBar.setProgress(prefs.getInt("card_opacity",92));appearance.addView(opacityBar,new LinearLayout.LayoutParams(-1,dp(48)));
        opacityBar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){
            public void onProgressChanged(SeekBar bar,int value,boolean user){if(user){prefs.edit().putInt("card_opacity",value).apply();opacity.setText(getString(R.string.card_opacity,value));refreshCards(body);}}
            public void onStartTrackingTouch(SeekBar bar){}public void onStopTrackingTouch(SeekBar bar){}
        });
        TextView blurLabel=text("壁纸高斯模糊 · "+prefs.getInt("background_blur",customBackground==null?0:25)+"%",13,muted,false);appearance.addView(blurLabel);
        GlassSlider blur=slider("壁纸模糊");blur.setMax(100);blur.setProgress(prefs.getInt("background_blur",customBackground==null?0:25));appearance.addView(blur,new LinearLayout.LayoutParams(-1,dp(48)));
        blur.setEnabled(customBackground!=null);blur.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){
            public void onProgressChanged(SeekBar bar,int value,boolean user){if(user){prefs.edit().putInt("background_blur",value).apply();blurLabel.setText(getString(R.string.wallpaper_blur,value));}}
            public void onStartTrackingTouch(SeekBar bar){}public void onStopTrackingTouch(SeekBar bar){scheduleBlur();}
        });
        SwitchCompat monet=toggle("壁纸主题取色（莫奈风格）",prefs.getBoolean("wallpaper_monet",false));appearance.addView(monet);
        monet.setOnCheckedChangeListener((b,checked)->{prefs.edit().putBoolean("wallpaper_monet",checked).apply();updatePalette();showSettingsDetail(SET_APPEARANCE);});
        appearance.addView(text("启用后，按钮、导航选中项和界面配色随壁纸变化；未导入图片时使用系统主题色。",12,muted,false));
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
    private Intent backgroundPickerIntent(){return Build.VERSION.SDK_INT>=33?new Intent(android.provider.MediaStore.ACTION_PICK_IMAGES).setType("image/*"):new Intent(Intent.ACTION_OPEN_DOCUMENT).setType("image/*").addCategory(Intent.CATEGORY_OPENABLE);}
    private void importBackground(Uri uri){
        if(importingBackground)return;importingBackground=true;if(currentPage==WELCOME)showWelcome();
        new Thread(()->{
            File temp=new File(getFilesDir(),"background.partial");Bitmap image=null;
            try{
                image=ImageDecoder.decodeBitmap(ImageDecoder.createSource(getContentResolver(),uri),(decoder,info,src)->{
                    decoder.setAllocator(ImageDecoder.ALLOCATOR_SOFTWARE);
                    int w=info.getSize().getWidth(),h=info.getSize().getHeight();float factor=Math.min(1f,1600f/Math.max(w,h));
                    decoder.setTargetSize(Math.max(1,Math.round(w*factor)),Math.max(1,Math.round(h*factor)));
                });
                if(image==null)throw new IOException("图片无法解码");
                try(OutputStream out=new FileOutputStream(temp)){if(!image.compress(Bitmap.CompressFormat.JPEG,90,out))throw new IOException("保存失败");}
                if(!temp.renameTo(backgroundFile()))throw new IOException("保存失败");
                final Bitmap result=image;
                ui.post(()->{importingBackground=false;if(customBackground==null)prefs.edit().putInt("background_blur",25).apply();customBackground=result;blurredBackground=null;if(!isDestroyed()){updatePalette();showPage(currentPage);scheduleBlur();}});
            }catch(Exception|OutOfMemoryError e){temp.delete();if(image!=null)image.recycle();ui.post(()->{importingBackground=false;Toast.makeText(this,"图片导入失败，请尝试其他图片",Toast.LENGTH_LONG).show();if(!isDestroyed()&&currentPage==WELCOME)showWelcome();});}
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
    @android.annotation.SuppressLint("SetTextI18n")
    private void addAiSettings(LinearLayout content){
        LinearLayout ai=card();modelSettingsAnchor=ai;content.addView(ai);ai.addView(text("导入的本地模型",18,ink,true));gap(ai,8);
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
        TextView localResult=text("",13,muted,false);local.addView(localResult);
        for(LocalModels.Entry e:localEntries){
            gap(local,8);
            LinearLayout row=new LinearLayout(this);row.setGravity(Gravity.CENTER_VERTICAL);
            TextView modelName=text(e.label+"\n"+(e.file.length()/1048576)+" MB · "+LocalModels.state(this,e)+(chosenModel!=null&&e.id.equals(chosenModel.id)?" · 当前模型":""),13,ink,false);
            row.addView(modelName,new LinearLayout.LayoutParams(0,-2,1));
            Button diagnose=button("诊断",false);row.addView(diagnose,new LinearLayout.LayoutParams(dp(78),dp(48)));
            Button remove=button("删除",false);row.addView(remove,new LinearLayout.LayoutParams(dp(78),dp(48)));local.addView(row);
            diagnose.setOnClickListener(v -> {
                if (LocalInference.busy() || locked()) { localResult.setText("本地引擎正忙，请等待当前任务完成"); return; }
                diagnose.setEnabled(false); modelName.setText(e.label+"\n"+(e.file.length()/1048576)+" MB · 检测中…");
                LocalModels.setState(this,e,"检测中");
                LocalInference.WORKER.execute(() -> {
                    LocalModelDiagnostic.Result result = LocalModelDiagnostic.run(getApplicationContext(),e);
                    ui.post(() -> {
                        diagnose.setEnabled(true);
                        LocalModels.setState(this,e,result.status);
                        modelName.setText(e.label+"\n"+(e.file.length()/1048576)+" MB · "+result.status);
                        localResult.setText("诊断 "+result.status+" · "+result.failureStage+" · "+result.errorType
                                +"\n后端："+result.backend+"\n上下文："+result.contextTokens+" Tokens · 加载/推理 "+result.inferenceMs+" ms"
                                +"\n输出："+(result.output.isEmpty()?"（无输出）":result.output));
                    });
                });
            });
            remove.setOnClickListener(v->{if(locked()||LocalInference.busy()){Toast.makeText(this,"请先停止翻译和测试",Toast.LENGTH_SHORT).show();return;}
                new AlertDialog.Builder(this).setTitle("删除模型？").setMessage(e.label+" 将从 MuYi 中删除，原下载文件不受影响。").setNegativeButton("取消",null).setPositiveButton("删除",(d,w)->{if(!locked()){if(LocalModels.remove(this,e))showSettingsDetail(SET_MODELS);else Toast.makeText(this,"删除失败",Toast.LENGTH_SHORT).show();}}).show();});
        }
        Button importFile=button("导入本地模型",false);local.addView(importFile);
        Button testLocal=button("测试本地翻译",false);local.addView(testLocal);
        testLocal.setOnClickListener(v->{if(locked()){localResult.setText("请先停止翻译和导入");return;}if(!LocalModelTranslator.ready(this)){localResult.setText("请先导入模型");return;}testingLocal=true;testLocal.setEnabled(false);localResult.setText("正在端侧推理…");
            LocalModelTranslator probe=new LocalModelTranslator(getApplicationContext(),ui);long t=android.os.SystemClock.elapsedRealtime();
            probe.translate("Hello, how are you?","英语",TargetLanguage.selected(prefs),new AiTranslator.Callback(){public void success(String value){testingLocal=false;testLocal.setEnabled(true);localResult.setText(getString(R.string.local_test_success,android.os.SystemClock.elapsedRealtime()-t,value));probe.close();}public void failure(Exception error){testingLocal=false;testLocal.setEnabled(true);localResult.setText(error.getMessage());probe.close();}});
        });
        Button dialogTest=button("兼容性快速检测",false);local.addView(dialogTest);
        dialogTest.setOnClickListener(v->{
            LocalModels.Entry entry=LocalModels.selected(this);if(entry==null||locked()||LocalInference.busy())return;
            testingLocal=true;dialogTest.setEnabled(false);localResult.setText("正在进行本机模型兼容性检测…");
            LocalModels.markChat(this,entry,false);LocalInference.WORKER.execute(()->{
                LocalChatSession.Generator probe=LocalModelFormat.isLiteRt(entry.file)
                        ? new LiteRtLmChatModel(getApplicationContext(),entry.file,entry.label)
                        : new LocalChatModel(getApplicationContext(),entry.file);boolean success=false;
                try{long t=android.os.SystemClock.elapsedRealtime();LocalModels.setState(this,entry,"检测中");String answer=probe.generate(java.util.Collections.emptyList(),"1+1等于多少？只输出答案。",()->false,value->{});success=answer!=null&&!answer.trim().isEmpty();Diagnostics.record(this,success?"MODEL_CHECK_PASSED":"MODEL_CHECK_FAILED",android.os.SystemClock.elapsedRealtime()-t);}
                catch(Exception|LinkageError|OutOfMemoryError ex){Diagnostics.record(this,"CHAT_TEST_FAILED");}finally{probe.release();}
                final boolean passed=success;LocalModels.markChat(this,entry,passed);LocalModels.setState(this,entry,passed?"检测通过":"检测失败");ui.post(()->{testingLocal=false;if(!isDestroyed()){dialogTest.setEnabled(true);localResult.setText(passed?"模型检测通过（回答错误不等于无法运行）":"模型未通过兼容性检测");}});
            });
        });
        gap(local, 12);
        menuRow(local, "模型能力评测", "MuYi Bench · 离线阅读理解和翻译", this::showBench);
        importFile.setOnClickListener(v->{if(locked()){Toast.makeText(this,"请先停止翻译",Toast.LENGTH_SHORT).show();return;}new AlertDialog.Builder(this).setTitle("导入本地模型？")
            .setMessage("本地生成式翻译会增加 CPU/GPU 和内存负载，大模型可能显著增加耗电、发热和存储占用。较长时间翻译时建议优先使用 Google ML Kit，或者降低扫描频率。导入后可随时切回其他引擎。")
            .setNegativeButton("取消",null).setPositiveButton("继续导入",(d,w)->{if(locked())return;Intent intent=new Intent(Intent.ACTION_OPEN_DOCUMENT).setType("*/*").addCategory(Intent.CATEGORY_OPENABLE);startActivityForResult(intent,IMPORT_MODEL);}).show();});
    }
    private void showBench() {
        if (benchPanel != null) benchPanel.detach();
        benchPanel = new BenchPanel(shell("模型能力评测", BENCH));
        benchPanel.read();
    }

    private final class BenchPanel implements BenchRunner.Observer {
        private final File file = new File(getFilesDir(), "muyi-bench.bin");
        private final LinearLayout result;
        private final TextView notice;
        private final ProgressBar progress;
        private final Button choose, startBench, stability, cancel, resume;
        private final java.util.Set<String> expanded = new java.util.HashSet<>();
        private LocalModels.Entry model = LocalModels.selected(MainActivity.this);
        private BenchRunner runner;
        private List<BenchHistory.Run> runs = java.util.Collections.emptyList();
        private BenchHistory.Run selected;
        private int readGeneration;
        private final Runnable whenStopped = () -> read();

        BenchPanel(LinearLayout content) {
            LinearLayout group = card();
            content.addView(group);
            group.addView(text("MuYi Bench", 19, ink, true));
            group.addView(text("六道离线题 · 样本有限，仅反映本次中文阅读理解和翻译表现。", 14, muted, false));
            gap(group, 10);
            choose = button(model == null ? "尚未导入本地模型" : model.label, false);
            choose.setOnClickListener(v -> chooseModel());
            group.addView(choose);
            gap(group, 8);
            startBench = button("开始能力评测", true);
            startBench.setOnClickListener(v -> launch(false));
            group.addView(startBench);
            gap(group, 8);
            stability = button("稳定性测试 · 3 轮", false);
            stability.setOnClickListener(v -> new AlertDialog.Builder(MainActivity.this)
                    .setTitle("开始稳定性测试？").setMessage("将串行执行 18 次推理。轮间间隔 2 秒，设备发热严重时会暂停。")
                    .setPositiveButton("开始", (dialog, which) -> launch(true)).setNegativeButton("取消", null).show());
            group.addView(stability);
            gap(group, 10);
            notice = text("", 14, ink, false);
            notice.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
            group.addView(notice);
            progress = bar(100, 0);
            group.addView(progress, new LinearLayout.LayoutParams(-1, dp(8)));
            progress.setVisibility(View.GONE);
            cancel = button("取消测试", false);
            resume = button("继续测试", true);
            cancel.setOnClickListener(v -> {
                if (runner != null) runner.cancel(false);
                cancel.setEnabled(false);
                resume.setVisibility(View.GONE);
            });
            resume.setOnClickListener(v -> { if (runner != null) runner.resume(); });
            group.addView(cancel);
            group.addView(resume);
            cancel.setVisibility(View.GONE);
            resume.setVisibility(View.GONE);
            gap(content, 12);
            result = column();
            content.addView(result);
            controls();
        }

        private boolean current() { return benchPanel == this && !isDestroyed() && currentPage == BENCH; }

        void read() {
            if (!current()) return;
            controls();
            if (BenchRunner.active() && runner == null) {
                notice.setText("正在等待前一轮释放本地推理资源…");
                ui.removeCallbacks(whenStopped);
                ui.postDelayed(whenStopped, 800);
                return;
            }
            int request = ++readGeneration;
            BenchRecords.read(file, (history, error) -> {
                if (!current() || request != readGeneration) return;
                if (error != null) notice.setText(error);
                else {
                    if (runner == null) notice.setText("");
                    updateHistory(history, selected == null ? "" : selected.id);
                }
            });
        }

        void detach() {
            ++readGeneration;
            ui.removeCallbacks(whenStopped);
            if (runner != null) {
                runner.cancel(true);
                runner = null;
            }
            progress.setVisibility(View.GONE);
            cancel.setVisibility(View.GONE);
            resume.setVisibility(View.GONE);
        }

        private void controls() {
            boolean idle = runner == null && !BenchRunner.active();
            choose.setEnabled(idle && !LocalModels.entries(MainActivity.this).isEmpty());
            startBench.setEnabled(idle && model != null);
            stability.setEnabled(idle && model != null);
        }

        private void chooseModel() {
            List<LocalModels.Entry> choices = LocalModels.entries(MainActivity.this);
            String[] labels = choices.stream().map(entry -> entry.label).toArray(String[]::new);
            new AlertDialog.Builder(MainActivity.this).setTitle("选择评测模型")
                    .setItems(labels, (dialog, index) -> {
                        model = choices.get(index);
                        choose.setText(model.label);
                        controls();
                    }).show();
        }

        private void launch(boolean stable) {
            if (locked() || manualBusy || LocalInference.busy()) {
                notice.setText("请等待其他翻译或模型任务完成。");
                return;
            }
            if (model == null || !model.file.isFile()) {
                notice.setText("请先导入或重新选择要评测的模型。");
                return;
            }
            ++readGeneration;
            selected = null;
            expanded.clear();
            render();
            runner = new BenchRunner(MainActivity.this, model, stable, file, this);
            progress.setProgress(0);
            progress.setVisibility(View.VISIBLE);
            cancel.setVisibility(View.VISIBLE);
            cancel.setEnabled(true);
            resume.setVisibility(View.GONE);
            notice.setText(getString(R.string.bench_preparing, model.label));
            controls();
            runner.start();
        }

        @Override public void progress(int done, int total, String message, boolean paused, boolean canResume) {
            if (!current() || runner == null) return;
            progress.setProgress(Math.round(100f * done / total), true);
            notice.setText(getString(R.string.bench_model_status, model.label, message));
            resume.setVisibility(paused ? View.VISIBLE : View.GONE);
            resume.setEnabled(canResume);
        }

        @Override public void finished(BenchHistory.Run run, List<BenchHistory.Run> history, String error) {
            if (!current()) return;
            runner = null;
            progress.setVisibility(View.GONE);
            cancel.setVisibility(View.GONE);
            resume.setVisibility(View.GONE);
            notice.setText(error == null ? run.status : run.status + " · " + error);
            selected = run;
            if (history != null) runs = history;
            controls();
            render();
        }

        private ProgressBar bar(int max, int value) {
            ProgressBar metric = new ProgressBar(MainActivity.this, null, android.R.attr.progressBarStyleHorizontal);
            metric.setMax(max);
            metric.setProgress(value);
            metric.setProgressTintList(ColorStateList.valueOf(green));
            return metric;
        }

        private void updateHistory(List<BenchHistory.Run> history, String id) {
            runs = history;
            for (BenchHistory.Run run : runs) if (run.id.equals(id)) { selected = run; break; }
            render();
        }

        private void render() {
            result.removeAllViews();
            if (selected != null) showReport(selected);
            LinearLayout group = card();
            result.addView(group);
            group.addView(text("评测历史", 17, ink, true));
            if (runs.isEmpty()) group.addView(text("暂无评测记录", 14, muted, false));
            for (boolean stable : new boolean[]{false, true}) {
                boolean first = true;
                for (BenchHistory.Run run : runs) {
                    if (run.stable != stable) continue;
                    if (first) {
                        group.addView(text(stable ? "稳定性测试" : "标准评测", 14, muted, true));
                        first = false;
                    }
                    menuRow(group, run.modelLabel, date(run.dateMs) + " · " + run.status, () -> {
                        selected = run;
                        expanded.clear();
                        render();
                        result.post(() -> { if (current() && scroll != null) scroll.smoothScrollTo(0, result.getTop()); });
                    });
                    divider(group);
                }
            }
        }

        private void showReport(BenchHistory.Run run) {
            LinearLayout report = card();
            result.addView(report);
            report.addView(text(run.modelLabel + " · " + (run.stable ? "稳定性测试" : "标准评测"), 18, ink, true));
            report.addView(text(date(run.dateMs) + " · " + run.status, 13, muted, false));
            for (int round = 0; round < (run.stable ? 3 : 1); round++) {
                gap(report, 8);
                if (run.stable) report.addView(text("第 " + (round + 1) + " 轮", 15, ink, true));
                report.addView(text(BenchSummary.averages(run, round), 15, ink, true));
                report.addView(text(metrics(run, round), 13, muted, false));
                for (BenchHistory.Trial trial : run.trials) if (trial.round == round) showTrial(report, run, trial);
            }
            LinearLayout technical = column();
            technical.setVisibility(View.GONE);
            menuRow(report, "技术详情", "上下文、模板、后端与温控记录", () ->
                    technical.setVisibility(technical.getVisibility() == View.VISIBLE ? View.GONE : View.VISIBLE));
            technical.addView(text(run.suite + " · 量化 " + run.quantization + "\n" + run.config, 13, muted, false));
            technical.addView(text("总耗时 " + seconds(run.elapsedMs) + "（含加载、轮次间隔及温控等待）\n加载 "
                    + seconds(run.loadMs) + " · 轮次间隔 " + seconds(run.gapMs) + " · 热暂停等待 "
                    + seconds(run.thermalMs) + "\n最高热状态 " + heat(run.maxThermal), 13, muted, false));
            report.addView(technical);
            if (run.stable) showRoundChanges(report, run);
            gap(report, 10);
            Button retry = button("重新测试", false);
            retry.setOnClickListener(v -> {
                for (LocalModels.Entry entry : LocalModels.entries(MainActivity.this)) {
                    if (entry.id.equals(run.modelId) && LocalModels.fingerprint(entry).equals(run.modelFingerprint)) {
                        model = entry;
                        choose.setText(entry.label);
                        launch(run.stable);
                        return;
                    }
                }
                Toast.makeText(MainActivity.this, "历史对应的模型文件已变更或移除，请重新选择模型。", Toast.LENGTH_LONG).show();
            });
            report.addView(retry);
            if (runs.size() > 1) {
                Button compare = button("比较历史结果", false);
                compare.setOnClickListener(v -> compare(run));
                report.addView(compare);
            }
            gap(result, 12);
        }

        private void showTrial(LinearLayout report, BenchHistory.Run run, BenchHistory.Trial trial) {
            BenchQuestions.Question question = BenchQuestions.VERSION.equals(run.suite) && trial.index >= 0
                    && trial.index < BenchQuestions.ALL.size() ? BenchQuestions.ALL.get(trial.index) : null;
            String key = run.id + "/" + trial.round + "/" + trial.index;
            BenchSummary.Score score = question == null ? null : BenchSummary.score(trial, question);
            String subtitle = !trial.error.isEmpty() ? trial.error : score == null ? "历史记录" : score.label();
            if (!trial.anomaly.isEmpty()) subtitle += " · " + trial.anomaly;
            if (score != null && !score.failed) {
                ProgressBar meter = bar(100, (int) Math.round(score.total()));
                meter.setContentDescription(subtitle);
                report.addView(meter, new LinearLayout.LayoutParams(-1, dp(6)));
                report.addView(text("已得 " + BenchSummary.amount(score.total()) + " 分 · 待复核 "
                        + score.pendingPoints + " 分 · 其余为明确扣分", 12, muted, false));
            }
            LinearLayout details = column();
            menuRow(report, question == null ? "题目 " + (trial.index + 1) : question.title, subtitle, () -> {
                if (expanded.remove(key)) details.setVisibility(View.GONE);
                else {
                    expanded.add(key);
                    if (details.getChildCount() == 0) fillTrial(details, run, trial, question, key);
                    details.setVisibility(View.VISIBLE);
                }
            });
            report.addView(details);
            details.setVisibility(expanded.contains(key) ? View.VISIBLE : View.GONE);
            if (expanded.contains(key)) fillTrial(details, run, trial, question, key);
            divider(report);
        }

        private void fillTrial(LinearLayout details, BenchHistory.Run run, BenchHistory.Trial trial,
                               BenchQuestions.Question question, String key) {
            if (trial.durationMs >= 0) details.addView(text("计入模板的输入保守估算 " + trial.inputTokens
                    + " Tokens · 推理 " + seconds(trial.durationMs), 13, muted, false));
            if (question != null) details.addView(selectable("题目\n" + question.prompt));
            if (!trial.error.isEmpty()) { details.addView(text(trial.error, 14, muted, false)); return; }
            BenchScoring.Result output = question == null ? null : BenchScoring.analyze(question, trial.raw);
            if (output != null && !output.ambiguous) details.addView(selectable("正式回答\n" + output.answer));
            TextView raw = selectable(trial.raw.isEmpty() ? "（没有输出）" : trial.raw);
            raw.setVisibility(View.GONE);
            menuRow(details, "模型原始回答", "含模型生成的完整文本", () -> raw.setVisibility(raw.getVisibility() == View.VISIBLE ? View.GONE : View.VISIBLE));
            details.addView(raw);
            Button copyRaw = button("复制完整回答", false);
            copyRaw.setOnClickListener(v -> {
                android.content.ClipboardManager clipboard = (android.content.ClipboardManager) getSystemService(CLIPBOARD_SERVICE);
                if (clipboard != null) clipboard.setPrimaryClip(android.content.ClipData.newPlainText("MuYi Bench 原始回答", trial.raw));
                Toast.makeText(MainActivity.this, "已复制完整原始回答", Toast.LENGTH_SHORT).show();
            });
            details.addView(copyRaw);
            if (!trial.anomaly.isEmpty()) details.addView(text("⚠ " + trial.anomaly + "：已保留完整输出，并使用已有内容评分。", 13, muted, false));
            if (output != null && !output.thought.isEmpty()) {
                TextView thought = selectable(output.thought);
                thought.setVisibility(View.GONE);
                menuRow(details, "思考内容", "默认折叠", () -> thought.setVisibility(thought.getVisibility() == View.VISIBLE ? View.GONE : View.VISIBLE));
                details.addView(thought);
            }
            if (question == null) return;
            details.addView(selectable("参考答案\n" + question.reference));
            for (int i = 0; i < question.criteria.size() && i < trial.marks.size(); i++) {
                int markIndex = i;
                BenchQuestions.Criterion criterion = question.criteria.get(i);
                BenchHistory.Mark mark = trial.marks.get(i);
                String auto = mark.autoLevel < 0 ? mark.status : mark.status + " · "
                        + BenchSummary.amount(criterion.points * mark.autoLevel / 2.0) + " 分";
                String reviewed = mark.manualLevel < 0 ? "" : " · 人工 "
                        + BenchSummary.amount(criterion.points * mark.manualLevel / 2.0) + " 分";
                menuRow(details, criterion.label + "（" + criterion.points + " 分）", auto + reviewed + "\n" + mark.reason,
                        () -> review(run, trial, markIndex, key));
                divider(details);
            }
        }

        private void review(BenchHistory.Run run, BenchHistory.Trial trial, int mark, String key) {
            String[] choices = {"符合 · 满分", "部分符合 · 半分", "不符合 · 0 分", "恢复自动结果"};
            new AlertDialog.Builder(MainActivity.this).setTitle("复核评分要点").setItems(choices, (dialog, choice) -> {
                int level = choice == 3 ? -1 : 2 - choice;
                ++readGeneration;
                BenchRecords.review(file, run.id, trial.round, trial.index, mark, level, (history, error) -> {
                    if (!current()) return;
                    if (error != null) notice.setText(error);
                    else if (selected != null && selected.id.equals(run.id)) {
                        expanded.add(key);
                        updateHistory(history, run.id);
                    } else updateHistory(history, selected == null ? "" : selected.id);
                });
            }).show();
        }

        private void compare(BenchHistory.Run base) {
            List<BenchHistory.Run> candidates = new java.util.ArrayList<>();
            for (BenchHistory.Run run : runs) if (!base.id.equals(run.id)) candidates.add(run);
            String[] names = candidates.stream().map(run -> run.modelLabel + " · " + date(run.dateMs)).toArray(String[]::new);
            new AlertDialog.Builder(MainActivity.this).setTitle("选择对比记录").setItems(names, (dialog, index) -> {
                BenchHistory.Run other = candidates.get(index);
                String note = BenchSummary.sameSetup(base, other) ? "含估算或人工复核的分数请结合评分来源比较。"
                        : "题库、评测模式或推理配置不同，成绩可能不可直接比较。";
                new AlertDialog.Builder(MainActivity.this).setTitle("评测比较")
                        .setMessage(comparison(base) + "\n\n" + comparison(other) + "\n\n" + note)
                        .setPositiveButton("关闭", null).show();
            }).show();
        }

        private String comparison(BenchHistory.Run run) {
            StringBuilder value = new StringBuilder(run.modelLabel);
            for (int round = 0; round < (run.stable ? 3 : 1); round++) {
                value.append('\n');
                if (run.stable) value.append("第 ").append(round + 1).append(" 轮 · ");
                value.append(BenchSummary.averages(run, round)).append('\n').append(metrics(run, round));
            }
            return value.toString();
        }

        private void showRoundChanges(LinearLayout report, BenchHistory.Run run) {
            String speed = BenchSummary.pairedChange(run, 0, true);
            String firstText = BenchSummary.pairedChange(run, 1, false);
            String firstAnswer = BenchSummary.pairedChange(run, 2, false);
            if (!speed.isEmpty()) report.addView(text("第 3 轮较第 1 轮生成速度下降比例 " + speed, 13, muted, false));
            if (!firstText.isEmpty()) report.addView(text("第 3 轮较第 1 轮首段输出时间变化 " + firstText, 13, muted, false));
            if (!firstAnswer.isEmpty()) report.addView(text("第 3 轮较第 1 轮首段正式答案时间变化 " + firstAnswer, 13, muted, false));
        }

        private TextView selectable(String content) {
            TextView view = text(content, 14, ink, false);
            view.setTextIsSelectable(true);
            return view;
        }

        private String metrics(BenchHistory.Run run, int round) {
            double speed = BenchSummary.average(run, round, 0);
            double first = BenchSummary.average(run, round, 1);
            double answer = BenchSummary.average(run, round, 2);
            if (speed < 0 && first < 0 && answer < 0) return "尚无可显示的性能数据";
            StringBuilder value = new StringBuilder();
            if (speed >= 0) value.append("平均文本流速 ").append(BenchSummary.amount(speed)).append(" 字符/s\n");
            if (first >= 0) value.append("平均首段输出 ").append(seconds(Math.round(first))).append('\n');
            if (answer >= 0) value.append("平均首段正式答案 ").append(seconds(Math.round(answer)));
            return value.toString().trim();
        }

        private String date(long millis) {
            return java.text.DateFormat.getDateTimeInstance(java.text.DateFormat.SHORT, java.text.DateFormat.SHORT)
                    .format(new java.util.Date(millis));
        }

        private String seconds(long millis) { return millis < 0 ? "未知" : BenchSummary.amount(millis / 1000.0) + " 秒"; }

        private String heat(int state) {
            String[] labels = {"正常", "轻度", "中度", "严重", "危急", "紧急", "关机"};
            return state >= 0 && state < labels.length ? labels[state] : "未知";
        }
    }

    private void confirmExternalDownload(String name,String url){
        new AlertDialog.Builder(this).setTitle("前往第三方网站？")
            .setMessage("即将离开幕译，前往 "+name+" 下载模型。下载、登录和文件安全由第三方网站负责；请核实模型来源、许可证及 .task 格式。本应用不会向该网站发送识别文字或 API 密钥。")
            .setNegativeButton("取消",null).setPositiveButton("继续前往",(d,w)->openWeb(url)).show();
    }
    private void apiPage(){
        LinearLayout content=shell("第三方 API",API_LIST);
        if(locked()){content.addView(text("请先停止翻译或等待任务完成",16,ink,false));return;}
        content.addView(text("仅在翻译时选用第三方 API 才会发送待译文字。",14,muted,false));
        gap(content,14);
        LinearLayout providers = card();
        content.addView(providers);
        for(int n=0;n<providerNames.length;n++){
            final int i=n;
            if (n>0) divider(providers);
            boolean configured = !profile(i,"key","").isEmpty();
            String providerStatus = (providerIndex()==i ? "当前服务 · " : "") + (configured ? "已保存配置" : "未配置");
            menuRow(providers, providerNames[i], providerStatus, () -> editApi(i));
        }
    }
    private String profile(int i,String field,String fallback){
        return prefs.getString(providerIndex()==i?"ai_"+field:"api_profile_"+i+"_"+field,fallback);
    }
    private void editApi(int i){
        if (apiEditor != i && currentPage != API_EDIT) detailScroll.delete(API_EDIT);
        apiEditor = i;
        LinearLayout content=shell(providerNames[i],API_EDIT);
        LinearLayout api=card();content.addView(api);
        String stored=profile(i,"key",""),old=ApiKeys.read(stored),url=profile(i,"endpoint",providerEndpoints[i]);
        EditText endpoint=apiField(api,"API 地址","ai_endpoint","https://api.openai.com/v1/chat/completions",false);
        EditText key=apiField(api,"API Key","ai_key","",true);
        EditText model=apiField(api,"模型名称","ai_model","gpt-4o-mini",false);
        String[] draft = apiDrafts.get(i);
        endpoint.setText(draft == null ? url : draft[0]);
        model.setText(draft == null ? profile(i,"model",providerModels[i]) : draft[1]);
        android.text.TextWatcher remember = new android.text.TextWatcher() {
            @Override public void beforeTextChanged(CharSequence text, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence text, int start, int before, int count) {
                apiDrafts.put(i, new String[]{endpoint.getText().toString(), model.getText().toString()});
            }
            @Override public void afterTextChanged(Editable text) {}
        };
        endpoint.addTextChangedListener(remember);
        model.addTextChangedListener(remember);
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
                edit.apply();apiDrafts.remove(i);navigateBack();
            }).show();
        });
        if(!stored.isEmpty()){
            Button delete=button("删除已保存的密钥",false);api.addView(delete);
            delete.setOnClickListener(v->secureDialog().setTitle("删除 "+providerNames[i]+" 的密钥？").setMessage("删除后需重新输入。其他服务商不受影响。").setNegativeButton("取消",null).setPositiveButton("确认删除",(d,w)->{
                if(locked())return;
                SharedPreferences.Editor edit=prefs.edit().remove("api_profile_"+i+"_key");if(i==providerIndex())edit.remove("ai_key");edit.apply();apiDrafts.remove(i);navigateBack();
            }).show());
        }
        api.addView(text("模型名称为示例，可自行修改。默认不请求思考，不提供联网工具；服务商实际支持的思考参数各不相同。",12,muted,false));
        Button test=button("测试 API 服务",false);api.addView(test);TextView result=text("",13,muted,false);api.addView(result);
        test.setOnClickListener(v->{if(testing)return;String testKey=key.getText().toString().trim();final String dest=endpoint.getText().toString().trim(),modelName=model.getText().toString().trim();final String token=testKey.isEmpty()&&dest.equals(url)?old:testKey;if(token.isEmpty()||modelName.isEmpty()){result.setText(getString(R.string.api_test_missing));return;}try{AiTranslator.completionUrl(dest);}catch(Exception e){result.setText(getString(R.string.api_test_endpoint));return;}
            secureDialog().setTitle("测试 API？").setMessage("仅发送固定测试句子 Hello, how are you?，不读取屏幕。服务商可能计费。").setNegativeButton("取消",null).setPositiveButton("测试",(d,w)->{
                testing=true;test.setEnabled(false);long begin=android.os.SystemClock.elapsedRealtime();result.setText("正在测试…");AiTranslator client=new AiTranslator(ui);
                client.translate("Hello, how are you?","英语",dest,token,modelName,false,false,TargetLanguage.selected(prefs),new AiTranslator.Callback(){
                    public void success(String value){testing=false;test.setEnabled(true);result.setText(getString(R.string.api_test_success,android.os.SystemClock.elapsedRealtime()-begin,value));client.close();}
                    public void failure(Exception error){testing=false;test.setEnabled(true);result.setText(getString(R.string.api_test_failure,error.getMessage()));client.close();}
                });
            }).show();});
    }
    private boolean validEndpoint(String url){try{AiTranslator.completionUrl(url);return true;}catch(Exception e){return false;}}
    private EditText apiField(LinearLayout host,String label,String key,String fallback,boolean secret){
        host.addView(text(label,13,muted,true));gap(host,8);
        EditText field=new EditText(this);field.setSingleLine(true);field.setTextSize(16);
        field.setContentDescription(label);
        field.setEnabled(!locked());field.setTextColor(ink);field.setPadding(dp(12),dp(10),dp(12),dp(10));android.graphics.drawable.StateListDrawable appearance = new android.graphics.drawable.StateListDrawable();
        appearance.addState(new int[]{android.R.attr.state_focused},outline(soft,16,green));
        appearance.addState(new int[]{},outline(soft,16,colorMix(cardColor,muted,.22f)));
        field.setBackground(appearance);
        field.setInputType(secret?InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_VARIATION_PASSWORD:InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        host.addView(field,new LinearLayout.LayoutParams(-1,dp(48)));gap(host,12);
        return field;
    }
    private void navigateBack(){
        if(currentPage==LOCAL_CHAT){showHome();return;}
        if(currentPage>SETTINGS&&currentPage!=WELCOME){
            int destination=backPages.isEmpty()?(currentPage==API_EDIT?API_LIST:currentPage==DIAGNOSTICS?HOME:detailReturnPage):backPages.removeLast();
            poppingPage=true;try{showPage(destination);}finally{poppingPage=false;}return;
        }
        if(currentPage!=HOME)showHome();
    }
    @Override public void onBackPressed(){if(currentPage==WELCOME){if(importingBackground)return;if(welcomeStep>0)setWelcomeStep(welcomeStep-1);else super.onBackPressed();return;}if(optionLayer!=null||optionWaiting){closeOptions(true,null);return;}if(drawerLayer!=null){closeDrawer(null);return;}if(currentPage!=HOME)navigateBack();else super.onBackPressed();}

    private RadioGroup addOptions(LinearLayout host, String key, String[] options, int defaultIndex) {
        RadioGroup group = new RadioGroup(this);
        group.setOrientation(RadioGroup.VERTICAL);
        int ind = Math.max(0,Math.min(options.length-1,prefs.getInt(key, defaultIndex)));
        for (int i = 0; i < options.length; i++) {
            RadioButton rb = new PressFeedback.AnimatedRadioButton(this);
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
        CaptureMode mode = CaptureMode.selected(prefs);
        CapturePlan plan = mode.plan(prefs);
        if(!chinese&&prefs.getBoolean("ai_enabled",false)&&ApiKeys.read(prefs.getString("ai_key","")).trim().isEmpty()){setStatus("请在设置中填写 API Key");return;}
        if (locked()) return;
        if(plan.voice&&chinese){setStatus("请选择支持语音识别的原文语言，或切换到屏幕翻译");return;}
        if(plan.voice&&!SpeechModels.ready(this,prefs,SourceLanguage.selected(prefs))){setStatus("请先安装当前语言的语音模型");return;}
        if(!chinese&&prefs.getBoolean("local_llm",false)&&!LocalModelTranslator.ready(this)){setStatus("请在设置中导入本地模型");return;}
        if (!chinese && selectedEngine() == 0 && !OfflineModelCatalog.ready(installedPacks,SourceLanguage.selected(prefs).ordinal())) {
            refreshOfflineModels();
            setStatus("请先在本地模型设置安装当前语言的 Google 离线包");
            return;
        }
        if (plan.screen && !Settings.canDrawOverlays(this)) {
            openOverlay();
            return;
        }
        if (plan.voice && checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            permissionRequest = mode.requestKey(plan);
            requestPermissions(new String[]{Manifest.permission.RECORD_AUDIO}, AUDIO);
            return;
        }
        if (plan.screen && Build.VERSION.SDK_INT >= 33 && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED &&
                !prefs.getBoolean("notificationAsked", false)) {
            prefs.edit().putBoolean("notificationAsked", true).apply();
            permissionRequest = mode.requestKey(plan);
            requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS}, NOTIFY);
            return;
        }
        requestCapture();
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
        if (request != AUDIO && request != NOTIFY) return;
        String expected = permissionRequest;
        permissionRequest = null;
        if (request == AUDIO && (results.length == 0 || results[0] != PackageManager.PERMISSION_GRANTED)) {
            Diagnostics.record(this,"AUDIO_DENIED");
            setStatus("语音识别未授权");
            return;
        }
        if (expected != null) {
            permissionRequest = expected;
            permissionReady = true;
            resumePermissionStart();
        }
    }
    private void resumePermissionStart() {
        if (!resumed || !permissionReady || permissionRequest == null) return;
        permissionReady = false;
        String expected = permissionRequest;
        permissionRequest = null;
        CaptureMode mode = CaptureMode.selected(prefs);
        if (currentPage == TRANSLATE && expected.equals(mode.requestKey(mode.plan(prefs)))) begin();
    }
    private String pendingCapture;
    private void requestCapture() {
        if(!resumed)return;
        CaptureMode mode = CaptureMode.selected(prefs);
        CapturePlan plan = mode.plan(prefs);
        if (!plan.needsProjection()) {
            launchCapture(mode.requestKey(plan), RESULT_CANCELED, null);
            return;
        }
        pendingCapture = mode.requestKey(plan);
        try {
            MediaProjectionManager manager = getSystemService(MediaProjectionManager.class);
            askingCapture = true;
            startActivityForResult(manager.createScreenCaptureIntent(), PROJECTION);
            refreshState();
        } catch (Exception e) {
            askingCapture = false;
            pendingCapture = null;
            refreshState();
            setStatus("无法打开系统录屏授权");
        }
    }
    @Override protected void onActivityResult(int request, int result, Intent data) {
        super.onActivityResult(request, result, data);
        if(request==EXPORT_LOG&&result==RESULT_OK&&data!=null&&data.getData()!=null){try(OutputStream out=getContentResolver().openOutputStream(data.getData(),"wt")){if(out==null)throw new IOException();out.write(Diagnostics.read(this).getBytes(java.nio.charset.StandardCharsets.UTF_8));Toast.makeText(this,"已导出",Toast.LENGTH_SHORT).show();}catch(IOException e){Toast.makeText(this,"导出失败",Toast.LENGTH_SHORT).show();}return;}
        if(request==IMPORT_BACKGROUND&&result==RESULT_OK&&data!=null&&data.getData()!=null){importBackground(data.getData());return;}
        if(request==IMPORT_MODEL&&result==RESULT_OK&&data!=null&&data.getData()!=null){
            if(locked())return;importing=true;Uri uri=data.getData();
            String label=displayName(uri);
            String lowerLabel = label.toLowerCase(java.util.Locale.ROOT);
            if(!lowerLabel.endsWith(".task")&&!lowerLabel.endsWith(".litertlm")){importing=false;Toast.makeText(this,"请选择 .task 或 .litertlm 模型文件",Toast.LENGTH_LONG).show();return;}
            Toast.makeText(this,"正在导入模型，请稍候",Toast.LENGTH_LONG).show();
            String id=java.util.UUID.randomUUID().toString();
            String extension = LocalModelFormat.extension(label);
            new Thread(()->{File dir=LocalModels.directory(this);dir.mkdirs();File dest=new File(dir,id+extension),tmp=new File(dir,id+".partial");
                try(InputStream in=getContentResolver().openInputStream(uri);OutputStream out=new FileOutputStream(tmp)){
                    if(in==null)throw new IOException("无法读取");byte[] b=new byte[65536];long count=0;int n;
                    while((n=in.read(b))!=-1){count+=n;if(count>6L*1024*1024*1024)throw new IOException("模型超过 6 GB");out.write(b,0,n);}
                    if(count<=1024*1024)throw new IOException("模型文件过小");out.flush();
                    if(!tmp.renameTo(dest))throw new IOException("保存失败");
                    prefs.edit().putString("model_name_"+id,label).putString(LocalModels.SELECTED,id).apply();
                    ui.post(()->{importing=false;Toast.makeText(this,"模型已导入",Toast.LENGTH_LONG).show();if(!isDestroyed()&&currentPage!=LOCAL_CHAT)showPage(currentPage);});
                }catch(Exception e){tmp.delete();ui.post(()->{importing=false;Toast.makeText(this,"导入失败："+e.getMessage(),Toast.LENGTH_LONG).show();});}
            },"local-model-import").start();return;
        }
        if (request == OVERLAY) {
            setStatus(Settings.canDrawOverlays(this) ? "悬浮窗已授权，请点击开始翻译" : "需要悬浮窗权限才能显示字幕");
        } else if (request == PROJECTION) {
            askingCapture = false;
            if (result != RESULT_OK || data == null) {
                refreshState();
                pendingCapture=null;Diagnostics.record(this,"PROJECTION_DENIED");setStatus("你未授权系统共享");
                return;
            }
            String expected = pendingCapture;
            pendingCapture = null;
            CaptureMode mode = CaptureMode.selected(prefs);
            CapturePlan plan = mode.plan(prefs);
            if (expected == null || !expected.equals(mode.requestKey(plan))) {setStatus("翻译模式已变化，请重新开始");return;}
            if (plan.screen && !Settings.canDrawOverlays(this)) {
                setStatus("悬浮窗权限已关闭");
                return;
            }
            launchCapture(expected,result,data);
        }
    }
    private void launchCapture(String request,int result,Intent data){
        Intent service=new Intent(this,CaptureService.class).putExtra(CaptureMode.START_REQUEST,request)
                .putExtra("projectionCode",result).putExtra("projectionData",data);
        int generation = ++captureStartGeneration;
        try{starting=true;startForegroundService(service);ui.postDelayed(()->{
            if (generation == captureStartGeneration) {starting=false;refreshState();}
        },3500);idleStatus="";setText(status,"正在启动…");refreshState();}
        catch(Exception e){starting=false;Diagnostics.record(this,"CAPTURE_START_FAILED");setStatus("启动失败，请检查权限后重试");}
    }
    private void setText(TextView target,String value){if(target!=null&&!value.contentEquals(target.getText())){target.setText(value);}}
    private void setStatus(String value){idleStatus=value;setText(status,value);}
    private void refreshState() {
        boolean running=CaptureService.running;
        if (stoppingCapture && !running) {
            stoppingCapture=false;
            setStatus("已停止翻译");
        }
        if(running && !stoppingCapture){starting=false;idleStatus="";}
        boolean busy=locked();
        if(homeSummary!=null)setText(homeSummary,getString(R.string.home_screen_languages,SourceLanguage.selected(prefs).nameChinese,TargetLanguage.selected(prefs).label,engineName()));
        if(screenResult!=null)setText(screenResult,currentPage==HOME?(CaptureService.latestTranslation.isEmpty()?"":CaptureService.latestTranslation):(CaptureService.latestScreenTranslation.isEmpty()?"等待屏幕译文":CaptureService.latestScreenTranslation));
        if(voiceResult!=null)setText(voiceResult,CaptureService.latestVoiceTranslation.isEmpty()?"等待语音译文":CaptureService.latestVoiceTranslation);
        if(start!=null){
            boolean canStop=running||starting;
            setText(start,canStop?"停止翻译":CaptureMode.selected(prefs).startLabel);
            start.setEnabled(!stoppingCapture && (canStop||!busy));
        }
        if(modeGroup!=null){for(int i=0;i<modeGroup.getChildCount();i++)modeGroup.getChildAt(i).setEnabled(canSwitchCaptureMode()&&(i==0||SourceLanguage.selected(prefs).supportsVoice()));}
        enableChoices(audioSourceGroup,!busy);
        if(engineGroup!=null)for(int i=0;i<engineGroup.getChildCount();i++)engineGroup.getChildAt(i).setEnabled(!busy);
        if(sourceButton!=null)sourceButton.setEnabled(!busy);if(targetButton!=null)targetButton.setEnabled(!busy);
        if(currentPage==HOME&&screenResult!=null)screenResult.setVisibility(screenResult.getText().length()==0?View.GONE:View.VISIBLE);
        if(languagePicker!=null)languagePicker.setEnabled(!busy);if(modelPicker!=null)modelPicker.setEnabled(!busy);if(apiPicker!=null)apiPicker.setEnabled(!busy);
        if(stoppingCapture)setText(status,"正在停止翻译…");
        else if(running)setText(status,CaptureService.status);
        else if(askingCapture)setText(status,"等待系统共享授权…");
        else if(starting)setText(status,"正在启动…");
        else setText(status,idleStatus.isEmpty()?CaptureService.status:idleStatus);
    }
    @Override protected void onStart() {
        super.onStart();
        if (benchPanel != null) benchPanel.read();
    }

    @Override protected void onResume() {
        super.onResume();refreshOfflineModels();if(newChatGlass!=null)newChatGlass.setEnableDynamicBackground(interfaceStyle()==NavigationChrome.GLASS&&!prefs.getBoolean("glass_reduce_transparency",false)&&!com.example.liquidglass.GlassAccessibility.INSTANCE.prefersReducedTransparency(this)); if(greeting!=null)greeting.setText(personalGreeting());if(composerGlow!=null)composerGlow.setActive(true);if(homeGlass!=null)homeGlass.setEnableDynamicBackground(interfaceStyle()==NavigationChrome.GLASS&&!prefs.getBoolean("glass_reduce_transparency",false)&&!com.example.liquidglass.GlassAccessibility.INSTANCE.prefersReducedTransparency(this));if(menuGlass!=null)menuGlass.setEnableDynamicBackground(interfaceStyle()==NavigationChrome.GLASS&&!prefs.getBoolean("glass_reduce_transparency",false)&&!com.example.liquidglass.GlassAccessibility.INSTANCE.prefersReducedTransparency(this));ownUiVisible=true; resumed = true; resumePermissionStart(); ui.removeCallbacks(refresh); ui.post(refresh);
    }
    @Override protected void onPause() { if(tts!=null)tts.stop();if(newChatGlass!=null)newChatGlass.setEnableDynamicBackground(false);removeOptionsImmediately();removeDrawerImmediately();if(composerGlow!=null)composerGlow.setActive(false);if(homeGlass!=null)homeGlass.setEnableDynamicBackground(false);if(menuGlass!=null)menuGlass.setEnableDynamicBackground(false);ownUiVisible=false; resumed = false; ui.removeCallbacks(refresh);if(pageTransition!=null)pageTransition.finish(); super.onPause(); }
    @Override protected void onStop() {
        // Settings/report transitions must not cancel an active local inference.
        if (benchPanel != null) benchPanel.detach();
        super.onStop();
    }
    @Override protected void onDestroy() {
        if (chatPage != null && chatPage.session != null) {
            Diagnostics.record(this,"CANCEL_REQUESTED",-1,"activity_destroy");
            chatPage.session.close();
            chatPage = null;
        }
        if (benchPanel != null) benchPanel.detach();
        if(tts!=null){tts.close();tts=null;}
        if(pageTransition!=null)pageTransition.finish();
        ui.removeCallbacks(refresh);++blurGeneration;if(blurJob!=null)blurJob.cancel(true);wallpaperWorker.shutdownNow();
        detachHomeOverlay();closeManualEngines();
        if (speechDownload != null) speechDownload.cancel();
        if(manualTranslator!=null){manualTranslator.close();manualTranslator=null;}
        super.onDestroy();
    }
    private LinearLayout column() { LinearLayout l = new LinearLayout(this); l.setOrientation(LinearLayout.VERTICAL); return l; }
    private boolean settingsSurface(int pageId) {
        return pageId >= TRANSLATE && pageId != WELCOME && pageId != LOCAL_CHAT;
    }
    private Drawable settingsBackground() {
        boolean glass = interfaceStyle() == NavigationChrome.GLASS && !isSensitive(currentPage);
        boolean opaque = !glass || prefs.getBoolean("glass_reduce_transparency", false)
                || com.example.liquidglass.GlassAccessibility.INSTANCE.prefersReducedTransparency(this);
        int alpha = dark ? 230 : 235;
        if (customBackground != null) {
            alpha = Math.round(Math.max(0, Math.min(100, prefs.getInt("card_opacity",92))) * 2.55f);
        }
        int fill = opaque ? cardColor : (cardColor & 0xffffff) | (alpha << 24);
        int edge = colorMix(cardColor, dark ? Color.WHITE : green, dark ? .18f : .12f);
        GradientDrawable surface = outline(fill, 24, edge);
        if (!opaque) {
            int top = colorMix(cardColor, dark ? Color.WHITE : green, dark ? .045f : .027f);
            surface.setColors(new int[]{(top & 0xffffff) | (fill & 0xff000000), fill});
            surface.setOrientation(GradientDrawable.Orientation.TOP_BOTTOM);
        }
        return surface;
    }
    private android.graphics.drawable.Drawable cardBackground(){
        if (settingsSurface(currentPage)) return settingsBackground();
        int alpha=customBackground==null?255:Math.round(Math.max(0,Math.min(100,prefs.getInt("card_opacity",92)))*2.55f);
        return outline((alpha<<24)|(cardColor&0xffffff),20,0);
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
        if (settingsSurface(currentPage) && v instanceof ProgressBar && !(v instanceof SeekBar)) {
            ProgressBar bar = (ProgressBar) v;
            bar.setProgressTintList(colors);
            bar.setIndeterminateTintList(colors);
        }
        if(v instanceof SwitchCompat){SwitchCompat sw=(SwitchCompat)v;sw.setThumbTintList(new ColorStateList(new int[][]{new int[]{android.R.attr.state_checked},new int[]{}},new int[]{green,0xfff5f5f5}));sw.setTrackTintList(new ColorStateList(new int[][]{new int[]{android.R.attr.state_checked},new int[]{}},new int[]{(green&0xffffff)|0x70000000,0xffb9c0c9}));}
        if(v instanceof android.view.ViewGroup){android.view.ViewGroup g=(android.view.ViewGroup)v;for(int i=0;i<g.getChildCount();i++)applyControlTheme(g.getChildAt(i));}
    }
    private TextView text(String value,int size,int color,boolean bold){
        TextView v=new TextView(this);v.setText(value);v.setTextSize(size);v.setTextColor(color);
        if(bold)v.setTypeface(Typeface.DEFAULT,Typeface.BOLD);v.setLineSpacing(dp(2),1f);return v;
    }
    private SwitchCompat toggle(String name,boolean checked){
        SwitchCompat s=new SwitchCompat(this);s.setText(name);s.setTextColor(ink);s.setTextSize(settingsSurface(currentPage)?16:18);s.setTypeface(Typeface.DEFAULT,Typeface.BOLD);s.setMinHeight(dp(48));s.setChecked(checked);return s;
    }
    private Button button(String label,boolean primary){
        Button b=new PressFeedback.AnimatedButton(this);b.setText(label);b.setTextSize(14);b.setAllCaps(false);b.setMinHeight(dp(48));b.setMinimumHeight(dp(48));
        b.setTextColor(new ColorStateList(new int[][]{new int[]{-android.R.attr.state_enabled},new int[]{}},new int[]{muted,primary?primaryInk:ink}));
        b.setPadding(dp(12),dp(8),dp(12),dp(8));b.setStateListAnimator(null);
        android.graphics.drawable.StateListDrawable states=new android.graphics.drawable.StateListDrawable();
        int radius=settingsSurface(currentPage)?18:14;
        states.addState(new int[]{-android.R.attr.state_enabled},outline(colorMix(cardColor,muted,.13f),radius,0));
        states.addState(new int[]{},outline(primary?green:soft,radius,0));
        b.setBackgroundTintList(null);b.setBackground(new RippleDrawable(ColorStateList.valueOf(0x22777777),states,null));return b;
    }
    private GradientDrawable outline(int fill,int radius,int border){
        GradientDrawable d=new GradientDrawable();d.setColor(fill);d.setCornerRadius(dp(radius));if(Color.alpha(border)>0)d.setStroke(Math.max(1,dp(1)),border);return d;
    }
    private void gap(LinearLayout parent, int height) { parent.addView(new View(this), new LinearLayout.LayoutParams(1, dp(height))); }
    private int dp(float n) { return Math.round(n * getResources().getDisplayMetrics().density); }
}
