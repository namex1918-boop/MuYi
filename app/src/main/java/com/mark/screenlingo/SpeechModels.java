package com.mark.screenlingo;

import android.content.Context;
import android.content.SharedPreferences;
import android.os.Build;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.InterruptedIOException;
import java.net.HttpURLConnection;
import java.net.URL;
import java.security.MessageDigest;
import java.util.Locale;
import java.util.function.IntConsumer;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;
import org.apache.commons.compress.archivers.tar.TarArchiveEntry;
import org.apache.commons.compress.archivers.tar.TarArchiveInputStream;
import org.apache.commons.compress.compressors.bzip2.BZip2CompressorInputStream;

/** Catalog, verified downloads, and compatibility rules shared by settings and the service. */
final class SpeechModels {
    enum Engine { VOSK, SENSE_VOICE }

    static final class Pack {
        final Engine engine;
        final String name, archive, hash;
        final long downloadBytes, installedBytes;

        Pack(Engine engine, String name, String archive, long downloadBytes, long installedBytes, String hash) {
            this.engine = engine;
            this.name = name;
            this.archive = archive;
            this.downloadBytes = downloadBytes;
            this.installedBytes = installedBytes;
            this.hash = hash;
        }

        String url() {
            return (engine == Engine.VOSK ? "https://alphacephei.com/vosk/models/"
                    : "https://github.com/k2-fsa/sherpa-onnx/releases/download/asr-models/") + name + archive;
        }

        boolean supports(SourceLanguage language) {
            if (engine == Engine.SENSE_VOICE) {
                return language == SourceLanguage.ENGLISH || language == SourceLanguage.JAPANESE;
            }
            return this == vosk(language);
        }

        boolean compatible() {
            return engine == Engine.VOSK || (android.os.Process.is64Bit()
                    && java.util.Arrays.asList(Build.SUPPORTED_ABIS).contains("arm64-v8a"));
        }

        String label() {
            if (engine == Engine.SENSE_VOICE) return "SenseVoice Small · INT8";
            if (this == JAPANESE) return "Vosk · 日语";
            if (this == ENGLISH) return "Vosk · 英语";
            return "Vosk · 德语";
        }
    }

    static final Pack JAPANESE = new Pack(Engine.VOSK, "vosk-model-small-ja-0.22", ".zip",
            49704573, 98852853, "efa092d280153a77615e9e0c7d7283e93e600de3d19d3bec686c57ef19d52eac");
    static final Pack ENGLISH = new Pack(Engine.VOSK, "vosk-model-small-en-us-0.15", ".zip",
            41205931, 70898967, "30f26242c4eb449f948e42cb302dd7a686cb29a3423a8367f99ff41780942498");
    static final Pack GERMAN = new Pack(Engine.VOSK, "vosk-model-small-de-0.15", ".zip",
            46499967, 95621761, "b7e53c90b1f0a38456f4cd62b366ecd58803cd97cd42b06438e2c131713d5e43");
    static final Pack SENSE = new Pack(Engine.SENSE_VOICE, "sherpa-onnx-sense-voice-zh-en-ja-ko-yue-int8-2024-07-17", ".tar.bz2",
            163002883, 239549735, "7d1efa2138a65b0b488df37f8b89e3d91a60676e416f515b952358d83dfd347e");
    static final Pack[] PACKS = {JAPANESE, ENGLISH, GERMAN, SENSE};

    private SpeechModels() {}

    static Pack vosk(SourceLanguage language) {
        switch (language) {
            case JAPANESE: return JAPANESE;
            case ENGLISH: return ENGLISH;
            case GERMAN: return GERMAN;
            default: return null;
        }
    }

    static Engine selected(SharedPreferences prefs, SourceLanguage language) {
        return Engine.SENSE_VOICE.name().equals(prefs.getString(key(language), ""))
                ? Engine.SENSE_VOICE : Engine.VOSK;
    }

    static String key(SourceLanguage language) { return "speech_engine_" + language.mlCode; }

    private static File root(Context context) { return new File(context.getFilesDir(), "speech-models"); }

    static boolean ready(Context context, Pack pack) {
        if (pack == null) return false;
        return complete(new File(root(context), pack.name), pack) &&
                new File(new File(root(context), pack.name), ".ready").isFile();
    }

