# 书声 · ebook2tts

> **v1.2.1** ｜ 作者 **Kermond** ｜ LICENSE **MIT** ｜ 包名 `com.kermond.ebook2tts`

纯原生 Kotlin 单进程 Android 系统朗读引擎，将多协议在线大模型语音合成与设备系统自带 TTS 自动兜底融合在同一服务中。仅生成一份 **零 `.so` 原生库** 的全架构通用 APK（约 `127 KiB`），任何支持切换系统 TTS 引擎的阅读软件（阅读 / Legado / 微信读书等）均可直接选用；**试听与默认引擎配置遵循 Android 原生方式，在系统「文字转语音」设置页完成**。

## 写在前面：绕了一大圈，从「大而全」回到 127 KiB 的一点故事

「书声」最初的起点其实很轻（`v0.1beta` 原型）：就是一个纯 Kotlin 写的小米 MiMo 系统 TTS 原型，顺带试探在本地做 `200K` 滚动文本缓存、说话人识别和后台大模型精标角色、按片段 `voicedesign` 演播有声小说。

很快，为了不依赖网络稳定性、流量成本和平台规则限制，胃口变大了——转而去追一个**「本地离线大模型（SherpaONNX）＋ 云端大模型多角色」二合一**的宏大方案。为了撑起这个构想，工程一路膨胀成 `:core` / `:engine` / `:app` 三模块、两套 Gradle、Flutter 界面壳、`:tts_service` 独立后台进程、MMKV 与 OkHttp。中间磕磕绊绊打磨了几十轮修复批，把单元测试堆到两三百条，硬生生啃下了 Release 包 JNI 回调防误裁、20 秒滑动窗口多镜像测速换源、长对白逗号软切（把 `205–230` 字长文首声等待从 `66–74 秒` 降到 `7–9 秒`）和 `400 MB+` 常驻内存闲置释放自愈等硬骨头。

但真正拿着真机一天天听下来，撞上了几堵工程技巧再花哨也绕不开的墙：

1. **端侧算力的物理瓶颈**：离线模型解压 `135–426 MB`、常驻内存超过 `400 MB`，安装包一度超过 `50 MB`。实测主推的 `kokoro-int8` 在默认 2 线程下合成实时率（RTF）只有 **`1.45–1.66×`（整体约 `1.55×`，合成比播放慢约 55%）**——只要长文连续朗读就必定抽干队列引发卡顿，在骁龙 845 这类旧机型上单句甚至超过 1 分钟，而听感依然偏平直、缺少自然语气。再看每台手机原本就内置的系统 TTS，单独背几十 MB 原生推理库做兜底实在得不偿失。
2. **系统 TTS 通道的天然边界**：Android 的 `TextToSpeechService` 每次只按**单句**被动收到纯文本，引擎看不到整章上下文，旁白里的人物设定很难积累；加上 `voicedesign` 无状态重采样会漂移、`voiceclone` 没有云端 `voice_id` 只能每句透传音频样本，“多角色 AI 造音色”在系统 TTS 通道里几乎触发不起来（这段实验代码已归档在 [`archive/ai-role-voice-design/`](archive/ai-role-voice-design/)，留给未来直接持有整书文本的新项目）。
3. **为妥协买单的技术债**：前面每一次功能叠加都留下一层壳与动态库。哪怕在 `v1.2.0` 彻底砍掉本地模型，安装包依然有 `8 MB`（Arm64）/ `22 MB`（Universal），跨进程同步还顺带让应用内运行日志长期变成空白。

走完这一大圈终于看清了边界：与其强求“本地+云端+多角色演播”的大而全，不如彻底收回拳头，把每天听书最真实的痛点解决干脆——**让任意阅读 App 稳稳用上多协议在线大模型 TTS；遇到弱网、断网或不想耗移动流量时，就地接回设备自带的系统 TTS**。

于是就有了 `v1.2.1` 这次彻底归零的纯原生 Kotlin 单进程重写：卸载整套 Flutter 壳与外部原生依赖，试听回归系统「文字转语音」原生入口，修好脱敏持久化运行日志，把最终产物收敛到 **`129,944 B`（`126.90 KiB`）、`0` 个 `.so`、全架构通用的单个 APK**。

它没按最初宏大的蓝图走成，但也不算失败——试过端侧极限、摸清协议边界、亲手清完技术债，最后干干净净只解决一个问题并把包体压到极致，也算给这段技术折腾画上一个踏实的句号、了却一桩心愿。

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
