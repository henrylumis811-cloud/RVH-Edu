# RVH Edu Platform Foundation — Checkpoint 031

## Teacher learning-material authoring

- Added a Create learning material action to the main RVH Edu Learning Library.
- Added curriculum-aware authoring selectors for framework, class/level, subject and optional topic.
- Added resource type, audience, title, Markdown body and version/change-note fields.
- Shows the authoring action only to workspace owners, school admins, teachers and content editors; the API still independently enforces write permission.
- Added Save draft flow using the existing workspace-scoped resource creation API.
- Added Submit for review flow: creates the draft, then submits its exact resource version to the existing review endpoint.
- Shows distinct feedback that a draft or review submission is not published to learners.
- Enforces HTTPS for authoring requests and performs network work off the UI thread.
- Preserves the existing published/offline Learning Library behavior.
- App version: 1.8.6 (versionCode 172).

## Verification

- Authoring source contract checks: 13/13.
- Curriculum navigation checks: 13/13.
- Curriculum version checks: run separately.
- Server contract suite: run separately; this checkpoint does not change server routes or migrations.
- Full Android Gradle build/device test and live PostgreSQL integration remain outstanding.

## Known limitation

This checkpoint creates new materials and can submit them for review. It does not yet provide a complete in-app draft list/editor for revising an existing resource after creation or responding to reviewer feedback. Attachments are also not yet part of the authoring form.
