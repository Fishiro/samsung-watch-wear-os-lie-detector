import numpy as np
import pandas as pd

from polygraph_analysis.ingestion import load_session
from polygraph_analysis.quality import coverage, gaps, movement_flags, summarize


def test_coverage_va_gaps():
    df = pd.DataFrame({"t": np.arange(0, 10, 1.0), "quality_flag": ["VALID"] * 5 + ["NO_CONTACT"] * 5})
    assert coverage(df, 0, 10, 1.0) == 0.5
    assert coverage(df.iloc[0:0], 0, 10, 1.0) == 0.0
    df2 = pd.DataFrame({"t": [0.0, 1.0, 2.0, 10.0, 11.0]})
    assert gaps(df2, 3.0) == [(2.0, 10.0)]


def test_phat_hien_cu_dong(synthetic_dir):
    s = load_session(synthetic_dir)
    flags = movement_flags(s.sensor("ACCELEROMETER"))
    moving = set(flags.loc[flags["moving"], "second"])
    assert moving, "phải phát hiện cử động giả lập"
    assert all(57 <= x <= 62 for x in moving)


def test_tom_tat_chat_luong(synthetic_dir):
    q = {x.sensor: x for x in summarize(load_session(synthetic_dir))}
    assert abs(q["PPG"].measured_hz - 25.0) < 0.5
    assert abs(q["EDA"].measured_hz - 1.0) < 0.05
    assert q["HEART_RATE"].valid_ratio < 1.0  # các giây bị đánh dấu MOTION
