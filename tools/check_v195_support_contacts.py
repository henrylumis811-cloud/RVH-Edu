#!/usr/bin/env python3
from pathlib import Path
import sys
root = Path(__file__).resolve().parents[1]
gate = (root / 'app/src/main/java/com/henrylumis/rvhgrader/ui/PinGate.kt').read_text()
gradle = (root / 'app/build.gradle.kts').read_text()
workflow = (root / '.github/workflows/android-build.yml').read_text()
import re

version_code_match = re.search(r'versionCode\s*=\s*(\d+)', gradle)
version_name_match = re.search(r'versionName\s*=\s*"([^"]+)"', gradle)
version_code = int(version_code_match.group(1)) if version_code_match else -1
version_name = version_name_match.group(1) if version_name_match else ""

checks = {
    'WhatsApp support number is correct': 'wa.me/256786997653' in gate,
    'Telegram support number is correct': 'phone=256786997653' in gate,
    'support email is correct': 'mailto:henrylumis811@gmail.com' in gate and 'henrylumis811@gmail.com' in gate,
    'generated request is attached to support message': 'Please generate a recovery response for this request:' in gate and 'putExtra(Intent.EXTRA_TEXT, message)' in gate,
    'teacher must generate request before contact actions appear': 'recoveryRequest?.let { req ->' in gate and 'Generate recovery request' in gate,
    'WhatsApp and Telegram actions are exposed': 'Send request on WhatsApp' in gate and 'Send request on Telegram' in gate,
    'email support action is exposed': 'Send request by email' in gate,
    'missing messaging apps have safe fallback': 'Missing or disabled messaging apps must never crash the PIN gate.' in gate,
    # The V195 checker originally froze the app at 1.7.6 / 162. Later releases
    # legitimately advanced to 1.10.10 / 196; validate monotonic upgrade metadata
    # instead of requiring that obsolete exact version.
    'install-over version advanced': version_code > 159 and bool(version_name),
    'stable app ID retained': 'applicationId = "com.henrylumis.rvhedu"' in gradle,
    # Verify the teacher, recovery-admin and platform-admin release outputs using
    # the actual variable names used by the workflow (not the stale ADMIN_APK).
    'CI builds and verifies all APKs': (
        'gradle assembleRelease --no-daemon' in workflow
        and 'gradle :recovery-admin:assembleRelease --no-daemon' in workflow
        and 'gradle :admin-app:assembleRelease --no-daemon' in workflow
        and 'apksigner" verify --verbose "$APK"' in workflow
        and 'apksigner" verify --verbose "$RECOVERY_APK"' in workflow
        and 'apksigner" verify --verbose "$PLATFORM_ADMIN_APK"' in workflow
    ),
    'CI artifact matches current teacher version': (
        'RVHEdu-${APP_VERSION_NAME}-release.apk' in workflow
        and 'RVH Edu version: ${APP_VERSION_NAME}' in workflow
        and 'RVH Edu version code: ${APP_VERSION_CODE}' in workflow
        and 'path: release-artifacts/*' in workflow
    ),
}
for name, ok in checks.items():
    print(('PASS' if ok else 'FAIL') + ': ' + name)
print(f"{sum(checks.values())}/{len(checks)} passed")
sys.exit(0 if all(checks.values()) else 1)
