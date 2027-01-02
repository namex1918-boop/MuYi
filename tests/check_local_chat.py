"""Integration guards for the Android UI. Run the two JVM smoke tests for request behavior."""
from pathlib import Path

base = Path(__file__).resolve().parents[1] / "app/src/main/java/com/mark/screenlingo"
activity = (base / "MainActivity.java").read_text()
engine = (base / "LocalChatModel.java").read_text()
session = (base / "LocalChatSession.java").read_text()
chat = activity.split("private void openLocalChat()", 1)[1].split("private int manualEngine()", 1)[0]
header = activity.split("LinearLayout.LayoutParams titleParams", 1)[1].split("header.addView(title", 1)[0]

assert "if(index==HOME)" in header
assert "LocalModels.selected(this)" in chat
assert "shell(\"本地聊天\", LOCAL_CHAT)" in chat
assert "attachComposer(input, chooser, action, info," in chat
assert "new LocalChatModel(MainActivity.this, next.file, next.label)" in chat
assert "new LocalChatSession(" in chat
assert "setModelPath(file.getAbsolutePath())" in engine and "session.generateResponseAsync(" in engine
assert "session::sizeInTokens" in engine and "session.cancelGenerateResponseAsync()" in engine
assert "session.stop()" in chat and "session.close()" in chat
assert "chatPage.session.close()" in activity and "onStop()" in activity
assert "currentPage==LOCAL_CHAT?HOME:currentPage" not in activity
assert "preserveChat" in activity and "showLocalChatPage()" in activity
assert "input.setSaveEnabled(false)" in activity and "IME_FLAG_NO_PERSONALIZED_LEARNING" in chat
for unexpected in ["ApiKeys.", "AiTranslator.", "new AiTranslator(", "translateManual(",
                   "history.append(", "saveHistory(", "manualDraft=", "prefs.edit(",
                   "HttpURLConnection", "LocalModels.select("]:
    assert unexpected not in chat + session + engine, unexpected
assert "LocalInference.WORKER" in chat and "LocalInference.WORKER" in (base / "LocalModelTranslator.java").read_text()
assert "LocalInference.busy()" in (base / "LocalModels.java").read_text()
assert "LocalChatCommand.isHelp(command)" in activity
assert "LocalModels.chatVerified(MainActivity.this,entry)" not in chat
assert "manualLocal!=null" in activity.split("private boolean otherTaskLocked()", 1)[1].split("}", 1)[0]
assert "ApiKeys.read(" not in activity.split("private boolean manualReady(", 1)[1].split("private void showHome()", 1)[0]
print("PASS local-only chat wiring, lifecycle, UI separation and model-removal guards (source checks)")
