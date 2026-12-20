<!-- TRELLIS:START -->
# Trellis Instructions

These instructions are for AI assistants working in this project.

This project is managed by Trellis. The working knowledge you need lives under `.trellis/`:

- `.trellis/workflow.md` — development phases, when to create tasks, skill routing
- `.trellis/spec/` — package- and layer-scoped coding guidelines (read before writing code in a given layer)
- `.trellis/workspace/` — per-developer journals and session traces
- `.trellis/tasks/` — active and archived tasks (PRDs, research, jsonl context)

If a Trellis command is available on your platform (e.g. `/trellis:finish-work`, `/trellis:continue`), prefer it over manual steps. Not every platform exposes every command.

If you're using Codex or another agent-capable tool, additional project-scoped helpers may live in:
- `.agents/skills/` — reusable Trellis skills
- `.codex/agents/` — optional custom subagents

Managed by Trellis. Edits outside this block are preserved; edits inside may be overwritten by a future `trellis update`.

<!-- TRELLIS:END -->

## Project Finish-work Rule

每次执行 Finish work，必须自动总结这次开发过程中遇到的坑并记入项目文档。

- Apply `.trellis/workflow.md` Phase 3.3 pitfalls capture on every `/finish-work` or `/trellis:finish-work` invocation, before dirty-tree checks, archive or journal completion. Do not wait for another request to document lessons.
- Record evidence, cause, fix/unresolved status and prevention in the current task's existing document; promote reusable contracts into `.trellis/spec/`. With no task, include the summary in the normal session journal. If nothing new was learned, say so explicitly rather than inventing a pitfall.
- Refresh summaries idempotently; do not append duplicate lessons or create timestamp-only changes on repeated calls.
- Code/spec commits remain Phase 3.4 work, not Finish work. If capture reveals changes needing a commit, return to Phase 3.4; do not silently commit or archive incomplete work.
