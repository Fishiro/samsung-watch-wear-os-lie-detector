"""App desktop điều khiển đồng hồ (thiết kế Figma D1–D4).

Chạy: `python -m polygraph_analysis desktop` (cần nhóm phụ thuộc `pip install -e ".[desktop]"`).
Đồng hồ là máy đo; app này ghép nối, gửi lệnh (bắt đầu, marker, dừng), nhận trạng thái trực tiếp
qua `live.json` và vẽ biểu đồ ngang. Lệnh ADB chạy ở luồng nền để giao diện không bị đứng.
"""

from __future__ import annotations

import importlib.metadata
import math
import os
import re
import statistics
import sys
import time
from collections.abc import Callable
from pathlib import Path
from typing import Any

import pyqtgraph as pg
from PySide6.QtCore import QByteArray, QObject, QRunnable, QSettings, QSize, Qt, QThreadPool, QTimer, QUrl, Signal
from PySide6.QtGui import QDesktopServices, QFontDatabase, QIcon, QKeySequence, QPainter, QPixmap, QShortcut
from PySide6.QtMultimedia import QMediaDevices, QSoundEffect
from PySide6.QtSvg import QSvgRenderer
from PySide6.QtWidgets import (
    QApplication,
    QCheckBox,
    QComboBox,
    QDialog,
    QFrame,
    QGridLayout,
    QHBoxLayout,
    QLabel,
    QLineEdit,
    QListWidget,
    QListWidgetItem,
    QMainWindow,
    QMenu,
    QMessageBox,
    QPushButton,
    QScrollBar,
    QSizePolicy,
    QSlider,
    QTableWidget,
    QTableWidgetItem,
    QToolButton,
    QVBoxLayout,
    QWidget,
)

from polygraph_analysis.desktop import texts
from polygraph_analysis.desktop.adb import Adb
from polygraph_analysis.desktop.watch import WatchLink, verified_locally

ASSETS = Path(__file__).parent / "assets"
try:
    APP_VERSION = importlib.metadata.version("polygraph-analysis")
except importlib.metadata.PackageNotFoundError:  # bản đóng gói không có metadata pip
    APP_VERSION = "0.2.0"
C = {"bg": "#000000", "surface": "#141416", "surface2": "#1E1E21", "border": "#2A2A2E", "text": "#E8E8EA", "dim": "#A1A1AA",
     "accent": "#9CC3F5", "on_accent": "#0B1B2E", "danger": "#F28B82", "on_danger": "#3A0B07", "ok": "#81C995", "warn": "#FDD663",
     "ibi": "#C58AF9", "move": "#8E8E96"}

STYLE = f"""
* {{ font-family: "Be Vietnam Pro", "Segoe UI", sans-serif; color: {C['text']}; font-size: 13px; }}
QMainWindow, QDialog {{ background: {C['bg']}; }}
QFrame#card {{ background: {C['surface']}; border-radius: 14px; }}
QLabel#dim {{ color: {C['dim']}; }}
QLabel#title {{ font-size: 15px; font-weight: 600; }}
QLabel#big {{ font-size: 32px; font-weight: 700; }}
QLabel#chip {{ background: {C['surface2']}; border-radius: 13px; padding: 4px 10px; }}
QLabel#banner {{ background: {C['surface2']}; border-radius: 10px; padding: 10px 14px; color: {C['accent']}; }}
QLineEdit {{ background: {C['surface2']}; border: 1px solid {C['border']}; border-radius: 10px; padding: 8px 10px; font-size: 15px; }}
QPushButton, QToolButton {{ background: {C['surface2']}; border: none; border-radius: 10px; padding: 9px 14px; font-weight: 500; }}
QPushButton:hover, QToolButton:hover {{ background: #2A2A2E; }}
QPushButton:pressed, QToolButton:pressed {{ background: #3A3A40; padding-top: 10px; padding-bottom: 8px; }}
QPushButton#primary:hover {{ background: #B3D1F8; }}
QPushButton#primary:pressed {{ background: #7FAEEA; }}
QPushButton#danger:hover {{ background: #F6A49D; }}
QPushButton#danger:pressed {{ background: #E06F65; }}
QPushButton#seg:pressed {{ background: #2A3A4D; }}
QPushButton:disabled {{ color: #55555B; }}
QPushButton#primary {{ background: {C['accent']}; color: {C['on_accent']}; }}
QPushButton#danger {{ background: {C['danger']}; color: {C['on_danger']}; }}
QPushButton#ghost {{ background: transparent; color: {C['dim']}; }}
QPushButton#seg {{ background: transparent; color: {C['dim']}; padding: 6px 10px; }}
QPushButton#seg:checked {{ background: {C['accent']}; color: {C['on_accent']}; }}
QToolButton#key {{ background: {C['surface2']}; border-radius: 14px; padding: 10px; font-size: 14px; font-weight: 600; }}
QToolButton#key[next="true"] {{ background: {C['accent']}; color: {C['on_accent']}; }}
QToolButton#key:pressed {{ background: #2A3A4D; }}
QToolButton#key[next="true"]:pressed {{ background: #7FAEEA; }}
QToolButton#key[flash="true"] {{ background: #2E4A6B; border: 2px solid {C['accent']}; }}
QToolButton#key[flash="true"][next="true"] {{ background: #7FAEEA; border: 2px solid #FFFFFF; }}
QToolButton#key:disabled, QToolButton#key[next="true"]:disabled {{ background: {C['surface2']}; color: #55555B; }}
QPushButton#primary:disabled {{ background: #1E2A38; color: #5A6675; }}
QPushButton#danger:disabled {{ background: #2A1A19; color: #6E4A47; }}
QListWidget {{ background: transparent; border: none; }}
QTableWidget {{ background: {C['surface']}; border: none; gridline-color: {C['border']}; selection-background-color: #16222F; }}
QHeaderView::section {{ background: {C['surface2']}; color: {C['dim']}; border: none; padding: 6px; }}
QListWidget::item {{ border-bottom: 1px solid {C['border']}; padding: 6px 2px; }}
QToolButton#menu {{ padding: 9px 16px; }}
QToolButton#menu::menu-indicator {{ image: none; width: 0px; }}
QScrollBar:horizontal {{ background: {C['surface2']}; height: 10px; border-radius: 5px; }}
QScrollBar::handle:horizontal {{ background: #4A4A52; border-radius: 5px; min-width: 40px; }}
QScrollBar::handle:horizontal:hover {{ background: {C['accent']}; }}
QScrollBar::add-line:horizontal, QScrollBar::sub-line:horizontal {{ width: 0px; }}
QMenu {{ background: {C['surface']}; border: 1px solid {C['border']}; border-radius: 10px; padding: 6px; }}
QMenu::item {{ padding: 8px 14px; border-radius: 6px; }}
QMenu::item:selected {{ background: {C['surface2']}; }}
"""

