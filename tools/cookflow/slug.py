"""菜谱 id 生成。见 plan Task 3 的依据说明。"""

import hashlib

DIGEST_LENGTH = 10


def make_recipe_id(category: str, repo_relative_path: str) -> str:
    """由分类与仓库相对路径生成稳定、唯一、纯 ASCII 的 id。

    用路径而不是菜名做哈希：上游仓库存在同名不同文件的菜谱
    （dishes/soup/陈皮排骨汤.md 与 dishes/soup/陈皮排骨汤/陈皮排骨汤.md）。
    """
    digest = hashlib.sha1(repo_relative_path.encode("utf-8")).hexdigest()
    return f"{category}__{digest[:DIGEST_LENGTH]}"
