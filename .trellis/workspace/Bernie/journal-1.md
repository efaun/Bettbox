# Journal - Bernie (Part 1)

> AI development session journal
> Started: 2026-12-15

---

## 2026-12-15 · 托管前置代理支持负载均衡组（规划完成）

**背景**：仓库实为 `efaun/Bettbox`（fork），`origin/main` 停在 2026-10-12，
真正最新在上游 `appshubcc/Bettbox`。已 `git remote add upstream` 并
`git reset --hard upstream/main`（`5ddc7f0f Release v1.20.4`），
本地 7 个自有提交已放弃（仍保留在 fork 的 `origin/main`）。
codegraph 已升到 v1.6.7 并全量重建索引（1,842 文件 / 40,546 节点）。

**结论（三层链路核实）**：
- Go 端 `core/nodes.go:311-332` 已支持**组名**作 `dialer-proxy`（`isGroup || proxyNames`），
  `dialerReach()` 防环；`core/hub.go:543` UDP 检查对组走 `group.Now()` 解包 →
  **运行时零改动**。
- 唯一缺口是 UI：`edit_node.dart:680` `fronts: [..._regions, ...nodeFronts]`。
- 脚本元数据通道是白名单：`plugins/code_forge/rust/src/script/mod.rs:283-308`
  `EXTRACT_OPTIONS` 只回传 `options/icons/policyGroupOptions/nodeRegions`。

**产出任务**：`.trellis/tasks/12-15-managed-front-loadbalance/`（status=planning）
- `prd.md` — 需求 R1-R5 + 验收 A1-A7
- `design.md` — **方案 A（脚本声明 `Compatible_With_Bettbox.frontGroups`，
  改 Rust 常量 + record + UI，已选定）** 与 **方案 B（读
  `currentGroupsStateProvider` 的 LoadBalance 组，零 Rust 改动，备选）**
- `implement.md` — 6 阶段清单、验证命令、回滚点、方案 B 快速路径
- `implement.jsonl` / `check.jsonl` — spec 清单（已 validate 通过）

**下一步**：由另一个 AI 会话执行（`task.py start` → Phase 2）。
本次会话只做规划，未改任何业务代码。


## Session 1: 方案 C 任意策略组与 Android 定制构建
<!-- trellis-session: v=2 fp=0af1b9f2117b9d90 -->

**Date**: 2026-12-15
**Task**: 方案 C 任意策略组与 Android 定制构建
**Branch**: `custom/managed-front-groups`

### Summary

完成托管模式任意策略组支持、个人 Android 签名与 com.bernie.bettbox 共存包名配置；推送并触发 Android-only 构建，arm64-v8a 与 standard arm64-v8a 构建成功。归档了 12-15-managed-front-loadbalance 任务；Android universal 因 GitHub Actions NDK 安装失败而未完成，后续需修复 NDK 安装校验。

### Git Commits

| Hash | Message |
|------|---------|
| `728561ea` | feat: support arbitrary managed front groups |
| `20030835` | build(android): use custom application id for fork |
| `8f0fd0da` | ci: limit fork builds to Android temporarily |
| `66a0c787` | ci: use Android-only matrix temporarily |

### Status

[OK] **Completed**


## Session 2: 无障碍与 Shizuku 保活及全平台 CI
<!-- trellis-session: v=2 fp=ecd7cb0b2a5c7055 -->

**Date**: 2026-12-15
**Task**: 无障碍与 Shizuku 保活及全平台 CI
**Branch**: `custom/managed-front-groups`

### Summary

完成 Android 无障碍服务与 Shizuku UserService 看门狗实现，修复 AIDL 事务编号和 Kotlin 类型推断问题；恢复全平台 GitHub Actions 矩阵，增加 Android Maven 镜像切换与重试；通过 GitHub Actions 验证 Android 多数矩阵构建成功，并定位过 Maven Central 429 限流。Flutter 定向分析、Trellis 校验和 XML 检查通过；Android 本地构建受依赖网络限制。已归档无障碍调研与组合实现任务。工作区保留未跟踪 scripts/git-snapshot.fish，未纳入本轮。

### Git Commits

| Hash | Message |
|------|---------|
| `abe8e634` | feat: add Android keep-alive and restore full CI matrix |
| `30ea17b4` | fix: use automatic AIDL transaction ids |
| `cfb64cfa` | fix: annotate keep-alive callback types |
| `3d10931e` | ci: retry Android builds across Maven mirrors |
| `42018c05` | ci: 增加 Android Maven 镜像重试 |

