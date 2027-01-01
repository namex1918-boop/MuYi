#!/usr/bin/env bash
# No Android SDK or model files needed. Run with JDK 17 or 21 and Python 3.
set -eu
cd "$(dirname "$0")/.."
classes=$(mktemp -d)
trap 'rm -rf "$classes"' EXIT
src=app/src/main/java/com/mark/screenlingo
javac -encoding UTF-8 -d "$classes" "$src/FiveTapGate.java" "$src/LocalChatSession.java" \
    "$src/LocalInference.java" "$src/ModelText.java" \
    tests/FiveTapGateSmoke.java tests/LocalChatSessionSmoke.java tests/ChatConcurrencyProbe.java
java -cp "$classes" com.mark.screenlingo.FiveTapGateSmoke
java -cp "$classes" com.mark.screenlingo.LocalChatSessionSmoke
java -cp "$classes" com.mark.screenlingo.ChatConcurrencyProbe
python3 tests/check_local_chat.py
