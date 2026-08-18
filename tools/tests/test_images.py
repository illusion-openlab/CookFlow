from pathlib import Path

import pytest
from PIL import Image

from cookflow.images import (HERO_WIDTH, THUMB_WIDTH, encode_webp,
                             find_local_images, pick_hero, resolve_ref_images)


@pytest.fixture
def nested_dish(tmp_path):
    """dishes/cat/菜名/菜名.md —— 有自己的目录"""
    d = tmp_path / "dishes" / "soup" / "陈皮排骨汤"
    d.mkdir(parents=True)
    md = d / "陈皮排骨汤.md"
    md.write_text("# 陈皮排骨汤的做法\n")
    (d / "陈皮排骨汤.jpg").write_bytes(b"fake")
    return md


@pytest.fixture
def flat_dish(tmp_path):
    """dishes/cat/菜名.md —— 没有自己的目录，同级还有别的菜的图"""
    d = tmp_path / "dishes" / "breakfast"
    d.mkdir(parents=True)
    md = d / "完美水煮蛋.md"
    md.write_text("# 完美水煮蛋的做法\n")
    (d / "别的菜.jpg").write_bytes(b"fake")      # 陷阱 1：这张图不属于它
    return md


def test_nested_layout_scans_own_directory(nested_dish):
    found = find_local_images(nested_dish, [])
    assert [p.name for p in found] == ["陈皮排骨汤.jpg"]


def test_nested_layout_scans_recursively(tmp_path):
    # 陷阱 2：酸梅汤的图在拼错名的 imges/ 子目录里
    d = tmp_path / "dishes" / "drink" / "酸梅汤"
    (d / "imges").mkdir(parents=True)
    md = d / "酸梅汤.md"
    md.write_text("# 酸梅汤的做法\n")
    (d / "imges" / "sour_plum_soup.jpg").write_bytes(b"fake")
    found = find_local_images(md, ["./imges/sour_plum_soup.jpg"])
    assert [p.name for p in found] == ["sour_plum_soup.jpg"]


def test_flat_layout_does_not_scan_parent_directory(flat_dish):
    # 陷阱 1：不得把同级别的菜的图算进来
    assert find_local_images(flat_dish, []) == []


def test_flat_layout_resolves_markdown_relative_ref(tmp_path):
    d = tmp_path / "dishes" / "staple"
    d.mkdir(parents=True)
    md = d / "手抓饼.md"
    md.write_text("# 手抓饼的做法\n")
    (d / "手抓饼.jpg").write_bytes(b"fake")
    found = find_local_images(md, ["./手抓饼.jpg"])
    assert [p.name for p in found] == ["手抓饼.jpg"]


def test_remote_refs_are_excluded(flat_dish):
    # 陷阱 3：站外 URL 一律不算有图
    refs = ["https://img-s-msn-com.akamaized.net/tenant/amp/entityid/AA1yBdnK.img",
            "http://example.com/a.jpg"]
    assert find_local_images(flat_dish, refs) == []


def test_broken_local_ref_is_excluded(flat_dish):
    assert find_local_images(flat_dish, ["./不存在的图.jpg"]) == []


def test_results_are_deduplicated(nested_dish):
    # 目录扫描与 markdown 引用会命中同一张图，只能出现一次
    found = find_local_images(nested_dish, ["./陈皮排骨汤.jpg", "./陈皮排骨汤.jpg"])
    assert len(found) == 1


def test_pick_hero_prefers_last_markdown_ref(tmp_path):
    d = tmp_path / "dishes" / "aquatic" / "清蒸鲈鱼"
    d.mkdir(parents=True)
    md = d / "清蒸鲈鱼.md"
    md.write_text("# 清蒸鲈鱼的做法\n")
    for name in ("改刀.jpg", "摆盘.jpg", "清蒸鲈鱼.jpg"):
        (d / name).write_bytes(b"fake")
    # 成品图是正文里最后一个引用
    hero = pick_hero(md, ["./改刀.jpg", "./摆盘.jpg", "./清蒸鲈鱼.jpg"])
    assert hero.name == "清蒸鲈鱼.jpg"


def test_pick_hero_falls_back_to_scan_when_no_valid_ref(nested_dish):
    hero = pick_hero(nested_dish, ["https://example.com/remote.jpg"])
    assert hero.name == "陈皮排骨汤.jpg"


def test_pick_hero_returns_none_when_no_images(flat_dish):
    assert pick_hero(flat_dish, []) is None


def test_resolve_ref_images_does_not_fall_back_to_scan(nested_dish):
    """步骤图专用：该步没有配图时必须返回空，不得回退到目录扫描。

    回退会让每个步骤都拿到目录里的第一张图——实测在小龙虾上踩过，
    第 1-4 步全部错配成 成品.jpg。
    """
    assert resolve_ref_images(nested_dish, []) == []


def test_resolve_ref_images_returns_only_referenced_file(tmp_path):
    d = tmp_path / "dishes" / "aquatic" / "小龙虾"
    d.mkdir(parents=True)
    md = d / "小龙虾.md"
    md.write_text("# 小龙虾的做法\n")
    for name in ("成品.jpg", "步骤1.jpg"):
        (d / name).write_bytes(b"fake")
    found = resolve_ref_images(md, ["./步骤1.jpg"])
    assert [p.name for p in found] == ["步骤1.jpg"]


def _make_png(path: Path, width: int, height: int):
    Image.new("RGB", (width, height), (120, 60, 30)).save(path)


def test_encode_webp_downscales_to_max_width(tmp_path):
    src = tmp_path / "big.png"
    _make_png(src, 4032, 3024)
    dest = tmp_path / "out.webp"
    written = encode_webp(src, dest, max_width=THUMB_WIDTH)
    assert written > 0
    assert dest.stat().st_size == written
    with Image.open(dest) as img:
        assert img.width == THUMB_WIDTH
        assert img.height == round(3024 * THUMB_WIDTH / 4032)
        assert img.format == "WEBP"


def test_encode_webp_does_not_upscale_small_images(tmp_path):
    src = tmp_path / "small.png"
    _make_png(src, 200, 150)
    dest = tmp_path / "out.webp"
    encode_webp(src, dest, max_width=HERO_WIDTH)
    with Image.open(dest) as img:
        assert img.width == 200          # 不放大
        assert img.height == 150


def test_encode_webp_creates_parent_directories(tmp_path):
    src = tmp_path / "a.png"
    _make_png(src, 400, 400)
    dest = tmp_path / "deep" / "nested" / "out.webp"
    encode_webp(src, dest, max_width=THUMB_WIDTH)
    assert dest.is_file()


def test_encode_webp_converts_rgba_to_rgb(tmp_path):
    src = tmp_path / "alpha.png"
    Image.new("RGBA", (500, 400), (10, 20, 30, 128)).save(src)
    dest = tmp_path / "out.webp"
    encode_webp(src, dest, max_width=HERO_WIDTH)
    with Image.open(dest) as img:
        assert img.mode in ("RGB", "RGBX")