    private static boolean complete(File folder, Pack pack) {
        if (pack.engine == Engine.SENSE_VOICE) {
            return new File(folder, "model.int8.onnx").length() == 239233841
                    && new File(folder, "tokens.txt").length() == 315894;
        }
        return new File(folder, "am/final.mdl").isFile() && new File(folder, "conf/model.conf").isFile();
    }

    static Pack current(SharedPreferences prefs, SourceLanguage language) {
        return selected(prefs, language) == Engine.SENSE_VOICE ? SENSE : vosk(language);
    }

    static boolean ready(Context context, SharedPreferences prefs, SourceLanguage language) {
        Pack pack = current(prefs, language);
        return pack != null && pack.supports(language) && pack.compatible() && ready(context, pack);
    }

    static SpeechRecognizerEngine open(Context context, Engine engine, SourceLanguage language) throws IOException {
        Pack pack = engine == Engine.SENSE_VOICE ? SENSE : vosk(language);
        if (pack == null || !pack.supports(language) || !pack.compatible() || !ready(context, pack)) {
            throw new IOException("所选模型未安装或不支持当前语言");
        }
        File folder = new File(root(context), pack.name);
        return engine == Engine.SENSE_VOICE ? new SenseVoiceSpeechModel(folder, language.mlCode)
                : new VoskSpeechModel(folder);
    }

    static final class Download {
        private boolean cancelled, installed;
        private HttpURLConnection connection;

        synchronized void check() throws InterruptedIOException {
            if (cancelled || Thread.currentThread().isInterrupted()) throw new InterruptedIOException("已取消");
        }

        synchronized void attach(HttpURLConnection value) throws InterruptedIOException {
            check();
            connection = value;
        }

        synchronized void detach() { connection = null; }

        void cancel() {
            HttpURLConnection current;
            synchronized (this) {
                if (installed) return;
                cancelled = true;
                current = connection;
            }
            if (current != null) new Thread(current::disconnect, "muyi-cancel-download").start();
        }

        synchronized boolean cancelled() { return cancelled; }

        synchronized void install(File stage, File destination) throws IOException {
            check();
            if (!stage.renameTo(destination)) throw new IOException("无法保存语音模型");
            installed = true;
        }
    }

    static synchronized void download(Context context, Pack pack, Download job, IntConsumer progress) throws Exception {
        if (ready(context, pack)) return;
        File root = root(context);
        if (!root.isDirectory() && !root.mkdirs()) throw new IOException("无法创建语音模型目录");
        if (root.getUsableSpace() < pack.downloadBytes + pack.installedBytes + 8 * 1024 * 1024) {
            throw new IOException("存储空间不足");
        }
        File stage = new File(root, pack.name + ".partial");
        File archive = new File(root, pack.name + ".download");
        File destination = new File(root, pack.name);
        try {
            deleteTree(stage);
            if (!stage.mkdir()) throw new IOException("无法创建语音模型临时目录");
            fetch(pack, job, progress, archive);
            progress.accept(-1);
            if (pack.engine == Engine.SENSE_VOICE) extractSenseVoice(archive, stage, pack, job);
            else extractVosk(archive, stage, pack, job);
            if (!complete(stage, pack)) throw new IOException("模型文件不完整");
            if (!new File(stage, ".ready").createNewFile()) throw new IOException("无法保存模型状态");
            job.check();
            if (destination.exists()) deleteTree(destination);
            job.install(stage, destination);
        } finally {
            archive.delete();
            try { deleteTree(stage); } catch (IOException ignored) {}
        }
    }

