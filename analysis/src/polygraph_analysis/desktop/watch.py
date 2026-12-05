"""Giao thức điều khiển đồng hồ từ desktop (xem docs/desktop-control.md).

Kiểm tra đầu vào giống whitelist của `RemoteCommand.kt` trên đồng hồ: sai định dạng thì từ chối
ngay ở desktop, không gửi đi.
"""

from __future__ import annotations

import json
import re
from dataclasses import dataclass
from typing import Any

from polygraph_analysis.desktop.adb import Adb, AdbError, parse_broadcast

PACKAGE = "dev.wearpolygraph.recorder"
RECEIVER = f"{PACKAGE}/dev.wearpolygraph.watch.remote.ControlReceiver"
REMOTE_START = f"{PACKAGE}/dev.wearpolygraph.watch.RemoteStart"

PARTICIPANT = re.compile(r"^P\d{3}$")
QUESTION = re.compile(r"^Q\d{2,3}$")
MARKABLE = {"QUESTION_START", "ANSWER_START", "ANSWER_END", "FOLLOW_UP", "DISTRACTION", "MOVEMENT", "SENSOR_ADJUSTMENT", "NOTE"}
CATEGORIES = {"NEUTRAL", "COMPARISON", "RELEVANT", "KNOWN_TRUTH", "KNOWN_FALSE"}
MAX_NOTE = 200


def sanitize_note(note: str) -> str:
    return "".join(ch for ch in note if ch.isprintable()).strip()[:MAX_NOTE]


@dataclass
class Ack:
    ok: bool
    data: str

    @property
    def wall_ms(self) -> int | None:
        """Thời điểm đồng hồ ghi marker (lệnh mark trả "event_id wall_ms")."""
        parts = self.data.split()
        return int(parts[1]) if self.ok and len(parts) == 2 and parts[1].isdigit() else None


class WatchLink:
    def __init__(self, adb: Adb):
        self.adb = adb

    def _broadcast(self, **extras: str) -> Ack:
        argv = ["am", "broadcast", "-n", RECEIVER]
        for k, v in extras.items():
            argv += ["--es", k, v]
        r = self.adb.shell(*argv, timeout=20)
        code, data = parse_broadcast(r.out)
        return Ack(code == 1, data or r.err.strip())

    def ping(self) -> Ack:
        return self._broadcast(cmd="ping")

    def request_start(self, participant: str) -> None:
        """Yêu cầu bắt đầu: đồng hồ hiện màn đồng ý; chỉ ghi khi người tham gia nhấn Đồng ý."""
        if not PARTICIPANT.match(participant):
            raise ValueError("Mã người tham gia phải dạng P001")
        r = self.adb.shell("am", "start", "-n", REMOTE_START, "--es", "cmd", "start",
                           "--es", "participant", participant, "--es", "consent", "true")
        if r.code != 0 or "Error" in r.out:
            raise AdbError((r.out + r.err).strip())

    def cancel(self) -> Ack:
        return self._broadcast(cmd="cancel")

    def end_baseline(self) -> Ack:
        return self._broadcast(cmd="end_baseline")

    def mark(self, event_type: str, question: str | None = None, category: str | None = None, note: str = "") -> Ack:
        if event_type not in MARKABLE:
            raise ValueError(f"Loại marker không hợp lệ: {event_type}")
        if question and not QUESTION.match(question):
            raise ValueError("Mã câu hỏi phải dạng Q01")
        if category and category not in CATEGORIES:
            raise ValueError(f"Nhóm câu hỏi không hợp lệ: {category}")
        extras = {"cmd": "mark", "type": event_type}
        if question:
            extras["question"] = question
        if category:
            extras["category"] = category
        note = sanitize_note(note)
        if note:
            extras["note"] = note
        return self._broadcast(**extras)

    def stop(self) -> Ack:
        return self._broadcast(cmd="stop")

    def live(self) -> dict[str, Any] | None:
        raw = self.adb.exec_out("run-as", PACKAGE, "cat", "files/live.json", timeout=8)
        text = raw.decode("utf-8", "replace").strip()
        if not text.startswith("{"):
            return None
        return json.loads(text)
