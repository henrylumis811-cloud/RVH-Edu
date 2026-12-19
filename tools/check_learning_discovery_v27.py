from pathlib import Path
p = Path('app/src/main/java/com/henrylumis/rvhgrader/ui/LearningLibraryScreen.kt')
s = p.read_text()
checks = {
    'search state': 'var searchQuery by remember { mutableStateOf("") }' in s,
    'search title matching': 'resource.title.contains(query, true)' in s,
    'search body matching': 'resource.body.contains(query, true)' in s,
    'bookmarks persisted per workspace': 'rvh_library_bookmarks_$workspaceId' in s and 'putStringSet("resource_ids", next)' in s,
    'bookmark filter': '"Bookmarked" -> resource.id in bookmarked' in s,
    'download filter': '"Downloaded" -> isSaved' in s,
    'update filter': '"Updates" -> hasOlderCopy && !isSaved' in s,
    'empty filtered state': 'No resources match this search or filter.' in s,
    'filter row scrolls on narrow screens': 'horizontalScroll(rememberScrollState())' in s,
    'server pagination retained': 'Load more resources' in s,
    'offline cache preserved': 'readCachedResource(context, workspaceId, resource.id, resource.version)' in s,
}
for name, ok in checks.items(): print(('PASS' if ok else 'FAIL') + ': ' + name)
print(f'{sum(checks.values())}/{len(checks)} checks passed')
raise SystemExit(0 if all(checks.values()) else 1)
