from cookflow.slug import make_recipe_id


def test_id_shape_is_category_plus_hash():
    result = make_recipe_id("soup", "dishes/soup/陈皮排骨汤.md")
    category, _, digest = result.partition("__")
    assert category == "soup"
    assert len(digest) == 10
    assert all(c in "0123456789abcdef" for c in digest)


def test_id_is_pure_ascii():
    # id 会作为图片文件名使用，必须是 ASCII
    result = make_recipe_id("meat_dish", "dishes/meat_dish/宫保鸡丁/宫保鸡丁.md")
    assert result.isascii()


def test_id_is_deterministic():
    path = "dishes/staple/火腿饭团/饭团.md"
    assert make_recipe_id("staple", path) == make_recipe_id("staple", path)


def test_same_dish_name_different_paths_get_different_ids():
    # 上游真实存在的重名情形，必须产生不同 id
    flat = make_recipe_id("soup", "dishes/soup/陈皮排骨汤.md")
    nested = make_recipe_id("soup", "dishes/soup/陈皮排骨汤/陈皮排骨汤.md")
    assert flat != nested


def test_different_categories_are_distinguishable():
    a = make_recipe_id("soup", "dishes/soup/x.md")
    b = make_recipe_id("dessert", "dishes/dessert/x.md")
    assert a.startswith("soup__")
    assert b.startswith("dessert__")
    assert a != b
