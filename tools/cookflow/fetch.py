"""获取 HowToCook 仓库与其 Git LFS 图片内容。"""

import http.client
import subprocess
import time
import urllib.error
import urllib.parse
import urllib.request
from pathlib import Path

REPO_URL = "https://github.com/Anduin2017/HowToCook.git"
LFS_MEDIA_BASE = "https://media.githubusercontent.com/media/Anduin2017/HowToCook/master/"
LFS_POINTER_MAGIC = b"version https://git-lfs.github.com/spec/v1"
DOWNLOAD_TIMEOUT_SECONDS = 60
DOWNLOAD_ATTEMPTS = 4
RETRY_BACKOFF_SECONDS = 1.5
MIN_IMAGE_BYTES = 1024


def clone_repo(dest: Path) -> Path:
    """浅克隆并跳过 LFS 平滑化——仓库因此只有 4 MB，图片单独取。"""
    if dest.exists():
        return dest
    env = {"GIT_LFS_SKIP_SMUDGE": "1"}
    subprocess.run(
        ["git", "clone", "--depth", "1", REPO_URL, str(dest)],
        check=True, env={**dict(**__import__("os").environ), **env},
    )
    # GIT_LFS_SKIP_SMUDGE=1 下首次 checkout 会因 LFS filter 报错而不完整，
    # 必须补一次 restore 才能拿到全部 Markdown。（已实测）
    subprocess.run(
        ["git", "-c", "filter.lfs.smudge=cat", "-c", "filter.lfs.process=",
         "-c", "filter.lfs.required=false", "restore", "--source=HEAD", ":/"],
        cwd=dest, check=True,
    )
    return dest


def is_lfs_pointer(path: Path) -> bool:
    """LFS 指针是 130 字节左右的文本文件，不是图片。"""
    with path.open("rb") as handle:
        return handle.read(len(LFS_POINTER_MAGIC)) == LFS_POINTER_MAGIC


def download_lfs_image(repo_relative: str, dest: Path) -> None:
    """从 media 端点取 LFS 真实内容。repo_relative 形如 dishes/soup/x.jpg。

    必须重试：连续下载近 300 张图时，GitHub 端会零星抛
    SSL UNEXPECTED_EOF_WHILE_READING 与 Connection reset by peer。
    实测无重试时约 7 次瞬时失败，直接导致 4 道菜被排除，且菜谱总数
    随网络运气浮动、让 --strict 断言变成 flaky。
    """
    url = LFS_MEDIA_BASE + urllib.parse.quote(repo_relative)
    dest.parent.mkdir(parents=True, exist_ok=True)

    last_error: Exception | None = None
    for attempt in range(DOWNLOAD_ATTEMPTS):
        if attempt:
            time.sleep(RETRY_BACKOFF_SECONDS * attempt)
        try:
            with urllib.request.urlopen(url, timeout=DOWNLOAD_TIMEOUT_SECONDS) as response:
                payload = response.read()
        except (urllib.error.URLError, OSError, http.client.HTTPException) as exc:
            # IncompleteRead 是 HTTPException 的子类，不是 OSError——实测漏过一次
            last_error = exc
            continue
        if payload.startswith(LFS_POINTER_MAGIC):
            raise RuntimeError(f"{repo_relative} 取到的仍是 LFS 指针")
        if len(payload) < MIN_IMAGE_BYTES:
            last_error = RuntimeError(
                f"{repo_relative} 只有 {len(payload)} 字节，疑似错误页"
            )
            continue
        dest.write_bytes(payload)
        return

    raise RuntimeError(f"{repo_relative} 下载失败（重试 {DOWNLOAD_ATTEMPTS} 次）: {last_error}")
