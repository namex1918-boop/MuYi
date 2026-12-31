from pathlib import Path
root=Path(__file__).resolve().parents[1]
d=root/'app/src/main/java/com/mark/screenlingo'
service=(d/'CaptureService.java').read_text()
activity=(d/'MainActivity.java').read_text()
speech=(d/'PlaybackSpeech.java').read_text()
manifest=(root/'app/src/main/AndroidManifest.xml').read_text()
assert 'plan.needsProjection()' in service
assert 'if (!ended && screenEnabled) initializeDisplay' in service
assert 'ocr = screenEnabled?selected.newRecognizer():null' in service
assert 'if(voiceEnabled)startVoiceRecognition()' in service
assert 'if(!pendingCapture.needsProjection()){launchCapture' in activity
assert 'if(microphone)builder.setAudioSource(MediaRecorder.AudioSource.MIC);else builder.setAudioPlaybackCaptureConfig(config)' in speech
assert 'FOREGROUND_SERVICE_MICROPHONE' in manifest and 'mediaProjection|microphone' in manifest
for blocked in ['READ_MEDIA_IMAGES','READ_EXTERNAL_STORAGE','READ_CONTACTS','ACCESS_FINE_LOCATION','BIND_ACCESSIBILITY_SERVICE']:
    assert blocked not in manifest
assert 'MediaStore.ACTION_PICK_IMAGES' in activity
assert 'isNetworkConnectionRequired()' in (d/'OfflineSpeech.java').read_text()
assert 'SetVoice' not in activity # voice selection goes through offline-only wrapper
assert 'getMessage()' not in (d/'Diagnostics.java').read_text()
print('PASS conditional capture paths, microphone-only authorization, minimal permissions, offline TTS selection and fixed diagnostic codes (source checks)')
