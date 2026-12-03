# 书声 · ebook2tts

> **v1.3.0（纯原生 Kotlin 极简重构）** ｜ 作者 **Kermond** ｜ LICENSE **MIT** ｜ 包名 `com.kermond.ebook2tts`

把「多协议在线大模型 TTS」与「系统自带 TTS 自动兜底」合成为**一个极简纯原生 Android 系统朗读引擎**：零 Flutter、零 Compose、零 OkHttp、零 MMKV、**零 `.so` 原生库**；一份通用包适配所有 Android 架构，任何支持「选择 TTS 引擎」的阅读软件（阅读 / Legado / 微信读书等）都能直接朗读；**试听与默认引擎选择遵循 Android 原生方式，直接在系统「文字转语音」设置页面完成**。

```mermaid
flowchart TB
    R["阅读软件 / 系统 TTS 设置试听<br/>阅读 / Legado / Android TTS Settings"]
    E["书声 · LocalTextToSpeechService<br/>单进程纯 Kotlin 引擎"]
    O["在线多引擎（优先）<br/>小米 MiMo / OpenAI 兼容 / 自定义 HTTP<br/>（标准 HttpURLConnection + MediaCodec）"]
    S["系统自带 TTS（弱网兜底）<br/>自动优选或指定系统内置引擎（硬性排除自身防递归）"]

    R -->|"标准 android.speech.tts 协议"| E
    E -->|"开启在线且网络可用"| O
    E -->|"未开在线 / 弱网超时 / 断网 / 蜂窝限制"| S
```

## 架构特点

| 维度 | 说明 |
|---|---|
| 极简原生技术栈 | 单套 Gradle（`:core` + `:app`）+ AGP 9.0.1 内置 Kotlin + Android 原生 View UI；Runtime 仅依赖 `media3-common` 提供的 WSOLA 时域变速处理器（`SonicAudioProcessor`） |
| 零原生 `.so` | 纯 DEX + 资源打包，无需区分 Arm64 / Arm32 / x86_64，单份通用安装包覆盖全部机型 |
| 三协议在线合成 | 小米 MiMo（`mimo-v2.5-tts`，SSE 流式 PCM16 + 8 款官方预置音色）、OpenAI `/v1/audio/speech` 兼容、自定义 HTTP JSON 模板 |
| 弱网系统兜底 | 可配首包硬超时（`4/6/8/12 秒` 档位 + 手动输入 `2–30 秒` 含小数）+ 连续失败短时熔断，超时、断网或蜂窝未授权时无缝切回设备系统 TTS，并通过 `StreamingPcmResampler` 自动对齐采样率 |
| 试听与接入规范 | 完整实现 `CheckTtsDataActivity` / `GetSampleTextActivity` / `InstallTtsDataActivity` / `LocalTextToSpeechService`，在系统「文字转语音」设置页直接试听并设为默认；覆盖升级保留系统勾选（注：`v1.3.0` 起改用 `SharedPreferences` 存储，由旧版跨代升级首次需重填密钥） |
| 持久化诊断日志 | 修复旧版跨进程隔离导致的日志空白问题：引擎与配置事件统一脱敏写入环形缓冲并持久化到 `filesDir/runtime.log`，诊断页支持实时查看、复制与清空 |
| 三页极简界面 | 顶部实时状态与诊断入口 + 底部「首页 / 在线 / 设置」三页；外加独立「诊断与日志」「免责声明」页 |

## 构建与测试

```bash
# 运行 JVM 单元测试（:core 纯逻辑 + :app 引擎 MockWebServer / 日志测试）
gradle :core:test :app:testDebugUnitTest --no-daemon

# 构建调试包
gradle :app:assembleDebug

# 构建并验签正式发布包（需提供 app/key.properties）
bash scripts/build-release.sh
```
