"""Kiểm tra chất lượng tín hiệu: độ phủ, khoảng trống, cường độ chuyển động."""

from __future__ import annotations

from dataclasses import dataclass

import numpy as np
import pandas as pd

from polygraph_analysis.ingestion import Session

NOMINAL_HZ = {"EDA": 1.0, "HEART_RATE": 1.0, "PPG": 25.0, "ACCELEROMETER": 25.0}


def valid(df: pd.DataFrame) -> pd.DataFrame:
    """Chỉ giữ mẫu có quality_flag = VALID (không sửa dữ liệu gốc)."""
    if df.empty:
        return df
    return df[df["quality_flag"] == "VALID"]


def coverage(df: pd.DataFrame, start: float, end: float, nominal_hz: float | None) -> float | None:
    """Tỷ lệ mẫu VALID trong [start, end) so với số mẫu kỳ vọng theo tần số danh nghĩa."""
    if nominal_hz is None or end <= start:
        return None
    if df.empty:
        return 0.0
    n = int(((df["t"] >= start) & (df["t"] < end) & (df["quality_flag"] == "VALID")).sum())
    expected = (end - start) * nominal_hz
    return float(min(1.0, n / expected)) if expected > 0 else None


def gaps(df: pd.DataFrame, max_gap_s: float) -> list[tuple[float, float]]:
    """Các khoảng mất dữ liệu dài hơn `max_gap_s` (theo timestamp mẫu)."""
    if len(df) < 2:
        return []
    t = df["t"].to_numpy()
    d = np.diff(t)
    idx = np.where(d > max_gap_s)[0]
    return [(float(t[i]), float(t[i + 1])) for i in idx]


def movement_per_second(acc: pd.DataFrame) -> pd.DataFrame:
    """Cường độ chuyển động mỗi giây = độ lệch chuẩn của độ lớn vector gia tốc (đơn vị raw SDK).

    Trả về DataFrame cột `second` (int, giây kể từ đầu phiên) và `movement`.
    """
    if acc.empty:
        return pd.DataFrame({"second": pd.Series(dtype=int), "movement": pd.Series(dtype=float)})
    mag = np.sqrt(acc["acc_x"] ** 2 + acc["acc_y"] ** 2 + acc["acc_z"] ** 2)
    sec = np.floor(acc["t"]).astype(int)
    out = pd.DataFrame({"second": sec, "mag": mag}).groupby("second")["mag"].std().fillna(0.0)
    return out.rename("movement").reset_index()


def movement_flags(acc: pd.DataFrame, k: float = 5.0, min_threshold: float = 0.0) -> pd.DataFrame:
    """Đánh dấu giây có chuyển động mạnh: movement > median + k·MAD·1.4826 (robust, theo chính phiên).

    Ngưỡng `k` là tham số khởi đầu, cần hiệu chỉnh bằng dữ liệu pilot.
    """
    mv = movement_per_second(acc)
    if mv.empty:
        mv["moving"] = pd.Series(dtype=bool)
        return mv
    med = float(mv["movement"].median())
    mad = float((mv["movement"] - med).abs().median()) * 1.4826
    thr = max(min_threshold, med + k * (mad if mad > 0 else max(med, 1e-9)))
    mv["moving"] = mv["movement"] > thr
    return mv


@dataclass
class QualitySummary:
    sensor: str
    samples: int
    valid_ratio: float | None
    measured_hz: float | None
    nominal_hz: float | None
    coverage: float | None
    gap_count: int
    longest_gap_s: float


def summarize(session: Session) -> list[QualitySummary]:
    """Tóm tắt chất lượng từng cảm biến trên toàn phiên."""
    out = []
    dur = session.duration_s
    for name, df in session.samples.items():
        nominal = NOMINAL_HZ.get(name)
        n = len(df)
        vr = float((df["quality_flag"] == "VALID").mean()) if n else None
        span = float(df["t"].max() - df["t"].min()) if n >= 2 else 0.0
        hz = (n - 1) / span if span > 0 else None
        g = gaps(df, max_gap_s=max(3.0, 3.0 / nominal) if nominal else 30.0)
        out.append(
            QualitySummary(
                sensor=name,
                samples=n,
                valid_ratio=vr,
                measured_hz=hz,
                nominal_hz=nominal,
                coverage=coverage(df, 0.0, dur, nominal) if dur > 0 else None,
                gap_count=len(g),
                longest_gap_s=max((b - a for a, b in g), default=0.0),
            )
        )
    return out
