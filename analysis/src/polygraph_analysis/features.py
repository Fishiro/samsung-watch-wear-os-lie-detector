"""Baseline cá nhân, phân đoạn cửa sổ theo câu hỏi và trích xuất đặc trưng.

Mọi độ lệch được tính so với baseline CỦA CHÍNH người tham gia trong phiên đó
(không so BPM/EDA giữa các cá nhân). Không có đặc trưng nào được gọi là "lie score".
"""

from __future__ import annotations

from dataclasses import dataclass, field

import numpy as np
import pandas as pd
from scipy import signal

from polygraph_analysis.ingestion import Session
from polygraph_analysis.preprocessing import eda_decompose
from polygraph_analysis.quality import NOMINAL_HZ, coverage, movement_flags, movement_per_second, valid

MAD_SCALE = 1.4826


@dataclass
class WindowParams:
    """Tham số cửa sổ (giây). Giá trị khởi đầu — cần xác định lại bằng pilot (docs/plan.md §6.2)."""

    pre_s: float = 5.0
    recovery_s: float = 15.0
    min_ibi_for_hrv: int = 10
    eda_peak_prominence: float = 0.02  # µS
    recovery_hold_s: float = 3.0


@dataclass
class SignalBaseline:
    """Phân phối baseline của một tín hiệu. p05/p95 là vùng tham chiếu, KHÔNG phải sàn/trần sinh lý."""

    median: float
    mad: float
    p05: float
    p10: float
    p90: float
    p95: float
    n: int

    def robust_z(self, x: float | None) -> float | None:
        if x is None or not np.isfinite(x):
            return None
        scale = self.mad * MAD_SCALE
        if scale <= 1e-12:
            return None
        return float((x - self.median) / scale)


@dataclass
class Baseline:
    start: float
    end: float
    signals: dict[str, SignalBaseline] = field(default_factory=dict)


def _dist(x: np.ndarray) -> SignalBaseline | None:
    x = x[np.isfinite(x)]
    if len(x) < 3:
        return None
    med = float(np.median(x))
    p05, p10, p90, p95 = (float(v) for v in np.percentile(x, [5, 10, 90, 95]))
    return SignalBaseline(med, float(np.median(np.abs(x - med))), p05, p10, p90, p95, len(x))


def _exclude_moving(df: pd.DataFrame, moving_seconds: set[int]) -> pd.DataFrame:
    if df.empty or not moving_seconds:
        return df
    return df[~np.floor(df["t"]).astype(int).isin(moving_seconds)]


def baseline_window(session: Session) -> tuple[float, float] | None:
    """Khoảng baseline từ event BASELINE_START/BASELINE_END."""
    ev = session.events
    if ev.empty:
        return None
    s = ev.loc[ev["event_type"] == "BASELINE_START", "t"]
    e = ev.loc[ev["event_type"] == "BASELINE_END", "t"]
    if s.empty or e.empty:
        return None
    return float(s.iloc[0]), float(e.iloc[0])


def compute_baseline(session: Session) -> Baseline | None:
    """Tính phân phối baseline từ mẫu VALID, bỏ các giây có chuyển động mạnh."""
    win = baseline_window(session)
    if win is None:
        return None
    a, b = win
    moving = _moving_seconds(session)
    bl = Baseline(a, b)

    def seg(name: str) -> pd.DataFrame:
        df = _exclude_moving(valid(session.sensor(name)), moving)
        return df[(df["t"] >= a) & (df["t"] < b)] if not df.empty else df

    specs = {
        "hr": ("HEART_RATE", "heart_rate_bpm"),
        "ibi": ("IBI", "ibi_ms"),
        "eda": ("EDA", "skin_conductance"),
        "skin_temp": ("SKIN_TEMPERATURE", "object_temperature_c"),
    }
    for key, (sensor, col) in specs.items():
        df = seg(sensor)
        if not df.empty and (d := _dist(df[col].to_numpy(dtype=float))):
            bl.signals[key] = d
    mv = movement_per_second(session.sensor("ACCELEROMETER"))
    if not mv.empty and (d := _dist(mv[(mv["second"] >= a) & (mv["second"] < b)]["movement"].to_numpy())):
        bl.signals["movement"] = d
    return bl


