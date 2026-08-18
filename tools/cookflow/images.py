"""图片发现与 WebP 重编码。三个陷阱见 spec §4.2。"""

import os
from pathlib import Path

from PIL import Image

IMAGE_SUFFIXES = (".jpg", ".jpeg", ".png", ".webp")
THUMB_WIDTH = 320
HERO_WIDTH = 800
WEBP_QUALITY = 80
WEBP_METHOD = 6          # 0-6，越大压得越狠越慢；构建期一次性，用最高


def _is_nested_layout(md_path: Path) -> bool:
    """dishes/分类/菜名/菜名.md 才算 nested，此时该菜有自己的目录。"""
    return md_path.parent.name == md_path.stem


def _scan_own_directory(md_path: Path) -> list[Path]:
    """递归扫描该菜自己的目录。

    必须递归：酸梅汤的图在拼错名的 imges/ 子目录里。
    flat 布局没有自己的目录，扫父目录会错认别的菜的图，因此直接返回空。
    """
    if not _is_nested_layout(md_path):
        return []
    found = []
    for root, _dirs, files in os.walk(md_path.parent):
        for name in sorted(files):
            if Path(name).suffix.lower() in IMAGE_SUFFIXES:
                found.append(Path(root) / name)
    return found


def _resolve_refs(md_path: Path, image_refs: list[str]) -> list[Path]:
    """把 markdown 里的相对引用解析成真实文件；站外 URL 一律丢弃。"""
    resolved = []
    for ref in image_refs:
        if ref.startswith(("http://", "https://")):
            continue          # 热链会失效且版权不明，不算有图
        candidate = (md_path.parent / ref).resolve()
        if candidate.is_file() and candidate.suffix.lower() in IMAGE_SUFFIXES:
            resolved.append(candidate)
    return resolved


def resolve_ref_images(md_path: Path, image_refs: list[str]) -> list[Path]:
    """只按 markdown 引用解析，**不做目录扫描回退**。

    步骤图必须用这个函数：用 find_local_images 会在该步没有配图时
    回退到目录扫描，导致每一步都拿到目录里的第一张图（实测踩过）。
    """
    return _dedupe(_resolve_refs(md_path, image_refs))


def find_local_images(md_path: Path, image_refs: list[str]) -> list[Path]:
    """该菜谱在仓库内可解析到的全部本地图片，按 引用顺序 → 扫描顺序 去重。

    用于判断「这道菜有没有图」与挑选成品图。**不要用于步骤图**，
    见 resolve_ref_images 的说明。
    """
    return _dedupe(_resolve_refs(md_path, image_refs) + _scan_own_directory(md_path))


def _dedupe(paths: list[Path]) -> list[Path]:
    seen: set[Path] = set()
    unique = []
    for path in paths:
        key = path.resolve()
        if key not in seen:
            seen.add(key)
            unique.append(key)
    return unique


def pick_hero(md_path: Path, image_refs: list[str]) -> Path | None:
    """成品图：正文最后一个有效引用；无有效引用时退回扫描结果的第一张。"""
    refs = _resolve_refs(md_path, image_refs)
    if refs:
        return refs[-1]
    scanned = _scan_own_directory(md_path)
    return scanned[0] if scanned else None


def encode_webp(src: Path, dest: Path, max_width: int,
                quality: int = WEBP_QUALITY) -> int:
    """按最大宽度等比缩放并编码为 WebP。不放大小图。返回写出字节数。"""
    dest.parent.mkdir(parents=True, exist_ok=True)
    with Image.open(src) as image:
        rgb = image.convert("RGB")
        if rgb.width > max_width:
            height = round(rgb.height * max_width / rgb.width)
            rgb = rgb.resize((max_width, height), Image.LANCZOS)
        rgb.save(dest, "WEBP", quality=quality, method=WEBP_METHOD)
    return dest.stat().st_size
