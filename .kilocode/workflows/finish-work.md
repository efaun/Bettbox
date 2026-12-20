# Finish Work

Wrap up the current session: archive the active task (and any other completed-but-unarchived tasks the user wants to clean up) and record the session journal. Code commits are NOT done here — those happen in workflow Phase 3.4 before you invoke this command.

## Step 1: Survey current state

```bash
mise exec -- python3 ./.trellis/scripts/get_context.py --mode record
```

This prints:

- **My active tasks** — review whether any besides the current one are actually done (code merged, AC met) and should be archived this round.
- **Git status** — quick visual on what's dirty.
- **Recent commits** — you'll need their hashes in Step 5 for `--commit`.

If `--mode record` surfaces other completed tasks not tied to the current session, surface them to the user with a one-shot confirmation: "These N tasks look done — archive them too in this round? [y/N]". Default is no; the current task is considered for archive in Step 4 after the completion checks below.

## Step 2: Automatically capture development pitfalls — required every invocation

每次执行 Trellis Finish work，必须自动总结这次开发过程中遇到的坑并记入项目文档。

```bash
mise exec -- python3 ./.trellis/scripts/get_context.py --mode phase --step 3.3 --platform kilo
```

Execute workflow Phase 3.3's mandatory capture now, before dirty-path checks or archive. Do not wait for another user request or merely mention the rule:

- Review the current task's artifacts, actual changes, debugging evidence and test/build results; distinguish facts, hypotheses and deferred validation.
- Refresh **Development pitfalls** in existing `implement.md`, or `prd.md` for a PRD-only task. Each entry includes evidence, cause, fix/unresolved status and prevention/validation.
- Promote reusable lessons into relevant `.trellis/spec/` documents and update indexes when necessary. Do not duplicate transient logs across specs.
- With no task, include the summary in the normal Step 5 journal record without creating a task. Explicitly record **No new development pitfalls** if appropriate.
- Reuse accurate summaries idempotently; do not append duplicate lessons or create timestamp-only changes on repeated Finish work calls.
- Report written/reviewed documentation paths and unresolved checks. Capture does not authorize product changes, tool/device permission changes or new tests outside the user's scope.

New current-task code/spec changes from capture must return to workflow Phase 3.4. Finish work must not silently commit them. This repository ignores `*.md`; do not assume a written document was committed or force-add ignored files during Finish work.

## Step 3: Sanity check — classify dirty paths

Run:

```bash
git status --porcelain
```

Filter out paths under `.trellis/workspace/` and `.trellis/tasks/` — those are managed by `add_session.py` and `task.py archive` auto-commits and will appear dirty as part of this skill's own work.

For each remaining dirty path, decide whether it belongs to **the current task** or to **other parallel work** (e.g., another terminal window editing the same repo). Heuristics:

- Paths referenced in the current task's `prd.md` / `implement.jsonl` / `check.jsonl` → current task
- Paths in code areas matching the task's stated scope, or that you remember editing this session → current task
- Paths in unrelated areas you have no recollection of touching this session → other parallel work

Then route:

- **Any remaining path looks like current-task work** — bail out with:
  > "Working tree has uncommitted code changes from this task: `<list>`. Return to workflow Phase 3.4 to commit them before running `/trellis:finish-work`."

  Do NOT run `git commit` here. Do NOT prompt the user to commit. The user goes back to Phase 3.4 and the AI drives the batched commit there.
- **All remaining paths look unrelated** (other parallel-window work) — report them once and continue to Step 4:
  > "FYI, dirty files outside this task's scope — leaving them for the other window: `<list>`."
- **Genuinely unsure** — ask the user once: "Are `<list>` this task's work I forgot to commit, or another window's? (commit / ignore)" — then route per their answer.

## Step 4: Archive task(s)

```bash
mise exec -- python3 ./.trellis/scripts/task.py archive <task-name>
```

Archive the current task when its completion criteria are met, plus any extra tasks the user confirmed in Step 1. Do not silently archive incomplete work or mark unrun checks passed; explicitly surface deferred acceptance first. Each archive produces a `chore(task): archive ...` bookkeeping commit via the script.

If there is no active task and the user did not confirm any cleanup archives, skip this step.

## Step 5: Record session journal

```bash
mise exec -- python3 ./.trellis/scripts/add_session.py \
  --title "Session Title" \
  --commit "hash1,hash2" \
  --summary "Work summary and development-pitfall documentation"
```

Use the work-commit hashes produced in Phase 3.4 (visible in Step 1's `Recent commits` list, or via `git log --oneline`) for `--commit`. Do not include archive hashes from Step 4. Include the pitfalls documentation path, or the actual pitfalls/no-new-pitfalls summary for a session without a task. This produces a `chore: record journal` bookkeeping commit.

Final git log order: `<work commits from 3.4>` → `chore(task): archive ...` (one or more) → `chore: record journal`.
