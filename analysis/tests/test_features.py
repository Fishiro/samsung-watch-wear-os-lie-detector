import math

import numpy as np

from polygraph_analysis.features import (
    SignalBaseline,
    category_summary,
    compute_baseline,
    extract_features,
    question_windows,
    rmssd,
)
from polygraph_analysis.ingestion import load_session


def test_robust_z():
    b = SignalBaseline(median=70, mad=2, p05=0, p10=0, p90=0, p95=0, n=10)
    assert math.isclose(b.robust_z(72.9652), 1.0, rel_tol=1e-3)
    assert SignalBaseline(70, 0, 0, 0, 0, 0, 3).robust_z(75) is None  # MAD = 0 -> không chia


def test_rmssd():
    assert rmssd(np.array([800.0, 810.0, 790.0, 800.0])) == math.sqrt((100 + 400 + 100) / 3)
    assert rmssd(np.array([800.0])) is None


def test_baseline_bo_giay_cu_dong(synthetic_dir):
    s = load_session(synthetic_dir)
    bl = compute_baseline(s)
    assert bl is not None and math.isclose(bl.start, 0.5) and math.isclose(bl.end, 120.0)
    hr = bl.signals["hr"]
    assert 64 < hr.median < 72 and hr.p05 <= hr.p10 <= hr.median <= hr.p90 <= hr.p95


def test_cua_so_cau_hoi(synthetic_dir):
    qs = question_windows(load_session(synthetic_dir))
    assert [q.question_id for q in qs] == ["Q01", "Q02", "Q03", "Q04", "Q05"]
    w = qs[0].windows(__import__("polygraph_analysis.features", fromlist=["WindowParams"]).WindowParams())
    assert set(w) == {"pre", "listening", "answer", "recovery"}
    assert w["listening"][1] == w["answer"][0]


def test_phan_ung_cai_san_lon_hon_cau_trung_tinh(synthetic_dir):
    f = extract_features(load_session(synthetic_dir))
    assert not f.empty
    assert {"hr_z", "eda_z", "movement_confounded"} <= set(f.columns)
    assert not any("lie" in c.lower() for c in f.columns)  # không có cột "lie score"
    ans = f[f.window == "answer"].set_index("question_id")
    neutral_max = ans.loc[["Q01", "Q02"], "eda_delta"].max()
    assert ans.loc["Q04", "eda_delta"] > neutral_max
    assert ans.loc["Q04", "eda_peak_count"] >= 1
    summary = category_summary(f)
    assert {"category", "window", "n_questions"} <= set(summary.columns)
