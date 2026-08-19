"""从中文步骤文本中抽取时长。

规则见 spec §4.7。返回 (durationSeconds, longWait)。
"""

import re

UNIT_SECONDS = {"秒": 1, "秒钟": 1, "分": 60, "分钟": 60, "小时": 3600}

CN_DIGITS = {"一": 1, "二": 2, "两": 2, "三": 3, "四": 4,
             "五": 5, "六": 6, "七": 7, "八": 8, "九": 9}

# 中文数字 1-99。做菜时间不会超过这个范围。
# 必须支持复合写法：实测「腌制二十分钟」在只认单字时被解析成 10 分钟，
# 「十五分钟」被解析成 5 分钟——都是严重低估。
CN_NUMBER = r"(?:[一二两三四五六七八九]?十[一二三四五六七八九]?|[一二两三四五六七八九])"


def _chinese_to_int(text: str) -> int:
    """把「二十五」「十五」「三十」「七」这类中文数字转成整数。"""
    if "十" not in text:
        return CN_DIGITS[text]
    tens_part, _, units_part = text.partition("十")
    tens = CN_DIGITS[tens_part] if tens_part else 1
    units = CN_DIGITS[units_part] if units_part else 0
    return tens * 10 + units

LONG_WAIT_SECONDS = 4 * 3600

# 无数字的模糊超长等待
VAGUE_LONG_WAIT = re.compile(r"(过夜|隔夜|一晚|一夜|次日|第二天)")

# 数量：阿拉伯数字或中文数字，可带「个」，可带「半」
_QTY = rf"(?:(\d+(?:\.\d+)?)|({CN_NUMBER}))"
_UNIT = r"(小时|分钟|分|秒钟|秒)"

# 匹配「10 分钟」「1 个半小时」「三分钟」
DURATION = re.compile(rf"{_QTY}\s*(?:个)?\s*(半)?\s*{_UNIT}")
# 匹配「半小时」——「半」单独出现在单位前，没有前置数量
BARE_HALF = re.compile(rf"半\s*{_UNIT}")


def _qty_to_float(arabic: str, chinese: str) -> float:
    if arabic:
        return float(arabic)
    return float(_chinese_to_int(chinese))


def extract_duration(text: str) -> tuple[int | None, bool]:
    """返回 (durationSeconds, longWait)。

    一个步骤内出现多个时间时取最大值——范围表达（如「8-10 分钟」）
    因此自然取到上界，这是有意的：宁可多计时，不可少计时。
    """
    if not text:
        return None, False

    best = 0
    for arabic, chinese, half, unit in DURATION.findall(text):
        value = _qty_to_float(arabic, chinese)
        if half:
            value += 0.5
        best = max(best, int(value * UNIT_SECONDS[unit]))

    if best == 0:
        match = BARE_HALF.search(text)
        if match:
            best = UNIT_SECONDS[match.group(1)] // 2

    if best == 0:
        return (None, True) if VAGUE_LONG_WAIT.search(text) else (None, False)

    return best, best > LONG_WAIT_SECONDS
