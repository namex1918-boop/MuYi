from pathlib import Path
root=Path(__file__).resolve().parents[1]
base=root/'app/src/main/java/com/mark/screenlingo'
s=(base/'MainActivity.java').read_text()
sheet=(base/'GlassOptionSheet.java').read_text()
assert 'requestOptions()' in s and 'buildCombinedOptions(list)' in s
assert 'keyboardVisible()||imeAnimating' in s
assert 'optionGeneration' in s and 'root.postOnAnimation' in s
assert 'root.getHeight()*.70f' in s
assert 'glassSurface(32)' in s and 'optionGlass.setBackdropSource(null)' in s
assert 'homeSafe.bottom+dp(8)' in s
assert 'group.setClipToOutline(true)' in s and 'optionLine(group)' in s
assert 'new SpringAnimation' in sheet and 'content.canScrollVertically(-1)' in sheet
assert 'composerEngine' not in s and 'updateComposerExpansion' not in s
assert 'closeOptions(false,this::apiPage)' in s and 'SET_MODELS' in s
assert 'home_target_v1491' in s and 'Math.min(manualSource(),SourceLanguage.TRADITIONAL_CHINESE.ordinal())' in s
print('PASS combined sheet, keyboard gating, max height, separate glass layer, grouped rows, cleanup and model links (source checks)')
assert 'if(state==null)history.fresh()' in s and 'active_history' in s
assert 'welcome_completed' in s and 'GreetingDisplay.format(Greeting.now(),nickname())' in s
delete=s.split('private void confirmDeleteHistory',1)[1].split('private void drawerFooter',1)[0]
assert 'outline(cardColor,28,0)' in delete and 'openDrawer()' not in delete
print('PASS first launch, fresh cold-start session and rounded history deletion without reopening')
assert 'drawerGlass.setRefractionHeight(0f)' in s and 'drawerGlass.setEnableChromaticDispersion(false)' in s
assert 'new TranslationActivityIndicator' in s and 'addConversationRow(pendingOriginal,""' in s
assert 'chatStream.removeView(pendingIndicator)' in s
print('PASS blur-only drawer and animated pending indicator')

assert "tabs.setTabTitles" in s and "tabs.setOnTabSelected" in s and "tabs.setBackdropSource(null)" in s
assert s.count("optionSegments(new String[]") == 2
print("PASS native sliding LiquidGlassTabBar segments and lifecycle cleanup")

assert "交换原文和译文" not in s and "Button swap" not in s.split("private void buildLanguageOptions")[1].split("private boolean configuredManualApi")[0]
assert "OptionSwitchContent" in s and "setSegmentMode(true)" in s
motion=(base/"OptionSwitchContent.java").read_text();nav=(base/"NavigationChrome.java").read_text()
assert "requestDisallowInterceptTouchEvent(true)" in nav and "setGravity(Gravity.CENTER)" in nav
assert "setStartDelay(160)" in motion and "setDuration(220)" in motion and "heightMotion=null" in motion
print("PASS no swap shortcut, centered labels, gesture routing, interruptible content transition")
