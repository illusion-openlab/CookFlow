from cookflow.text_clean import strip_markdown, extract_image_refs


def test_removes_code_fence_entirely():
    # 桂林十八酿的步骤里嵌了「桥接模式」类图玩笑，整块必须删掉
    text = """混合馅：猪肉 + 虾滑混搭 ### 桥接模式 ```text
抽象层
├── 青椒酿
``` 收尾"""
    result = strip_markdown(text)
    assert "```" not in result
    assert "抽象层" not in result
    assert "青椒酿" not in result
    assert "桥接模式" in result          # 标题标记去掉但文字保留
    assert result.startswith("混合馅")
    assert result.endswith("收尾")


def test_keeps_bold_and_italic_text():
    assert strip_markdown("要一直搅拌，此时**转为小火**") == "要一直搅拌，此时转为小火"
    assert strip_markdown("*注：*若需上色") == "注：若需上色"


def test_strips_blockquote_markers():
    assert strip_markdown(">1. 确定酵母没有过期") == "1. 确定酵母没有过期"
    assert strip_markdown("> > 嵌套引用") == "嵌套引用"


def test_strips_heading_markers():
    assert strip_markdown("### 桥接模式(Bridge Pattern)") == "桥接模式(Bridge Pattern)"


def test_strips_inline_code_backticks():
    assert strip_markdown("准备好执行下面的`操作1`") == "准备好执行下面的操作1"


def test_removes_images_from_body_but_keeps_link_text():
    assert strip_markdown("先看图 ![改刀](./改刀.jpg) 再动手") == "先看图 再动手"
    assert strip_markdown("参考[这篇文章](https://example.com)") == "参考这篇文章"


def test_collapses_whitespace():
    assert strip_markdown("多个    空格\n\n和换行") == "多个 空格 和换行"


def test_plain_text_unchanged():
    text = "将香葱洗净，并切成葱花放到案板上待命。"
    assert strip_markdown(text) == text


def test_empty_input():
    assert strip_markdown("") == ""


def test_extract_image_refs_local_and_remote():
    text = "![改刀](./改刀.jpg) 和 ![外链](https://img.example.com/a.jpg)"
    assert extract_image_refs(text) == ["./改刀.jpg", "https://img.example.com/a.jpg"]


def test_extract_image_refs_none():
    assert extract_image_refs("没有图片的步骤") == []
