"""Tiền xử lý tín hiệu cơ bản."""

from __future__ import annotations

import numpy as np
import pandas as pd
from scipy import signal


def lowpass(x: np.ndarray, fs: float, cutoff_hz: float, order: int = 2) -> np.ndarray:
    """Lọc thông thấp Butterworth hai chiều (không lệch pha). Trả lại nguyên nếu quá ngắn."""
    x = np.asarray(x, dtype=float)
    if len(x) < 3 * (order + 1) or cutoff_hz >= fs / 2:
        return x.copy()
    b, a = signal.butter(order, cutoff_hz / (fs / 2), btype="low")
    padlen = min(len(x) - 1, 3 * max(len(a), len(b)))
    return signal.filtfilt(b, a, x, padlen=padlen)


def resample_uniform(df: pd.DataFrame, column: str, fs: float) -> pd.DataFrame:
    """Nội suy tuyến tính `column` lên lưới thời gian đều `fs` Hz (chỉ trong vùng có dữ liệu)."""
    d = df[["t", column]].dropna()
    if len(d) < 2:
        return pd.DataFrame({"t": [], column: []})
    t = np.arange(d["t"].iloc[0], d["t"].iloc[-1], 1.0 / fs)
    return pd.DataFrame({"t": t, column: np.interp(t, d["t"], d[column])})


def eda_decompose(eda: pd.DataFrame, fs: float = 1.0, tonic_cutoff_hz: float = 0.05) -> pd.DataFrame:
    """Tách EDA thành thành phần tonic (chậm, lọc thông thấp) và phasic (phần còn lại).

    Đây là cách xấp xỉ đơn giản phù hợp dữ liệu 1 Hz; các phương pháp chuẩn (cvxEDA,
    NeuroKit2) có thể thử ở giai đoạn sau sau khi kiểm chứng với dữ liệu thật.
    """
    u = resample_uniform(eda, "skin_conductance", fs)
    if u.empty:
        return pd.DataFrame({"t": [], "eda": [], "tonic": [], "phasic": []})
    tonic = lowpass(u["skin_conductance"].to_numpy(), fs, tonic_cutoff_hz)
    return pd.DataFrame(
        {"t": u["t"], "eda": u["skin_conductance"], "tonic": tonic, "phasic": u["skin_conductance"] - tonic}
    )
