from pathlib import Path

root = Path(__file__).resolve().parents[1]
screen = (root / "app/src/main/java/com/henrylumis/rvhgrader/ui/LearningLibraryScreen.kt").read_text()
gradle = (root / "app/build.gradle.kts").read_text()
checks = {
    "preview explicitly rethrows coroutine cancellation": "catch (cancelled: CancellationException)" in screen and "throw cancelled" in screen,
    "failed preview closes PDF renderer": "runCatching { renderer?.close() }" in screen,
    "failed preview closes file descriptor": "runCatching { descriptor?.close() }" in screen,
    "failed preview deletes temporary PDF": "tempFile?.delete()" in screen,
    "image dimensions are bounded": "bounds.outWidth in 1..100_000" in screen and "250_000_000L" in screen,
    "PDF page count is bounded": "pageCount in 1..5000" in screen,
    "existing HTTPS requirement remains": 'require(apiBase.startsWith("https://"))' in screen,
    "attachment SHA-256 verification remains": "digest.equals(asset.sha256, true)" in screen,
    "current app version is 1.10.11 build 197": 'versionCode = 197' in gradle and 'versionName = "1.10.11"' in gradle,
}
failed = [name for name, ok in checks.items() if not ok]
for name, ok in checks.items():
    print(("PASS " if ok else "FAIL ") + name)
if failed:
    raise SystemExit(f"{len(failed)} check(s) failed")
print(f"All {len(checks)} preview-safety checks passed.")
