#!/usr/bin/env python3
"""把 HowToCook 仓库构建成 CookFlow 的 assets。

用法：
    python3 build_recipe_db.py --out ../app/src/main/assets
    python3 build_recipe_db.py --out /tmp/probe --repo /tmp/htc --no-require-images
"""

import argparse
import json
import shutil
import sys
import tempfile
from dataclasses import dataclass, field
from pathlib import Path

from cookflow import fetch
from cookflow.images import (HERO_WIDTH, THUMB_WIDTH, encode_webp,
                             find_local_images, pick_hero, resolve_ref_images)
from cookflow.markdown_parse import ParseError, parse_recipe_markdown
from cookflow.slug import make_recipe_id

TEMPLATE_DIR_NAME = "template"
NON_TIMED_STEP_SECONDS = 120          # 非计时步骤按 2 分钟估，spec §4.6
EXPECTED_MARKDOWN_COUNT = 368
EXPECTED_RECIPE_COUNT = 181
EXPECTED_IMAGE_COUNT = 294   # 实测：181 张成品图 + 113 张被步骤引用的图（零失败）
MIN_CATEGORY_SIZE = 5                 # 类目菜谱数低于此值则隐藏，spec §5.2


@dataclass
class BuildReport:
    markdown_count: int = 0
    recipe_count: int = 0
    image_count: int = 0
    skipped_no_image: list[str] = field(default_factory=list)
    download_failures: list[str] = field(default_factory=list)
    category_counts: dict[str, int] = field(default_factory=dict)
    timed_recipe_count: int = 0
    long_wait_recipe_count: int = 0
    total_bytes: int = 0


def _category_of(md_path: Path, repo: Path) -> str:
    """dishes/{分类}/... 的第二段。"""
    return md_path.relative_to(repo / "dishes").parts[0]


def _dish_files(repo: Path) -> list[Path]:
    return sorted(p for p in repo.glob("dishes/**/*.md")
                  if TEMPLATE_DIR_NAME not in p.parts)


def _estimate_total_seconds(steps) -> int:
    """可计时步骤实际时长 + 非计时步骤按 2 分钟估。longWait 不计入。"""
    total = 0
    for step in steps:
        if step.long_wait:
            continue
        total += step.duration_seconds if step.duration_seconds else NON_TIMED_STEP_SECONDS
    return total


def _materialize(src: Path, repo: Path) -> Path:
    """src 可能是 LFS 指针；是则下载真实内容到临时文件并返回该路径。"""
    if not fetch.is_lfs_pointer(src):
        return src
    handle = tempfile.NamedTemporaryFile(suffix=src.suffix, delete=False)
    handle.close()
    real = Path(handle.name)
    fetch.download_lfs_image(str(src.relative_to(repo)), real)
    return real


def build(repo: Path, out_assets: Path, require_images: bool = True,
          report_path: Path = Path("build_report.md")) -> BuildReport:
    # 必须 resolve：find_local_images 返回的是绝对路径，若 repo 是相对路径
    # （例如命令行传了 --repo ../htc），_materialize 里的 relative_to 会全部失败。
    repo = repo.resolve()
    report = BuildReport()
    images_root = out_assets / "images"
    if images_root.exists():
        shutil.rmtree(images_root)

    files = _dish_files(repo)
    report.markdown_count = len(files)
    recipes = []

    for md_path in files:
        try:
            parsed = parse_recipe_markdown(md_path.read_text(encoding="utf-8"))
        except ParseError as exc:
            raise SystemExit(f"解析失败（构建终止）：{md_path}: {exc}") from exc

        category = _category_of(md_path, repo)
        recipe_id = make_recipe_id(category, str(md_path.relative_to(repo)))
        local_images = find_local_images(md_path, parsed.body_image_refs)

        if require_images and not local_images:
            report.skipped_no_image.append(parsed.name)
            continue

        hero_src = pick_hero(md_path, parsed.body_image_refs)
        hero_rel = thumb_rel = None
        if hero_src:
            try:
                real = _materialize(hero_src, repo)
                hero_rel = f"hero/{recipe_id}.webp"
                thumb_rel = f"thumb/{recipe_id}.webp"
                report.total_bytes += encode_webp(real, images_root / hero_rel, HERO_WIDTH)
                report.total_bytes += encode_webp(real, images_root / thumb_rel, THUMB_WIDTH)
                report.image_count += 1
            except Exception as exc:                       # noqa: BLE001
                report.download_failures.append(f"{parsed.name} 成品图: {exc}")
                hero_rel = thumb_rel = None

        steps_json = []
        for index, step in enumerate(parsed.steps, start=1):
            step_rel = None
            # 只按引用解析。用 find_local_images 会在该步无图时回退目录扫描，
            # 导致每一步都错配成目录里的第一张图。
            step_sources = resolve_ref_images(md_path, step.image_refs)
            if step_sources:
                try:
                    real = _materialize(step_sources[0], repo)
                    step_rel = f"step/{recipe_id}_{index}.webp"
                    report.total_bytes += encode_webp(real, images_root / step_rel, HERO_WIDTH)
                    report.image_count += 1
                except Exception as exc:                   # noqa: BLE001
                    report.download_failures.append(f"{parsed.name} 第{index}步图: {exc}")
            steps_json.append({
                "t": step.text,
                "d": step.duration_seconds,
                "lw": step.long_wait,
                "img": step_rel,
            })

        if require_images and not hero_rel:
            # 成品图下载失败 -> 不入库，而不是静默降级成无图菜谱
            report.download_failures.append(f"{parsed.name} 无可用成品图，已排除")
            continue

        recipes.append({
            "id": recipe_id,
            "name": parsed.name,
            "cat": category,
            "brief": parsed.brief,
            "diff": parsed.difficulty,
            "cal": parsed.calories,
            "tools": parsed.tools,
            "amounts": [{"n": n, "w": w} for n, w in parsed.amounts],
            "steps": steps_json,
            "tips": parsed.tips,
            "hero": hero_rel,
            "thumb": thumb_rel,
            "total": _estimate_total_seconds(parsed.steps),
            "longWait": any(s.long_wait for s in parsed.steps),
        })

    ids = [r["id"] for r in recipes]
    names = [r["name"] for r in recipes]
    if len(set(ids)) != len(ids):
        raise SystemExit("id 有重复，构建终止")
    if len(set(names)) != len(names):
        duplicates = {n for n in names if names.count(n) > 1}
        raise SystemExit(f"菜名有重复，构建终止：{duplicates}")

    report.recipe_count = len(recipes)
    report.timed_recipe_count = sum(1 for r in recipes if any(s["d"] for s in r["steps"]))
    report.long_wait_recipe_count = sum(1 for r in recipes if r["longWait"])
    for recipe in recipes:
        report.category_counts[recipe["cat"]] = report.category_counts.get(recipe["cat"], 0) + 1

    out_assets.mkdir(parents=True, exist_ok=True)
    payload = json.dumps(recipes, ensure_ascii=False, separators=(",", ":"))
    (out_assets / "recipes.json").write_text(payload, encoding="utf-8")
    _write_report(report_path, report, recipes, len(payload.encode()))
    return report