def _moving_seconds(session: Session) -> set[int]:
    flags = movement_flags(session.sensor("ACCELEROMETER"))
    return set(flags.loc[flags["moving"], "second"].astype(int)) if not flags.empty else set()


@dataclass
class QuestionWindows:
    question_id: str
    category: str | None
    question_start: float
    answer_start: float | None
    answer_end: float | None

    def windows(self, p: WindowParams) -> dict[str, tuple[float, float]]:
        out = {"pre": (self.question_start - p.pre_s, self.question_start)}
        a_start = self.answer_start
        if a_start is not None:
            out["listening"] = (self.question_start, a_start)
            if self.answer_end is not None and self.answer_end > a_start:
                out["answer"] = (a_start, self.answer_end)
                out["recovery"] = (self.answer_end, self.answer_end + p.recovery_s)
        return out


def question_windows(session: Session) -> list[QuestionWindows]:
    """Ghép QUESTION_START / ANSWER_START / ANSWER_END theo question_id (lần đầu tiên mỗi loại)."""
    ev = session.events
    if ev.empty or "question_id" not in ev:
        return []
    out = []
    for qid, g in ev[ev["question_id"].notna()].groupby("question_id", sort=False):
        def first(kind: str, g: pd.DataFrame = g) -> float | None:
            s = g.loc[g["event_type"] == kind, "t"]
            return float(s.iloc[0]) if not s.empty else None

        qs = first("QUESTION_START")
        if qs is None:
            continue
        cat = g.loc[g["event_type"] == "QUESTION_START", "question_category"].iloc[0]
        out.append(QuestionWindows(str(qid), cat if isinstance(cat, str) else None, qs, first("ANSWER_START"),
                                   first("ANSWER_END")))
    return sorted(out, key=lambda q: q.question_start)


def _in(df: pd.DataFrame, a: float, b: float) -> pd.DataFrame:
    return df[(df["t"] >= a) & (df["t"] < b)] if not df.empty else df


def _col(df: pd.DataFrame, a: float, b: float, col: str) -> pd.Series:
    """Giá trị cột `col` trong [a, b); Series rỗng nếu cảm biến/cột không có (thiết bị không hỗ trợ)."""
    if df.empty or col not in df.columns:
        return pd.Series(dtype=float)
    return _in(df, a, b)[col]


def _mean(x: pd.Series) -> float | None:
    return float(x.mean()) if len(x) else None


def _median(x: pd.Series) -> float | None:
    return float(x.median()) if len(x) else None


def rmssd(ibi_ms: np.ndarray) -> float | None:
    if len(ibi_ms) < 3:
        return None
    return float(np.sqrt(np.mean(np.diff(ibi_ms) ** 2)))


def recovery_time(hr: pd.DataFrame, start: float, bl: SignalBaseline | None, hold_s: float,
                  horizon_s: float = 60.0) -> float | None:
    """Số giây sau `start` tới khi HR nằm trong [p10, p90] baseline liên tục `hold_s` giây."""
    if bl is None or hr.empty:
        return None
    seg = _in(hr, start, start + horizon_s)
    inside_since = None
    for t, v in zip(seg["t"], seg["heart_rate_bpm"], strict=False):
        if bl.p10 <= v <= bl.p90:
            inside_since = t if inside_since is None else inside_since
            if t - inside_since >= hold_s:
                return float(inside_since - start)
        else:
            inside_since = None
    return None


