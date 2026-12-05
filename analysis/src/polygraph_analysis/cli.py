"""Giao diện dòng lệnh: `python -m polygraph_analysis <lệnh> ...`."""

from __future__ import annotations

import argparse
import sys
from pathlib import Path

from polygraph_analysis.features import extract_features
from polygraph_analysis.ingestion import load_session, validate_session
from polygraph_analysis.reports import build_report
from polygraph_analysis.synthetic import SyntheticConfig, generate_session


def _cmd_validate(args: argparse.Namespace) -> int:
    problems = validate_session(args.session_dir)
    if problems:
        print(f"KHÔNG hợp lệ ({len(problems)} lỗi):")
        for p in problems[:50]:
            print("  -", p)
        return 1
    print("Hợp lệ theo schemas/.")
    return 0


def _cmd_report(args: argparse.Namespace) -> int:
    out = Path(args.out) if args.out else Path(args.session_dir) / "report"
    files = build_report(args.session_dir, out)
    for k, v in files.items():
        print(f"{k:10s} {v}")
    return 0


def _cmd_features(args: argparse.Namespace) -> int:
    df = extract_features(load_session(args.session_dir))
    if args.csv:
        df.to_csv(args.csv, index=False)
        print(f"Đã ghi {len(df)} dòng vào {args.csv}")
    else:
        print(df.to_string())
    return 0


def _cmd_synth(args: argparse.Namespace) -> int:
    cfg = SyntheticConfig(seed=args.seed, baseline_s=args.baseline,
                          movement_at_s=args.movement_at)
    path = generate_session(args.out_dir, cfg)
    print(path)
    return 0


def _cmd_desktop(args: argparse.Namespace) -> int:
    from polygraph_analysis.desktop.app import main as desktop_main

    return desktop_main()


def main(argv: list[str] | None = None) -> int:
    p = argparse.ArgumentParser(prog="polygraph_analysis", description=__doc__)
    sub = p.add_subparsers(dest="cmd", required=True)

    s = sub.add_parser("validate", help="Kiểm tra một thư mục phiên theo schemas/")
    s.add_argument("session_dir")
    s.set_defaults(func=_cmd_validate)

    s = sub.add_parser("report", help="Tạo báo cáo (Markdown, HTML, PNG, CSV)")
    s.add_argument("session_dir")
    s.add_argument("--out", help="Thư mục xuất (mặc định <session_dir>/report)")
    s.set_defaults(func=_cmd_report)

    s = sub.add_parser("features", help="In/xuất bảng đặc trưng theo câu hỏi")
    s.add_argument("session_dir")
    s.add_argument("--csv")
    s.set_defaults(func=_cmd_features)

    s = sub.add_parser("synth", help="Sinh một phiên GIẢ để thử pipeline")
    s.add_argument("out_dir")
    s.add_argument("--seed", type=int, default=7)
    s.add_argument("--baseline", type=float, default=120.0, help="Thời lượng baseline (s)")
    s.add_argument("--movement-at", type=float, default=None, help="Giả lập cử động mạnh tại giây này")
    s.set_defaults(func=_cmd_synth)

    s = sub.add_parser("desktop", help="Mở app desktop điều khiển đồng hồ (cần pip install -e .[desktop])")
    s.set_defaults(func=_cmd_desktop)

    args = p.parse_args(argv)
    return int(args.func(args))


if __name__ == "__main__":
    sys.exit(main())
