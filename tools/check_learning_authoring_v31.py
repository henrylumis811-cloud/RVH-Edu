from pathlib import Path
p=Path('app/src/main/java/com/henrylumis/rvhgrader/ui/LearningLibraryScreen.kt')
s=p.read_text()
checks={
 'authoring entry point':'Create learning material' in s and 'showAuthoring = true' in s,
 'authoring action role-gated':'if (canAuthor)' in s and 'canAuthor: Boolean = false' in s,
 'workspace role passed from account':'canAuthor = state.workspaces.firstOrNull' in Path('app/src/main/java/com/henrylumis/rvhgrader/ui/CentralAccountScreen.kt').read_text(),
 'curriculum framework selector':'AuthoringDropdown("Curriculum"' in s,
 'subject required':'subjectId.isNotBlank()' in s,
 'optional level and topic':'levelId.isNotBlank()' in s and 'topicId.isNotBlank()' in s,
 'resource type and audience':'"teacher_notes"' in s and '"both" to "Teachers and learners"' in s,
 'draft creation API':'/api/v1/workspaces/$workspaceId/learning-resources' in s and 'requestMethod = "POST"' in s,
 'review submission API':'/submit-review' in s,
 'HTTPS enforced':'RVH Central must use HTTPS.' in s,
 'clear distinction draft vs published':'not yet published' in s and 'not published yet' in s,
 'background coroutine network calls':'withContext(Dispatchers.IO) { createLearningResource' in s,
 'version updated':'versionCode = 197' in Path('app/build.gradle.kts').read_text() and 'versionName = "1.10.11"' in Path('app/build.gradle.kts').read_text(),
}
for name,ok in checks.items(): print(('PASS' if ok else 'FAIL')+' '+name)
print(f'{sum(checks.values())}/{len(checks)} checks passed')
raise SystemExit(0 if all(checks.values()) else 1)
