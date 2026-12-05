from polygraph_analysis.cli import main
from polygraph_analysis.reports import DISCLAIMER, build_report


def test_bao_cao_day_du(synthetic_dir, tmp_path):
    files = build_report(synthetic_dir, tmp_path / "r")
    for key in ("timeline", "features", "quality", "markdown", "html"):
        assert files[key].exists() and files[key].stat().st_size > 0
    md = files["markdown"].read_text(encoding="utf-8")
    page = files["html"].read_text(encoding="utf-8")
    assert "session_id <code>" in page and "timeline.png" in page
    assert DISCLAIMER in md
    assert "DỮ LIỆU GIẢ" in md
    # Báo cáo không bao giờ kết luận nói dối
    lowered = md.lower()
    for forbidden in ("lie score", "deception score", "đang nói dối", "kết luận: nói dối"):
        assert forbidden not in lowered


def test_cli(synthetic_dir, tmp_path, capsys):
    assert main(["validate", str(synthetic_dir)]) == 0
    assert main(["features", str(synthetic_dir), "--csv", str(tmp_path / "f.csv")]) == 0
    assert (tmp_path / "f.csv").exists()
    assert main(["synth", str(tmp_path / "s"), "--seed", "3"]) == 0
    out = capsys.readouterr().out.strip().splitlines()[-1]
    assert main(["report", out]) == 0
