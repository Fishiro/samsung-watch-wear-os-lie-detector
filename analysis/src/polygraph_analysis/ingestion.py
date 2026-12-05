"""Đọc một thư mục phiên (định dạng ở docs/data-dictionary.md) thành DataFrame."""

from __future__ import annotations

import json
from dataclasses import dataclass, field
from pathlib import Path
from typing import Any

import numpy as np
import pandas as pd

from polygraph_analysis import schema

INTEGER_COLUMNS = {"timestamp_wall_ms", "timestamp_elapsed_ns", "sensor_timestamp_ms", "raw_status", "ibi_status"}


@dataclass
class Session:
    """Dữ liệu một phiên.

    - `samples[sensor]`: DataFrame theo cột CSV, thêm cột `t` = giây kể từ đầu phiên.
      Mốc thời gian của mẫu ưu tiên `sensor_timestamp_ms` (SDK), nếu thiếu dùng thời điểm nhận.
    - `events`: DataFrame các event, thêm cột `t`.
    """

    path: Path
    metadata: dict[str, Any]
    events: pd.DataFrame
    samples: dict[str, pd.DataFrame] = field(default_factory=dict)

    @property
    def session_id(self) -> str:
        return str(self.metadata["session_id"])

    @property
    def start_wall_ms(self) -> int:
        return int(self.metadata["start_wall_ms"])

    @property
    def duration_s(self) -> float:
        end = self.metadata.get("end_wall_ms")
        if end is not None:
            return (int(end) - self.start_wall_ms) / 1000.0
        ts = [df["t"].max() for df in self.samples.values() if not df.empty]
        return float(max(ts)) if ts else 0.0

    @property
    def is_synthetic(self) -> bool:
        return self.metadata.get("device", {}).get("sensor_backend") == "fake"

    def sensor(self, name: str) -> pd.DataFrame:
        return self.samples.get(name, pd.DataFrame())


def _read_csv(path: Path) -> pd.DataFrame:
    df = pd.read_csv(path, dtype={"quality_flag": "string"}, keep_default_na=True)
    for col in df.columns:
        if col in INTEGER_COLUMNS:
            df[col] = pd.to_numeric(df[col], errors="coerce").astype("Int64")
        elif col != "quality_flag":
            df[col] = pd.to_numeric(df[col], errors="coerce").astype(float)
    return df


IBI_BATCH_MIN = 3


def spread_ibi_batches(df: pd.DataFrame) -> pd.DataFrame:
    """Dựng lại thời điểm từng nhịp khi SDK gom IBI của cả lô vào một data point.

    Khi màn hình tắt, SDK trả cả lô IBI (hàng chục đến hàng trăm nhịp) trong data point đầu
    tiên, nên mọi dòng có chung `sensor_timestamp_ms`. Đo trên SM-L500: tổng IBI của lô khớp
    khoảng trống đến lô kế tiếp, nên nhịp i được đặt tại mốc lô + tổng các IBI đứng trước nó.
    Nhóm nhỏ hơn `IBI_BATCH_MIN` dòng (chế độ thường, 1–2 nhịp/giây) giữ nguyên.
    Cột `t_reconstructed` đánh dấu dòng đã dựng lại; dữ liệu thô không bị sửa.
    """
    df = df.copy()
    df["t_reconstructed"] = False
    if df.empty or "ibi_ms" not in df:
        return df
    key = df["sensor_timestamp_ms"]
    sizes = key.map(key.value_counts())
    batched = key.notna() & (sizes >= IBI_BATCH_MIN)
    if not batched.any():
        return df
    ibi_s = df["ibi_ms"].where(df["ibi_ms"] > 0, 0.0).fillna(0.0) / 1000.0
    offset = ibi_s[batched].groupby(key[batched]).cumsum() - ibi_s[batched]
    df.loc[batched, "t"] = df.loc[batched, "t"] + offset
    df.loc[batched, "t_reconstructed"] = True
    return df


