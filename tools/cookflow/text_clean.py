"""步骤正文的 Markdown 清洗。规则见 spec §4.3。"""

import re

CODE_FENCE = re.compile(r"```.*?```", re.S)
INLINE_CODE = re.compile(r"`([^`]*)`")
HEADING = re.compile(r"#{1,6}\s*")
BOLD = re.compile(r"\*\*([^*]+)\*\*")
ITALIC = re.compile(r"\*([^*]+)\*")
BLOCKQUOTE = re.compile(r">+\s*")
IMAGE = re.compile(r"!\[[^\]]*\]\(([^)]+)\)")
LINK = re.compile(r"\[([^\]]*)\]\(([^)]+)\)")
WHITESPACE = re.compile(r"\s+")


def extract_image_refs(text: str) -> list[str]:
    """按出现顺序返回正文中的图片引用路径，含站外 URL。"""
    if not text:
        return []
    return IMAGE.findall(text)


def strip_markdown(text: str) -> str:
    """把内嵌 Markdown 的步骤正文压成适合大字卡片的纯文本。"""
    if not text:
        return ""
    text = CODE_FENCE.sub(" ", text)      # 代码块整块删除，必须在其它规则之前
    text = IMAGE.sub(" ", text)           # 图片必须在链接之前处理
    text = LINK.sub(r"\1", text)
    text = INLINE_CODE.sub(r"\1", text)
    text = HEADING.sub("", text)
    text = BOLD.sub(r"\1", text)
    text = ITALIC.sub(r"\1", text)
    text = BLOCKQUOTE.sub("", text)
    return WHITESPACE.sub(" ", text).strip()
