"""构建编排器的集成测试。设置 HOWTOCOOK_DIR 后才运行。"""

import json
import os
from pathlib import Path

import pytest

from build_recipe_db import EXPECTED_RECIPE_COUNT, MIN_CATEGORY_SIZE, build

REPO = os.environ.get("HOWTOCOOK_DIR")
pytestmark = pytest.mark.skipif(not REPO, reason="未设置 HOWTOCOOK_DIR")


@pytest.fixture(scope="module")
def built(tmp_path_factory):
    out = tmp_path_factory.mktemp("assets")
    report_path = out.parent / "build_report.md"
    report = build(Path(REPO), out, require_images=True, report_path=report_path)
    payload = json.loads((out / "recipes.json").read_text(encoding="utf-8"))
    return report, payload, out, report_path


def test_recipe_count_matches_measurement(built):
    report, payload, _, _ = built
    assert report.recipe_count == EXPECTED_RECIPE_COUNT
    assert len(payload) == EXPECTED_RECIPE_COUNT


def test_every_recipe_has_required_fields(built):
    _, payload, _, _ = built
    for recipe in payload:
        assert recipe["id"] and recipe["name"] and recipe["cat"]
        assert 1 <= recipe["diff"] <= 5
        assert recipe["steps"], recipe["name"]
        assert all(step["t"].strip() for step in recipe["steps"])
        assert recipe["total"] > 0
        assert recipe["hero"] and recipe["thumb"]


def test_ids_and_names_are_unique(built):
    _, payload, _, _ = built
    assert len({r["id"] for r in payload}) == len(payload)
    assert len({r["name"] for r in payload}) == len(payload)


def test_every_referenced_image_file_exists(built):
    _, payload, out, _ = built
    for recipe in payload:
        for key in ("hero", "thumb"):
            assert (out / "images" / recipe[key]).is_file(), recipe[key]
        for step in recipe["steps"]:
            if step["img"]:
                assert (out / "images" / step["img"]).is_file(), step["img"]


def test_long_wait_steps_have_no_countdown_expectation(built):
    _, payload, _, _ = built
    # longWait 步骤要么没有时长，要么时长 > 4 小时；两种情况都不该起前台计时器
    for recipe in payload:
        for step in recipe["steps"]:
            if step["lw"]:
                assert step["d"] is None or step["d"] > 4 * 3600


def test_json_size_stays_small(built):
    _, _, out, _ = built
    size = (out / "recipes.json").stat().st_size
    assert size < 400_000, f"recipes.json 涨到 {size} 字节，检查是否混入了不该有的字段"


def test_category_visibility_threshold_hides_gutted_categories(built):
    report, _, _, _ = built
    hidden = {c for c, n in report.category_counts.items() if n < MIN_CATEGORY_SIZE}
    # spec §5.2 实测：breakfast 只剩 1 道、condiment 只剩 3 道
    assert "breakfast" in hidden
    assert "condiment" in hidden


def test_report_is_written(built):
    _, _, _, report_file = built
    assert report_file.is_file()
    assert "id 对照表" in report_file.read_text(encoding="utf-8")
