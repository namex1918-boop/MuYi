"""Source-level checks for the stationary wallpaper and native View navigation."""
from pathlib import Path
root=Path(__file__).resolve().parents[1]
base=root/'app/src/main/java/com/mark/screenlingo'
activity=(base/'MainActivity.java').read_text()
nav=(base/'NavigationChrome.java').read_text()
assert 'root.addView(backdropHost,new FrameLayout.LayoutParams(-1,-1))' in activity
assert 'backdropHost.addView(shellColumn,new FrameLayout.LayoutParams(-1,-1))' in activity
assert 'body.setBackground(backgroundDrawable())' not in activity
assert 'root.setBackground(backgroundDrawable())' not in activity
assert 'preview.setBackground(backgroundDrawable())' in activity # independent wallpaper thumbnail
assert 'glass.setBackdropSource(backdropHost)' in activity
assert 'new BottomNavigationView' not in nav
assert 'backdropHost.addView(overlay' not in nav
assert 'glass.setEnableAdaptiveTint(true)' not in nav
assert 'GlassMaterial.CLEAR' in nav and '0x4DFFFFFF' in nav
assert 'drop.setEnableBackdropBlur(false)' in nav
assert 'glass.setEnableDynamicBackground(!reduced)' in activity
page=activity.split('private void showTranslate()',1)[1].split('private void styleEngineRow',1)[0]
assert page.index('addCaptureLanguageCard(content)') < page.index('start=button(') < page.index('翻译引擎') < page.index('翻译模式')
assert page.count('start=button(')==1 and 'stop=button(' not in page
assert 'if(CaptureService.running||starting)' in page and 'stopCapture();' in page
assert 'stopService(new Intent(this, CaptureService.class))' in activity
assert 'if(!locked())begin()' in page
assert '"开启第三方 API？"' in page and 'g.check(200+selectedEngine())' in page
assert '管理本地模型' in page
assert 'canStop||!busy' in activity
print('PASS stationary wallpaper, separate glass capture plane, native engine rows, single action and unchanged privacy gates (source checks)')
home=activity.split('private void showHome()',1)[1].split('private void requestOptions',1)[0]
assert 'attachComposer(manualInput,composerLanguage,manualButton,composerStatus,' in home and 'input.setMaxLines(' in home
assert 'Screen translation' not in home
assert 'root.addView(homeOverlay' in activity
assert 'new NavigationChrome(' not in activity
assert 'root.addView(drawerLayer' in activity
assert 'new ComposerContainer' in home
assert 'Gravity.BOTTOM|Gravity.CENTER_HORIZONTAL' in home
assert 'wallpaper_blur_v1481_migrated' in activity
actions=activity.split('private void addTranslationActions(',1)[1].split('private ImageButton translationAction',1)[0]
assert actions.count('R.drawable.ic_muyi_speak')==1 and 'if(!ManualLanguagePair.chinese(source))' in actions
assert 'speech().speak(pair[0]' in actions and 'newPlainText("译文",pair[1])' in actions
assert 'R.drawable.ic_muyi_retry' in actions and 'startManualTranslation(pair[0]' in actions
assert 'if(ManualLanguagePair.historyHasLanguagePair(pair))' in actions
assert '.setNegativeButton("取消",null).setPositiveButton("确认重试",(dialog,which)->translate.run())' in actions
assert 'history.replaceResult(retry,result,pendingSource,pendingTarget)' in activity
assert 'addPendingRow(true)' in activity
composer=(base/'ComposerContainer.java').read_text()
assert composer.index('content.measure(')<composer.index('surface.measure(')<composer.index('halo.measure(')
assert 'setMeasuredDimension(width,height)' in composer
assert 'glass.setBackdropSource(backdropHost)' in activity
about=activity.split('private void aboutPage()',1)[1].split('private void expandableHeader',1)[0]
assert 'old.setVisibility(View.GONE)' in about and 'details.setVisibility(View.GONE)' in about
assert about.count('button("检查更新",true)')==1
assert 'menuRow(links,"GitHub 仓库"' in about and 'menuRow(links,"发行版"' in about
assert 'SwitchCompat' in activity
print('PASS home panel and history accordion structure')
