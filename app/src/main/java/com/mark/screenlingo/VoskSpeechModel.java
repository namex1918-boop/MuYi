package com.mark.screenlingo;

import java.io.*;
import org.json.JSONObject;
import org.vosk.Model;
import org.vosk.Recognizer;

final class VoskSpeechModel implements SpeechRecognizerEngine {
    private final Model model;
    private final Recognizer recognizer;
    private int chunks;

    VoskSpeechModel(File path) throws IOException {
        model = new Model(path.getAbsolutePath());
        try {
            recognizer = new Recognizer(model, SAMPLE_RATE);
        } catch (IOException | RuntimeException | LinkageError failure) {
            model.close();
            throw failure;
        }
    }

    @Override public String accept(short[] samples, int length) throws Exception {
        boolean complete = recognizer.acceptWaveForm(samples, length);
        if (!complete && ++chunks < 64) return "";
        String result = complete ? recognizer.getResult() : recognizer.getFinalResult();
        if (!complete) recognizer.reset();
        chunks = 0;
        return new JSONObject(result).optString("text", "").trim();
    }

    @Override public void close() {
        try { recognizer.close(); } finally { model.close(); }
    }

}
