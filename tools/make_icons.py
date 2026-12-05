"""Sinh icon dùng chung cho APK đồng hồ và app desktop (EXE) từ một định nghĩa hình học.

Thiết kế: hai sóng sin mềm trên nền đen AMOLED, xanh (giọng nói) ở trên, hồng (nhịp tim) ở dưới,
giống hai dải sóng trên màn đang đo. Chạy lại script khi đổi thiết kế:

    python tools/make_icons.py

Đầu ra:
- android/watch-app/src/main/res/drawable/ic_launcher_foreground.xml (adaptive icon, nền đen)
- assets/brand/polygraph-icon.svg (bản gốc 1024)
- analysis/src/polygraph_analysis/desktop/assets/polygraph.ico và polygraph.png
"""

from __future__ import annotations

import math
from pathlib import Path

from PIL import Image, ImageDraw

ROOT = Path(__file__).resolve().parent.parent
BLUE = "#9CC3F5"
PINK = "#F28B82"
BG = "#000000"
SAMPLES = 48


def waves() -> list[tuple[str, list[tuple[float, float]]]]:
    """Hai sóng trong hộp nội dung chuẩn hóa [0,1]×[0,1]."""
    def sample(y0: float, amp: float, cycles: float, phase: float) -> list[tuple[float, float]]:
        return [(i / SAMPLES, y0 - amp * math.sin(2 * math.pi * cycles * i / SAMPLES + phase)) for i in range(SAMPLES + 1)]
    return [(BLUE, sample(0.34, 0.11, 1.25, 0.0)), (PINK, sample(0.66, 0.11, 2.0, math.pi / 2))]


STROKE = 0.09  # độ dày nét theo cạnh hộp nội dung


def path_d(pts: list[tuple[float, float]], x0: float, y0: float, size: float) -> str:
    return " ".join(f"{'M' if i == 0 else 'L'}{x0 + x * size:.2f},{y0 + y * size:.2f}" for i, (x, y) in enumerate(pts))


def android_vector() -> str:
    # Viewport 108; vùng an toàn của adaptive icon là vòng tròn 66 ở giữa → hộp nội dung 32..76.
    x0, size = 32.0, 44.0
    paths = "\n".join(
        f'    <path android:pathData="{path_d(p, x0, x0, size)}" android:strokeColor="{c}" '
        f'android:strokeWidth="{STROKE * size:.2f}" android:strokeLineCap="round" android:strokeLineJoin="round" />'
        for c, p in waves()
    )
    return (
        '<?xml version="1.0" encoding="utf-8"?>\n'
        "<!-- Sinh bởi tools/make_icons.py: hai sóng sin (giọng nói, nhịp tim). Không sửa tay. -->\n"
        '<vector xmlns:android="http://schemas.android.com/apk/res/android"\n'
        '    android:width="108dp" android:height="108dp"\n'
        '    android:viewportWidth="108" android:viewportHeight="108">\n'
        f"{paths}\n</vector>\n"
    )


def svg(size: int = 1024) -> str:
    x0, box = size * 0.2, size * 0.6
    paths = "\n".join(
        f'  <path d="{path_d(p, x0, x0, box)}" fill="none" stroke="{c}" stroke-width="{STROKE * box:.1f}" '
        'stroke-linecap="round" stroke-linejoin="round"/>'
        for c, p in waves()
    )
    return (
        f'<svg xmlns="http://www.w3.org/2000/svg" width="{size}" height="{size}" viewBox="0 0 {size} {size}">\n'
        f'  <rect width="{size}" height="{size}" rx="{size * 0.22:.0f}" fill="{BG}"/>\n{paths}\n</svg>\n'
    )


def raster(size: int) -> Image.Image:
    """Vẽ khử răng cưa bằng cách vẽ lớn gấp 4 rồi thu nhỏ."""
    s = size * 4
    img = Image.new("RGBA", (s, s), (0, 0, 0, 0))
    d = ImageDraw.Draw(img)
    d.rounded_rectangle((0, 0, s - 1, s - 1), radius=int(s * 0.22), fill=BG)
    x0, box = s * 0.2, s * 0.6
    w = max(1, int(STROKE * box))
    for color, pts in waves():
        xy = [(x0 + x * box, x0 + y * box) for x, y in pts]
        d.line(xy, fill=color, width=w, joint="curve")
        for px, py in (xy[0], xy[-1]):  # đầu nét tròn
            d.ellipse((px - w / 2, py - w / 2, px + w / 2, py + w / 2), fill=color)
    return img.resize((size, size), Image.LANCZOS)


def main() -> None:
    fg = ROOT / "android/watch-app/src/main/res/drawable/ic_launcher_foreground.xml"
    fg.write_text(android_vector(), encoding="utf-8")
    colors = ROOT / "android/watch-app/src/main/res/values/colors.xml"
    colors.write_text(
        '<?xml version="1.0" encoding="utf-8"?>\n<resources>\n'
        f'    <color name="ic_launcher_background">{BG}</color>\n</resources>\n', encoding="utf-8")
    brand = ROOT / "assets/brand"
    brand.mkdir(parents=True, exist_ok=True)
    (brand / "polygraph-icon.svg").write_text(svg(), encoding="utf-8")
    desk = ROOT / "analysis/src/polygraph_analysis/desktop/assets"
    desk.mkdir(parents=True, exist_ok=True)
    big = raster(256)
    big.save(desk / "polygraph.png")
    big.save(desk / "polygraph.ico", sizes=[(16, 16), (24, 24), (32, 32), (48, 48), (64, 64), (128, 128), (256, 256)])
    print("Đã sinh icon:", fg.relative_to(ROOT), (brand / "polygraph-icon.svg").relative_to(ROOT), (desk / "polygraph.ico").relative_to(ROOT))


if __name__ == "__main__":
    main()
