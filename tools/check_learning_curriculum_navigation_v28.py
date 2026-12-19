from pathlib import Path
p=Path('app/src/main/java/com/henrylumis/rvhgrader/ui/LearningLibraryScreen.kt')
s=p.read_text()
checks={
 'curriculum framework endpoint':'/api/v1/curriculum/frameworks' in s,
 'framework structure endpoint':'/structure' in s and 'fetchCurriculum' in s,
 'framework selection':'selectedFramework' in s and 'frameworkMenu' in s,
 'class level selection':'selectedLevel' in s and 'levelMenu' in s,
 'subject selection':'selectedSubject' in s and 'subjectMenu' in s,
 'topic selection':'selectedTopic' in s and 'topicMenu' in s,
 'manifest framework identity':'item.optString("framework_id")' in s,
 'manifest level identity':'item.optString("level_id")' in s,
 'manifest subject identity':'item.optString("subject_id")' in s,
 'manifest topic identity':'item.optString("topic_id")' in s,
 'combined curriculum filtering':'matchesCurriculum' in s and 'matchesQuery && matchesFilter && matchesCurriculum' in s,
 'clear filters control':'Clear curriculum and search filters' in s,
 'HTTPS-only curriculum':'Curriculum browsing requires HTTPS.' in s,
}
for name,ok in checks.items(): print(('PASS' if ok else 'FAIL')+' '+name)
print(f'{sum(checks.values())}/{len(checks)} checks passed')
raise SystemExit(0 if all(checks.values()) else 1)
