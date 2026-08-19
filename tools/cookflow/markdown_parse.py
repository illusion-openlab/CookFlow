"""HowToCook 单个菜谱 Markdown 的解析。规则见 spec §4.2。"""

import re
from dataclasses import dataclass, field

from cookflow.duration import extract_duration
from cookflow.text_clean import extract_image_refs, strip_markdown


class ParseError(Exception):
    """解析失败。调用方必须让构建失败，不得静默跳过菜谱。"""


@dataclass
class ParsedStep:
    text: str
    duration_seconds: int | None
    long_wait: bool
    image_refs: list[str] = field(default_factory=list)


@dataclass
class ParsedRecipe:
    name: str
    brief: str
    difficulty: int
    calories: float | None
    tools: list[str]
    amounts: list[tuple[str, str]]
    steps: list[ParsedStep]
    tips: list[str]
    body_image_refs: list[str]


# (?!#) 是必需的：没有它，`## 操作` 也会被当成一级标题，菜名会被解析成「# 操作」
TITLE_WITH_SUFFIX = re.compile(r"^#(?!#)\s*(.+?)的做法\s*$", re.M)
TITLE_PLAIN = re.compile(r"^#(?!#)\s*(.+?)\s*$", re.M)
DIFFICULTY = re.compile(r"预估烹饪难度[：:]\s*(★+)")
CALORIES = re.compile(r"预估卡路里[：:]\s*([\d.]+)")
# 有序列表允许 `1.` 与 `1)` 两种写法
NUMBERED_ITEM = re.compile(
    r"^\s*\d+[.)]\s*(.+?)(?=^\s*\d+[.)]|\Z)", re.M | re.S
)
# Markdown 的三种项目符号都要认。实测 19% 的菜谱用 `*` 而不是 `-`
# （如「酱排骨」），只认 `-` 会让这些菜谱的原料与贴士全部丢失。
# `\s+` 是必需的：它把 `**粗体**` 排除在外（`*` 后紧跟 `*` 而非空白）。
BULLET = re.compile(r"^\s*[-*+]\s+(.*\S)\s*$", re.M)
DEFAULT_DIFFICULTY = 1
MAX_TIPS = 4


def _section(text: str, title: str) -> str | None:
    """取 `## {title}` 到下一个 `## ` 之间的内容。"""
    match = re.search(rf"^##\s*{re.escape(title)}\s*$(.*?)(?=^##\s|\Z)",
                      text, re.M | re.S)
    return match.group(1).strip() if match else None


def _parse_title(text: str) -> str:
    match = TITLE_WITH_SUFFIX.search(text) or TITLE_PLAIN.search(text)
    if not match:
        raise ParseError("缺少一级标题")
    return match.group(1).strip()


def _parse_brief(text: str) -> str:
    """标题之后、首个「预估」行之前的正文段落。"""
    after_title = re.sub(r"^#[^\n]*\n", "", text, count=1)
    cutoff = after_title.find("预估")
    body = after_title[:cutoff] if cutoff != -1 else after_title
    paragraphs = [p.strip() for p in body.split("\n\n") if p.strip()]
    return strip_markdown(paragraphs[0]) if paragraphs else ""


def _parse_amounts(section: str | None) -> list[tuple[str, str]]:
    """把「- 鲈鱼 一条」拆成 ("鲈鱼", "一条")。无空格时用量为空串。"""
    if not section:
        return []
    result = []
    for line in BULLET.findall(section):
        parts = line.split(maxsplit=1)
        name = parts[0]
        quantity = parts[1].strip() if len(parts) > 1 else ""
        result.append((name, quantity))
    return result


def _parse_steps(section: str) -> list[ParsedStep]:
    """有序列表 → 步骤。纯图片项并入上一个有文字的步骤。"""
    steps: list[ParsedStep] = []
    for raw in NUMBERED_ITEM.findall(section):
        refs = extract_image_refs(raw)
        cleaned = strip_markdown(raw)
        if not cleaned:
            # 纯图片步骤：不得单独成屏，图片挂到上一步
            if steps:
                steps[-1].image_refs.extend(refs)
            continue
        seconds, long_wait = extract_duration(cleaned)
        steps.append(ParsedStep(text=cleaned, duration_seconds=seconds,
                                long_wait=long_wait, image_refs=list(refs)))
    return steps


def parse_recipe_markdown(text: str) -> ParsedRecipe:
    name = _parse_title(text)

    operations = _section(text, "操作")
    if not operations:
        raise ParseError(f"「{name}」缺少「## 操作」章节")

    steps = _parse_steps(operations)
    if not steps:
        raise ParseError(f"「{name}」的「## 操作」里解析不出任何步骤")

    difficulty_match = DIFFICULTY.search(text)
    calories_match = CALORIES.search(text)

    return ParsedRecipe(
        name=name,
        brief=_parse_brief(text),
        difficulty=len(difficulty_match.group(1)) if difficulty_match else DEFAULT_DIFFICULTY,
        calories=float(calories_match.group(1)) if calories_match else None,
        tools=BULLET.findall(_section(text, "必备原料和工具") or ""),
        amounts=_parse_amounts(_section(text, "计算")),
        steps=steps,
        tips=[strip_markdown(t) for t in BULLET.findall(_section(text, "附加内容") or "")][:MAX_TIPS],
        body_image_refs=extract_image_refs(text),
    )