def load_session(path: str | Path, validate: bool = False) -> Session:
    """Đọc phiên. Với `validate=True`, ném ValueError nếu dữ liệu không khớp schema."""
    path = Path(path)
    if validate:
        problems = validate_session(path)
        if problems:
            raise ValueError("Phiên không hợp lệ:\n" + "\n".join(problems[:20]))

    metadata = json.loads((path / "session.json").read_text(encoding="utf-8"))
    start = int(metadata["start_wall_ms"])

    events_path = path / "events.jsonl"
    rows = []
    if events_path.exists():
        rows = [json.loads(line) for line in events_path.read_text(encoding="utf-8").splitlines() if line.strip()]
    events = pd.DataFrame(rows)
    if not events.empty:
        events = events.sort_values("timestamp_elapsed_ns", kind="stable").reset_index(drop=True)
        events["t"] = (events["timestamp_wall_ms"] - start) / 1000.0

    samples: dict[str, pd.DataFrame] = {}
    for sensor, fname in schema.sample_files().items():
        f = path / fname
        if not f.exists():
            continue
        df = _read_csv(f)
        ts = df["sensor_timestamp_ms"].astype("Float64").fillna(df["timestamp_wall_ms"].astype("Float64"))
        df["t"] = ((ts - start) / 1000.0).astype(float)
        if sensor == "IBI":
            df = spread_ibi_batches(df)
        df = df.sort_values("t", kind="stable").reset_index(drop=True)
        samples[sensor] = df
    return Session(path=path, metadata=metadata, events=events, samples=samples)


def validate_session(path: str | Path, max_rows_per_file: int = 5000) -> list[str]:
    """Kiểm tra phiên theo schemas/. Trả về danh sách lỗi (rỗng = hợp lệ).

    Kiểm tra mọi event, header CSV và tối đa `max_rows_per_file` dòng mỗi file mẫu.
    """
    path = Path(path)
    problems: list[str] = []
    meta_path = path / "session.json"
    if not meta_path.exists():
        return [f"Thiếu {meta_path}"]
    metadata = json.loads(meta_path.read_text(encoding="utf-8"))
    problems += [f"session.json {e}" for e in schema.errors("session", metadata)]

    events_path = path / "events.jsonl"
    if events_path.exists():
        for i, line in enumerate(events_path.read_text(encoding="utf-8").splitlines(), start=1):
            if not line.strip():
                continue
            try:
                ev = json.loads(line)
            except json.JSONDecodeError as exc:
                problems.append(f"events.jsonl:{i} JSON lỗi: {exc}")
                continue
            problems += [f"events.jsonl:{i} {e}" for e in schema.errors("event", ev)]
            if ev.get("session_id") != metadata.get("session_id"):
                problems.append(f"events.jsonl:{i} session_id không khớp session.json")

    for sensor, fname in schema.sample_files().items():
        f = path / fname
        if not f.exists():
            continue
        df = pd.read_csv(f, nrows=max_rows_per_file, dtype=str, keep_default_na=False)
        expected = schema.sample_columns(sensor)
        if list(df.columns) != expected:
            problems.append(f"{fname}: header {list(df.columns)} khác schema {expected}")
            continue
        for i, row in enumerate(df.to_dict(orient="records"), start=2):
            inst = {"sensor_type": sensor, **{k: _parse_cell(k, v) for k, v in row.items()}}
            errs = schema.errors("sample", inst)
            if errs:
                problems += [f"{fname}:{i} {e}" for e in errs[:3]]
                if len(problems) > 200:
                    return problems
    return problems


def _parse_cell(col: str, value: str) -> Any:
    if value == "":
        return None
    if col == "quality_flag":
        return value
    try:
        num = float(value)
    except ValueError:
        return value
    if col in INTEGER_COLUMNS and np.isfinite(num) and num.is_integer():
        return int(num)
    return num