### Status

[OK] **Completed**


## Session 3: Shizuku 看门狗与 Android CI 构建
<!-- trellis-session: v=2 fp=3d133d43f8d5d864 -->

**Date**: 2026-12-16
**Task**: Shizuku 看门狗与 Android CI 构建
**Branch**: `custom/managed-front-groups`

### Summary

完成并推送 Shizuku 看门狗与权限兼容性修复、UserService 版本更新、Android NDK/Clang 修复、Debug arm64 限制、bypassDomain null 兼容及 standard 构建相关更改；Android CI 运行 49618735365 尚在进行中。归档已完成的 Bootstrap Guidelines 任务。

### Git Commits

| Hash | Message |
|------|---------|
| `50936400` | 快照：测试2 |
| `3d10931e` | ci: retry Android builds across Maven mirrors |
| `cfb64cfa` | fix: annotate keep-alive callback types |
| `30ea17b4` | fix: use automatic AIDL transaction ids |
| `abe8e634` | feat: add Android keep-alive and restore full CI matrix |

### Status

[OK] **Completed**


## Session 4: 合并 v1.20.5-pre1 并验证托管覆写兼容性
<!-- trellis-session: v=2 fp=9dbc1b67ea904503 -->

**Date**: 2026-12-16
**Task**: 合并 v1.20.5-pre1 并验证托管覆写兼容性
**Branch**: `custom/managed-front-groups`

### Summary

合并 upstream v1.20.5-pre1 到 custom/managed-front-groups；保留托管前置组、脚本节点和 KeepAlive 定制逻辑，修复 VPN 权限缺失时清理 KeepAlive 状态；记录 mise/WSL Android standard 构建、合并和测试避坑；ARM64 standard release 构建成功并确认 APK 保留 KeepAliveAccessibilityService；推送 origin 并触发 GitHub Actions 运行 49645511415。工作区中的 guize.txt、peizhi-bak 配置备份和 tuoguan.js 保留未提交。

### Git Commits

| Hash | Message |
|------|---------|
| `3f3f4887` | ci: mirror Kotlin dependencies in included Gradle builds |
| `b962af82` | Merge tag 'v1.20.5-pre1' into custom/managed-front-groups |
| `13c7e7a8` | fix: stop keepalive after VPN permission loss |

### Status

[OK] **Completed**


## Session 5: 独立看门狗本地日志与设备验证
<!-- trellis-session: v=2 fp=63ad6e735c7e0630 -->

**Date**: 2026-12-18
**Task**: 独立看门狗本地日志与设备验证
**Branch**: `custom/managed-front-groups`

### Summary

实现 Shizuku 独立看门狗本地诊断日志、周期检查事件和有限轮转；本地签名 release 安装至主用户 com.bernie.bettbox。排查发现升级后旧 shell 看门狗因复用 marker 未替换，手动关闭/开启后新脚本启动，手机 Download/Bettbox/keepalive.log 中验证周期追加约 31 秒。主进程被杀后追加及轮转边界仍未实际测试。提交 ded6e35e。

### Git Commits

| Hash | Message |
|------|---------|
| `ded6e35e` | feat: persist Shizuku watchdog diagnostics |

### Status

[OK] **Completed**


## Session 6: 合并上游 v1.20.5 并构建安装定制 Release APK
<!-- trellis-session: v=2 fp=257b834fb2d4d76b -->

**Date**: 2026-12-19
**Task**: 合并上游 v1.20.5 并构建安装定制 Release APK
**Branch**: `custom/managed-front-groups`

### Summary

将 upstream/main 最新提交 1424c808 (Release v1.20.5) 合并到 custom/managed-front-groups，解决 core/Mihomo 与 Flutter 冲突，替换失效本地化键并运行 dart analyze 与 Go 定向测试。构建 com.bernie.bettbox 定制 Release APK（1.20.5+2026121801，arm64），校验签名后更新安装到 Samsung S22 Ultra 并启动验证。补充 Android Release 构建与增量缓存指南到 Trellis 文档及 README，归档 3 个已完成任务。

### Main Changes

- 合并 upstream/main 1424c808 到 custom/managed-front-groups
- 解决冲突并修正 smartGroupType 本地化键引用
- 补充 Android Release 构建与增量缓存的 Trellis/README 文档

