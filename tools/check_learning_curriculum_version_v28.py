from pathlib import Path
s=Path('app/build.gradle.kts').read_text()
assert 'versionCode = 197' in s
assert 'versionName = "1.10.11"' in s
print('PASS Android versionName 1.10.11')
print('PASS Android versionCode 197')
