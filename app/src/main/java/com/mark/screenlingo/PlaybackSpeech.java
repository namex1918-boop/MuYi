package com.mark.screenlingo;

import android.content.Context;
import android.content.pm.PackageManager;
import android.media.*;
import android.media.projection.MediaProjection;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;

/** Captures only the selected source and passes PCM to one on-device recognizer. */
final class PlaybackSpeech implements AutoCloseable {
    private static final ExecutorService MODEL_WORKER = Executors.newSingleThreadExecutor(
            work -> new Thread(work, "muyi-offline-asr"));
    private volatile boolean stopped, captureEnded;
    private volatile RuntimeException captureFailure;
    private AudioRecord record;

    void start(Context context, MediaProjection projection, boolean microphone,
               SpeechModels.Engine engine, SourceLanguage language,
               Consumer<String> result, Consumer<String> error) {
        MODEL_WORKER.execute(() -> {
            if (stopped) return;
            if (context.checkSelfPermission(android.Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
                if (!stopped) error.accept("音频权限已撤销，请重新授权");
                return;
            }
            ArrayBlockingQueue<short[]> pcm = new ArrayBlockingQueue<>(24);
            Thread capture = null;
            try (SpeechRecognizerEngine recognizer = SpeechModels.open(context, engine, language)) {
                if (stopped) return;
                capture = new Thread(() -> readAudio(context, projection, microphone, pcm), "muyi-audio-input");
                capture.start();
                while (!stopped && (!captureEnded || !pcm.isEmpty())) {
                    short[] samples = pcm.poll(100, TimeUnit.MILLISECONDS);
                    if (samples == null || stopped) continue;
                    String text = recognizer.accept(samples, samples.length);
                    if (!text.isEmpty() && !stopped) result.accept(text);
                }
                if (captureFailure != null && !stopped) throw captureFailure;
            } catch (SecurityException denied) {
                if (!stopped) error.accept("音频授权失效，请重新开始翻译");
            } catch (Exception | LinkageError | OutOfMemoryError failure) {
                if (!stopped) error.accept("语音识别失败：" + failure.getClass().getSimpleName());
            } finally {
                close();
                if (capture != null) {
                    try { capture.join(); }
                    catch (InterruptedException interrupted) { Thread.currentThread().interrupt(); }
                }
                pcm.clear();
            }
        });
    }

    private void readAudio(Context context, MediaProjection projection, boolean microphone, ArrayBlockingQueue<short[]> pcm) {
        try {
            AudioRecord local = createAudioRecord(context, projection, microphone);
            try {
                synchronized (this) {
                    if (stopped) return;
                    record = local;
                    local.startRecording();
                }
                short[] buffer = new short[2000];
                while (!stopped) {
                    int count = local.read(buffer, 0, buffer.length);
                    if (count <= 0) throw new IllegalStateException("音频读取失败");
                    short[] frame = java.util.Arrays.copyOf(buffer, count);
                    if (!pcm.offer(frame)) {
                        pcm.poll();
                        pcm.offer(frame);
                    }
                }
            } finally {
                synchronized (this) {
                    if (record == local) {
                        record = null;
                        try { local.stop(); } catch (IllegalStateException ignored) {}
                    }
                    local.release();
                }
            }
        } catch (RuntimeException failure) {
            if (!stopped) captureFailure = failure;
        } finally {
            captureEnded = true;
        }
    }

    private AudioRecord createAudioRecord(Context context, MediaProjection projection, boolean microphone) {
        if (context.checkSelfPermission(android.Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            throw new SecurityException("音频权限已撤销");
        }
        int rate = SpeechRecognizerEngine.SAMPLE_RATE;
        int channel = AudioFormat.CHANNEL_IN_MONO;
        int pcm = AudioFormat.ENCODING_PCM_16BIT;
        int minimum = AudioRecord.getMinBufferSize(rate, channel, pcm);
        if (minimum <= 0) throw new IllegalStateException("16 kHz PCM 不可用");
        AudioRecord.Builder builder = new AudioRecord.Builder();
        if (microphone) {
            builder.setAudioSource(MediaRecorder.AudioSource.MIC);
        } else {
            builder.setAudioPlaybackCaptureConfig(new AudioPlaybackCaptureConfiguration.Builder(projection)
                    .addMatchingUsage(AudioAttributes.USAGE_MEDIA)
                    .addMatchingUsage(AudioAttributes.USAGE_GAME)
                    .addMatchingUsage(AudioAttributes.USAGE_UNKNOWN).build());
        }
        return builder.setAudioFormat(new AudioFormat.Builder().setSampleRate(rate)
                        .setEncoding(pcm).setChannelMask(channel).build())
                .setBufferSizeInBytes(Math.max(8192, minimum)).build();
    }

    @Override public synchronized void close() {
        stopped = true;
        if (record != null) try { record.stop(); } catch (IllegalStateException ignored) {}

    }
}
