package com.mark.screenlingo;

/** A single recognizer, owned and closed by its PCM worker. */
interface SpeechRecognizerEngine extends AutoCloseable {
    int SAMPLE_RATE = 16000;

    String accept(short[] samples, int length) throws Exception;

    @Override void close();
}
