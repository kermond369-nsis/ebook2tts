# 书声 · ebook2tts

> **v1.2.1** ｜ 作者 **Kermond** ｜ LICENSE **MIT** ｜ 包名 `com.kermond.ebook2tts`

纯原生 Kotlin 单进程 Android 系统朗读引擎，将多协议在线大模型语音合成与设备系统自带 TTS 自动兜底融合在同一服务中。仅生成一份 **零 `.so` 原生库** 的全架构通用 APK（约 `127 KiB`），任何支持切换系统 TTS 引擎的阅读软件（阅读 / Legado / 微信读书等）均可直接选用；**试听与默认引擎配置遵循 Android 原生方式，在系统「文字转语音」设置页完成**。

```mermaid
flowchart TB
    R["阅读软件 / 系统「文字转语音」设置试听<br/>阅读 / Legado / Android TTS Settings"]
    E["书声 · LocalTextToSpeechService<br/>单进程纯 Kotlin 系统 TTS 服务"]
    O["在线多协议合成（优先）<br/>小米 MiMo / OpenAI 兼容 / 自定义 HTTP<br/>（HttpURLConnection + MediaCodec + Sonic 变速）"]
    S["系统自带 TTS（弱网 / 离线兜底）<br/>自动优选或指定设备内置 TTS（硬性排除自身防递归）"]

    R -->|"标准 android.speech.tts 协议"| E
    E -->|"开启在线且网络可用"| O
    E -->|"未开在线 / 弱网超时 / 断网 / 蜂窝限制"| S
```

## 核心特性

| 维度 | 说明 |
|---|---|
| 纯原生 Kotlin 极简架构 | 单套 Gradle（`:core` + `:app`）+ AGP 9.0.1 内置 Kotlin + Android 原生 View UI；网络与配置分别采用标准库 `HttpURLConnection` 与 `SharedPreferences`，运行时仅依赖 `media3-common` 提供 WSOLA 时域变速（`SonicAudioProcessor`） |
| 零原生 `.so` 通用单包 | 纯 ART 字节码（`classes.dex`）与资源打包，无需区分 `arm64-v8a` / `armeabi-v7a` / `x86_64`，单包适配所有 Android 8.1+（`minSdk 27`）设备 |
| 三协议在线合成 | 小米 MiMo（`mimo-v2.5-tts`，SSE 流式 PCM16 + 8 款官方预置音色）、OpenAI `/v1/audio/speech` 兼容、自定义 HTTP JSON 模板（支持 PCM / WAV / MP3 / AAC） |
| 弱网系统 TTS 兜底 | 可配首包硬超时（`4/6/8/12 秒` 档位 + 手动输入 `2–30 秒` 含小数）与连续失败短时熔断；超时、断网或移动网络未授权时自动切换系统 TTS，并通过 `StreamingPcmResampler` 对齐采样率 |
| 原生系统试听与接入 | 完整实现 `CheckTtsDataActivity` / `GetSampleTextActivity` / `InstallTtsDataActivity` / `LocalTextToSpeechService`，在系统「文字转语音」设置页试听并设为默认引擎 |
| 持久化诊断日志 | 统一引擎与配置事件，自动脱敏密钥后写入 `filesDir/runtime.log`（超过 64 KB 自动裁剪保留最近 200 条），诊断页支持实时刷新、复制与清空 |
| 三页轻量界面 | 顶部状态栏与诊断入口 + 底部「首页 / 在线 / 设置」三页；另设独立「诊断与日志」「在线朗读免责声明」页 |

> **跨版本升级提示**：由 `v1.2.0` 及更早版本覆盖安装至 `v1.2.1` 可直接保留系统 TTS 默认选择；因配置存储改用 Android 原生 `SharedPreferences`，首次升级后需重新填写并保存一次在线 API Key。

## 构建与测试

```bash
# 运行 JVM 单元测试（:core 纯逻辑 + :app 引擎测试）
gradle :core:test :app:testDebugUnitTest --no-daemon

# 构建调试包
gradle :app:assembleDebug

# 构建并验签正式通用发布包（需提供 app/key.properties）
bash scripts/build-release.sh
```
