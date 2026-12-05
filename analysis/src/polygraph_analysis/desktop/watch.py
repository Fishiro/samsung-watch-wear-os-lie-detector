"""Giao thức điều khiển đồng hồ từ desktop (xem docs/desktop-control.md).

Kiểm tra đầu vào giống whitelist của `RemoteCommand.kt` trên đồng hồ: sai định dạng thì từ chối
ngay ở desktop, không gửi đi.
"""

from __future__ import annotations

import csv
import hashlib
import io
import json
import math
import re
import shutil
import tarfile
import tempfile
from collections import defaultdict
from dataclasses import dataclass
from pathlib import Path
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
UUID = re.compile(r"^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$")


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

    def _csv(self, session_id: str, sensor: str) -> list[dict[str, str]]:
        if not UUID.match(session_id):
            raise ValueError("session_id không hợp lệ")
        raw = self.adb.exec_out("run-as", PACKAGE, "cat", f"files/sessions/{session_id}/samples_{sensor}.csv", timeout=30)
        return list(csv.DictReader(io.StringIO(raw.decode("utf-8", "replace"))))

    def history(self, session_id: str, start_wall_ms: int) -> dict[str, tuple[list[float], list[float]]]:
        """Lịch sử phiên đang chạy cho biểu đồ (khi mở app giữa phiên). Chỉ lấy mẫu hợp lệ."""
        def t_of(r: dict[str, str]) -> float:
            ts = r.get("sensor_timestamp_ms") or r["timestamp_wall_ms"]
            return (int(ts) - start_wall_ms) / 1000

        out: dict[str, tuple[list[float], list[float]]] = {}
        for key, sensor, col, low in (("hr", "heart_rate", "heart_rate_bpm", 20.0), ("eda", "eda", "skin_conductance", 0.0)):
            rows = [r for r in self._csv(session_id, sensor) if r["quality_flag"] == "VALID" and r[col]]
            pts = [(t_of(r), float(r[col])) for r in rows if float(r[col]) > low]
            out[key] = ([p[0] for p in pts], [p[1] for p in pts])
        # IBI: khi màn hình tắt, cả lô dùng chung timestamp; trải lại theo tổng IBI (như ingestion.spread_ibi_batches).
        groups: dict[float, list[float]] = defaultdict(list)
        for r in self._csv(session_id, "ibi"):
            if r["quality_flag"] == "VALID" and r["ibi_ms"] and float(r["ibi_ms"]) > 200:
                groups[t_of(r)].append(float(r["ibi_ms"]))
        xs, ys = [], []
        for t0 in sorted(groups):
            vals = groups[t0]
            off = 0.0
            for v in vals:
                xs.append(t0 + (off if len(vals) >= 3 else 0.0))
                ys.append(v)
                off += v / 1000
        out["ibi"] = (xs, ys)
        # Gia tốc: gộp 1 điểm mỗi giây (độ lớn trung bình) cho nhẹ.
        bins: dict[int, list[float]] = defaultdict(list)
        for r in self._csv(session_id, "accelerometer"):
            if r["acc_x"] and r["acc_y"] and r["acc_z"]:
                bins[int(t_of(r))].append(math.sqrt(sum(float(r[k]) ** 2 for k in ("acc_x", "acc_y", "acc_z"))))
        out["move"] = ([float(s) for s in sorted(bins)], [sum(bins[s]) / len(bins[s]) for s in sorted(bins)])
        return out

    # ---------- thư viện phiên ----------
    def list_sessions(self) -> list[dict[str, Any]]:
        """Metadata các phiên trên đồng hồ, kèm dung lượng (KB)."""
        script = 'cd files/sessions 2>/dev/null || exit 0; for d in */; do echo "@@ ${d%/} $(du -sk "$d" | cut -f1)"; cat "$d/session.json"; echo; done'
        r = self.adb.shell("run-as", PACKAGE, "sh", "-c", script, timeout=30)
        out = []
        for block in r.out.split("@@ ")[1:]:
            head, _, body = block.partition("\n")
            parts = head.split()
            if len(parts) < 2 or not UUID.match(parts[0]):
                continue
            try:
                meta = json.loads(body.strip())
            except json.JSONDecodeError:
                continue
            meta["_size_kb"] = int(parts[1]) if parts[1].isdigit() else 0
            out.append(meta)
        return sorted(out, key=lambda m: m.get("start_wall_ms", 0), reverse=True)

    def remote_checksums(self, session_id: str) -> dict[str, str]:
        if not UUID.match(session_id):
            raise ValueError("session_id không hợp lệ")
        r = self.adb.shell("run-as", PACKAGE, "sh", "-c", f"cd files/sessions/{session_id} && sha256sum *", timeout=60)
        sums = {}
        for ln in r.out.splitlines():
            parts = ln.split()
            if len(parts) == 2 and re.fullmatch(r"[0-9a-f]{64}", parts[0]):
                sums[parts[1].lstrip("*")] = parts[0]
        if not sums:
            raise AdbError("Không đọc được SHA-256 trên đồng hồ")
        return sums

    def pull(self, session_id: str, dest_root: Path) -> Path:
        """Lấy một phiên về máy, kiểm tra SHA-256 từng tệp; lệch thì báo lỗi và không ghi đè."""
        expected = self.remote_checksums(session_id)
        data = self.adb.exec_out("run-as", PACKAGE, "tar", "-cf", "-", "-C", "files/sessions", session_id, timeout=300)
        dest = Path(dest_root) / session_id
        with tempfile.TemporaryDirectory() as tmp:
            with tarfile.open(fileobj=io.BytesIO(data)) as tar:
                tar.extractall(tmp, filter="data")  # chặn đường dẫn thoát khỏi thư mục tạm
            got = Path(tmp) / session_id
            bad = [n for n, h in expected.items() if not (got / n).is_file() or local_sha256(got / n) != h]
            if bad:
                raise AdbError("SHA-256 không khớp: " + ", ".join(bad))
            if dest.exists():
                if all((dest / n).is_file() and local_sha256(dest / n) == h for n, h in expected.items()):
                    return dest
                raise AdbError(f"Thư mục {dest} đã có dữ liệu khác; không ghi đè")
            dest.parent.mkdir(parents=True, exist_ok=True)
            shutil.copytree(got, dest)
        (dest / "SHA256SUMS").write_text("".join(f"{h}  {n}\n" for n, h in sorted(expected.items())), encoding="utf-8")
        return dest

    def delete(self, session_id: str) -> Ack:
        if not UUID.match(session_id):
            raise ValueError("session_id không hợp lệ")
        return self._broadcast(cmd="delete", session=session_id)


def local_sha256(path: Path) -> str:
    h = hashlib.sha256()
    with open(path, "rb") as fh:
        for chunk in iter(lambda: fh.read(1 << 16), b""):
            h.update(chunk)
    return h.hexdigest()


def verified_locally(dest: Path) -> bool:
    """Bản trên máy còn khớp SHA256SUMS lúc lấy về (điều kiện để cho phép xóa trên đồng hồ)."""
    sums = dest / "SHA256SUMS"
    if not sums.is_file():
        return False
    for ln in sums.read_text(encoding="utf-8").splitlines():
        h, _, name = ln.partition("  ")
        if not (dest / name).is_file() or local_sha256(dest / name) != h:
            return False
    return True