def _write_report(dest: Path, report: BuildReport, recipes, json_bytes: int) -> None:
    lines = [
        "# CookFlow 构建报告", "",
        f"- Markdown 文件：{report.markdown_count}",
        f"- 入库菜谱：{report.recipe_count}",
        f"- 处理图片：{report.image_count}",
        f"- recipes.json：{json_bytes / 1000:.1f} KB",
        f"- 图片总计：{report.total_bytes / 1e6:.2f} MB",
        f"- 含可计时步骤：{report.timed_recipe_count}",
        f"- 含 longWait 步骤：{report.long_wait_recipe_count}",
        "", "## 分类分布", "",
        "| 分类 | 菜谱数 | 是否显示（>=5） |", "|---|---|---|",
    ]
    for category, count in sorted(report.category_counts.items(), key=lambda kv: -kv[1]):
        lines.append(f"| {category} | {count} | {'是' if count >= MIN_CATEGORY_SIZE else '否'} |")
    if report.download_failures:
        lines += ["", "## 图片失败", ""] + [f"- {f}" for f in report.download_failures]
    lines += ["", f"## 因无图排除（{len(report.skipped_no_image)} 道）", "",
              "、".join(report.skipped_no_image) or "（无）"]
    lines += ["", "## id 对照表", "", "| id | 菜名 | 步骤数 |", "|---|---|---|"]
    for recipe in recipes:
        lines.append(f"| `{recipe['id']}` | {recipe['name']} | {len(recipe['steps'])} |")
    dest.write_text("\n".join(lines) + "\n", encoding="utf-8")


def main() -> int:
    parser = argparse.ArgumentParser(description="构建 CookFlow assets")
    parser.add_argument("--out", required=True, type=Path, help="assets 输出目录")
    parser.add_argument("--repo", type=Path, help="已有的 HowToCook 克隆目录")
    parser.add_argument("--no-require-images", action="store_true",
                        help="收录无图菜谱（放量用，见 spec §4.5）")
    parser.add_argument("--report", type=Path, default=Path("build_report.md"),
                        help="构建报告输出路径")
    parser.add_argument("--strict", action="store_true",
                        help="断言实测数量，CI 用")
    args = parser.parse_args()

    repo = args.repo or fetch.clone_repo(Path(tempfile.mkdtemp()) / "HowToCook")
    report = build(repo, args.out, require_images=not args.no_require_images,
                   report_path=args.report)

    print(f"Markdown {report.markdown_count} / 入库 {report.recipe_count} / 图片 {report.image_count}")
    if report.download_failures:
        print(f"图片失败 {len(report.download_failures)} 项，详见 build_report.md", file=sys.stderr)

    if args.strict:
        assert report.markdown_count == EXPECTED_MARKDOWN_COUNT, report.markdown_count
        assert report.recipe_count == EXPECTED_RECIPE_COUNT, report.recipe_count
        assert report.image_count == EXPECTED_IMAGE_COUNT, report.image_count
    return 0


if __name__ == "__main__":
    sys.exit(main())
