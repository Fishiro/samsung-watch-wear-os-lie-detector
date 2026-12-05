"""Fixture dùng chung cho test."""

from __future__ import annotations

from pathlib import Path

import pytest

from polygraph_analysis.synthetic import SyntheticConfig, generate_session

REPO = Path(__file__).resolve().parents[2]
EXAMPLE = REPO / "schemas" / "examples" / "session-example"


@pytest.fixture(scope="session")
def synthetic_dir(tmp_path_factory: pytest.TempPathFactory) -> Path:
    """Phiên giả: Q03 (COMPARISON) và Q04 (RELEVANT) có phản ứng cài sẵn; cử động mạnh ở giây 60."""
    return generate_session(tmp_path_factory.mktemp("synthetic"), SyntheticConfig(movement_at_s=60.0))