MARKERS = [
    # (nhãn, loại event, phím tắt, icon, kèm nhóm câu hỏi)
    ("Hỏi", "QUESTION_START", "Q", "help", True),
    ("Trả lời", "ANSWER_START", "A", "mic", True),
    ("Xong câu", "ANSWER_END", "Space", "check_circle", True),
    ("Hỏi thêm", "FOLLOW_UP", "F", "reply", True),
    ("Cử động", "MOVEMENT", "M", "directions_run", False),
    ("Ghi chú", "NOTE", "N", "edit", False),
    ("Phân tâm", "DISTRACTION", "D", "warning", False),
    ("Đeo lại", "SENSOR_ADJUSTMENT", "W", "watch", False),
]
CATEGORIES = [("Trung tính", "NEUTRAL"), ("So sánh", "COMPARISON"), ("Liên quan", "RELEVANT")]
FLOW_NEXT = {None: "QUESTION_START", "ANSWER_END": "QUESTION_START", "QUESTION_START": "ANSWER_START", "ANSWER_START": "ANSWER_END"}
STATE_LABEL = {"IDLE": "Sẵn sàng", "AWAITING_CONSENT": "Chờ đồng ý", "CONSENT_DECLINED": "Đã từ chối", "PREPARING": "Đang chuẩn bị",
               "BASELINE": "Baseline", "RUNNING": "Hỏi đáp", "STOPPING": "Đang lưu", "STOPPED": "Đã dừng"}


def icon(name: str, color: str = C["text"], size: int = 24) -> QIcon:
    svg = (ASSETS / "icons" / f"{name}.svg").read_text(encoding="utf-8").replace("<path ", f'<path fill="{color}" ')
    renderer = QSvgRenderer(QByteArray(svg.encode("utf-8")))
    pm = QPixmap(QSize(size * 2, size * 2))
    pm.fill(Qt.GlobalColor.transparent)
    p = QPainter(pm)
    renderer.render(p)
    p.end()
    return QIcon(pm)


class _Signals(QObject):
    done = Signal(object)
    failed = Signal(str)


class _Task(QRunnable):
    def __init__(self, fn: Callable[[], Any]):
        super().__init__()
        self.fn = fn
        self.signals = _Signals()

    def run(self) -> None:
        try:
            self.signals.done.emit(self.fn())
        except Exception as e:  # noqa: BLE001 - lỗi nào cũng báo lên giao diện
            self.signals.failed.emit(str(e) or e.__class__.__name__)


def card(title: str | None = None) -> tuple[QFrame, QVBoxLayout]:
    f = QFrame(objectName="card")
    lay = QVBoxLayout(f)
    lay.setContentsMargins(16, 16, 16, 16)
    lay.setSpacing(10)
    if title:
        lay.addWidget(QLabel(title, objectName="title"))
    return f, lay


class PairDialog(QDialog):
    """D1 · Ghép nối an toàn: kết nối bằng host:port, ghép mới bằng mã 6 số (không lưu mã)."""

    def __init__(self, parent: MainWindow):
        super().__init__(parent)
        self.main = parent
        self.setWindowTitle("Ghép nối đồng hồ")
        self.setMinimumWidth(460)
        lay = QVBoxLayout(self)
        lay.setSpacing(12)
        lay.addWidget(QLabel("Ghép đồng hồ với máy tính", objectName="title"))
        hint = QLabel("Trên đồng hồ: Cài đặt → Tùy chọn nhà phát triển → Gỡ lỗi không dây. "
                      "Kết nối mã hóa TLS; chỉ máy đã ghép mới điều khiển được.", objectName="dim")
        hint.setWordWrap(True)
        lay.addWidget(hint)
        s = QSettings("Polygraph", "Desktop")
        self.host = QLineEdit(s.value("host", "192.168.1.136"))
        self.port = QLineEdit(s.value("port", ""))
        self.port.setPlaceholderText("cổng kết nối")
        row = QHBoxLayout()
        row.addWidget(self.host, 3)
        row.addWidget(self.port, 1)
        lay.addLayout(row)
        btn = QPushButton(icon("link", C["on_accent"]), " Kết nối", objectName="primary")
        btn.clicked.connect(self.do_connect)
        lay.addWidget(btn)
        lay.addWidget(QLabel("Ghép lần đầu (Ghép nối bằng mã)", objectName="dim"))
        self.pair_port = QLineEdit()
        self.pair_port.setPlaceholderText("cổng ghép")
        self.code = QLineEdit()
        self.code.setPlaceholderText("mã 6 số")
        self.code.setMaxLength(6)
        row2 = QHBoxLayout()
        row2.addWidget(self.pair_port)
        row2.addWidget(self.code)
        pb = QPushButton(" Ghép")
        pb.clicked.connect(self.do_pair)
        row2.addWidget(pb)
        lay.addLayout(row2)
        self.msg = QLabel("", objectName="dim")
        self.msg.setWordWrap(True)
        lay.addWidget(self.msg)

    def do_pair(self) -> None:
        hp, code = f"{self.host.text().strip()}:{self.pair_port.text().strip()}", self.code.text().strip()
        self.msg.setText("Đang ghép…")
        self.main.run_bg(lambda: Adb().pair(hp, code), lambda r: self.msg.setText("Đã ghép. Giờ bấm Kết nối."), self.msg.setText)
        self.code.clear()

    def do_connect(self) -> None:
        host, port = self.host.text().strip(), self.port.text().strip()
        if not re.fullmatch(r"[\w.\-]+", host) or not port.isdigit():
            self.msg.setText("Nhập địa chỉ và cổng hợp lệ")
            return
        hp = f"{host}:{port}"
        self.msg.setText("Đang kết nối…")

        def ok(_: Any) -> None:
            s = QSettings("Polygraph", "Desktop")
            s.setValue("host", host)
            s.setValue("port", port)
            self.main.set_device(hp)
            self.accept()
        self.main.run_bg(lambda: Adb().connect(hp), ok, self.msg.setText)


def data_dir() -> Path:
    """Thư mục lưu phiên lấy về: datasets/raw/sessions khi chạy từ repo, ngược lại Documents/Polygraph."""
    saved = QSettings("Polygraph", "Desktop").value("data_dir")
    if saved:
        return Path(saved)
    repo = Path(__file__).resolve().parents[4] / "datasets" / "raw"
    return repo / "sessions" if repo.is_dir() else Path.home() / "Documents" / "Polygraph" / "sessions"


