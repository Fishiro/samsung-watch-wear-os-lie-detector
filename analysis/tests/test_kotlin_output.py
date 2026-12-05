"""Kiểm tra chéo: phiên do module Kotlin `core` ghi ra phải hợp lệ theo schemas/ và phân tích được.

Chạy `./gradlew :core:test` trong android/ trước (hoặc đặt KOTLIN_SESSION_DIR). Bỏ qua nếu chưa có.
"""

import os
from pathlib import Path

import pytest

from polygraph_analysis.features import extract_features
from polygraph_analysis.ingestion import load_session, validate_session

from .conftest import REPO

KOTLIN_DIR = Path(os.environ.get("KOTLIN_SESSION_DIR", REPO / "android/core/build/e2e-session/kotlin-e2e"))


@pytest.mark.skipif(not (KOTLIN_DIR / "session.json").exists(), reason="Chưa chạy ./gradlew :core:test")
def test_phien_kotlin_hop_le_va_phan_tich_duoc():
    assert validate_session(KOTLIN_DIR) == []
    s = load_session(KOTLIN_DIR)
    f = extract_features(s)
    assert set(f["question_id"]) == {"Q01", "Q02"}
    assert f["hr_median"].notna().any()
