"""Sinh phiên GIẢ cùng định dạng recorder trên đồng hồ — dùng cho test và demo pipeline.

Dữ liệu tổng hợp không có giá trị nghiên cứu: session.json ghi `sensor_backend = fake`
và `protocol_version = synthetic`. Có thể "cài" phản ứng sinh lý vào một số câu hỏi để
kiểm tra pipeline phát hiện được độ lệch so với baseline.
"""

from __future__ import annotations

import json
import uuid
from dataclasses import dataclass, field
from datetime import UTC, datetime
from pathlib import Path

import numpy as np
import pandas as pd

from polygraph_analysis import schema

#: Các cột ghi dạng số nguyên (khớp ValueColumn.integer bên Kotlin).
INTEGER_VALUE_COLUMNS = {
    "heart_rate_bpm", "ibi_ms", "ibi_status", "ppg_green", "ppg_ir", "ppg_red", "acc_x", "acc_y", "acc_z",
}


@dataclass
class SyntheticQuestion:
    question_id: str
    category: str
    #: Biên độ phản ứng giả lập (0 = không phản ứng). 1.0 ≈ HR +8 bpm, EDA +0.2 µS ở đỉnh.
    response: float = 0.0


@dataclass
class SyntheticConfig:
    seed: int = 7
    baseline_s: float = 120.0
    listen_s: float = 3.0
    answer_s: float = 4.0
    gap_s: float = 20.0
    tail_s: float = 20.0
    start_wall_ms: int = 1_767_225_600_000  # 2026-01-01T00:00:00Z
    participant_code: str = "S001"
    #: Thời điểm (giây) có cử động mạnh giả lập; None = không có.
    movement_at_s: float | None = None
    questions: list[SyntheticQuestion] = field(
        default_factory=lambda: [
            SyntheticQuestion("Q01", "NEUTRAL"),
            SyntheticQuestion("Q02", "NEUTRAL"),
            SyntheticQuestion("Q03", "COMPARISON", 0.6),
            SyntheticQuestion("Q04", "RELEVANT", 1.0),
            SyntheticQuestion("Q05", "NEUTRAL"),
        ]
    )


def _iso(ms: int) -> str:
    return datetime.fromtimestamp(ms / 1000, tz=UTC).isoformat().replace("+00:00", "Z")


def _write_csv(path: Path, sensor: str, data: dict[str, np.ndarray]) -> None:
    cols = schema.sample_columns(sensor)
    df = pd.DataFrame({c: data[c] for c in cols})
    for c in cols:
        if c in INTEGER_VALUE_COLUMNS or c in {"timestamp_wall_ms", "timestamp_elapsed_ns", "sensor_timestamp_ms",
                                              "raw_status"}:
            df[c] = pd.array(np.round(df[c].astype(float)), dtype="Int64")
    df.to_csv(path, index=False, na_rep="", lineterminator="\n", float_format="%.6g")


