from pathlib import Path
import re
root = Path(__file__).resolve().parents[1]
log = (root/'app/src/main/assets/changelog.txt').read_text()
doc = (root/'README.md').read_text().split('## 更新日志\n',1)[1]
assert [l.removeprefix('### ') for l in doc.splitlines() if l] == [l for l in log.splitlines() if l]
versions = re.findall(r'^([0-9.]+) ·',log,re.M)
assert versions == ['2.1.2','2.1.1','2.1.0','2.0.1','2.0.0','1.4.9.3','1.4.9.2','1.4.9.1','1.4.9','1.4.8.1','1.4.8','1.4.7.2','1.4.7.1','1.4.7','1.4.6','1.4.5.1','1.4.5','1.4.4','1.4.3','1.4.2','1.4.1','1.4.0']+['1.3.'+str(i) for i in range(7,0,-1)]+['1.3','1.2','1.1']
assert "versionName '"+versions[0]+"'" in (root/'app/build.gradle').read_text()
assert 'CURRENT="'+versions[0]+'"' in (root/'app/src/main/java/com/mark/screenlingo/ReleaseCheck.java').read_text()
print('PASS',len(versions),'releases')
