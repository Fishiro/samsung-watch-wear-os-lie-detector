"""Báo cáo phiên: Markdown + HTML + biểu đồ timeline + CSV đặc trưng.

Ngôn ngữ báo cáo cố định: chỉ mô tả "phản ứng sinh lý khác baseline". Báo cáo
không bao giờ kết luận người tham gia nói dối hay nói thật.
"""

from __future__ import annotations

import html
from dataclasses import asdict
from pathlib import Path

import matplotlib

matplotlib.use("Agg")
import matplotlib.pyplot as plt  # noqa: E402
import pandas as pd  # noqa: E402

from polygraph_analysis.features import (  # noqa: E402
    WindowParams,
    baseline_window,
    category_summary,
    compute_baseline,
    extract_features,
    question_windows,
)
from polygraph_analysis.ingestion import Session, load_session  # noqa: E402
from polygraph_analysis.quality import movement_flags, movement_per_second, summarize, valid  # noqa: E402

DISCLAIMER = (
    "Báo cáo này mô tả phản ứng sinh lý so với baseline của chính người tham gia. "
    "Nhịp tim, HRV, EDA hay PPG thay đổi KHÔNG phải dấu hiệu đặc hiệu của nói dối: chúng có thể do lo lắng, "
    "vận động, nhiệt độ, caffeine, thiếu ngủ, cảm xúc, bệnh lý hoặc chính việc bị kiểm tra. "
    "Không được dùng báo cáo để kết luận một người nói dối hay nói thật."
)

CONFOUNDER_NOTES = [
    "Cử động tay làm hỏng PPG/HR; các cửa sổ có cờ movement_confounded bị loại khỏi bảng tổng hợp.",
    "EDA phụ thuộc nhiệt độ, mồ hôi và tiếp xúc da; xem nhiệt độ da và chất lượng tín hiệu.",
    "Thứ tự câu hỏi, cách hỏi và người hỏi có thể làm thay đổi phản ứng.",
    "Khi màn hình tắt, SDK gửi dữ liệu theo lô; timestamp phân tích dùng timestamp của SDK.",
    "HRV (RMSSD) chỉ tính khi có đủ IBI hợp lệ; với cửa sổ ngắn giá trị rất không ổn định.",
]

# Bảng màu tham chiếu (dataviz skill): màu chuỗi slot 1, màu nhóm câu hỏi theo thứ tự cố định.
SERIES = "#257de0"
CATEGORY_COLORS = {"NEUTRAL": "#257de0", "COMPARISON": "#f47230", "RELEVANT": "#00b894",
                   "KNOWN_TRUTH": "#f2a600", "KNOWN_FALSE": "#ee7fac"}
TEXT = "#191919"
TEXT_2 = "#666666"
GRID = "#e6e6e6"


def plot_timeline(session: Session, out_png: Path) -> Path:
    """Small multiples (mỗi panel một tín hiệu, một trục): HR, EDA, chuyển động; tô vùng baseline và
    cửa sổ trả lời theo nhóm câu hỏi."""
    panels = [
        ("Nhịp tim (bpm)", valid(session.sensor("HEART_RATE")), "heart_rate_bpm"),
        ("EDA (µS)", valid(session.sensor("EDA")), "skin_conductance"),
    ]
    mv = movement_per_second(session.sensor("ACCELEROMETER"))
    fig, axes = plt.subplots(len(panels) + 1, 1, figsize=(11, 7), sharex=True, constrained_layout=True)
    bl = baseline_window(session)
    qs = question_windows(session)
    used_categories: list[str] = []

    def decorate(ax: plt.Axes, title: str) -> None:
        ax.set_title(title, loc="left", fontsize=10, color=TEXT)
        ax.grid(axis="y", color=GRID, linewidth=0.8)
        for s in ("top", "right"):
            ax.spines[s].set_visible(False)
        for s in ("left", "bottom"):
            ax.spines[s].set_color(GRID)
        ax.tick_params(colors=TEXT_2, labelsize=8)
        if bl:
            ax.axvspan(bl[0], bl[1], color="#efefef", zorder=0)
        for q in qs:
            color = CATEGORY_COLORS.get(q.category or "", "#9c9c9c")
            end = q.answer_end or (q.answer_start or q.question_start) + 1
            ax.axvspan(q.question_start, end, color=color, alpha=0.18, zorder=0, linewidth=0)
            if q.category and q.category not in used_categories:
                used_categories.append(q.category)

    for ax, (title, df, col) in zip(axes, panels, strict=False):
        decorate(ax, title)
        if not df.empty:
            ax.plot(df["t"], df[col], color=SERIES, linewidth=1.5)
        else:
            ax.text(0.5, 0.5, "không có dữ liệu hợp lệ", transform=ax.transAxes, ha="center", color=TEXT_2)

    ax = axes[-1]
    decorate(ax, "Cường độ chuyển động (SD độ lớn gia tốc, đơn vị raw)")
    if not mv.empty:
        ax.plot(mv["second"], mv["movement"], color=SERIES, linewidth=1.5)
        flags = movement_flags(session.sensor("ACCELEROMETER"))
        moving = flags[flags["moving"]]
        if not moving.empty:
            ax.scatter(moving["second"], moving["movement"], s=24, color="#ec4647", zorder=3,
                       edgecolors="white", linewidths=1.5, label="chuyển động mạnh")
    ax.set_xlabel("Thời gian từ đầu phiên (s)", color=TEXT_2, fontsize=9)

    # Chú thích: baseline + các nhóm câu hỏi (vùng tô), đặt phía trên cùng.
    from matplotlib.patches import Patch

    handles = [Patch(color="#efefef", label="Baseline")] + [
        Patch(color=CATEGORY_COLORS.get(c, "#9c9c9c"), alpha=0.35, label=c) for c in used_categories
    ]
    axes[0].legend(handles=handles, loc="lower left", bbox_to_anchor=(0, 1.12), ncol=len(handles),
                   frameon=False, fontsize=8, labelcolor=TEXT_2)
    if session.is_synthetic:
        fig.suptitle("DỮ LIỆU GIẢ (synthetic/fake backend) — chỉ dùng kiểm thử pipeline", color="#dc3c3d",
                     fontsize=10)
    fig.savefig(out_png, dpi=130)
    plt.close(fig)
    return out_png


