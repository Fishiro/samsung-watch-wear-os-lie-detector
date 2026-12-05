import json

import pytest

from polygraph_analysis import schema
from polygraph_analysis.ingestion import load_session, validate_session

from .conftest import EXAMPLE


def test_schemas_hop_le_theo_draft_2020_12():
    for name in ("session", "event", "sample"):
        schema.validator(name)  # check_schema sẽ ném lỗi nếu schema sai


def test_phien_mau_trong_repo_hop_le():
    assert validate_session(EXAMPLE) == []


def test_phien_gia_hop_le_va_doc_duoc(synthetic_dir):
    assert validate_session(synthetic_dir) == []
    s = load_session(synthetic_dir, validate=True)
    assert s.is_synthetic
    assert set(s.samples) == set(schema.SENSOR_TYPES)
    assert s.duration_s > 200
    # mốc thời gian t tính từ đầu phiên, tăng dần
    hr = s.sensor("HEART_RATE")
    assert hr["t"].is_monotonic_increasing and hr["t"].iloc[0] >= 0


def test_phat_hien_loi_schema(tmp_path, synthetic_dir):
    import shutil

    bad = tmp_path / "bad"
    shutil.copytree(synthetic_dir, bad)
    meta = json.loads((bad / "session.json").read_text())
    meta["consent"] = False
    meta["participant_code"] = "Nguyễn Văn A"
    (bad / "session.json").write_text(json.dumps(meta))
    with (bad / "samples_eda.csv").open("a") as f:
        f.write("1,2,3,NOT_A_FLAG,0,1.0\n")
    problems = validate_session(bad)
    joined = "\n".join(problems)
    assert "consent" in joined
    assert "participant_code" in joined
    assert "NOT_A_FLAG" in joined
    with pytest.raises(ValueError):
        load_session(bad, validate=True)


def test_header_sai_bi_bao_loi(tmp_path, synthetic_dir):
    import shutil

    bad = tmp_path / "bad_header"
    shutil.copytree(synthetic_dir, bad)
    p = bad / "samples_heart_rate.csv"
    lines = p.read_text().splitlines()
    lines[0] = lines[0].replace("heart_rate_bpm", "hr")
    p.write_text("\n".join(lines) + "\n")
    assert any("header" in x for x in validate_session(bad))


def test_ibi_ca_lo_chung_timestamp_duoc_trai_theo_tong_ibi():
    import pandas as pd

    from polygraph_analysis.ingestion import spread_ibi_batches

    # 1 nhịp thường, rồi một lô 4 nhịp chung timestamp (màn hình tắt).
    df = pd.DataFrame({
        "sensor_timestamp_ms": [1000, 2000, 2000, 2000, 2000],
        "ibi_ms": [800.0, 700.0, 900.0, -1.0, 1000.0],
        "t": [1.0, 2.0, 2.0, 2.0, 2.0],
    })
    out = spread_ibi_batches(df)
    assert out["t"].tolist() == pytest.approx([1.0, 2.0, 2.7, 3.6, 3.6])
    assert out["t_reconstructed"].tolist() == [False, True, True, True, True]
