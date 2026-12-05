"""Nạp JSON Schema dùng chung (thư mục `schemas/` ở gốc repo) và kiểm tra dữ liệu."""

from __future__ import annotations

import json
import os
from functools import cache
from pathlib import Path
from typing import Any

from jsonschema import Draft202012Validator

SENSOR_TYPES = ("EDA", "HEART_RATE", "IBI", "PPG", "ACCELEROMETER", "SKIN_TEMPERATURE")


def schemas_dir() -> Path:
    """Vị trí thư mục schemas: biến môi trường POLYGRAPH_SCHEMAS_DIR hoặc `<repo>/schemas`."""
    env = os.environ.get("POLYGRAPH_SCHEMAS_DIR")
    if env:
        return Path(env)
    # src/polygraph_analysis/schema.py -> analysis/src/polygraph_analysis -> repo
    return Path(__file__).resolve().parents[3] / "schemas"


@cache
def load_schema(name: str) -> dict[str, Any]:
    return json.loads((schemas_dir() / f"{name}.schema.json").read_text(encoding="utf-8"))


@cache
def validator(name: str) -> Draft202012Validator:
    schema = load_schema(name)
    Draft202012Validator.check_schema(schema)
    return Draft202012Validator(schema)


def sample_files() -> dict[str, str]:
    """Ánh xạ sensor_type -> tên file CSV (từ `x-files` trong sample schema)."""
    return dict(load_schema("sample")["x-files"])


def sample_columns(sensor_type: str) -> list[str]:
    cols = load_schema("sample")["x-columns"]
    return list(cols["common"]) + list(cols[sensor_type])


def errors(name: str, instance: Any) -> list[str]:
    """Danh sách lỗi (chuỗi) khi kiểm tra `instance` theo schema `name`."""
    return [
        f"{'/'.join(str(p) for p in e.absolute_path) or '<root>'}: {e.message}"
        for e in validator(name).iter_errors(instance)
    ]