def extract_features(session: Session, params: WindowParams | None = None) -> pd.DataFrame:
    """Bảng đặc trưng: mỗi dòng là một (câu hỏi, cửa sổ).

    Cột chính: hr_mean, hr_median, hr_delta, hr_z, ibi_mean, ibi_sd, rmssd, eda_mean, eda_delta,
    eda_z, eda_tonic_mean, eda_peak_count, eda_peak_max, skin_temp_mean, movement_mean,
    movement_confounded, cov_<sensor>, hr_recovery_s.
    """
    p = params or WindowParams()
    bl = compute_baseline(session)
    sig = bl.signals if bl else {}
    moving = _moving_seconds(session)
    hr = valid(session.sensor("HEART_RATE"))
    ibi = valid(session.sensor("IBI"))
    eda_raw = valid(session.sensor("EDA"))
    eda = eda_decompose(eda_raw) if not eda_raw.empty else pd.DataFrame(columns=["t", "eda", "tonic", "phasic"])
    temp = valid(session.sensor("SKIN_TEMPERATURE"))
    mv = movement_per_second(session.sensor("ACCELEROMETER"))
    # Phát hiện đỉnh phasic trên TOÀN tín hiệu rồi gán theo thời điểm, tránh mất đỉnh ở mép cửa sổ ngắn.
    if len(eda) >= 3:
        pk, props = signal.find_peaks(eda["phasic"].to_numpy(), prominence=p.eda_peak_prominence)
        eda_peaks = pd.DataFrame({"t": eda["t"].to_numpy()[pk], "prominence": props["prominences"]})
    else:
        eda_peaks = pd.DataFrame({"t": [], "prominence": []})

    rows = []
    for q in question_windows(session):
        for wname, (a, b) in q.windows(p).items():
            r: dict[str, object] = {
                "question_id": q.question_id,
                "category": q.category,
                "window": wname,
                "start_s": a,
                "end_s": b,
                "duration_s": b - a,
            }
            h = _col(hr, a, b, "heart_rate_bpm")
            r["hr_mean"], r["hr_median"] = _mean(h), _median(h)
            r["hr_delta"] = r["hr_median"] - sig["hr"].median if r["hr_median"] is not None and "hr" in sig else None
            r["hr_z"] = sig["hr"].robust_z(r["hr_median"]) if "hr" in sig else None

            ib = _col(ibi, a, b, "ibi_ms").to_numpy(dtype=float)
            r["ibi_mean"] = float(ib.mean()) if len(ib) else None
            r["ibi_sd"] = float(ib.std(ddof=1)) if len(ib) > 1 else None
            r["rmssd"] = rmssd(ib) if len(ib) >= p.min_ibi_for_hrv else None

            e = _in(eda, a, b)
            r["eda_mean"] = _mean(e["eda"]) if not e.empty else None
            r["eda_delta"] = r["eda_mean"] - sig["eda"].median if r["eda_mean"] is not None and "eda" in sig else None
            r["eda_z"] = sig["eda"].robust_z(r["eda_mean"]) if "eda" in sig else None
            r["eda_tonic_mean"] = _mean(e["tonic"]) if not e.empty else None
            if not e.empty:
                pw = _in(eda_peaks, a, b)
                r["eda_peak_count"] = len(pw)
                r["eda_peak_max"] = float(pw["prominence"].max()) if len(pw) else 0.0
            else:
                r["eda_peak_count"], r["eda_peak_max"] = None, None

            r["skin_temp_mean"] = _mean(_col(temp, a, b, "object_temperature_c"))
            m = mv[(mv["second"] >= np.floor(a)) & (mv["second"] < np.ceil(b))]["movement"] if not mv.empty else []
            r["movement_mean"] = _mean(pd.Series(m))
            r["movement_confounded"] = bool(any(int(s) in moving for s in range(int(np.floor(a)), int(np.ceil(b)))))
            for sensor, hz in NOMINAL_HZ.items():
                r[f"cov_{sensor.lower()}"] = coverage(session.sensor(sensor), a, b, hz)
            r["hr_recovery_s"] = (
                recovery_time(hr, a, sig.get("hr"), p.recovery_hold_s) if wname == "recovery" else None
            )
            rows.append(r)
    return pd.DataFrame(rows)


def category_summary(features: pd.DataFrame) -> pd.DataFrame:
    """Trung vị đặc trưng theo (nhóm câu hỏi, cửa sổ), bỏ cửa sổ bị nhiễu chuyển động.

    Chỉ mang tính mô tả; số câu hỏi mỗi nhóm thường quá ít để suy luận thống kê.
    """
    if features.empty:
        return features
    clean = features[~features["movement_confounded"]]
    cols = ["hr_delta", "hr_z", "eda_delta", "eda_z", "eda_peak_count", "rmssd"]
    agg = clean.groupby(["category", "window"])[cols].median(numeric_only=True)
    agg["n_questions"] = clean.groupby(["category", "window"])["question_id"].nunique()
    return agg.reset_index()
