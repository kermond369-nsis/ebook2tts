# AI 角色造音色（已存档，不参与编译）

存档自分支 `refactor/online-system-fallback` 的提交 `f704774`。本目录不在任何 Gradle 源码根下，不会进入安装包。

## 功能简述
- `core/OnlineRole.kt`：角色档案 `RoleVoiceDesign`、限频/限量策略 `OnlineRolePolicy`、逐段出参 `OnlineSegmentPlanner`（命中档案即切到 `mimo-v2.5-tts-voicedesign`）、精标提示词 `RoleRefinePrompt`。
- `engine/RoleRegistry.kt` / `RoleRegistryCodec.kt`：角色库（MMKV 单键 JSON）、候选与文本摘录缓存。
- `engine/OnlineRoleRefiner.kt`：主进程后台调用文本 LLM 提炼角色档案。

## 存档原因
1. 系统 TTS 通道逐句流式下发，引擎看不到上下文，说话人正则只能命中少数「人名+言说动词+冒号」句式，旁白里的人物设定几乎写不进摘录缓存。
2. `mimo-v2.5-tts-voicedesign` 无状态采样，同一描述词跨请求音色会漂移，且不接受 `audio.voice`。
3. 精标线程只在主进程运行；用外部阅读器听书时主进程常被冻结，档案库长期为空，实际几乎不触发。

## 恢复方式
- 把本目录文件按原路径放回 `core/` 与 `engine/` 对应源码目录，并恢复调用点（`SynthesisCoordinator`、`PreviewPlayer`、`OnlineRouter`、`ConfigStore`、`EngineApp`、`EngineBridgePlugin` 及 Flutter 侧开关）；
- 或使用 `git show f704774:<原路径>` 取回原文件，`git diff f704774..HEAD` 查看全部调用点改动。

## 后续方向（备忘）
- 全局风格指令 + 固定预置音色；
- 「设计 → 克隆」：用 voicedesign 抽卡定妆音频，之后走 `mimo-v2.5-tts-voiceclone` 稳定继承（需评估每次请求透传样本带来的蜂窝流量，建议仅 Wi‑Fi 启用）。
