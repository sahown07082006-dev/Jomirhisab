# Project Rules for Coding Agent

1. Shorthand trigger: If the user sends only a task ID (e.g. `T02`, `T03`), execute ONLY that task and stop.
2. Save tokens when reading: Read `PROGRESS.md` and ONLY the needed sections of `PLAN.md` (use line ranges or headings—do NOT read unrelated sections of `PLAN.md`). Read ONLY existing code files directly imported/needed by this task. Never scan the whole repo.
3. Task-to-Plan section guide:
   - T01: §5, §10 | T02: §3, §10 | T03: §2, §8, §10 | T04: §6, §7(Nav/Home), §10
   - T05: §6.5, §6.6, §10 | T06-T07: §3, §5, §6.7, §7, §10 | T08-T09: §4, §6.5, §7, §10
   - T10-T12: §4, §5, §7, §10 | T13-T14: §2, §7, §8, §10 | T15: §3.2, §7, §8, §10
   - T16: §7(Report), §9, §10 | T17: §6, §10 | T18: §9, §10
4. Modify/create ONLY files needed for this task. Do NOT refactor or touch unrelated code.
5. Think briefly. Output complete files without `...`. Do NOT run Gradle builds/tests unless asked.
6. Never add extra libraries, `INTERNET`, or storage permissions.
7. On finish: check `[x]` in `PROGRESS.md` + 1 short line listing the main created class/function names, then stop.