### Git Commits

| Hash | Message |
|------|---------|
| `e67a33aa` | Merge remote-tracking branch 'upstream/main' into HEAD |
| `f586456d` | Add Android release build guidance |

### Testing

- [OK] mise exec -- dart analyze（通过，仅有既有冗余导入提示）
- [OK] Go 定向测试：common/net、tunnel、listener/sing 等通过；全量测试存在已知环境/断言失败
- [OK] APK 核验：包名 com.bernie.bettbox、versionCode 2026121801、arm64-v8a、签名 SHA-256 592a378d... 与设备一致；安装启动成功

### Status

[OK] **Completed**

### Next Steps

- 若需继续增量构建，避免清理 Flutter/Gradle/Cargo/Pub 缓存；网络不稳时确保依赖已缓存


## Session 7: 修复看门狗恢复与 Shizuku+ 兼容性
<!-- trellis-session: v=2 fp=e14ae5e7318ebf29 -->

**Date**: 2026-12-21
**Task**: 修复看门狗恢复与 Shizuku+ 兼容性

### Summary

修复 Shizuku 看门狗恢复逻辑与 Shizuku+ 兼容性：移除固定 UID 门禁，改为 API>=12、Binder 与授权检查；增加三态状态查询、会话/停止意图持久化、受保护 START 恢复、脚本与 UserService 版本联动替换及历史退出诊断。13 项回归测试通过，ARM64 Standard Debug/Release 构建成功，Release APK 已校验签名并覆盖安装 user 0。按 Finish work 规则把[REDACTED]记入任务文档与 .trellis/spec/backend/quality-guidelines.md，并确认后续 Finish work 必做该步骤。真机进程被杀恢复与全量 Lint 仍待处理（Lint 受插件测试依赖缓存缺失阻塞）。

### Git Commits

| Hash | Message |
|------|---------|
| `eb855a73` | 已合并最新代码，等待保活日志 |
| `157d559a` | 准备调整看门狗方案。 |
| `7a9adf20` | 修复看门狗恢复与 Shizuku+ 兼容性 |

### Status

[OK] **Completed**


## Session 8: 增强看门狗诊断与状态加载占位
<!-- trellis-session: v=2 fp=e5a6f4c8dc703508 -->

**Date**: 2026-12-23
**Task**: 增强看门狗诊断与状态加载占位

### Summary

完成 Watchdog v8 incident 诊断日志、系统证据采集、退出字段增强、恢复来源归因及 Flutter 看门狗状态加载占位；17 项 keep-alive 回归、Kotlin 编译和 Flutter 静态分析通过，lint 仍受 6 个既有无关错误阻塞，live kill/recovery 验收未执行。坑点已记录于归档任务 implement.md 和 .trellis/spec/backend/quality-guidelines.md：dumpsys 行尾解析、bounded logcat 上下文过滤、Kotlin 脱敏替换、lint 阻塞边界及敏感历史清理须枚举所有 refs。

### Git Commits

| Hash | Message |
|------|---------|
| `ee9ac8e7` | 增强看门狗诊断与加载占位 |
| `93ddb7d2` | 记录看门狗诊断开发坑点 |

### Status

[OK] **Completed**


## Session 9: 完成看门狗恢复归因日志与 Release 签名安装
<!-- trellis-session: v=2 fp=2a48e9f3f2b40ba8 -->

**Date**: 2026-12-23
**Task**: 完成看门狗恢复归因日志与 Release 签名安装

### Summary

完成看门狗历史退出归因日志与回归测试，19 项测试通过；构建并安装 ARM64 Standard Release 到 user 0；为 GitHub Actions 配置固定 Release 签名 Secrets。Finish work 坑点已记录并推广至 .trellis/spec/guides/environment-and-build-pitfalls.md：CI Release 可能使用 Debug fallback 签名，必须独立核验构建类型、ABI、包名、签名和 Android user。当前未完成真实进程杀死/低内存注入验证，:app:lintDebug 仍有 6 个既有错误。当前无活动任务，跳过归档。

### Git Commits

| Hash | Message |
|------|---------|
| `15492506` | 增强看门狗历史退出归因日志 |
| `65a3f4f0` | 记录 Android Release 签名配置规范 |

### Status

[OK] **Completed**
