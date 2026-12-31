package com.mark.screenlingo;

import android.content.Context;
import android.media.*;
import android.media.projection.MediaProjection;
import org.vosk.Model;
import org.vosk.Recognizer;
import org.json.JSONObject;
import java.io.*;
import java.net.*;
import java.util.zip.*;
import java.util.function.Consumer;

/** Captures the explicitly selected microphone or permitted playback source. */
final class PlaybackSpeech implements AutoCloseable {
    private volatile boolean stopped;
    private volatile AudioRecord record;
    private Thread thread;
    static String modelName(SourceLanguage l) {
        switch (l) {
            case JAPANESE: return "vosk-model-small-ja-0.22";
            case GERMAN: return "vosk-model-small-de-0.15";
            case ENGLISH: return "vosk-model-small-en-us-0.15";
            default: throw new IllegalArgumentException("该文字转换语言不支持语音");
        }
    }
    static File modelDir(Context c, SourceLanguage l) {
        return new File(new File(c.getFilesDir(), "speech-models"), modelName(l));
    }
    static boolean ready(Context c, SourceLanguage l) {
        if(!l.supportsVoice())return false;
        File d = modelDir(c,l);
        return new File(d,".ready").isFile() && new File(d,"am/final.mdl").isFile() && new File(d,"conf/model.conf").isFile();
    }
    static synchronized void download(Context c, SourceLanguage l, Consumer<String> progress) throws Exception {
        if(!l.supportsVoice())throw new IOException("当前语言不支持语音");
        if (ready(c,l)) return;
        File root = modelDir(c,l).getParentFile();
        if (!root.exists() && !root.mkdirs()) throw new IOException("无法创建模型目录");
        // A fresh private staging directory avoids reusing corrupted partial files.
        File stage = new File(root, modelName(l)+".partial");
        deleteTree(stage);
        if(!stage.mkdirs())throw new IOException("无法创建语音模型临时目录");
        String model = modelName(l);
        HttpURLConnection conn=null;
        long extracted = 0;
        try {
            conn=(HttpURLConnection)new URL("https://alphacephei.com/vosk/models/"+model+".zip").openConnection();
            conn.setConnectTimeout(20000);conn.setReadTimeout(30000);
            if (conn.getResponseCode()!=200) throw new IOException("HTTP "+conn.getResponseCode());
            try (ZipInputStream zip = new ZipInputStream(new BufferedInputStream(conn.getInputStream()))) {
                ZipEntry entry; byte[] buffer = new byte[65536];int files=0;
                while ((entry = zip.getNextEntry()) != null) {
                    if (Thread.currentThread().isInterrupted()) throw new InterruptedIOException();
                    if(++files>10000)throw new IOException("语音模型文件数量异常");
                    String path = entry.getName();
                    if (!path.startsWith(model+"/")) continue;
                    File target = new File(stage,path.substring(model.length()+1));
                    if (!target.getCanonicalPath().startsWith(stage.getCanonicalPath()+File.separator) && !target.equals(stage)) throw new IOException("模型路径非法");
                    if (entry.isDirectory()) { if(!target.isDirectory()&&!target.mkdirs())throw new IOException("无法创建模型目录");continue; }
                    if(target.equals(stage))throw new IOException("模型文件路径非法");
                    if(!target.getParentFile().isDirectory()&&!target.getParentFile().mkdirs())throw new IOException("无法创建模型目录");
                    try (OutputStream out = new FileOutputStream(target)) {
                        int n; while ((n=zip.read(buffer))!=-1) {
                            extracted+=n;
                            if (extracted>512L*1024*1024) throw new IOException("模型超过大小限制");
                            out.write(buffer,0,n);
                        }
                    }
                    progress.accept("已解压 "+extracted/1048576+" MB");
                }
            }
            if (!new File(stage,"am/final.mdl").isFile() || !new File(stage,"conf/model.conf").isFile()) throw new IOException("模型文件不完整");
            File finalDir = modelDir(c,l);
            if(ready(c,l))return;
            // Existing incomplete model is owned by this app and can be safely replaced.
            if(finalDir.exists())deleteTree(finalDir);
            if(!new File(stage,".ready").createNewFile())throw new IOException("无法标记模型完成");
            if(!stage.renameTo(finalDir))throw new IOException("模型保存失败");
        } finally { if(conn!=null)conn.disconnect();try{deleteTree(stage);}catch(IOException ignored){} }
    }
    private static void deleteTree(File file) throws IOException{
        if(!file.exists())return;
        if(file.isDirectory()&&!java.nio.file.Files.isSymbolicLink(file.toPath())){
            File[] entries=file.listFiles();if(entries==null)throw new IOException("无法读取模型目录");
            for(File child:entries)deleteTree(child);
        }
        if(!file.delete())throw new IOException("无法清理不完整的模型");
    }
    void start(Context context, MediaProjection projection, boolean microphone, SourceLanguage language, Consumer<String> result, Consumer<String> error) {
        if (!ready(context,language)) { error.accept("请先在设置下载"+language.nameChinese+"语音模型"); return; }
        final File path=modelDir(context,language);
        thread=new Thread(() -> {
            try (Model model = new Model(path.getAbsolutePath()); Recognizer recognizer = new Recognizer(model,16000.0f)) {
                if (stopped) return;
                AudioPlaybackCaptureConfiguration config=microphone?null:new AudioPlaybackCaptureConfiguration.Builder(projection)
                    .addMatchingUsage(AudioAttributes.USAGE_MEDIA)
                    .addMatchingUsage(AudioAttributes.USAGE_GAME)
                    .addMatchingUsage(AudioAttributes.USAGE_UNKNOWN).build();
                int buffer=Math.max(8192,AudioRecord.getMinBufferSize(16000,AudioFormat.CHANNEL_IN_MONO,AudioFormat.ENCODING_PCM_16BIT));
                if(context.checkSelfPermission(android.Manifest.permission.RECORD_AUDIO)!=android.content.pm.PackageManager.PERMISSION_GRANTED){
                    if(!stopped)error.accept("系统音频权限已撤销，请重新授权");return;
                }
                AudioRecord.Builder builder=new AudioRecord.Builder();
                if(microphone)builder.setAudioSource(MediaRecorder.AudioSource.MIC);else builder.setAudioPlaybackCaptureConfig(config);
                AudioRecord local=builder.setAudioFormat(new AudioFormat.Builder().setSampleRate(16000).setEncoding(AudioFormat.ENCODING_PCM_16BIT).setChannelMask(AudioFormat.CHANNEL_IN_MONO).build())
                    .setBufferSizeInBytes(buffer).build();
                record=local;
                try {
                    if (stopped) return;
                    local.startRecording();
                    short[] samples=new short[2000];
                    int chunks=0;
                    while (!stopped) {
                        int n=local.read(samples,0,samples.length);
                        if(n<=0) { if (!stopped) error.accept("音频读取失败"); break; }
                        boolean complete=recognizer.acceptWaveForm(samples,n);
                        if (complete || ++chunks>=64) {
                            String json=complete?recognizer.getResult():recognizer.getFinalResult();
                            if(!complete)recognizer.reset();
                            chunks=0;
                            String value=new JSONObject(json).optString("text","").trim();
                            if(!value.isEmpty()&&!stopped) result.accept(value);
                        }
                    }
                } finally {
                    record=null;
                    try { local.stop(); } catch(Exception ignored){}
                    local.release();
                }
            } catch(SecurityException denied){if(!stopped)error.accept("系统音频授权失效，请重新开始翻译");}
            catch(Throwable e) { if(!stopped) error.accept("系统音频识别失败："+e.getClass().getSimpleName()); }
        },"screenlingo-playback-asr");
        thread.start();
    }
    public void close() {
        stopped=true;
        AudioRecord local=record;
        if(local!=null) try {local.stop();} catch(Exception ignored){}
        if(thread!=null) thread.interrupt();
    }
}
