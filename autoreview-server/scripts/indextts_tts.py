#!/usr/bin/env python3
"""IndexTTS 调用脚本 - 语音合成、音色上传/删除/列表
用法:
  python indextts_tts.py <command> <args...>

Commands:
  voices <api_base>
  generate <output.wav> <api_base> <voice_id> <text> [speed]
  prepare-upload <api_base> <audio_file> <name>   - 自动转 16kHz mono WAV → 上传 (输出 JSON)
  delete <api_base> <voice_id>                    - 删除音色
  health <api_base>
"""
import sys, json, os, subprocess, tempfile
import requests

FFMPEG = r"C:\Users\ZY\AppData\Roaming\TRAE SOLO CN\ModularData\ai-agent\vm\tools\app\ffmpeg\ffmpeg.exe"

if len(sys.argv) < 2:
    print("Usage: indextts_tts.py <command> <args>")
    sys.exit(1)

cmd = sys.argv[1]

if cmd == "voices":
    api_base = sys.argv[2] if len(sys.argv) > 2 else "http://127.0.0.1:7866"
    try:
        r = requests.get(f"{api_base}/v1/audio/voices", timeout=10)
        r.raise_for_status()
        data = r.json()
        voices = [{"id": v["id"], "name": v.get("name", v["id"])} for v in data.get("data", [])]
        print(json.dumps(voices, ensure_ascii=False))
    except Exception as e:
        print(f"ERROR: {e}", file=sys.stderr)
        sys.exit(1)

elif cmd == "generate":
    if len(sys.argv) < 6:
        print("Usage: indextts_tts.py generate <output.wav> <api_base> <voice_id> <text> [speed]")
        sys.exit(1)
    output, api_base, voice_id, text = sys.argv[2], sys.argv[3], sys.argv[4], sys.argv[5]
    speed = float(sys.argv[6]) if len(sys.argv) > 6 else 1.0

    try:
        r = requests.post(f"{api_base}/v1/audio/speech",
            json={"model": "indextts-2", "input": text, "id": voice_id,
                  "speed": speed, "response_format": "wav"},
            timeout=300)
        r.raise_for_status()
        with open(output, "wb") as f:
            f.write(r.content)
        print(f"OK: {output}")
    except Exception as e:
        print(f"ERROR: {e}", file=sys.stderr)
        sys.exit(1)

elif cmd == "prepare-upload":
    if len(sys.argv) < 5:
        print("Usage: indextts_tts.py prepare-upload <api_base> <audio_file> <name>")
        sys.exit(1)
    api_base, audio_file, name = sys.argv[2], sys.argv[3], sys.argv[4]

    try:
        # 1. 用 ffmpeg 统一转成 16kHz 单声道 s16le WAV
        converted = audio_file + ".idxconv.wav"
        subprocess.run([FFMPEG, "-y", "-i", audio_file,
            "-ac", "1", "-ar", "16000", "-sample_fmt", "s16",
            "-af", "silenceremove=start_periods=1:start_duration=1:start_threshold=-50dB",  # trim leading silence
            converted],
            capture_output=True, check=True)

        # 2. 截取前 12 秒（IndexTTS 参考音频不宜过长）
        trimmed = audio_file + ".idxtrim.wav"
        result = subprocess.run([FFMPEG, "-y", "-i", converted,
            "-t", "12", "-c", "copy", trimmed],
            capture_output=True)

        # 如果截取成功用截取版，否则用完整版
        use_file = trimmed
        if result.returncode != 0:
            use_file = converted

        # 3. 上传到 IndexTTS
        with open(use_file, "rb") as f:
            r = requests.post(f"{api_base}/v1/audio/voices",
                files={"file": (name + ".wav", f, "audio/wav")},
                data={"name": name}, timeout=30)
            r.raise_for_status()
            result = r.json()

        # 4. 清理临时文件
        for tmp in [converted, trimmed]:
            try: os.remove(tmp)
            except: pass

        voice_id = result.get("id", "")
        print(json.dumps({"status": "ok", "voice_id": voice_id, "name": name}, ensure_ascii=False))

    except Exception as e:
        print(f"ERROR: {e}", file=sys.stderr)
        sys.exit(1)

elif cmd == "delete":
    if len(sys.argv) < 4:
        print("Usage: indextts_tts.py delete <api_base> <voice_id>")
        sys.exit(1)
    api_base, voice_id = sys.argv[2], sys.argv[3]

    try:
        r = requests.delete(f"{api_base}/v1/audio/voices/{voice_id}", timeout=10)
        r.raise_for_status()
        print(json.dumps({"status": "ok", "message": f"Deleted {voice_id}"}))
    except Exception as e:
        print(f"ERROR: {e}", file=sys.stderr)
        sys.exit(1)

elif cmd == "upload":
    # 原始上传（不转换格式，用于预转换好的文件）
    if len(sys.argv) < 4:
        print("Usage: indextts_tts.py upload <api_base> <audio_file> [name]")
        sys.exit(1)
    api_base, audio_file = sys.argv[2], sys.argv[3]
    name = sys.argv[4] if len(sys.argv) > 4 else None

    try:
        with open(audio_file, "rb") as f:
            files = {"file": (os.path.basename(audio_file), f, "audio/wav")}
            data = {}
            if name:
                data["name"] = name
            r = requests.post(f"{api_base}/v1/audio/voices", files=files, data=data, timeout=30)
            r.raise_for_status()
            result = r.json()
            print(json.dumps(result, ensure_ascii=False))
    except Exception as e:
        print(f"ERROR: {e}", file=sys.stderr)
        sys.exit(1)

elif cmd == "health":
    api_base = sys.argv[2] if len(sys.argv) > 2 else "http://127.0.0.1:7866"
    try:
        r = requests.get(f"{api_base}/v1/health", timeout=5)
        r.raise_for_status()
        data = r.json()
        print(json.dumps({"status": data.get("status", "unknown"), "version": data.get("version", "")}))
    except Exception as e:
        print(f"ERROR: {e}", file=sys.stderr)
        sys.exit(1)

else:
    print(f"Unknown command: {cmd}", file=sys.stderr)
    sys.exit(1)