    private static void fetch(Pack pack, Download job, IntConsumer progress, File file) throws Exception {
        URL url = new URL(pack.url());
        for (int redirects = 0; redirects < 5; redirects++) {
            job.check();
            HttpURLConnection connection = (HttpURLConnection) url.openConnection();
            try {
                job.attach(connection);
                connection.setConnectTimeout(15000);
                connection.setReadTimeout(15000);
                connection.setInstanceFollowRedirects(false);
                int response = connection.getResponseCode();
                if (response == 301 || response == 302 || response == 303 || response == 307 || response == 308) {
                    String location = connection.getHeaderField("Location");
                    if (location == null) throw new IOException("模型下载跳转缺少地址");
                    url = new URL(url, location);
                    String host = url.getHost().toLowerCase(Locale.ROOT);
                    if (!"https".equals(url.getProtocol()) || url.getUserInfo() != null
                            || !(host.equals("alphacephei.com") || host.equals("github.com")
                            || host.equals("release-assets.githubusercontent.com")
                            || host.equals("objects.githubusercontent.com"))) {
                        throw new IOException("模型下载来源无效");
                    }
                    continue;
                }
                if (response != 200) throw new IOException("模型下载 HTTP " + response);
                MessageDigest digest = MessageDigest.getInstance("SHA-256");
                try (InputStream input = connection.getInputStream(); FileOutputStream out = new FileOutputStream(file)) {
                    byte[] buffer = new byte[65536];
                    long bytes = 0;
                    int last = -1;
                    for (int n; (n = input.read(buffer)) != -1;) {
                        job.check();
                        bytes += n;
                        if (bytes > pack.downloadBytes) throw new IOException("模型下载大小超限");
                        digest.update(buffer, 0, n);
                        out.write(buffer, 0, n);
                        int percent = (int) (100 * bytes / pack.downloadBytes);
                        if (percent != last) { last = percent; progress.accept(percent); }
                    }
                    if (bytes != pack.downloadBytes) throw new IOException("模型下载不完整");
                }
                StringBuilder actual = new StringBuilder();
                for (byte value : digest.digest()) {
                    actual.append(Character.forDigit((value & 255) >>> 4, 16));
                    actual.append(Character.forDigit(value & 15, 16));
                }
                if (!pack.hash.contentEquals(actual)) throw new IOException("模型完整性校验失败");
                return;
            } finally {
                job.detach();
                connection.disconnect();
            }
        }
        throw new IOException("模型下载跳转过多");
    }

    private static void extractSenseVoice(File archive, File stage, Pack pack, Download job) throws IOException {
        try (TarArchiveInputStream tar = new TarArchiveInputStream(
                new BZip2CompressorInputStream(new java.io.BufferedInputStream(new FileInputStream(archive))))) {
            for (TarArchiveEntry entry; (entry = tar.getNextEntry()) != null;) {
                job.check();
                String name = entry.getName();
                if (entry.isFile() && (name.equals(pack.name + "/model.int8.onnx") || name.equals(pack.name + "/tokens.txt"))) {
                    File output = new File(stage, new File(name).getName());
                    copy(tar, output, entry.getSize(), job);
                }
            }
        }
    }

    private static void extractVosk(File archive, File stage, Pack pack, Download job) throws IOException {
        String prefix = pack.name + "/";
        String directory = stage.getCanonicalPath() + File.separator;
        long total = 0;
        try (ZipInputStream zip = new ZipInputStream(new java.io.BufferedInputStream(new FileInputStream(archive)))) {
            for (ZipEntry entry; (entry = zip.getNextEntry()) != null;) {
                job.check();
                String name = entry.getName();
                if (!name.startsWith(prefix) || entry.isDirectory()) continue;
                File output = new File(stage, name.substring(prefix.length()));
                if (!output.getCanonicalPath().startsWith(directory)) throw new IOException("模型路径无效");
                File parent = output.getParentFile();
                if (!parent.isDirectory() && !parent.mkdirs()) throw new IOException("无法创建模型目录");
                total += copy(zip, output, pack.installedBytes - total, job);
            }
        }
        if (total != pack.installedBytes) throw new IOException("模型解压不完整");
    }

    private static long copy(InputStream input, File output, long maximum, Download job) throws IOException {
        try (FileOutputStream stream = new FileOutputStream(output)) {
            byte[] buffer = new byte[65536];
            long count = 0;
            for (int n; (n = input.read(buffer)) != -1;) {
                job.check();
                count += n;
                if (count > maximum) throw new IOException("模型文件大小异常");
                stream.write(buffer, 0, n);
            }
            return count;
        }
    }

    static synchronized void remove(Context context, Pack pack) throws IOException {
        File directory = new File(root(context), pack.name);
        File discarded = new File(root(context), pack.name + ".deleted");
        deleteTree(discarded);
        if (!directory.exists()) return;
        if (!directory.renameTo(discarded)) throw new IOException("无法删除语音模型");
        deleteTree(discarded);
    }

    private static void deleteTree(File file) throws IOException {
        if (!file.exists()) return;
        if (file.isDirectory() && !java.nio.file.Files.isSymbolicLink(file.toPath())) {
            File[] children = file.listFiles();
            if (children == null) throw new IOException("无法读取模型目录");
            for (File child : children) deleteTree(child);
        }
        if (!file.delete()) throw new IOException("无法清理模型文件");
    }
}
