# RVH Edu Platform Foundation 019

## Learning resources foundation

- Added authenticated curriculum catalogue endpoints for active frameworks and their levels, subjects and topics.
- Added a Uganda P1–P7, S1–S4 and S5–S6 structural scaffold; subject and topic lists are deliberately not invented and remain for verified curriculum import.
- Added workspace-scoped learning-resource listing with curriculum, type, audience and title filters.
- Added resource creation with curriculum-reference validation, initial Markdown version and audit event in one transaction.
- Added numbered resource revisions. A revision moves the resource back to draft so edited content is not silently republished, while the last published revision remains visible to learners until the new version is published.
- Added publishing restricted to workspace owner, school administrator and content editor roles; publishing records reviewer and timestamp.
- Added resource detail access rules and per-account workspace bookmarks.
- Added catalogue indexes and a composite workspace/resource key for bookmark tenant integrity.

## Resource types

Teacher notes, learner notes, schemes of work, lesson plans, exercises, question sets, marking guides, answer explanations and assessments.

## Not included yet

- Official Uganda curriculum subject/topic import. The existing schema is ready, but authoritative subject lists and syllabi must be imported from verified curriculum documents rather than guessed.
- File upload/storage, PDF/DOCX rendering, offline download queue and device cache management.
- Global platform-published content editorial workflow and review queue.
- Actual PostgreSQL migration execution and Android integration testing.
