"""Điểm khởi chạy app desktop (cả khi chạy từ mã nguồn lẫn khi đóng gói thành Polygraph.exe)."""

import os
import sys

if getattr(sys, "frozen", False):
    # Bản đóng gói mang theo schemas/ trong thư mục dữ liệu của PyInstaller.
    os.environ.setdefault("POLYGRAPH_SCHEMAS_DIR", os.path.join(sys._MEIPASS, "schemas"))

from polygraph_analysis.desktop.app import main  # noqa: E402

raise SystemExit(main())
