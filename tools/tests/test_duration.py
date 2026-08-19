import pytest
from cookflow.duration import extract_duration


@pytest.mark.parametrize("text,expected", [
    # 基本情形
    ("大火清蒸 10 分钟。", (600, False)),
    ("水浴法150度烤60分钟", (3600, False)),
    ("翻炒均匀后略焖2分钟。", (120, False)),
    ("小火慢炖2小时", (7200, False)),
    # 范围取上界：宁可多计时不可少计时
    ("蒸 8-10 分钟", (600, False)),
    ("静置15~20分钟", (1200, False)),
    ("蒸 8 到 10 分钟", (600, False)),
    # 「半」修饰
    ("煮 1 个半小时", (5400, False)),
    ("煮半小时", (1800, False)),
    ("焖半分钟", (30, False)),
    # 中文数字：单字
    ("静置一小时", (3600, False)),
    # 中文数字：复合写法。只认单字时「二十分钟」会被解析成 10 分钟、
    # 「十五分钟」被解析成 5 分钟——都是严重低估，实测在「烤鱼」上踩到过
    ("把鱼腌制二十分钟入味", (1200, False)),
    ("煮十五分钟", (900, False)),
    ("焖二十五分钟", (1500, False)),
    ("静置十分钟", (600, False)),
    ("蒸三十分钟", (1800, False)),
    ("煮九十分钟", (5400, False)),
    ("炖九十九分钟", (5940, False)),
    ("煮三分钟", (180, False)),
    ("炖两个小时", (7200, False)),
    ("蒸十分钟", (600, False)),
    # 后缀噪音
    ("腌制 10 分钟以上。", (600, False)),
    ("醒面20分钟左右", (1200, False)),
    ("煮约 5 分钟", (300, False)),
    # 一个步骤多个时间 -> 取最大
    ("先煮 3 分钟，再焖 8 分钟", (480, False)),
    # 秒
    ("爆香 30 秒", (30, False)),
    ("翻炒十秒钟", (10, False)),
    # longWait：无数字的模糊超长等待
    ("腌制一晚", (None, True)),
    ("冷藏过夜", (None, True)),
    ("放冰箱隔夜发酵", (None, True)),
    # longWait 阈值是「严格大于 4 小时」（spec §4.7）
    ("冷藏 6 小时", (21600, True)),
    ("发酵 5 个小时", (18000, True)),
    # 恰好 4 小时不算 longWait（边界，两种写法结果必须一致）
    ("冷藏 4 小时", (14400, False)),
    ("放入冰箱冷藏4个小时", (14400, False)),
    # 无时间
    ("分离蛋清蛋黄", (None, False)),
    ("将香葱洗净，并切成葱花放到案板上待命。", (None, False)),
    ("", (None, False)),
    # 不要把温度/重量误当时间
    ("上下火 180℃ 烤制", (None, False)),
    ("加入姜黄粉 3g、盐 5g", (None, False)),
])
def test_extract_duration(text, expected):
    assert extract_duration(text) == expected
