from pathlib import Path
s=(Path(__file__).resolve().parents[1]/'app/src/main/java/com/mark/screenlingo/MainActivity.java').read_text()
welcome=s.split('private void showWelcome()',1)[1].split('private void editNickname()',1)[0]
assert '暂时跳过' not in welcome and '请输入昵称' in welcome and '下一步' in welcome
assert 'addOfflineModelCard(content)' in welcome and '使用默认背景' in welcome and 'IMPORT_BACKGROUND' in welcome
assert 'getDownloadedModels(TranslateRemoteModel.class)' in s and 'RemoteModelManager.getInstance().download' in s
assert 'manualReady(manualEngine())' in s and 'engine==0&&!offlineReady(sourceIndex)' in s
manual=s.split('private void translateManual()',1)[1].split('private void closeManualEngines()',1)[0]
assert 'downloadModelIfNeeded' not in manual
assert 'R.drawable.ic_muyi_plus' in s and 'Button fresh=button' not in s
assert 'attachComposer(manualInput,composerLanguage,manualButton,composerStatus' in s and 'composerEngine' not in s
assert 'detail?R.drawable.ic_muyi_back' in s and 'backPages.removeLast()' in s and 'showPage(destination)' in s
assert 'addOfflineModelCard(content);gap(content,12);addAiSettings(content)' in s
print('PASS three-step onboarding, explicit model downloads, no implicit home download, single language selector and return navigation')

assert "欢迎使用幕译" in welcome and "R.drawable.ic_muyi_mark" in welcome
assert "SpectralCurtainView" not in s and "showWelcomeIntro" not in s
assert "composerLanguage.setBackgroundColor(Color.TRANSPARENT)" in s
print("PASS restored original three-step welcome, no shader opening or background chip")
