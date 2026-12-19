#!/usr/bin/env python3
from pathlib import Path

root = Path(__file__).resolve().parents[1]
checks = {
    'error handler narrows unknown errors safely': (
        'server/src/app.ts',
        "app.setErrorHandler((error: unknown, request, reply)"),
    'error handler validates status code type': (
        'server/src/app.ts',
        "typeof candidateStatus === 'number'"),
    'auth password hashing uses callback-compatible Promise': (
        'server/src/routes/auth.ts',
        'scryptCallback(password, salt, 64, { N: 16384, r: 8, p: 1, maxmem: 64 * 1024 * 1024 },'),
    'invitation password hashing uses callback-compatible Promise': (
        'server/src/routes/school-invitations.ts',
        'scryptCallback(password, salt, 64, { N: 16384, r: 8, p: 1, maxmem: 64 * 1024 * 1024 },'),
    'grading band indexes are guarded under strict indexed access': (
        'server/src/routes/academic.ts',
        'sorted[i]!.minimumPercentage <= sorted[i - 1]!.maximumPercentage'),
    'content type handles string-array and missing header': (
        'server/src/routes/learning-resources.ts',
        "Array.isArray(contentTypeHeader) ? contentTypeHeader[0] ?? '' : contentTypeHeader ?? ''"),
}
failed = 0
for label, (relative, needle) in checks.items():
    content = (root / relative).read_text()
    ok = needle in content
    print(('PASS' if ok else 'FAIL') + ': ' + label)
    failed += not ok
print(f'{len(checks)-failed}/{len(checks)} passed')
raise SystemExit(1 if failed else 0)
