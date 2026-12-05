"""Gọi ADB an toàn cho app desktop.

- Tham số luôn truyền dạng danh sách cho `subprocess` (không qua shell của Windows).
- Lệnh chạy trên đồng hồ (`adb shell ...`) được ghép thành một chuỗi shell POSIX: mọi tham số
  đều qua `shlex.quote`, nên dữ liệu người dùng nhập không thể chèn thêm lệnh.
- Không mở cổng mạng nào; kênh là ADB Wireless debugging (ghép mã, TLS).
"""

from __future__ import annotations

import re
import shlex
import shutil
import subprocess
from dataclasses import dataclass

CREATE_NO_WINDOW = getattr(subprocess, "CREATE_NO_WINDOW", 0)


class AdbError(RuntimeError):
    pass


@dataclass
class AdbResult:
    code: int
    out: str
    err: str


def find_adb() -> str | None:
    return shutil.which("adb")


class Adb:
    def __init__(self, exe: str | None = None, serial: str | None = None, timeout: float = 15.0):
        self.exe = exe or find_adb()
        self.serial = serial
        self.timeout = timeout

    def _base(self) -> list[str]:
        if not self.exe:
            raise AdbError("Không tìm thấy adb. Cài Android platform-tools và thêm vào PATH.")
        return [self.exe] + (["-s", self.serial] if self.serial else [])

    def run(self, *args: str, timeout: float | None = None, binary: bool = False) -> AdbResult:
        try:
            p = subprocess.run(
                self._base() + list(args), capture_output=True, timeout=timeout or self.timeout,
                creationflags=CREATE_NO_WINDOW, check=False,
            )
        except subprocess.TimeoutExpired as e:
            raise AdbError(f"adb hết thời gian chờ: {' '.join(args[:2])}") from e
        out = p.stdout if binary else p.stdout.decode("utf-8", "replace")
        return AdbResult(p.returncode, out, p.stderr.decode("utf-8", "replace"))

    def shell(self, *argv: str, timeout: float | None = None) -> AdbResult:
        """Chạy một lệnh trên đồng hồ; từng tham số được quote cho shell POSIX của Android."""
        return self.run("shell", " ".join(shlex.quote(a) for a in argv), timeout=timeout)

    def exec_out(self, *argv: str, timeout: float | None = None) -> bytes:
        r = self.run("exec-out", " ".join(shlex.quote(a) for a in argv), timeout=timeout, binary=True)
        if r.code != 0:
            raise AdbError(r.err.strip() or "exec-out thất bại")
        return r.out

    # ---- kết nối ----
    def connect(self, host_port: str) -> str:
        r = Adb(self.exe).run("connect", host_port, timeout=20)
        text = (r.out + r.err).strip()
        if "connected to" not in text:
            raise AdbError(text or "Không kết nối được")
        return text

    def pair(self, host_port: str, code: str) -> str:
        """Ghép bằng mã 6 số (SPAKE2). Mã chỉ dùng một lần và không được lưu."""
        if not re.fullmatch(r"\d{6}", code):
            raise AdbError("Mã ghép phải gồm 6 chữ số")
        r = Adb(self.exe).run("pair", host_port, code, timeout=30)
        text = (r.out + r.err).strip()
        if "Successfully paired" not in text:
            raise AdbError(text or "Ghép thất bại")
        return text

    def devices(self) -> list[str]:
        r = Adb(self.exe).run("devices")
        return [ln.split("\t")[0] for ln in r.out.splitlines()[1:] if ln.endswith("\tdevice")]

    def mdns(self) -> list[tuple[str, str]]:
        """(tên, host:port) của các đồng hồ đang bật Gỡ lỗi không dây (TLS)."""
        r = Adb(self.exe).run("mdns", "services", timeout=8)
        found = []
        for ln in r.out.splitlines():
            parts = ln.split()
            if len(parts) >= 3 and "_adb-tls-connect" in parts[1]:
                found.append((parts[0], parts[-1]))
        return found


_BROADCAST = re.compile(r'Broadcast completed: result=(-?\d+)(?:, data="(.*)")?')


def parse_broadcast(out: str) -> tuple[int, str]:
    """Đọc kết quả `am broadcast`: (mã, dữ liệu). Mã 1 = OK, 2 = lỗi (xem ControlReceiver)."""
    m = _BROADCAST.search(out)
    if not m:
        return 0, out.strip()
    return int(m.group(1)), m.group(2) or ""
