#!/usr/bin/env python3
"""Replays a fixed set of JT/T 808 scenarios against a running gateway and records what it does.

Run it against the original C# gateway and the Java gateway, then diff the two JSON files:

    pip install confluent-kafka
    python3 gateway_parity.py --out csharp.json
    python3 gateway_parity.py --out java.json
    diff csharp.json java.json

The gateway must be freshly started (the platform serial number is a process-wide counter) and the
topics in TOPICS must be empty. Forwarding is recorded when the gateway has 127.0.0.1:18849 in
RemoteServerOptions.RemoteServers.
"""
import argparse
import json
import re
import socket
import threading
import time
import urllib.request

from confluent_kafka import Consumer, TopicPartition

TOPICS = ["jt808", "JT808SessionOnline", "JT808SessionOffline"]
PHONE = "13812345678"
BODY_0200 = bytes.fromhex(
    "000000010000000200BA7F0E07E4F11C0028003C00001810151010100104000000640202007D")
BODY_REGISTER = bytes.fromhex("0028003231") + b"12345" + b"smallchi1234567890ab" + b"ID12345" + b"\x01" + "粤A12345".encode("gbk")


def escape(data):
    return data.replace(b"\x7d", b"\x7d\x01").replace(b"\x7e", b"\x7d\x02")


def frame(msg_id, body=b"", phone=PHONE, serial=1, split=None, bad_check=False):
    props = len(body) | (0x2000 if split else 0)
    raw = msg_id.to_bytes(2, "big") + props.to_bytes(2, "big") + bytes.fromhex(phone.zfill(12)) + serial.to_bytes(2, "big")
    if split:
        raw += split[0].to_bytes(2, "big") + split[1].to_bytes(2, "big")
    raw += body
    check = 0
    for b in raw:
        check ^= b
    if bad_check:
        check ^= 0xFF
    return b"\x7e" + escape(raw + bytes([check])) + b"\x7e"


SCENARIOS = [
    ("register_0100", frame(0x0100, BODY_REGISTER, serial=10)),
    ("auth_0102", frame(0x0102, b"J13812345678", serial=11)),
    ("heartbeat_0002", frame(0x0002, serial=126)),
    ("location_0200", frame(0x0200, BODY_0200, serial=125)),
    ("batch_0704", frame(0x0704, b"\x00\x01\x01\x00\x26" + BODY_0200, serial=12)),
    ("passthrough_0900", frame(0x0900, b"\x41\x01\x02\x7e\x7d", serial=13)),
    ("can_0705", frame(0x0705, bytes.fromhex("0001101010030400000001" "0102030405060708"), serial=14)),
    ("media_0801", frame(0x0801, bytes(36) + b"\xff\xd8", serial=15)),
    ("media_0801_split", frame(0x0801, b"\x01\x02\x03", serial=16, split=(3, 2))),
    ("terminal_reply_0001", frame(0x0001, bytes.fromhex("0001810300"), serial=17)),
    ("unhandled_0104", frame(0x0104, bytes.fromhex("000100"), serial=18)),
    ("unknown_0F01", frame(0x0F01, b"\x01", serial=19)),
    ("bad_checksum", frame(0x0200, BODY_0200, serial=20, bad_check=True)),
    ("two_in_one_write", frame(0x0002, serial=21) + frame(0x0200, BODY_0200, serial=22)),
    ("other_phone_hk", frame(0x0002, phone="85298765432", serial=23)),
    ("logout_0003", frame(0x0003, serial=24)),
]


def drain(sock, quiet=0.7):
    sock.settimeout(quiet)
    data = b""
    try:
        while True:
            part = sock.recv(65536)
            if not part:
                return data.hex() + "|closed"
            data += part
    except socket.timeout:
        return data.hex()


def api(port, path, body=""):
    req = urllib.request.Request(f"http://127.0.0.1:{port}{path}", data=body.encode(), method="POST")
    with urllib.request.urlopen(req, timeout=10) as resp:
        return {"status": resp.status, "type": resp.headers.get("Content-Type"),
                "server": resp.headers.get("Server"), "body": mask(resp.read().decode())}


def mask(text):
    text = re.sub(r"\d{4}-\d\d-\d\dT[\d:.]+(Z|[+-]\d\d:\d\d)", "<time>", text)
    text = re.sub(r'(127\.0\.0\.1(?:\])?):\d{4,5}', r"\1:<port>", text)
    text = re.sub(r'"(ProcessId|WorkingSet64|PeakWorkingSet64|PrivateMemorySize64)":[\d.E-]+', r'"\1":<n>', text)
    return re.sub(r'"CPUTotalProcessorTime":"[\d:.]+"', '"CPUTotalProcessorTime":"<span>"', text)


class ForwardSink:
    def __init__(self, port=18849):
        self.data = b""
        self.server = socket.socket()
        self.server.setsockopt(socket.SOL_SOCKET, socket.SO_REUSEADDR, 1)
        self.server.bind(("127.0.0.1", port))
        self.server.listen(5)
        threading.Thread(target=self.run, daemon=True).start()

    def run(self):
        while True:
            conn, _ = self.server.accept()
            threading.Thread(target=self.read, args=(conn,), daemon=True).start()

    def read(self, conn):
        while True:
            part = conn.recv(65536)
            if not part:
                return
            self.data += part