class LibraryDialog(QDialog):
    """D3 · Thư viện phiên: lấy về kèm kiểm tra SHA-256, mở báo cáo, xóa trên đồng hồ khi đã khớp."""

    COLS = ["Phiên", "Bắt đầu", "Thời lượng", "Dung lượng", "Trạng thái"]

    def __init__(self, parent: MainWindow):
        super().__init__(parent)
        self.main = parent
        self.sessions: list[dict[str, Any]] = []
        self.setWindowTitle("Thư viện phiên")
        self.resize(980, 600)
        lay = QVBoxLayout(self)
        head = QHBoxLayout()
        head.addWidget(QLabel("Phiên trên đồng hồ", objectName="title"))
        head.addStretch(1)
        self.dir_lbl = QLabel(f"Lưu vào: {data_dir()}", objectName="dim")
        head.addWidget(self.dir_lbl)
        lay.addLayout(head)
        self.table = QTableWidget(0, len(self.COLS))
        self.table.setHorizontalHeaderLabels(self.COLS)
        self.table.setSelectionBehavior(QTableWidget.SelectionBehavior.SelectRows)
        self.table.setSelectionMode(QTableWidget.SelectionMode.SingleSelection)
        self.table.setEditTriggers(QTableWidget.EditTrigger.NoEditTriggers)
        self.table.verticalHeader().setVisible(False)
        self.table.horizontalHeader().setStretchLastSection(True)
        self.table.itemSelectionChanged.connect(self._sel)
        lay.addWidget(self.table, 1)
        row = QHBoxLayout()
        self.b_refresh = QPushButton(icon("refresh"), " Làm mới")
        self.b_pull = QPushButton(icon("download", C["on_accent"]), " Lấy về", objectName="primary")
        self.b_all = QPushButton(icon("download"), " Lấy tất cả về")
        self.b_report = QPushButton(icon("description"), " Mở báo cáo")
        self.b_folder = QPushButton(icon("folder"), " Mở thư mục")
        self.b_delete = QPushButton(icon("delete", C["danger"]), " Xóa trên đồng hồ", objectName="ghost")
        for b in (self.b_refresh, self.b_pull, self.b_all, self.b_report, self.b_folder):
            row.addWidget(b)
        row.addStretch(1)
        row.addWidget(self.b_delete)
        lay.addLayout(row)
        self.msg = QLabel("Chỉ xóa trên đồng hồ khi bản trên máy đã khớp SHA-256. Không xóa được phiên đang ghi.", objectName="dim")
        lay.addWidget(self.msg)
        self.b_refresh.clicked.connect(self.refresh)
        self.b_pull.clicked.connect(lambda: self.pull([self.current()]))
        self.b_all.clicked.connect(lambda: self.pull([m for m in self.sessions if not self._local_ok(m)]))
        self.b_report.clicked.connect(self.report)
        self.b_folder.clicked.connect(lambda: QDesktopServices.openUrl(QUrl.fromLocalFile(str(self._dest(self.current()) if self.current() else data_dir()))))
        self.b_delete.clicked.connect(self.delete)
        self.refresh()

    def current(self) -> dict[str, Any] | None:
        r = self.table.currentRow()
        return self.sessions[r] if 0 <= r < len(self.sessions) else None

    def _dest(self, m: dict[str, Any]) -> Path:
        return data_dir() / m["session_id"]

    def _local_ok(self, m: dict[str, Any]) -> bool:
        return verified_locally(self._dest(m))

    def _sel(self) -> None:
        m = self.current()
        ok = bool(m) and self._local_ok(m)
        active = bool(m) and m.get("end_time") is None
        self.b_pull.setEnabled(bool(m) and not ok and not active)
        self.b_report.setEnabled(ok)
        self.b_delete.setEnabled(ok and not active)

    def refresh(self) -> None:
        if not self.main.link:
            self.msg.setText("Chưa kết nối đồng hồ")
            return
        self.msg.setText("Đang đọc danh sách phiên…")
        self.main.run_bg(self.main.link.list_sessions, self._fill, self.msg.setText)

    def _fill(self, sessions: list[dict[str, Any]]) -> None:
        self.sessions = sessions
        self.table.setRowCount(len(sessions))
        for i, m in enumerate(sessions):
            start = time.strftime("%d/%m %H:%M", time.localtime(m["start_wall_ms"] / 1000))
            dur = "đang ghi" if not m.get("end_wall_ms") else f"{(m['end_wall_ms'] - m['start_wall_ms']) // 60000:02d}:{(m['end_wall_ms'] - m['start_wall_ms']) // 1000 % 60:02d}"
            if self._local_ok(m):
                st = "Đã lấy về · SHA-256 ✓"
            elif m.get("end_reason") == "APP_KILLED_RECOVERED":
                st = "Bị ngắt · trên đồng hồ"
            else:
                st = "Trên đồng hồ"
            if m.get("device", {}).get("sensor_backend") == "fake":
                st += " · dữ liệu giả"
            for j, v in enumerate([m["participant_code"], start, dur, f"{m['_size_kb']} KB", st]):
                self.table.setItem(i, j, QTableWidgetItem(v))
        self.table.resizeColumnsToContents()
        self.msg.setText(f"{len(sessions)} phiên trên đồng hồ.")
        self._sel()

    def pull(self, items: list[dict[str, Any] | None]) -> None:
        items = [m for m in items if m and m.get("end_time")]
        if not items:
            return
        self.msg.setText(f"Đang lấy {len(items)} phiên về và kiểm tra SHA-256…")
        link, root = self.main.link, data_dir()

        def work() -> list[str]:
            return [link.pull(m["session_id"], root).name for m in items]
        self.main.run_bg(work, lambda r: (self.msg.setText(f"Đã lấy {len(r)} phiên · SHA-256 khớp."), self._fill(self.sessions)), lambda e: self.msg.setText("Lỗi: " + e))

    def report(self) -> None:
        m = self.current()
        if not m:
            return
        d = self._dest(m)
        self.msg.setText("Đang tạo báo cáo…")

        def work() -> Path:
            from polygraph_analysis.cli import main as cli_main
            cli_main(["report", str(d)])
            return d / "report" / "report.html"
        self.main.run_bg(work, lambda p: (self.msg.setText("Đã mở báo cáo."), QDesktopServices.openUrl(QUrl.fromLocalFile(str(p)))), lambda e: self.msg.setText("Lỗi báo cáo: " + e))

    def delete(self) -> None:
        m = self.current()
        if not m or not self._local_ok(m):
            return
        if QMessageBox.question(self, "Xóa trên đồng hồ?", f"Xóa phiên {m['participant_code']} khỏi đồng hồ? Bản trên máy đã khớp SHA-256 và được giữ lại.") != QMessageBox.StandardButton.Yes:
            return
        sid = m["session_id"]
        self.main.run_bg(lambda: self.main.link.delete(sid), lambda a: (self.msg.setText("Đã xóa trên đồng hồ." if a.ok else "Không xóa được: " + a.data), self.refresh()))


