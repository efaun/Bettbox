#!/usr/bin/env fish

# Save the complete working tree (including ignored files) to a local
# `snapshots` branch, then return to the original branch and worktree state.

if not git rev-parse --show-toplevel >/dev/null 2>&1
    echo "错误：当前目录不在 Git 仓库中。" >&2
    exit 1
end

set -l original_branch (git branch --show-current)
if test -z "$original_branch"
    echo "错误：当前处于 detached HEAD；请先切换到一个分支。" >&2
    exit 1
end

set -l message
if test (count $argv) -gt 0
    set message (string join ' ' -- $argv)
else
    read -P "快照提交信息（留空使用时间）: " message
end
if test -z "$message"
    set message "snapshot: "(date '+%Y-%m-%d %H:%M:%S')
end

# Compare stash refs so an existing stash is never mistaken for this run's.
set -l stash_before (git rev-parse -q --verify refs/stash 2>/dev/null)
if test $status -gt 1
    echo "错误：无法读取 Git stash 状态。" >&2
    exit 1
end

git stash push --all -m "temporary snapshot transfer" -- . ':(exclude).codegraph/**'
or exit 1

set -l stash_after (git rev-parse -q --verify refs/stash 2>/dev/null)
set -l created_stash
if test -n "$stash_after"; and test "$stash_after" != "$stash_before"
    set created_stash $stash_after
end

if git show-ref --verify --quiet refs/heads/snapshots
    git switch snapshots
    or begin
        echo "切换快照分支失败；工作区内容仍保存在 stash 中。" >&2
        exit 1
    end
else
    git switch -c snapshots "$original_branch"
    or begin
        echo "创建快照分支失败；工作区内容仍保存在 stash 中。" >&2
        exit 1
    end
end

if test -n "$created_stash"
    git stash apply "$created_stash"
    or begin
        echo "应用工作区快照失败；stash 未删除，可用 'git stash list' 找回。" >&2
        exit 1
    end
end

git add --all --force -- . ':(exclude).codegraph/**'
or begin
    echo "暂存文件失败；工作区内容仍保存在 stash 中（若本次创建了 stash）。" >&2
    exit 1
end

git commit --allow-empty -m "$message"
or begin
    echo "提交失败；工作区内容仍保存在 stash 中（若本次创建了 stash）。" >&2
    exit 1
end

git switch "$original_branch"
or begin
    echo "快照已提交，但切回原分支失败。可手动执行：git switch '$original_branch'" >&2
    exit 1
end

if test -n "$created_stash"
    # It is still the newest stash; remove only the temporary entry we made.
    git stash drop stash@{0}
    or begin
        echo "已切回原分支，但临时 stash 未能删除；可在确认后手动清理。" >&2
        exit 1
    end
end

echo "快照已保存到 snapshots 分支：$message"