def read_topics(bootstrap):
    consumer = Consumer({"bootstrap.servers": bootstrap, "group.id": f"parity-{time.time()}",
                         "enable.auto.commit": False, "auto.offset.reset": "earliest"})
    meta = consumer.list_topics(timeout=10).topics
    parts = [TopicPartition(t, p, 0) for t in TOPICS if t in meta for p in meta[t].partitions]
    consumer.assign(parts)
    seen, idle = [], 0
    while idle < 5:
        msg = consumer.poll(1.0)
        if msg is None:
            idle += 1
        elif not msg.error():
            idle = 0
            topic = msg.topic()
            value = msg.value()
            seen.append({"topic": topic, "partition": msg.partition() if topic == "jt808" else None,
                         "key": msg.key().decode() if msg.key() is not None else None,
                         "value": value.hex() if topic == "jt808" else value.decode()})
    consumer.close()
    return {"partitions": len(meta["jt808"].partitions) if "jt808" in meta else 0,
            "messages": sorted(seen, key=lambda m: (m["topic"], m["partition"] or 0))}


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("--tcp", type=int, default=12808)
    ap.add_argument("--udp", type=int, default=12818)
    ap.add_argument("--web", type=int, default=12828)
    ap.add_argument("--kafka", default="127.0.0.1:9092")
    ap.add_argument("--forward-wait", type=float, default=0, help="seconds to wait for the gateway to dial the sink")
    ap.add_argument("--out", required=True)
    args = ap.parse_args()

    sink = ForwardSink()
    time.sleep(args.forward_wait)
    result = {"tcp": {}, "udp": {}, "api": {}}
    base = "/jt808api"

    tcp = socket.create_connection(("127.0.0.1", args.tcp))
    # The first message makes the gateway build its Kafka producer and expand the topic.
    for name, data in SCENARIOS:
        tcp.sendall(data)
        result["tcp"][name] = {"sent": data.hex(), "reply": drain(tcp, 4 if name == "register_0100" else 0.7)}
    half = frame(0x0002, serial=25)
    tcp.sendall(half[:7])
    time.sleep(0.2)
    tcp.sendall(half[7:])
    result["tcp"]["split_write"] = {"sent": half.hex(), "reply": drain(tcp)}

    result["api"]["tcp_sessions_two_phones_one_channel"] = api(args.web, f"{base}/Tcp/Session/GetAll")
    downlink = json.dumps({"TerminalPhoneNo": PHONE, "Data": "fjAxfg=="})
    result["api"]["send_shared_channel"] = api(args.web, f"{base}/Tcp/UnificationSend", downlink)

    single = socket.create_connection(("127.0.0.1", args.tcp))
    single.sendall(frame(0x0002, phone="13900000001", serial=1))
    result["tcp"]["second_terminal"] = {"reply": drain(single)}
    result["api"]["send_online"] = api(args.web, f"{base}/Tcp/UnificationSend",
                                       json.dumps({"TerminalPhoneNo": "13900000001", "Data": "fjAxfg=="}))
    result["tcp"]["downlink_received"] = {"reply": drain(single)}
    result["api"]["send_offline"] = api(args.web, f"{base}/Tcp/UnificationSend",
                                        json.dumps({"TerminalPhoneNo": "1", "Data": "fjAxfg=="}))

    udp = socket.socket(socket.AF_INET, socket.SOCK_DGRAM)
    udp.connect(("127.0.0.1", args.udp))
    for name, data in SCENARIOS:
        if name == "two_in_one_write":
            continue
        udp.send(data)
        result["udp"][name] = {"reply": drain(udp)}
    result["api"]["udp_send_online"] = api(args.web, f"{base}/Udp/UnificationSend", downlink)
    result["udp"]["downlink_received"] = {"reply": drain(udp)}

    for name, path, body in [
        ("tcp_counter", "/Tcp/GetAtomicCounter", ""), ("udp_counter", "/Udp/GetAtomicCounter", ""),
        ("tcp_traffic", "/Tcp/Traffic/Get", ""), ("udp_traffic", "/Udp/Traffic/Get", ""),
        ("udp_sessions", "/Udp/Session/GetAll", ""), ("system", "/SystemCollect/Get", ""),
        ("transmit_empty", "/Tcp/Transmit/GetAll", ""),
        ("transmit_add", "/Tcp/Transmit/Add", '{"Host":"10.0.0.9","Port":6565}'),
        ("transmit_add_again", "/Tcp/Transmit/Add", '{"Host":"10.0.0.9","Port":6565}'),
        ("transmit_list", "/Tcp/Transmit/GetAll", ""),
        ("transmit_remove", "/Tcp/Transmit/Remove", '{"Host":"10.0.0.9","Port":6565}'),
        ("transmit_remove_again", "/Tcp/Transmit/Remove", '{"Host":"10.0.0.9","Port":6565}'),
        ("empty_body", "/Tcp/UnificationSend", ""), ("not_found", "/nope", ""),
        ("remove_shared", "/Tcp/Session/RemoveByTerminalPhoneNo", PHONE),
        ("remove_missing", "/Tcp/Session/RemoveByTerminalPhoneNo", "1"),
        ("tcp_sessions_after_remove", "/Tcp/Session/GetAll", ""),
        ("udp_remove", "/Udp/Session/RemoveByTerminalPhoneNo", "1"),
    ]:
        result["api"][name] = api(args.web, base + path, body)
    result["tcp"]["after_remove"] = {"reply": drain(tcp)}
    single.close()
    time.sleep(1)
    result["api"]["tcp_sessions_after_close"] = api(args.web, f"{base}/Tcp/Session/GetAll")
    time.sleep(2)
    result["kafka"] = read_topics(args.kafka)
    result["forwarded"] = sink.data.hex()
    with open(args.out, "w", encoding="utf-8") as f:
        json.dump(result, f, ensure_ascii=False, indent=1, sort_keys=True)
        f.write("\n")


if __name__ == "__main__":
    main()
