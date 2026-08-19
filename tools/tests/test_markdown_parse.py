from pathlib import Path

import pytest

from cookflow.markdown_parse import ParseError, parse_recipe_markdown

FIXTURE = Path(__file__).parent / "fixtures" / "清蒸鲈鱼.md"


@pytest.fixture
def recipe():
    return parse_recipe_markdown(FIXTURE.read_text(encoding="utf-8"))


def test_extracts_name_without_suffix(recipe):
    assert recipe.name == "清蒸鲈鱼"


def test_extracts_brief(recipe):
    assert recipe.brief == "清蒸鲈鱼是一道粤式经典蒸菜，鱼肉细嫩爽滑。"


def test_counts_difficulty_stars(recipe):
    assert recipe.difficulty == 3


def test_extracts_calories(recipe):
    assert recipe.calories == 385.0


def test_extracts_tools(recipe):
    assert recipe.tools == ["鲈鱼", "香葱", "姜"]


def test_extracts_amounts_as_name_and_quantity(recipe):
    assert ("鲈鱼", "一条") in recipe.amounts
    assert ("食用油", "10-15ml") in recipe.amounts


def test_image_only_step_merges_into_previous_step(recipe):
    # 第 4 项是纯图片，不得成为独立步骤；图片挂到第 3 步上
    texts = [s.text for s in recipe.steps]
    assert "补充一个鲈鱼改刀和摆盘的方法。" in texts
    merged = next(s for s in recipe.steps if s.text.startswith("补充一个"))
    assert "./改刀.jpg" in merged.image_refs
    # 步骤总数是 5（6 项减去 1 个纯图片项）
    assert len(recipe.steps) == 5


def test_no_step_is_empty(recipe):
    assert all(s.text.strip() for s in recipe.steps)


def test_step_durations(recipe):
    by_text = {s.text: s.duration_seconds for s in recipe.steps}
    assert by_text["姜切片切丝、香葱的葱白切段。"] is None
    assert by_text["大火清蒸 10 分钟。"] == 600
    marinate = next(s for s in recipe.steps if "腌制" in s.text)
    assert marinate.duration_seconds == 600


def test_step_text_is_markdown_cleaned(recipe):
    last = recipe.steps[-1]
    assert last.text == "鱼身浇上 15ml 蒸鱼豉油"
    assert "**" not in last.text


def test_collects_all_body_image_refs(recipe):
    assert "./改刀.jpg" in recipe.body_image_refs
    assert "./清蒸鲈鱼.jpg" in recipe.body_image_refs
    # 成品图是最后一个引用
    assert recipe.body_image_refs[-1] == "./清蒸鲈鱼.jpg"


def test_extracts_tips(recipe):
    assert any("大火蒸鱼" in t for t in recipe.tips)


ASTERISK_FIXTURE = Path(__file__).parent / "fixtures" / "星号列表.md"


def test_asterisk_bullets_are_parsed():
    """Markdown 允许 - * + 三种项目符号。

    只认 `-` 时实测 19% 的菜谱（34 道）原料与贴士全部丢失，详情页的
    「原料」区完全空白——用户在真机上看到的正是这个。
    """
    recipe = parse_recipe_markdown(ASTERISK_FIXTURE.read_text(encoding="utf-8"))
    assert recipe.tools == ["排骨", "五香粉", "料酒"]
    assert ("排骨", "300 g") in recipe.amounts
    assert ("五香粉", "20 g") in recipe.amounts
    assert any("炒糖色" in t for t in recipe.tips)


def test_paren_numbered_steps_are_parsed():
    """有序列表允许 `1.` 与 `1)` 两种写法。"""
    recipe = parse_recipe_markdown(ASTERISK_FIXTURE.read_text(encoding="utf-8"))
    assert len(recipe.steps) == 2
    assert recipe.steps[0].text.startswith("起锅烧热水")
    assert recipe.steps[1].duration_seconds == 180


def test_bold_markers_are_not_mistaken_for_bullets():
    """`**粗体**` 开头的行不得被当成项目符号——`\s+` 负责挡住它。"""
    text = (
        "# 测试菜的做法\n\n简介。\n\n预估烹饪难度：★\n\n"
        "## 必备原料和工具\n\n* 盐\n\n**这不是列表项**\n\n"
        "## 操作\n\n1. 加盐\n"
    )
    recipe = parse_recipe_markdown(text)
    assert recipe.tools == ["盐"]


def test_missing_operations_section_raises():
    with pytest.raises(ParseError, match="操作"):
        parse_recipe_markdown("# 无操作的菜的做法\n\n预估烹饪难度：★\n")


def test_missing_title_raises():
    with pytest.raises(ParseError, match="标题"):
        parse_recipe_markdown("没有标题的内容\n\n## 操作\n\n1. 做点什么\n")


def test_missing_optional_sections_is_tolerated():
    # 22% 的菜谱没有「## 计算」，37% 没有「## 附加内容」，不得崩溃
    text = (
        "# 简单菜的做法\n\n简介文字。\n\n预估烹饪难度：★★\n\n预估卡路里：100 大卡\n\n"
        "## 必备原料和工具\n\n- 盐\n\n## 操作\n\n1. 加盐\n2. 搅拌 2 分钟\n"
    )
    parsed = parse_recipe_markdown(text)
    assert parsed.amounts == []
    assert parsed.tips == []
    assert len(parsed.steps) == 2
    assert parsed.steps[1].duration_seconds == 120


def test_missing_calories_is_none():
    text = (
        "# 无卡路里的菜的做法\n\n简介。\n\n预估烹饪难度：★\n\n"
        "## 操作\n\n1. 随便做\n"
    )
    assert parse_recipe_markdown(text).calories is None
