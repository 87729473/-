#!/usr/bin/env python3
"""豆包(Doubao) TTS WebSocket 调用脚本
用法: python doubao_tts.py <output.mp3> <appid> <token> <cluster> <voice_type> <text>
"""
import sys, json, gzip, struct, uuid, websocket

OUTPUT = sys.argv[1]
APPID = sys.argv[2]
TOKEN = sys.argv[3]
CLUSTER = sys.argv[4] if len(sys.argv) > 4 else "volcano_tts"
VOICE_TYPE = sys.argv[5] if len(sys.argv) > 5 else "zh_female_vv_mars_bigtts"
TEXT = sys.argv[6] if len(sys.argv) > 6 else "测试文本"

REQ_ID = str(uuid.uuid4())
request_json = {
    "app": {"appid": APPID, "token": TOKEN, "cluster": CLUSTER},
    "user": {"uid": "autoreview_" + REQ_ID[:8]},
    "audio": {"voice_type": VOICE_TYPE, "encoding": "mp3", "speed_ratio": 1.0, "volume_ratio": 1.0},
    "request": {"reqid": REQ_ID, "text": TEXT, "text_type": "plain", "operation": "submit"}
}

# 构建 binary protocol payload
json_bytes = json.dumps(request_json).encode("utf-8")
payload_gz = gzip.compress(json_bytes)

# Header: version(4bit)0x1 header_size(4bit)0x1 msg_type(4bit)0x1 flags(4bit)0x0
#          serialization(4bit)0x1=json compression(4bit)0x1=gzip reserved(1byte)0x00
header = bytes([0x11, 0x10, 0x11, 0x00])
size_bytes = struct.pack(">I", len(payload_gz))
full_request = header + size_bytes + payload_gz

url = "wss://openspeech.bytedance.com/api/v1/tts/ws_binary"
extra_headers = {"Authorization": "Bearer; " + TOKEN}

ws = websocket.create_connection(url, header=extra_headers)
ws.send(full_request)

with open(OUTPUT, "wb") as f:
    while True:
        res = ws.recv()
        if not res:
            break
        protocol_version = res[0] >> 4
        header_size = res[0] & 0x0f
        message_type = res[1] >> 4
        message_type_flags = res[1] & 0x0f
        serialization = res[2] >> 4
        compression = res[2] & 0x0f

        payload = res[header_size * 4:]

        if message_type == 0xb:  # audio-only server response
            if message_type_flags == 0:  # ACK, no payload
                continue
            else:
                seq = int.from_bytes(payload[:4], "big", signed=True)
                payload_size = int.from_bytes(payload[4:8], "big", signed=False)
                audio_data = payload[8:8+payload_size]
                f.write(audio_data)
                if seq < 0:  # last message
                    break
        elif message_type == 0xf:  # error
            code = int.from_bytes(payload[:4], "big", signed=False)
            msg_size = int.from_bytes(payload[4:8], "big", signed=False)
            err_bytes = payload[8:8+msg_size]
            if compression == 1:
                err_bytes = gzip.decompress(err_bytes)
            err_msg = err_bytes.decode("utf-8")
            print(f"ERROR: code={code} msg={err_msg}", file=sys.stderr)
            sys.exit(1)
        elif message_type == 0xc:  # frontend message
            msg_size = int.from_bytes(payload[:4], "big", signed=False)
            msg_bytes = payload[4:4+msg_size]
            if compression == 1:
                msg_bytes = gzip.decompress(msg_bytes)
            print(f"INFO: {msg_bytes.decode('utf-8')}", file=sys.stderr)

ws.close()
print(f"OK: {OUTPUT}")
