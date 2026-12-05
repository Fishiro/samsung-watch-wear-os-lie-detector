import shlex

import pytest

from polygraph_analysis.desktop.adb import Adb, AdbResult, parse_broadcast
from polygraph_analysis.desktop.watch import Ack, WatchLink


class FakeAdb(Adb):
    def __init__(self, out: str = 'Broadcast completed: result=1, data="ok"'):
        super().__init__(exe="adb", serial="x")
        self.calls: list[tuple[str, ...]] = []
        self.out = out

    def run(self, *args, timeout=None, binary=False):
        self.calls.append(args)
        return AdbResult(0, self.out, "")


def test_doc_ket_qua_broadcast():
    assert parse_broadcast('Broadcast completed: result=1, data="abc 123"') == (1, "abc 123")
    assert parse_broadcast("Broadcast completed: result=2, data=\"Lỗi\"") == (2, "Lỗi")
    assert Ack(True, "id-1 1796482188610").wall_ms == 1796482188610


def test_ghi_chu_nguy_hiem_chi_la_mot_tham_so():
    adb = FakeAdb()
    WatchLink(adb).mark("NOTE", note="x; rm -rf / $(reboot) `id`")
    shell_cmd = adb.calls[-1][1]
    argv = shlex.split(shell_cmd)
    assert argv[:3] == ["am", "broadcast", "-n"]
    assert argv[3].endswith("/dev.wearpolygraph.watch.remote.ControlReceiver")
    assert argv[argv.index("note") + 1] == "x; rm -rf / $(reboot) `id`"


def test_tu_choi_dau_vao_sai_khong_gui_gi():
    adb = FakeAdb()
    w = WatchLink(adb)
    with pytest.raises(ValueError):
        w.request_start("P1; reboot")
    with pytest.raises(ValueError):
        w.mark("SYSTEM")
    with pytest.raises(ValueError):
        w.mark("QUESTION_START", question="../x")
    assert adb.calls == []