def _fmt(v: object) -> str:
    if v is None or (isinstance(v, float) and pd.isna(v)):
        return "–"
    if isinstance(v, float):
        return f"{v:.3g}"
    return str(v)


def _md_table(df: pd.DataFrame) -> str:
    if df.empty:
        return "_(không có dữ liệu)_\n"
    cols = list(df.columns)
    lines = ["| " + " | ".join(cols) + " |", "|" + "---|" * len(cols)]
    for _, row in df.iterrows():
        lines.append("| " + " | ".join(_fmt(row[c]) for c in cols) + " |")
    return "\n".join(lines) + "\n"


def build_report(session_dir: str | Path, out_dir: str | Path, params: WindowParams | None = None) -> dict[str, Path]:
    """Tạo báo cáo cho một phiên. Trả về đường dẫn các file đã ghi."""
    session = load_session(session_dir)
    out = Path(out_dir)
    out.mkdir(parents=True, exist_ok=True)

    quality = pd.DataFrame([asdict(q) for q in summarize(session)])
    baseline = compute_baseline(session)
    features = extract_features(session, params)
    summary = category_summary(features)

    files = {
        "timeline": plot_timeline(session, out / "timeline.png"),
        "features": out / "features.csv",
        "quality": out / "quality.csv",
    }
    features.to_csv(files["features"], index=False)
    quality.to_csv(files["quality"], index=False)

    m = session.metadata
    bl_rows = pd.DataFrame(
        [{"tín hiệu": k, **asdict(v)} for k, v in (baseline.signals.items() if baseline else [])]
    )
    key_cols = ["question_id", "category", "window", "duration_s", "hr_delta", "hr_z", "eda_delta", "eda_z",
                "eda_peak_count", "movement_confounded", "hr_recovery_s"]
    feat_view = features[key_cols] if not features.empty else features

    md = [
        f"# Báo cáo phiên {m['participant_code']} — {m['start_time']}",
        "",
        f"> **Giới hạn diễn giải.** {DISCLAIMER}",
        "",
    ]
    if session.is_synthetic:
        md += ["> ⚠ **DỮ LIỆU GIẢ** (backend `fake`/synthetic) — chỉ dùng để kiểm thử pipeline.", ""]
    md += [
        "## Thông tin phiên",
        f"- session_id: `{m['session_id']}`",
        f"- Protocol: `{m['protocol_version']}` · App: `{m['app_version']}`",
        f"- Thiết bị: {m['device']['model']} · {m['device']['os_version']} · backend `{m['device']['sensor_backend']}`"
        f" · SDK `{m['device'].get('sdk_version')}`",
        f"- Thời lượng: {session.duration_s:.0f} s · Kết thúc: `{m.get('end_reason')}`",
        f"- Baseline: {f'{baseline.start:.0f}–{baseline.end:.0f} s' if baseline else 'không có'}",
        "",
        "## Chất lượng tín hiệu",
        _md_table(quality),
        "## Baseline cá nhân",
        "Phân vị chỉ là vùng tham chiếu thống kê trong lúc nghỉ, không phải giới hạn sinh lý.",
        "",
        _md_table(bl_rows),
        "## Đặc trưng theo câu hỏi và cửa sổ",
        "Độ lệch (`_delta`) và robust z-score (`_z`, dựa trên median/MAD) so với baseline của chính người tham gia.",
        "",
        _md_table(feat_view),
        "## Tổng hợp mô tả theo nhóm câu hỏi",
        "Trung vị, đã loại cửa sổ nhiễu chuyển động. Số câu hỏi mỗi nhóm thường quá ít để suy luận thống kê.",
        "",
        _md_table(summary),
        "## Yếu tố gây nhiễu cần cân nhắc",
        *[f"- {n}" for n in CONFOUNDER_NOTES],
        "",
        "## Kết luận",
        "Báo cáo chỉ ghi nhận các cửa sổ có phản ứng sinh lý khác baseline (nếu có) cùng chất lượng tín hiệu. "
        "Không có kết luận nào về tính trung thực của câu trả lời.",
        "",
        "![timeline](timeline.png)",
        "",
    ]
    files["markdown"] = out / "report.md"
    files["markdown"].write_text("\n".join(md), encoding="utf-8")

    files["html"] = out / "report.html"
    files["html"].write_text(_html(m, session, quality, bl_rows, feat_view, summary), encoding="utf-8")
    return files


