from pathlib import Path

root = Path(__file__).resolve().parents[1]
screen = (root / 'app/src/main/java/com/henrylumis/rvhgrader/ui/LearningLibraryScreen.kt').read_text()
routes = (root / 'server/src/routes/learning-resources.ts').read_text()
checks = {
    'teacher workspace entry point': 'showDraftWorkspace = true' in screen and 'My materials' in screen,
    'workspace resource list API': '/api/v1/workspaces/$workspaceId/learning-resources' in screen,
    'resource detail retrieval': 'fetchDraftDetail' in screen and '/learning-resources/$resourceId' in screen,
    'draft body editing': 'Revised material (Markdown supported)' in screen,
    'versioned save endpoint': '/learning-resources/$resourceId/versions' in screen,
    'review resubmission endpoint': '/learning-resources/$resourceId/submit-review' in screen,
    'review feedback displayed': 'Reviewer feedback' in screen and 'review_note' in screen,
    'published version protection communicated': 'previously published version remains available' in screen,
    'list includes review metadata': 'v.review_status,v.review_note' in routes,
    'detail includes review metadata': 'v.review_status,v.review_note,v.submitted_at' in routes,
    'version creation blocks edits during review': 'current_version_is_under_review' in routes,
    'server version guard checks pending status': "review_status === 'pending'" in routes,
    'HTTPS enforced for editor requests': screen.count('base.startsWith("https://")') >= 3,
    'app version bumped': 'versionCode = 197' in (root / 'app/build.gradle.kts').read_text(),
}
for label, passed in checks.items():
    print(('PASS' if passed else 'FAIL') + ' ' + label)
print(f'\n{sum(checks.values())}/{len(checks)} checks passed')
raise SystemExit(0 if all(checks.values()) else 1)
