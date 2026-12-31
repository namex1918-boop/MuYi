package com.mark.screenlingo;

import android.content.Context;
import android.content.SharedPreferences;
import android.speech.tts.TextToSpeech;
import android.speech.tts.Voice;
import java.util.*;
import java.util.function.Consumer;

/** Lazy system TTS, explicitly selects installed non-network voices only. */
final class OfflineSpeech implements AutoCloseable {
    private final Context app;
    private TextToSpeech tts;
    private boolean ready,closed;
    private String engine="";
    private int generation;
    private Consumer<Boolean> pending;
    private String active="";
    OfflineSpeech(Context c){app=c.getApplicationContext();}
    void prepare(String requested,Consumer<Boolean> done){
        if(closed){done.accept(false);return;}
        if(tts!=null && engine.equals(requested)){if(ready)done.accept(true);else pending=done;return;}
        if(!requested.isEmpty()){
            android.content.Intent intent=new android.content.Intent(TextToSpeech.Engine.INTENT_ACTION_TTS_SERVICE).setPackage(requested);
            if(app.getPackageManager().queryIntentServices(intent,0).isEmpty()){done.accept(false);return;}
        }
        stopAndRelease();engine=requested;pending=done;int epoch=++generation;
        TextToSpeech.OnInitListener listener=status->new android.os.Handler(android.os.Looper.getMainLooper()).post(()->{
            if(closed||generation!=epoch||tts==null)return;
            ready=status==TextToSpeech.SUCCESS;
            Consumer<Boolean> callback=pending;pending=null;boolean success=ready;if(!success)stopAndRelease();if(callback!=null)callback.accept(success);
        });
        try{tts=requested.isEmpty()?new TextToSpeech(app,listener):new TextToSpeech(app,listener,requested);}
        catch(RuntimeException e){pending=null;done.accept(false);}
    }
    List<TextToSpeech.EngineInfo> engines(){return ready?tts.getEngines():Collections.emptyList();}
    List<Voice> voices(){
        List<Voice> out=new ArrayList<>();if(ready){Set<Voice> all=tts.getVoices();if(all!=null)for(Voice v:all)if(!v.isNetworkConnectionRequired()&&(v.getFeatures()==null||!v.getFeatures().contains(TextToSpeech.Engine.KEY_FEATURE_NOT_INSTALLED)))out.add(v);}
        out.sort(Comparator.comparing(v->v.getLocale().toLanguageTag()+" "+v.getName()));return out;
    }
    void speak(String value,Locale locale,SharedPreferences prefs,Consumer<String> status){
        if(value.trim().isEmpty())return;
        if(ready&&tts.isSpeaking()&&active.equals(value)){stop();return;}
        prepare(prefs.getString("tts_engine",""),ok->{
            if(!ok){status.accept("系统朗读引擎不可用");return;}
            Voice chosen=null;String preferred=prefs.getString("tts_voice","");
            for(Voice v:voices())if(locale.getLanguage().equals(v.getLocale().getLanguage())){
                if(v.getName().equals(preferred)){chosen=v;break;}
                if(chosen==null||v.getLocale().equals(locale))chosen=v;
            }
            if(chosen==null){status.accept("未安装此语言的离线语音，请在系统朗读设置中安装");return;}
            if(tts.setVoice(chosen)!=TextToSpeech.SUCCESS){status.accept("离线语音不可用");return;}
            tts.setSpeechRate(Math.max(.5f,Math.min(2f,prefs.getInt("tts_rate",100)/100f)));
            tts.stop();active=value;
            int max=TextToSpeech.getMaxSpeechInputLength();for(int i=0;i<value.length();){
                int end=Math.min(value.length(),i+max);if(end<value.length()&&Character.isHighSurrogate(value.charAt(end-1)))end--;
                if(tts.speak(value.substring(i,end),i==0?TextToSpeech.QUEUE_FLUSH:TextToSpeech.QUEUE_ADD,null,"muyi-"+i)!=TextToSpeech.SUCCESS){stop();status.accept("朗读失败");break;}i=end;
            }
        });
    }
    void stop(){pending=null;active="";if(tts!=null)tts.stop();}
    private void stopAndRelease(){stop();ready=false;generation++;if(tts!=null){tts.shutdown();tts=null;}}
    public void close(){closed=true;stopAndRelease();}
}
