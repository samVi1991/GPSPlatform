#!/usr/bin/env python3
"""比较两次 gateway_parity.py 的录制结果，只打印不同的地方：python3 compare.py csharp.json java.json"""
import json
import sys


def normalize(value):
    """会话列表和逗号拼接的手机号本来就没有固定顺序，Kafka 各主题之间也没有先后关系。"""
    if isinstance(value, dict):
        result = {k: normalize(v) for k, v in value.items()}
        # SignalR 每条消息以 0x1E 结尾，几条消息合并成一帧还是分开发由时机决定。
        if isinstance(value.get("f"), list):
            result["f"] = "".join(frame.removeprefix("T:") for frame in value["f"]).split("\x1e")
        if str(result.get("topic", "")).startswith("JT808Session"):
            result["value"] = ",".join(sorted(result["value"].split(",")))
        if isinstance(result.get("body"), str) and result["body"].startswith("{"):
            result["body"] = json.loads(result["body"].replace(":<n>", ':"<n>"'))
            if isinstance(result["body"].get("Data"), list):
                result["body"]["Data"].sort(key=str)
        return result
    if isinstance(value, list):
        return [normalize(v) for v in value]
    return value


def diff(a, b, path=""):
    if isinstance(a, dict) and isinstance(b, dict):
        return sum(diff(a.get(k), b.get(k), f"{path}/{k}") for k in sorted(a.keys() | b.keys()))
    if isinstance(a, list) and isinstance(b, list) and len(a) == len(b):
        return sum(diff(x, y, f"{path}[{i}]") for i, (x, y) in enumerate(zip(a, b)))
    if a == b:
        return 0
    print(f"{path}\n  - {json.dumps(a, ensure_ascii=False)}\n  + {json.dumps(b, ensure_ascii=False)}")
    return 1


if __name__ == "__main__":
    left, right = (normalize(json.load(open(name, encoding="utf-8"))) for name in sys.argv[1:3])
    print(f"{diff(left, right)} 处不同")
