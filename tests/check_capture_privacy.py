from pathlib import Path
root=Path(__file__).resolve().parents[1]
d=root/'app/src/main/java/com/mark/screenlingo'
service=(d/'CaptureService.java').read_text()
activity=(d/'MainActivity.java').read_text()
speech=(d/'PlaybackSpeech.java').read_text()
manifest=(root/'app/src/main/AndroidManifest.xml').read_text()
assert 'plan.needsProjection()' in service
assert 'if (screenEnabled) {' in service and 'if (!ended) initializeDisplay' in service
assert 'if (plan.screen) createOverlay();' in service
assert 'if (plan.screen && !Settings.canDrawOverlays(this))' in service
assert 'if (plan.screen && !Settings.canDrawOverlays(this))' in activity
assert 'CaptureMode.selected(prefs)' in service and 'CaptureMode.selected(prefs).startLabel' in activity
assert 'intent.getStringExtra(CaptureMode.START_REQUEST)' in service
for legacy in ['screen_enabled', 'voice_enabled']:
    assert legacy not in activity + service
switch = activity.split('modes.setOnCheckedChangeListener', 1)[1].split('if (mode.screen)', 1)[0]
assert switch.index('stopCapture();') < switch.index('CaptureMode.save(')
assert 'ocr = screenEnabled?selected.newRecognizer():null' in service
assert 'if(voiceEnabled)startVoiceRecognition()' in service
assert 'if (!plan.needsProjection()) {' in activity
mic_branch = speech.split('if (microphone) {', 1)[1].split('} else {', 1)
assert 'setAudioSource(MediaRecorder.AudioSource.MIC)' in mic_branch[0]
assert 'setAudioPlaybackCaptureConfig' not in mic_branch[0]
assert 'setAudioPlaybackCaptureConfig' in mic_branch[1]
assert 'SpeechModels.selected(prefs, activeLanguage)' in service
assert 'downloadModelIfNeeded' not in service
assert 'downloadModelIfNeeded' not in activity.split('private void begin()', 1)[1]
assert 'FOREGROUND_SERVICE_MICROPHONE' in manifest and 'mediaProjection|microphone' in manifest
for blocked in ['READ_MEDIA_IMAGES','READ_EXTERNAL_STORAGE','READ_CONTACTS','ACCESS_FINE_LOCATION','BIND_ACCESSIBILITY_SERVICE']:
    assert blocked not in manifest
assert 'MediaStore.ACTION_PICK_IMAGES' in activity
assert 'isNetworkConnectionRequired()' in (d/'OfflineSpeech.java').read_text()
assert 'SetVoice' not in activity # voice selection goes through offline-only wrapper
assert 'getMessage()' not in (d/'Diagnostics.java').read_text()
handle_frame = service.split('private void handleRecognized(', 1)[1].split('private void translateSource(', 1)[0]
assert handle_frame.index('API_RETRY_DELAY_MS') < handle_frame.index('translateSource(source, true)')
assert 'SystemClock.elapsedRealtime() - lastApiFailure < API_RETRY_DELAY_MS' in handle_frame
assert 'if (usingApi) recentApiFailures.put(source, SystemClock.elapsedRealtime())' in service
assert 'recentApiFailures.remove(source)' in service and 'recentApiFailures.clear()' in service
voice = service.split('private void translateVoice(', 1)[1].split('private void drainVoice(', 1)[0]
assert 'status = translated;' in voice and 'if (!screenEnabled) status = "翻译运行中 · " + message;' in voice
assert 'translationFailureMessage(error)' in voice and 'error.getMessage()' not in voice
print('PASS conditional capture paths, microphone-only authorization, minimal permissions, offline TTS selection and fixed diagnostic codes (source checks)')