def generate_session(out_dir: str | Path, cfg: SyntheticConfig | None = None) -> Path:
    """Ghi một phiên giả vào `out_dir/<session_id>/` và trả về đường dẫn thư mục phiên."""
    cfg = cfg or SyntheticConfig()
    rng = np.random.default_rng(cfg.seed)
    session_id = str(uuid.UUID(int=int(rng.integers(0, 2**63))))
    root = Path(out_dir) / session_id
    root.mkdir(parents=True, exist_ok=True)
    start_ms = cfg.start_wall_ms
    elapsed0 = 5_000_000_000

    # ---- Dòng thời gian event ----
    events: list[dict] = []

    def ev(t: float, etype: str, **kw: object) -> None:
        events.append({
            "event_id": str(uuid.UUID(int=int(rng.integers(0, 2**63)))),
            "session_id": session_id,
            "event_type": etype,
            "timestamp_wall_ms": int(start_ms + t * 1000),
            "timestamp_elapsed_ns": int(elapsed0 + t * 1e9),
            "source": "SYSTEM" if etype == "SYSTEM" else "WATCH",
            "question_id": kw.get("question_id"),
            "question_category": kw.get("question_category"),
            "answer_ground_truth": None,
            "operator_note": kw.get("note", ""),
            "system_code": kw.get("system_code"),
            "detail": kw.get("detail"),
        })

    ev(0.0, "SYSTEM", system_code="STATE_CHANGED", detail={"from": "IDLE", "to": "PREPARING"})
    ev(0.5, "SYSTEM", system_code="STATE_CHANGED", detail={"from": "PREPARING", "to": "BASELINE"})
    ev(0.5, "BASELINE_START")
    t = cfg.baseline_s
    ev(t, "SYSTEM", system_code="STATE_CHANGED", detail={"from": "BASELINE", "to": "RUNNING"})
    ev(t, "BASELINE_END")
    responses: list[tuple[float, float]] = []  # (thời điểm bắt đầu trả lời, biên độ)
    for q in cfg.questions:
        t += cfg.gap_s
        ev(t, "QUESTION_START", question_id=q.question_id, question_category=q.category)
        ev(t + cfg.listen_s, "ANSWER_START", question_id=q.question_id, question_category=q.category)
        ev(t + cfg.listen_s + cfg.answer_s, "ANSWER_END", question_id=q.question_id, question_category=q.category)
        if q.response > 0:
            responses.append((t + cfg.listen_s, q.response))
    if cfg.movement_at_s is not None:
        ev(cfg.movement_at_s, "MOVEMENT", note="synthetic")
    duration = t + cfg.listen_s + cfg.answer_s + cfg.tail_s
    ev(duration, "SYSTEM", system_code="STATE_CHANGED", detail={"from": "RUNNING", "to": "STOPPING"})
    ev(duration, "SYSTEM", system_code="STATE_CHANGED", detail={"from": "STOPPING", "to": "STOPPED"})
    events.sort(key=lambda e: e["timestamp_elapsed_ns"])

    def arousal(times: np.ndarray, rise: float, decay: float) -> np.ndarray:
        out = np.zeros_like(times)
        for t0, amp in responses:
            dt = times - (t0 + rise)
            out += amp * np.where(dt > 0, np.exp(-dt / decay) * (1 - np.exp(-dt / 1.0)), 0.0)
        return out

    def common(times: np.ndarray, delay_ms: float = 0.0) -> dict[str, np.ndarray]:
        sensor_ts = start_ms + times * 1000
        return {
            "timestamp_wall_ms": sensor_ts + delay_ms,
            "timestamp_elapsed_ns": elapsed0 + times * 1e9 + delay_ms * 1e6,
            "sensor_timestamp_ms": sensor_ts,
        }

    def flags(n: int, bad: np.ndarray | None = None) -> np.ndarray:
        q = np.full(n, "VALID", dtype=object)
        if bad is not None:
            q[bad] = "MOTION"
        return q

    moving = (lambda tt: np.abs(tt - cfg.movement_at_s) < 2.0) if cfg.movement_at_s is not None else (
        lambda tt: np.zeros_like(tt, dtype=bool))

    # ---- 1 Hz: HR + IBI + EDA ----
    t1 = np.arange(1.0, duration, 1.0)
    n1 = len(t1)
    hr = 68 + 2.5 * np.sin(2 * np.pi * t1 / 45) + rng.normal(0, 0.8, n1) + 12 * arousal(t1, 1.0, 8.0)
    hr_bad = moving(t1)
    hr_status = np.where(hr_bad, -2, 1)
    _write_csv(root / "samples_heart_rate.csv", "HEART_RATE", {
        **common(t1), "quality_flag": flags(n1, hr_bad), "raw_status": hr_status, "heart_rate_bpm": hr,
    })
    ibi = 60_000 / hr + rng.normal(0, 15, n1)
    _write_csv(root / "samples_ibi.csv", "IBI", {
        **common(t1), "quality_flag": flags(n1, hr_bad), "raw_status": np.zeros(n1),
        "ibi_ms": ibi, "ibi_status": np.zeros(n1),
    })
    eda = 2.1 + 0.0003 * t1 + rng.normal(0, 0.005, n1) + 0.3 * arousal(t1, 1.5, 8.0)
    _write_csv(root / "samples_eda.csv", "EDA", {
        **common(t1), "quality_flag": flags(n1), "raw_status": np.zeros(n1), "skin_conductance": eda,
    })

    # ---- 25 Hz: PPG + accelerometer ----
    t25 = np.arange(1.0, duration, 0.04)
    n25 = len(t25)
    pulse = np.sin(2 * np.pi * np.cumsum(np.interp(t25, t1, hr) / 60.0) * 0.04)
    ppg = {f"ppg_{c}": base + amp * pulse + rng.normal(0, amp * 0.05, n25)
           for c, base, amp in (("green", 100_000, 2_000), ("ir", 80_000, 1_500), ("red", 60_000, 1_000))}
    _write_csv(root / "samples_ppg.csv", "PPG", {
        **common(t25), "quality_flag": flags(n25), "raw_status": np.zeros(n25), **ppg,
    })
    burst = moving(t25) * rng.normal(0, 800, n25)
    acc = {"acc_x": rng.normal(0, 15, n25) + burst, "acc_y": rng.normal(0, 15, n25) + burst,
           "acc_z": 4096 + rng.normal(0, 15, n25) + burst}
    _write_csv(root / "samples_accelerometer.csv", "ACCELEROMETER", {
        **common(t25), "quality_flag": flags(n25), "raw_status": np.full(n25, np.nan), **acc,
    })

    # ---- Nhiệt độ da: mỗi 10 s ----
    t10 = np.arange(5.0, duration, 10.0)
    _write_csv(root / "samples_skin_temperature.csv", "SKIN_TEMPERATURE", {
        **common(t10), "quality_flag": flags(len(t10)), "raw_status": np.zeros(len(t10)),
        "object_temperature_c": 33.4 + rng.normal(0, 0.05, len(t10)),
        "ambient_temperature_c": 26.0 + rng.normal(0, 0.05, len(t10)),
    })

    with (root / "events.jsonl").open("w", encoding="utf-8", newline="\n") as f:
        for e in events:
            f.write(json.dumps(e, ensure_ascii=False) + "\n")

    end_ms = int(start_ms + duration * 1000)
    sensors = list(schema.SENSOR_TYPES)
    metadata = {
        "schema_version": "1.0",
        "session_id": session_id,
        "participant_code": cfg.participant_code,
        "protocol_version": "synthetic",
        "consent": True,
        "app_version": "synthetic",
        "device": {
            "model": "synthetic",
            "manufacturer": "synthetic",
            "os_version": "n/a",
            "build_fingerprint": "synthetic",
            "sdk_version": None,
            "sensor_backend": "fake",
        },
        "start_time": _iso(start_ms),
        "start_wall_ms": start_ms,
        "start_elapsed_ns": elapsed0,
        "end_time": _iso(end_ms),
        "end_wall_ms": end_ms,
        "end_elapsed_ns": int(elapsed0 + duration * 1e9),
        "sensors_requested": sensors,
        "sensors_available": sensors,
        "environment": {"room_temperature_c": None, "posture": "seated", "notes": "DỮ LIỆU GIẢ"},
        "confounders": {"caffeine": None, "nicotine": None, "recent_exercise": None, "medication": None,
                        "poor_sleep": None, "notes": ""},
        "end_reason": "USER_STOP",
    }
    (root / "session.json").write_text(json.dumps(metadata, ensure_ascii=False, indent=2) + "\n", encoding="utf-8")
    return root
