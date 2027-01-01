package com.mark.screenlingo;

import com.k2fsa.sherpa.onnx.OfflineModelConfig;
import com.k2fsa.sherpa.onnx.OfflineRecognizer;
import com.k2fsa.sherpa.onnx.OfflineRecognizerConfig;
import com.k2fsa.sherpa.onnx.OfflineSenseVoiceModelConfig;
import com.k2fsa.sherpa.onnx.OfflineStream;
import java.io.File;

/** SenseVoice decodes finished PCM segments. It does not provide streaming partial results. */
final class SenseVoiceSpeechModel implements SpeechRecognizerEngine {
    private final OfflineRecognizer recognizer;
    private final PcmSegmenter segments = new PcmSegmenter();

    SenseVoiceSpeechModel(File folder, String language) {
        OfflineSenseVoiceModelConfig sense = new OfflineSenseVoiceModelConfig();
        sense.setModel(new File(folder, "model.int8.onnx").getAbsolutePath());
        sense.setLanguage(language);
        sense.setUseInverseTextNormalization(true);
        OfflineModelConfig model = new OfflineModelConfig();
        model.setSenseVoice(sense);
        model.setTokens(new File(folder, "tokens.txt").getAbsolutePath());
        model.setModelType("sense_voice");
        model.setProvider("cpu");
        model.setNumThreads(2);
        OfflineRecognizerConfig config = new OfflineRecognizerConfig();
        config.setModelConfig(model);
        recognizer = new OfflineRecognizer(null, config);
    }

    @Override public String accept(short[] samples, int length) {
        float[] segment = segments.accept(samples, length);
        if (segment == null) return "";
        OfflineStream stream = recognizer.createStream();
        try {
            stream.acceptWaveform(segment, SAMPLE_RATE);
            recognizer.decode(stream);
            return recognizer.getResult(stream).getText().trim();
        } finally {
            stream.release();
        }
    }

    @Override public void close() {
        recognizer.release();
    }
}
