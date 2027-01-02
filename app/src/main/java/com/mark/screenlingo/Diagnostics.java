package com.mark.screenlingo;

import android.content.Context;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.Set;
import java.util.HashMap;
import java.util.Arrays;
import java.util.HashSet;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

/** Fixed event codes only; never write exception messages, user text, URLs or keys. */
final class Diagnostics {
    private static final int LIMIT=128*1024;
    private static final Set<String> EVENTS=new HashSet<>(Arrays.asList("APP_START","UNCAUGHT","CAPTURE_START_FAILED","CAPTURE_STARTED","CAPTURE_STOPPED","PROJECTION_DENIED","AUDIO_DENIED","OCR_FAILED","ASR_FAILED","MODEL_LOAD_FAILED","MODEL_READY","MODEL_CHECK_START","MODEL_CHECK_PASSED","MODEL_CHECK_FAILED","BACKEND_INIT_START","BACKEND_INIT_FAILED","BACKEND_SELECTED","SESSION_CREATE_START","SESSION_CREATED","SESSION_CREATE_FAILED","INFERENCE_START","INFERENCE_FIRST_OUTPUT","INFERENCE_FIRST_ANSWER","INFERENCE_COMPLETED","INFERENCE_TIMEOUT","INFERENCE_FAILED","REPETITION_DETECTED","CANCEL_REQUESTED","CANCEL_COMPLETED","RELEASE_START","SESSION_RELEASED","MODEL_RELEASED","RELEASE_FAILED","TRANSLATION_FAILED","TTS_FAILED","CHAT_TEST_FAILED"));
    private static final HashMap<String,Long> recent=new HashMap<>();
    private static boolean installed;
    private static File file(Context c){return new File(c.getFilesDir(),"diagnostics.log");}
    static synchronized void install(Context context){
        if(installed)return;installed=true;Context app=context.getApplicationContext();
        Thread.UncaughtExceptionHandler previous=Thread.getDefaultUncaughtExceptionHandler();
        Thread.setDefaultUncaughtExceptionHandler((thread,error)->{record(app,"UNCAUGHT");if(previous!=null)previous.uncaughtException(thread,error);else android.os.Process.killProcess(android.os.Process.myPid());});
    }
    static synchronized void record(Context c,String code){record(c,code,-1);}
    static synchronized void record(Context c,String code,long elapsed){
        record(c,code,elapsed,"-");
    }
    static synchronized void record(Context c,String code,long elapsed,String taskId){
        if(!EVENTS.contains(code))return;
        long now=android.os.SystemClock.elapsedRealtime();Long last=recent.get(code);if(last!=null&&now-last<1000&&elapsed<0)return;recent.put(code,now);
        try{
            String stamp=new SimpleDateFormat("yyyy-MM-dd HH:mm:ss.SSS", Locale.ROOT).format(new Date());
            String safeTask=taskId==null||!taskId.matches("[A-Za-z0-9_-]{1,40}")?"-":taskId;
            File f=file(c);byte[] line=(stamp+" "+System.currentTimeMillis()+" "+code+" task="+safeTask+(elapsed>=0?" "+elapsed+"ms":"")+"\n").getBytes(StandardCharsets.UTF_8);
            if(f.length()+line.length>LIMIT){try(FileOutputStream out=new FileOutputStream(f,false)){out.write(line);}}
            else try(FileOutputStream out=new FileOutputStream(f,true)){out.write(line);}
        }catch(IOException|SecurityException ignored){}
    }
    static synchronized String read(Context c){
        try{File f=file(c);if(!f.isFile())return "";if(f.length()>LIMIT){clear(c);return "";}return new String(java.nio.file.Files.readAllBytes(f.toPath()),StandardCharsets.UTF_8);}catch(IOException|SecurityException e){return "";}
    }
    static synchronized void clear(Context c){file(c).delete();recent.clear();}
    private Diagnostics(){}
}