def _html_table(df: pd.DataFrame) -> str:
    if df.empty:
        return "<p><em>(không có dữ liệu)</em></p>"
    head = "".join(f"<th>{html.escape(str(c))}</th>" for c in df.columns)
    body = "".join(
        "<tr>" + "".join(f"<td>{html.escape(_fmt(row[c]))}</td>" for c in df.columns) + "</tr>"
        for _, row in df.iterrows()
    )
    return f"<table><thead><tr>{head}</tr></thead><tbody>{body}</tbody></table>"


def _html(m: dict, session: Session, quality: pd.DataFrame, bl: pd.DataFrame, feats: pd.DataFrame,
          summary: pd.DataFrame) -> str:
    warn = ('<p class="warn">⚠ DỮ LIỆU GIẢ (backend fake/synthetic) — chỉ dùng để kiểm thử pipeline.</p>'
            if session.is_synthetic else "")
    notes = "".join(f"<li>{html.escape(n)}</li>" for n in CONFOUNDER_NOTES)
    return f"""<!DOCTYPE html>
<html lang="vi"><head><meta charset="utf-8">
<title>Báo cáo phiên {html.escape(m['participant_code'])}</title>
<style>
body {{ font-family: system-ui, sans-serif; color: {TEXT}; max-width: 1100px; margin: 2rem auto; padding: 0 1rem; }}
.disclaimer {{ border-left: 4px solid #f2a600; background: #fff8e6; padding: .75rem 1rem; }}
.warn {{ color: #dc3c3d; font-weight: 600; }}
table {{ border-collapse: collapse; font-size: 13px; margin: .5rem 0 1.5rem; }}
th, td {{ border-bottom: 1px solid {GRID}; padding: 4px 8px; text-align: right; }}
th {{ color: {TEXT_2}; font-weight: 600; }}
td:first-child, th:first-child {{ text-align: left; }}
img {{ max-width: 100%; }}
</style></head><body>
<h1>Báo cáo phiên {html.escape(m['participant_code'])} — {html.escape(m['start_time'])}</h1>
<p class="disclaimer"><strong>Giới hạn diễn giải.</strong> {html.escape(DISCLAIMER)}</p>
{warn}
<p>session_id <code>{html.escape(m['session_id'])}</code>
 · backend <code>{html.escape(m['device']['sensor_backend'])}</code>
 · thời lượng {session.duration_s:.0f} s</p>
<img src="timeline.png" alt="Timeline nhịp tim, EDA và chuyển động với vùng baseline và các câu hỏi">
<h2>Chất lượng tín hiệu</h2>{_html_table(quality)}
<h2>Baseline cá nhân</h2><p>Phân vị chỉ là vùng tham chiếu thống kê, không phải giới hạn sinh lý.</p>{_html_table(bl)}
<h2>Đặc trưng theo câu hỏi và cửa sổ</h2>{_html_table(feats)}
<h2>Tổng hợp mô tả theo nhóm câu hỏi</h2>{_html_table(summary)}
<h2>Yếu tố gây nhiễu</h2><ul>{notes}</ul>
<h2>Kết luận</h2><p>Chỉ ghi nhận các cửa sổ có phản ứng sinh lý khác baseline (nếu có). Không có kết luận nào về tính
trung thực của câu trả lời.</p>
</body></html>
"""