class MainWindow(QMainWindow):
    def __init__(self) -> None:
        super().__init__()
        self.setWindowTitle(f"Polygraph {APP_VERSION} · điều khiển phiên")
        self.setWindowIcon(QIcon(str(ASSETS / "polygraph.ico")))
        self.resize(1600, 900)
        self.pool = QThreadPool.globalInstance()
        self._tasks: set[_Task] = set()
        self.link: WatchLink | None = None
        self.serial: str | None = None
        self.live_busy = False
        self.last_live: dict[str, Any] | None = None
        self.session_id: str | None = None
        self.q_index = 1
        self.category = "NEUTRAL"
        self.last_flow: str | None = None
        self.series: dict[str, tuple[list[float], list[float]]] = {}
        self.last_update = 0
        self.last_event_ms = 0
        self.pending: set[str] = set()  # marker đang chờ đồng hồ xác nhận (chống gửi trùng)
        self.busy: set[QPushButton] = set()  # nút hành động đang chờ phản hồi
        self.window_s = 60
        self.follow = True
        self.t_end = 0.0
        self._scroll_internal = False
        self.t_baseline_end: float | None = None
        self.answer_start_t: float | None = None
        s = QSettings("Polygraph", "Desktop")
        self.sound_on = str(s.value("sound_on", "true")) == "true"
        self.cues: dict[str, QSoundEffect] = {}
        self._make_cues(str(s.value("sound_device", "")), float(s.value("sound_vol", 0.8)))
        self._build()
        self.live_timer = QTimer(self, interval=1000, timeout=self.poll_live)
        self.ping_timer = QTimer(self, interval=5000, timeout=self.ping)
        s = QSettings("Polygraph", "Desktop")
        if s.value("host") and s.value("port"):
            hp = f"{s.value('host')}:{s.value('port')}"
            self.run_bg(lambda: Adb().connect(hp), lambda _: self.set_device(hp), lambda e: self.log(f"Chưa kết nối: {e}"))

    # ---------- dựng giao diện ----------
    def _build(self) -> None:
        root = QWidget()
        self.setCentralWidget(root)
        v = QVBoxLayout(root)
        v.setContentsMargins(0, 0, 0, 0)
        v.setSpacing(0)
        v.addWidget(self._topbar())
        body = QHBoxLayout()
        body.setContentsMargins(20, 20, 20, 12)
        body.setSpacing(16)
        body.addWidget(self._rail())
        body.addWidget(self._charts(), 1)
        body.addWidget(self._log_panel())
        v.addLayout(body, 1)
        foot = QLabel("ⓘ  " + texts.DISCLAIMER, objectName="dim")
        foot.setContentsMargins(24, 0, 24, 12)
        v.addWidget(foot)
        for _label, etype, key, _, _ in MARKERS:
            sc = QShortcut(QKeySequence(Qt.Key.Key_Space if key == "Space" else key), self)
            sc.activated.connect(lambda e=etype: self._shortcut(e))

    def _topbar(self) -> QWidget:
        bar = QFrame()
        bar.setStyleSheet(f"QFrame {{ border-bottom: 1px solid {C['border']}; }} QLabel, QPushButton {{ border: none; }}")
        h = QHBoxLayout(bar)
        h.setContentsMargins(20, 10, 20, 10)
        logo = QLabel()
        logo.setPixmap(QIcon(str(ASSETS / "polygraph.png")).pixmap(32, 32))
        h.addWidget(logo)
        h.addWidget(QLabel("Polygraph", objectName="title"))
        self.session_lbl = QLabel("", objectName="dim")
        h.addWidget(self.session_lbl)
        h.addStretch(1)
        self.chip_state = QLabel("● Chưa kết nối", objectName="chip")
        self.chip_dev = QLabel("Đồng hồ: —", objectName="chip")
        self.chip_bat = QLabel("Pin —", objectName="chip")
        for c in (self.chip_state, self.chip_dev, self.chip_bat):
            h.addWidget(c)
        lib = QPushButton(icon("folder", C["dim"]), " Thư viện phiên", objectName="ghost")
        lib.clicked.connect(lambda: LibraryDialog(self).exec())
        h.addWidget(lib)
        pair = QPushButton(icon("link", C["dim"]), " Ghép nối", objectName="ghost")
        pair.clicked.connect(lambda: PairDialog(self).exec())
        h.addWidget(pair)
        menu_btn = QToolButton(objectName="menu")
        menu_btn.setIcon(icon("menu", C["dim"]))
        menu_btn.setText(" Menu")
        menu_btn.setToolButtonStyle(Qt.ToolButtonStyle.ToolButtonTextBesideIcon)
        menu_btn.setPopupMode(QToolButton.ToolButtonPopupMode.InstantPopup)
        m = QMenu(menu_btn)
        m.addAction(icon("link"), "Ghép nối", lambda: PairDialog(self).exec())
        m.addAction(icon("folder"), "Thư viện phiên", lambda: LibraryDialog(self).exec())
        m.addAction(icon("volume_up"), "Nghe thử âm báo", self.show_sounds)
        m.addAction(icon("description"), "Điều khoản", self.show_terms)
        m.addAction(icon("info"), "Ghi công & giấy phép", self.show_credits)
        menu_btn.setMenu(m)
        h.addWidget(menu_btn)
        return bar

    def _rail(self) -> QWidget:
        w = QWidget()
        w.setFixedWidth(340)
        v = QVBoxLayout(w)
        v.setContentsMargins(0, 0, 0, 0)
        v.setSpacing(14)
        f, lay = card("Phiên")
        lay.addWidget(QLabel("Người tham gia", objectName="dim"))
        self.participant = QLineEdit(QSettings("Polygraph", "Desktop").value("participant", "P001"))
        self.participant.setMaxLength(4)
        lay.addWidget(self.participant)
        self.btn_start = QPushButton(icon("play_arrow", C["on_accent"]), " Bắt đầu (chờ đồng ý trên đồng hồ)", objectName="primary")
        self.btn_start.clicked.connect(self.start_session)
        lay.addWidget(self.btn_start)
        row = QHBoxLayout()
        self.btn_baseline = QPushButton(icon("skip_next"), " Xong baseline")
        self.btn_baseline.clicked.connect(lambda: self.send(lambda: self.link.end_baseline(), "Xong baseline", self.btn_baseline, "Đang gửi…"))
        self.btn_cancel = QPushButton(" Hủy yêu cầu", objectName="ghost")
        self.btn_cancel.clicked.connect(lambda: self.send(lambda: self.link.cancel(), "Hủy yêu cầu đồng ý", self.btn_cancel, "Đang hủy…"))
        row.addWidget(self.btn_baseline)
        row.addWidget(self.btn_cancel)
        lay.addLayout(row)
        self.btn_stop = QPushButton(icon("stop", C["on_danger"]), " Dừng phiên", objectName="danger")
        self.btn_stop.clicked.connect(self.stop_session)
        lay.addWidget(self.btn_stop)
        v.addWidget(f)

        f, lay = card("Câu hỏi")
        row = QHBoxLayout()
        self.q_lbl = QLabel("Q01", objectName="big")
        row.addWidget(self.q_lbl)
        row.addStretch(1)
        prev = QPushButton(icon("undo"), "")
        prev.clicked.connect(lambda: self.set_q(self.q_index - 1))
        nxt = QPushButton(icon("skip_next"), "")
        nxt.clicked.connect(lambda: self.set_q(self.q_index + 1))
        row.addWidget(prev)
        row.addWidget(nxt)
        lay.addLayout(row)
        seg = QHBoxLayout()
        self.seg_btns: dict[str, QPushButton] = {}
        for label, code in CATEGORIES:
            b = QPushButton(label, objectName="seg", checkable=True)
            b.clicked.connect(lambda _=False, c=code: self.set_category(c))
            seg.addWidget(b)
            self.seg_btns[code] = b
        lay.addLayout(seg)
        self.set_category("NEUTRAL")
        v.addWidget(f)

        f, lay = card("Marker")
        grid = QGridLayout()
        grid.setSpacing(10)
        self.key_btns: dict[str, QToolButton] = {}
        for i, (label, etype, key, ic, _) in enumerate(MARKERS):
            b = QToolButton(objectName="key")
            b.setText(f"{label}\n{key}")
            b.setIcon(icon(ic, C["accent"]))
            b.setIconSize(QSize(26, 26))
            b.setToolButtonStyle(Qt.ToolButtonStyle.ToolButtonTextUnderIcon)
            b.setSizePolicy(QSizePolicy.Policy.Expanding, QSizePolicy.Policy.Expanding)
            b.setMinimumHeight(84)
            b.clicked.connect(lambda _=False, e=etype: self.mark(e))
            grid.addWidget(b, i // 2, i % 2)
            self.key_btns[etype] = b
        lay.addLayout(grid, 1)
        hint = QLabel("Ô sáng là bước kế tiếp. Mỗi marker có xác nhận từ đồng hồ.", objectName="dim")
        hint.setWordWrap(True)
        lay.addWidget(hint)
        v.addWidget(f, 1)
        self._refresh_next()
        return w

    def _charts(self) -> QWidget:
        f, lay = card("Tín hiệu theo thời gian")
        self.banner = QLabel("", objectName="banner")
        self.banner.hide()
        lay.addWidget(self.banner)
        pg.setConfigOptions(antialias=True, background=C["surface"], foreground=C["dim"])
        self.glw = pg.GraphicsLayoutWidget()
        self.plots: dict[str, pg.PlotItem] = {}
        self.curves: dict[str, pg.PlotDataItem] = {}
        first = None
        for i, (key, title, color) in enumerate([("hr", "Nhịp tim (bpm)", C["accent"]), ("eda", "EDA (µS)", C["ok"]),
                                                 ("ibi", "IBI (ms)", C["ibi"]), ("move", "Chuyển động", C["move"])]):
            p = self.glw.addPlot(row=i, col=0)
            p.setTitle(f"<span style='color:{C['dim']}'>{title}</span>", justify="left")
            p.showGrid(x=True, y=True, alpha=0.12)
            # Trục ngang do thanh cuộn điều khiển (không tự thu nhỏ); trục dọc co theo đoạn đang xem.
            p.setMouseEnabled(x=False, y=False)
            p.disableAutoRange(axis="x")
            p.enableAutoRange(axis="y")
            p.setAutoVisible(y=True)
            p.setLimits(xMin=0)
            if first is None:
                first = p
            else:
                p.setXLink(first)
            self.plots[key] = p
            self.curves[key] = p.plot([], [], pen=pg.mkPen(color, width=2))
        self.plots["move"].setLabel("bottom", "giây từ đầu phiên")
        lay.addWidget(self.glw, 1)
        # Cửa sổ thời gian cố định + một thanh cuộn ngang chung cho mọi biểu đồ.
        nav = QHBoxLayout()
        self.win_btns: dict[int, QPushButton] = {}
        for secs, label in [(60, "1 phút"), (120, "2 phút"), (300, "5 phút")]:
            b = QPushButton(label, objectName="seg", checkable=True)
            b.clicked.connect(lambda _=False, s=secs: self.set_window(s))
            nav.addWidget(b)
            self.win_btns[secs] = b
        self.scroll = QScrollBar(Qt.Orientation.Horizontal)
        self.scroll.setRange(0, 0)
        self.scroll.valueChanged.connect(self._on_scroll)
        nav.addWidget(self.scroll, 1)
        self.btn_live = QPushButton(icon("skip_next"), " Về hiện tại", objectName="ghost")
        self.btn_live.clicked.connect(self.follow_live)
        nav.addWidget(self.btn_live)
        lay.addLayout(nav)
        self.set_window(60)
        return f

    def set_window(self, secs: int) -> None:
        self.window_s = secs
        for s, b in self.win_btns.items():
            b.setChecked(s == secs)
        self._sync_scroll()

    def follow_live(self) -> None:
        self.follow = True
        self._sync_scroll()

    def _on_scroll(self, value: int) -> None:
        if self._scroll_internal:
            return
        # Người dùng kéo về cuối thì lại bám theo thời gian thực.
        self.follow = value >= self.scroll.maximum() - 5
        self._apply_window()

    def _sync_scroll(self) -> None:
        """Cập nhật thanh cuộn theo độ dài dữ liệu (đơn vị 0,1 giây) rồi đặt lại khung nhìn."""
        span = max(0, self.t_end - self.window_s)
        self._scroll_internal = True
        self.scroll.setRange(0, int(span * 10))
        self.scroll.setPageStep(int(self.window_s * 10))
        if self.follow:
            self.scroll.setValue(self.scroll.maximum())
        self._scroll_internal = False
        self.t_baseline_end: float | None = None
        self.answer_start_t: float | None = None
        s = QSettings("Polygraph", "Desktop")
        self.sound_on = str(s.value("sound_on", "true")) == "true"
        self.cues: dict[str, QSoundEffect] = {}
        self._make_cues(str(s.value("sound_device", "")), float(s.value("sound_vol", 0.8)))
        self.btn_live.setVisible(not self.follow)
        self._apply_window()

    def _apply_window(self) -> None:
        start = self.scroll.value() / 10
        self.plots["hr"].setXRange(start, start + self.window_s, padding=0)

    def _log_panel(self) -> QWidget:
        f, lay = card("Nhật ký event")
        f.setFixedWidth(320)
        self.log_list = QListWidget()
        lay.addWidget(self.log_list, 1)
        lay.addWidget(QLabel("Chất lượng tín hiệu", objectName="title"))
        self.quality = QLabel("—", objectName="dim")
        self.quality.setWordWrap(True)
        lay.addWidget(self.quality)
        return f

    # ---------- nền ----------
    def run_bg(self, fn: Callable[[], Any], on_ok: Callable[[Any], None] | None = None, on_err: Callable[[str], None] | None = None) -> None:
        t = _Task(fn)
        self._tasks.add(t)
        t.signals.done.connect(lambda r: (self._tasks.discard(t), on_ok and on_ok(r)))
        t.signals.failed.connect(lambda e: (self._tasks.discard(t), (on_err or (lambda m: self.log("Lỗi: " + m)))(e)))
        self.pool.start(t)

    def set_device(self, serial: str) -> None:
        self.serial = serial
        self.link = WatchLink(Adb(serial=serial))
        self.chip_dev.setText(f"Đồng hồ: {serial} · TLS")
        self.log(f"Đã kết nối {serial}")
        self.ping()
        self.live_timer.start()
        self.ping_timer.start()

    def ping(self) -> None:
        if self.link:
            self.run_bg(self.link.ping, lambda a: None, lambda e: self.chip_state.setText("● Mất kết nối"))

    def poll_live(self) -> None:
        if not self.link or self.live_busy:
            return
        self.live_busy = True

        def done(d: Any) -> None:
            self.live_busy = False
            if d:
                self.update_live(d)

        def fail(e: str) -> None:
            self.live_busy = False
            self.chip_state.setText("● Mất kết nối")
        self.run_bg(self.link.live, done, fail)

    # ---------- trạng thái trực tiếp ----------
    def update_live(self, d: dict[str, Any]) -> None:
        self.last_live = d
        state = d.get("state", "IDLE")
        self.chip_state.setText("● " + STATE_LABEL.get(state, state))
        self.chip_bat.setText(f"Pin {d.get('battery_pct', '—')}%")
        recording = state in ("PREPARING", "BASELINE", "RUNNING", "STOPPING")
        if state == "AWAITING_CONSENT":
            self.banner.setText(f"Chờ {d.get('participant_code') or ''} đồng ý trên đồng hồ… Phiên chỉ ghi khi người tham gia tự nhấn Đồng ý.")
            self.banner.show()
        elif state == "CONSENT_DECLINED":
            self.banner.setText("Người tham gia đã từ chối. Không có dữ liệu nào được ghi.")
            self.banner.show()
        else:
            self.banner.hide()
        if d.get("error"):
            self.banner.setText("Đồng hồ báo: " + d["error"])
            self.banner.show()
        awaiting = state == "AWAITING_CONSENT"
        self.btn_start.setText(" Chờ đồng ý trên đồng hồ…" if awaiting else " Bắt đầu (chờ đồng ý trên đồng hồ)")
        # Nút đang chờ phản hồi giữ nguyên trạng thái khóa để không bị bấm lặp.
        for b, on in ((self.btn_start, not recording and not awaiting), (self.btn_baseline, state == "BASELINE"), (self.btn_stop, recording)):
            if b not in self.busy:
                b.setEnabled(on)
        self.btn_cancel.setVisible(awaiting)
        for b in self.key_btns.values():
            b.setEnabled(state == "RUNNING")
        sid = d.get("session_id")
        if recording and sid != self.session_id:
            self.session_id = sid
            self.series = {k: ([], []) for k in self.curves}
            self.t_end, self.follow = 0.0, True
            self.t_baseline_end, self.answer_start_t = None, None
            for p in self.plots.values():
                for item in list(p.items):
                    if isinstance(item, pg.InfiniteLine):
                        p.removeItem(item)
            self.q_index, self.last_flow = 0, None
            self.set_q(1)
            self.log(f"Phiên {d.get('participant_code')} bắt đầu ({sid[:8]})")
            if d.get("start_wall_ms"):
                start = d["start_wall_ms"]
                self.run_bg(lambda: self.link.history(sid, start), self._seed_history, lambda e: self.log("Không nạp được lịch sử: " + e))
        if recording:
            self.participant.setText(d.get("participant_code") or "")
        self.participant.setEnabled(not recording and state != "AWAITING_CONSENT")
        ev = d.get("last_event") or {}
        if recording and d.get("start_wall_ms") and ev.get("timestamp_wall_ms", 0) > self.last_event_ms:
            # Vạch marker lấy từ sự kiện thật của đồng hồ, nên marker gửi từ đâu cũng hiện.
            self.last_event_ms = ev["timestamp_wall_ms"]
            et = ev.get("event_type")
            if et == "BASELINE_END":
                self.t_baseline_end = (ev["timestamp_wall_ms"] - d["start_wall_ms"]) / 1000
            if et not in ("BASELINE_START", "SYSTEM"):
                t = (ev["timestamp_wall_ms"] - d["start_wall_ms"]) / 1000
                color = C["accent"] if et in ("QUESTION_START", "BASELINE_END") else C["warn"] if et == "MOVEMENT" else C["text"]
                for p in self.plots.values():
                    p.addItem(pg.InfiniteLine(t, angle=90, pen=pg.mkPen(color, width=1.2)))
        if recording and d.get("start_wall_ms"):
            el = (d["updated_wall_ms"] - d["start_wall_ms"]) / 1000
            self.session_lbl.setText(f"{d.get('participant_code')} · {int(el // 60):02d}:{int(el % 60):02d} · {STATE_LABEL.get(state, state)}")
            if d["updated_wall_ms"] != self.last_update:
                self.last_update = d["updated_wall_ms"]
                self._append(el, d.get("sensors", {}))
        elif not recording:
            self.session_lbl.setText("")
        q = []
        for k, label in [("HEART_RATE", "Nhịp tim"), ("EDA", "EDA"), ("IBI", "IBI"), ("ACCELEROMETER", "Gia tốc")]:
            s = d.get("sensors", {}).get(k)
            if s and s.get("valid_ratio") is not None:
                q.append(f"{label}: {s['valid_ratio'] * 100:.0f}% · {s.get('hz') or 0:.1f} Hz")
        self.quality.setText("\n".join(q) or "—")

    def _seed_history(self, hist: dict[str, tuple[list[float], list[float]]]) -> None:
        """Ghép lịch sử phiên (đọc từ CSV trên đồng hồ) với các điểm trực tiếp đã nhận."""
        for k, (hx, hy) in hist.items():
            xs, ys = self.series.get(k, ([], []))
            last = hx[-1] if hx else -1.0
            tail = [(x, y) for x, y in zip(xs, ys, strict=True) if x > last]
            nx, ny = list(hx) + [p[0] for p in tail], list(hy) + [p[1] for p in tail]
            self.series[k] = (nx, ny)
            if k in self.curves:
                self.curves[k].setData(nx, ny)
            if nx:
                self.t_end = max(self.t_end, nx[-1])
        self._sync_scroll()

    def _append(self, t: float, sensors: dict[str, Any]) -> None:
        def last(k: str) -> list[float]:
            return [v for v in (sensors.get(k, {}).get("last") or []) if v is not None]
        # Bỏ giá trị chưa hợp lệ (0 bpm lúc cảm biến chưa bắt được nhịp) để trục không bị kéo giãn.
        vals = {"hr": [v for v in last("HEART_RATE")[:1] if v > 20], "eda": last("EDA")[:1], "ibi": [v for v in last("IBI")[:1] if v > 200]}
        acc = last("ACCELEROMETER")
        if len(acc) == 3:
            vals["move"] = [math.sqrt(sum(a * a for a in acc))]
        for k, v in vals.items():
            if v:
                xs, ys = self.series.setdefault(k, ([], []))
                xs.append(t)
                ys.append(v[0])
                self.curves[k].setData(xs, ys)
        self.t_end = max(self.t_end, t)
        self._sync_scroll()

    # ---------- thao tác ----------
    def log(self, text: str) -> None:
        self.log_list.insertItem(0, QListWidgetItem(f"{time.strftime('%H:%M:%S')}  {text}"))

    def _hold(self, b: QPushButton, text: str) -> Callable[[], None]:
        """Khóa nút và đổi chữ ngay khi bấm (tránh bấm lặp); trả về hàm khôi phục."""
        old = b.text()
        self.busy.add(b)
        b.setEnabled(False)
        b.setText(" " + text)

        def restore() -> None:
            self.busy.discard(b)
            b.setText(old)
            if self.last_live:
                self.update_live(self.last_live)
        return restore

    def send(self, fn: Callable[[], Any], label: str, button: QPushButton | None = None, busy_text: str = "Đang gửi…") -> None:
        if not self.link:
            self.log("Chưa kết nối đồng hồ")
            return
        restore = self._hold(button, busy_text) if button else (lambda: None)

        def ok(a: Any) -> None:
            restore()
            self.log(label + (" ✓" if getattr(a, "ok", True) else f" ✗ {a.data}"))

        def err(e: str) -> None:
            restore()
            self.log(f"{label} ✗ {e}")
        self.run_bg(fn, ok, err)

    def start_session(self) -> None:
        code = self.participant.text().strip().upper()
        if not re.fullmatch(r"P\d{3}", code):
            QMessageBox.warning(self, "Mã không hợp lệ", "Mã người tham gia phải dạng P001.")
            return
        if not self.link:
            PairDialog(self).exec()
            return
        QSettings("Polygraph", "Desktop").setValue("participant", code)
        self.send(lambda: self.link.request_start(code), f"Yêu cầu bắt đầu {code} (chờ đồng ý trên đồng hồ)", self.btn_start, "Đang gửi yêu cầu…")

    def stop_session(self) -> None:
        if QMessageBox.question(self, "Dừng phiên?", "Đồng hồ lưu dữ liệu cuối rồi đóng phiên. Không thể tiếp tục phiên này.") \
                == QMessageBox.StandardButton.Yes:
            self.send(lambda: self.link.stop(), "Dừng phiên", self.btn_stop, "Đang lưu…")

    def set_q(self, n: int) -> None:
        self.q_index = max(1, n)
        self.q_lbl.setText(f"Q{self.q_index:02d}")

    def set_category(self, code: str) -> None:
        self.category = code
        for c, b in self.seg_btns.items():
            b.setChecked(c == code)

    def _set_prop(self, w: QWidget, name: str, value: str) -> None:
        w.setProperty(name, value)
        w.style().unpolish(w)
        w.style().polish(w)

    def _flash(self, etype: str, text: str | None = None) -> None:
        """Phản hồi trên phím marker (cả khi bấm bằng phím tắt).

        text None: đang gửi, phím sáng và hiện "…" cho tới khi có kết quả.
        text "✓"/"✗": kết quả từ đồng hồ, giữ 0,7 giây rồi trở lại bình thường.
        """
        b = self.key_btns[etype]
        label, _, key, _, _ = next(m for m in MARKERS if m[1] == etype)
        self._set_prop(b, "flash", "true")
        b.setText(f"{label} {text or '…'}\n{key}")
        if text is None:
            return

        def reset() -> None:
            if etype in self.pending:
                return
            self._set_prop(b, "flash", "false")
            b.setText(f"{label}\n{key}")
        QTimer.singleShot(700, reset)

    def _refresh_next(self) -> None:
        nxt = FLOW_NEXT.get(self.last_flow, "QUESTION_START")
        for etype, b in self.key_btns.items():
            ic = next(m[3] for m in MARKERS if m[1] == etype)
            # Ô sáng nền xanh: icon đổi sang màu tối để không bị chìm.
            b.setIcon(icon(ic, C["on_accent"] if etype == nxt else C["accent"]))
            b.setProperty("next", "true" if etype == nxt else "false")
            b.style().unpolish(b)
            b.style().polish(b)

    def _shortcut(self, etype: str) -> None:
        if isinstance(QApplication.focusWidget(), QLineEdit):
            return
        if self.key_btns[etype].isEnabled():
            self.mark(etype)

    def mark(self, etype: str) -> None:
        if not self.link:
            return
        if etype in self.pending:
            return  # đang chờ xác nhận lần bấm trước
        label, _, _, _, with_cat = next(m for m in MARKERS if m[1] == etype)
        qid = f"Q{self.q_index:02d}"
        cat = self.category if with_cat else None
        self.pending.add(etype)
        self._flash(etype)

        def done(ack: Any) -> None:
            self.pending.discard(etype)
            if not ack.ok:
                self._flash(etype, "✗")
                self.log(f"{label} ✗ {ack.data}")
                return
            self.log(f"{label} · {qid}" + (f" · {cat}" if cat else "") + " ✓")
            self._flash(etype, "✓")

            if self.last_live and ack.wall_ms and self.last_live.get("start_wall_ms"):
                t_ack = (ack.wall_ms - self.last_live["start_wall_ms"]) / 1000
                if etype == "ANSWER_START":
                    self.answer_start_t = t_ack
                elif etype == "ANSWER_END" and self.answer_start_t is not None:
                    a, q = self.answer_start_t, qid
                    # Phản ứng sinh lý trễ vài giây: chờ 5 s rồi mới so với baseline.
                    QTimer.singleShot(5000, lambda: self.evaluate(q, a, t_ack))
            if etype in FLOW_NEXT.values():
                self.last_flow = etype
                if etype == "ANSWER_END":
                    self.set_q(self.q_index + 1)
                self._refresh_next()
        def fail(e: str) -> None:
            self.pending.discard(etype)
            self._flash(etype, "✗")
            self.log(f"{label} ✗ {e}")
        self.run_bg(lambda: self.link.mark(etype, qid, cat), done, fail)

    # ---------- âm báo theo mức lệch baseline ----------
    def evaluate(self, qid: str, start: float, end: float) -> None:
        """So cửa sổ trả lời với baseline của chính người tham gia (robust z của HR, EDA).

        Chỉ báo mức lệch sinh lý; không phải kết luận nói dối hay nói thật.
        """
        if self.t_baseline_end is None:
            self.log(f"{qid}: chưa biết mốc kết thúc baseline, không đánh giá")
            return
        zs = {}
        for key, name in (("hr", "Nhịp tim"), ("eda", "EDA")):
            xs, ys = self.series.get(key, ([], []))
            base = [y for x, y in zip(xs, ys, strict=True) if 10 <= x <= self.t_baseline_end]
            win = [y for x, y in zip(xs, ys, strict=True) if start <= x <= end + 4]
            if len(base) < 20 or len(win) < 3:
                continue
            med = statistics.median(base)
            mad = statistics.median(abs(y - med) for y in base) * 1.4826 or 1e-6
            zs[name] = (statistics.median(win) - med) / mad
        if not zs:
            self.log(f"{qid}: chưa đủ dữ liệu để so với baseline")
            return
        above = any(abs(z) >= 2 for z in zs.values())
        detail = ", ".join(f"{n} z={z:+.1f}" for n, z in zs.items())
        self.log(f"{qid}: phản ứng {'VƯỢT' if above else 'trong'} ngưỡng baseline ({detail})")
        self.play_cue("above" if above else "within")

    def _make_cues(self, device_id: str, volume: float) -> None:
        """Tạo hiệu ứng âm báo trên loa đã chọn (rỗng = loa mặc định của Windows)."""
        dev = next((d for d in QMediaDevices.audioOutputs() if bytes(d.id()).decode("utf-8", "replace") == device_id), None)
        for fx in self.cues.values():
            fx.deleteLater()
        self.cues = {}
        for kind in ("above", "within"):
            fx = QSoundEffect(dev, self) if dev else QSoundEffect(self)
            fx.setSource(QUrl.fromLocalFile(str(ASSETS / "sounds" / f"cue_{kind}.wav")))
            fx.setVolume(volume)
            self.cues[kind] = fx

    def play_cue(self, kind: str) -> None:
        """Phát âm báo 2 lần, cách nhau 0,6 giây."""
        if not self.sound_on:
            return
        fx = self.cues[kind]
        if fx.status() != QSoundEffect.Status.Ready:
            self.log(f"Không phát được âm báo ({fx.status().name}): kiểm tra loa và tệp âm thanh")
            return
        if fx.volume() < 0.05:
            self.log("Âm báo đang để âm lượng 0: chỉnh trong Menu → Nghe thử âm báo")
        fx.play()
        QTimer.singleShot(1300 if kind == "above" else 850, fx.play)

    # ---------- menu ----------
    def _text_dialog(self, title: str, rows: list[tuple[str, str]]) -> None:
        d = QDialog(self)
        d.setWindowTitle(title)
        d.setMinimumWidth(620)
        lay = QVBoxLayout(d)
        lay.addWidget(QLabel(title, objectName="title"))
        for i, (h, b) in enumerate(rows, 1):
            lab = QLabel(f"<b>{i}. {h}</b><br><span style='color:{C['dim']}'>{b}</span>")
            lab.setWordWrap(True)
            lay.addWidget(lab)
        d.exec()

    def show_terms(self) -> None:
        self._text_dialog(f"Điều khoản tham gia · {texts.TERMS_VERSION}", texts.TERMS)

    def show_credits(self) -> None:
        self._text_dialog("Ghi công & giấy phép", texts.CREDITS)

    def show_sounds(self) -> None:
        """D4b · Âm báo: nghe thử, bật/tắt, âm lượng."""
        d = QDialog(self)
        d.setWindowTitle("Âm báo")
        d.setMinimumWidth(560)
        lay = QVBoxLayout(d)
        lay.addWidget(QLabel("Âm báo sau mỗi câu trả lời", objectName="title"))
        note = QLabel("Phát 5 giây sau \"Xong câu\", lặp 2 lần. Báo mức lệch của nhịp tim và EDA so với baseline của chính "
                      "người tham gia (robust z ≥ 2), không phải kết luận nói dối hay nói thật.", objectName="dim")
        note.setWordWrap(True)
        lay.addWidget(note)
        for kind, title in (("above", "Vượt ngưỡng baseline"), ("within", "Trong ngưỡng baseline")):
            row = QHBoxLayout()
            row.addWidget(QLabel(title))
            row.addStretch(1)
            b = QPushButton(icon("play_arrow"), " Nghe thử ×2")
            b.clicked.connect(lambda _=False, k=kind: self._preview(k))
            row.addWidget(b)
            lay.addLayout(row)
        lay.addWidget(QLabel("Loa phát", objectName="dim"))
        dev_box = QComboBox()
        dev_box.addItem("Loa mặc định của Windows", "")
        saved = str(QSettings("Polygraph", "Desktop").value("sound_device", ""))
        for dv in QMediaDevices.audioOutputs():
            did = bytes(dv.id()).decode("utf-8", "replace")
            dev_box.addItem(dv.description(), did)
            if did == saved:
                dev_box.setCurrentIndex(dev_box.count() - 1)
        lay.addWidget(dev_box)
        on = QCheckBox("Bật âm báo")
        on.setChecked(self.sound_on)
        lay.addWidget(on)
        vol = QSlider(Qt.Orientation.Horizontal)
        vol.setRange(0, 100)
        vol.setValue(int(self.cues["above"].volume() * 100))
        lay.addWidget(QLabel("Âm lượng", objectName="dim"))
        lay.addWidget(vol)
        lay.addWidget(QLabel("Âm thanh: arach/peal, giấy phép MIT (xem Ghi công).", objectName="dim"))

        def save() -> None:
            self.sound_on = on.isChecked()
            for fx in self.cues.values():
                fx.setVolume(vol.value() / 100)
            s = QSettings("Polygraph", "Desktop")
            s.setValue("sound_on", "true" if self.sound_on else "false")
            s.setValue("sound_vol", vol.value() / 100)
        def change_device() -> None:
            did = dev_box.currentData() or ""
            QSettings("Polygraph", "Desktop").setValue("sound_device", did)
            self._make_cues(did, vol.value() / 100)
        on.toggled.connect(lambda _: save())
        vol.valueChanged.connect(lambda _: save())
        dev_box.currentIndexChanged.connect(lambda _: change_device())
        d.exec()

    def _preview(self, kind: str) -> None:
        was = self.sound_on
        self.sound_on = True
        self.play_cue(kind)
        self.sound_on = was


def _sound_test(w: MainWindow) -> None:
    """Chẩn đoán âm thanh (cả bản EXE): phát thử rồi ghi trạng thái ra %TEMP%/polygraph-sound.log."""


    fx = w.cues["above"]
    w.play_cue("above")
    lines = [
        f"status={fx.status().name} volume={fx.volume():.2f} playing={fx.isPlaying()}",
        f"default={QMediaDevices.defaultAudioOutput().description()!r}",
        f"outputs={[d.description() for d in QMediaDevices.audioOutputs()]}",
    ]
    log = Path(os.environ.get("TEMP", ".")) / "polygraph-sound.log"
    log.write_text(chr(10).join(lines), encoding="utf-8")


def main() -> int:
    app = QApplication(sys.argv)
    app.setApplicationName("Polygraph")
    for ttf in sorted((ASSETS / "fonts").glob("*.ttf")):
        QFontDatabase.addApplicationFont(str(ttf))
    app.setWindowIcon(QIcon(str(ASSETS / "polygraph.ico")))
    app.setStyleSheet(STYLE)
    w = MainWindow()
    w.show()
    if os.environ.get("POLYGRAPH_SOUND_TEST") == "1":
        QTimer.singleShot(1500, lambda: _sound_test(w))
    w.raise_()
    w.activateWindow()
    return app.exec()


if __name__ == "__main__":
    raise SystemExit(main())
