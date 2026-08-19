"""对真实仓库全量回归。设置 HOWTOCOOK_DIR 后才运行。"""

import os
from pathlib import Path

import pytest

from cookflow.markdown_parse import parse_recipe_markdown

REPO = os.environ.get("HOWTOCOOK_DIR")
pytestmark = pytest.mark.skipif(not REPO, reason="未设置 HOWTOCOOK_DIR")

EXPECTED_FILE_COUNT = 368


def _dish_files():
    return sorted(
        p for p in Path(REPO).glob("dishes/**/*.md")
        if "template" not in p.parts
    )


def test_file_count_matches_expectation():
    # 上游增删菜谱时这里会失败，提醒人工确认而不是静默漂移
    assert len(_dish_files()) == EXPECTED_FILE_COUNT


def test_every_real_file_parses():
    failures = []
    for path in _dish_files():
        try:
            parsed = parse_recipe_markdown(path.read_text(encoding="utf-8"))
            assert parsed.name, f"{path} 菜名为空"
            assert parsed.steps, f"{path} 无步骤"
            assert all(s.text.strip() for s in parsed.steps), f"{path} 有空步骤"
        except Exception as exc:                      # noqa: BLE001
            failures.append(f"{path}: {exc}")
    assert not failures, "解析失败:\n" + "\n".join(failures)


def test_measured_coverage_holds():
    parsed = [parse_recipe_markdown(p.read_text(encoding="utf-8")) for p in _dish_files()]
    assert sum(1 for r in parsed if r.difficulty) == EXPECTED_FILE_COUNT
    assert sum(1 for r in parsed if r.calories is not None) == EXPECTED_FILE_COUNT
    timed = sum(1 for r in parsed if any(s.duration_seconds for s in r.steps))
    assert timed == 326, f"含可计时步骤的菜谱数应为 326，实际 {timed}"
    # 每道菜都必须有原料——否则详情页的「原料」区会是一片空白。
    # 只认 `-` 项目符号时这里会掉到 334/368。
    with_tools = sum(1 for r in parsed if r.tools)
    assert with_tools == EXPECTED_FILE_COUNT, f"有原料的菜谱应为全部，实际 {with_tools}"
