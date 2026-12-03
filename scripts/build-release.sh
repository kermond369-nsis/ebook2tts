#!/usr/bin/env bash
# build-release.sh —— 纯原生 Kotlin 单体正式包统一构建与验签脚本（零 Flutter / 零 .so 原生库）
#
# 用法：
#   scripts/build-release.sh [输出路径]
#
# 前置：app/key.properties 存在（本地手工维护；CI 注入 Secrets 后生成）。
set -euo pipefail
cd "$(dirname "$0")/.."

PROPS="app/key.properties"
[ -f "$PROPS" ] || { echo "缺少 $PROPS：正式包必须签名（此为有意设计，禁用无凭据构建）" >&2; exit 2; }

DEFAULT_OUT="app/build/outputs/apk/release/app-release.apk"
OUT="${1:-$DEFAULT_OUT}"

echo "::group::gradle :app:assembleRelease"
gradle :app:assembleRelease --no-daemon --stacktrace
echo "::endgroup::"

SRC="app/build/outputs/apk/release/app-release.apk"
test -f "$SRC"

python3 - "$SRC" "$OUT" <<'PY'
import os, re, shutil, subprocess, sys, zipfile

src, out = os.path.abspath(sys.argv[1]), os.path.abspath(sys.argv[2])
os.makedirs(os.path.dirname(out), exist_ok=True)
if src != out:
    shutil.copy2(src, out)

sdk = os.environ.get("ANDROID_HOME") or os.environ.get("ANDROID_SDK_ROOT") or ""
bt = os.path.join(sdk, "build-tools")
vers = sorted([d for d in os.listdir(bt)], key=lambda s: [int(x) for x in re.findall(r"\d+", s)]) if os.path.isdir(bt) else []
assert vers, "未找到 build-tools（需要 apksigner / aapt2）"
btd = os.path.join(bt, vers[-1])

v = subprocess.run([f"{btd}/apksigner", "verify", "--print-certs", out], capture_output=True, text=True)
assert v.returncode == 0, f"验签失败: {v.stderr or v.stdout}"

b = subprocess.run([f"{btd}/aapt2", "dump", "badging", out], capture_output=True, text=True).stdout
pkg = [l for l in b.splitlines() if l.startswith("package:")]
nat = [l for l in b.splitlines() if l.startswith("native-code")]
print("[核验]", pkg[0][:96] if pkg else "?")
print("[核验]", nat[0].strip() if nat else "native-code: none (全架构通用纯字节码 APK)")

dex_bytes = b""
so_names = []
entries = []
with zipfile.ZipFile(out) as zout:
    for it in zout.infolist():
        entries.append((it.filename, it.compress_size, it.file_size))
        if it.filename.startswith("classes") and it.filename.endswith(".dex"):
            dex_bytes += zout.read(it.filename)
        elif it.filename.endswith(".so"):
            so_names.append(it.filename)

assert not so_names, f"纯 Kotlin 重写包不得包含任何原生 .so 库: {so_names}"
assert b"Lcom/kermond/ebook2tts/engine/LocalTextToSpeechService;" in dex_bytes, "R8 丢失 LocalTextToSpeechService"
assert b"Lcom/kermond/ebook2tts/engine/SystemTtsBackend;" in dex_bytes, "R8 丢失 SystemTtsBackend"
assert b"Lcom/k2fsa/sherpa/" not in dex_bytes, "DEX 不得包含 Sherpa 残留"
assert b"Lio/flutter/" not in dex_bytes, "DEX 不得包含 Flutter 残留"
assert b"Lcom/tencent/mmkv/" not in dex_bytes, "DEX 不得包含 MMKV 残留"
assert b"Lokhttp3/" not in dex_bytes, "DEX 不得包含 OkHttp 残留"
assert b"Lcom/kermond/ebook2tts/engine/OnlineRoleRefiner;" not in dex_bytes, "DEX 不得包含已存档的 AI 角色精标类"
assert b"Lcom/kermond/ebook2tts/engine/RoleRegistry;" not in dex_bytes, "DEX 不得包含已存档的角色库类"
assert b"Lcom/kermond/ebook2tts/engine/PreviewPlayer;" not in dex_bytes, "DEX 不得包含已移除的应用内试听类"

print("[核验] R8 DEX 与零原生库守卫通过: 0 .so / LocalTextToSpeechService + SystemTtsBackend")
print(f"[完成] out={out} bytes={os.path.getsize(out)} entries={len(entries)}")
PY
