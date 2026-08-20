#!/usr/bin/env python3
"""从一张原图生成 PICO OS 6 所需的全套应用图标。

PICO 的分层图标规范（spatial-design_foundation_icon_app-icon-and-layered-design）：

- **背景层必需**，1024x1024。**内切圆内不允许透明或半透明像素**，
  否则提交商店审核会不通过。用于背景色、纹理、氛围元素。
- **第二层（主体）必需**，1024x1024，内容需收在内切圆内，边缘锐利。
- 第三层可选。
- **系统自动添加高光与阴影，不要手动加。**
- 避免纯黑或深黑背景。

脚手架另外还有 `icon_3d_sdf_*`（各层轮廓遮罩）。该文件不在官方分层图标
文档的覆盖范围内，本脚本按脚手架样例观察到的约定生成（层 alpha 的边缘），
属于**未见文档规范的推断实现**。

用法：
    python3 tools/make_app_icon.py --source path/to/art.png
"""

import argparse
from pathlib import Path

from PIL import Image, ImageFilter

LAYER_SIZE = 1024
LAUNCHER_SIZE = 1424

# 背景色：从原图四角采样得到的米色 #F9EEDC。
# 这是原图自己的背景色——绿色只是画面里那个圆盘，不是背景。
BACKGROUND_COLOR = (249, 238, 220)

# 主体内容对角线相对内切圆直径的占比。留出规范要求的 buffer area。
CONTENT_DIAGONAL_RATIO = 0.97

# SDF 轮廓宽度（像素）
SDF_EDGE_WIDTH = 6
SDF_COLOR = (170, 170, 170)


def load_source(path: Path) -> Image.Image:
    image = Image.open(path).convert("RGBA")
    bbox = image.split()[3].getbbox()
    if bbox is None:
        raise SystemExit(f"{path} 全透明，无法用作图标")
    return image.crop(bbox)


def fit_into_circle(content: Image.Image, canvas: int) -> Image.Image:
    """把内容等比缩放到能收进画布内切圆，并居中。

    收进内切圆的条件是内容对角线不超过圆直径——这是规范对主体层的要求，
    也保证了 buffer area。
    """
    diagonal = (content.width ** 2 + content.height ** 2) ** 0.5
    scale = canvas * CONTENT_DIAGONAL_RATIO / diagonal
    target = (max(1, round(content.width * scale)), max(1, round(content.height * scale)))
    scaled = content.resize(target, Image.LANCZOS)

    out = Image.new("RGBA", (canvas, canvas), (0, 0, 0, 0))
    out.alpha_composite(scaled, ((canvas - target[0]) // 2, (canvas - target[1]) // 2))
    return out


def make_background() -> Image.Image:
    """满幅不透明背景层，用原图自己的背景色。

    - 满幅方形而非画圆：启动器自己裁圆，满幅保证内切圆 100% 不透明
      （规范要求，否则商店审核不通过）。
    - 纯色不加渐变或暗角——规范明确说系统会自动添加高光与阴影，
      手动加会与之打架。
    """
    return Image.new("RGBA", (LAYER_SIZE, LAYER_SIZE), (*BACKGROUND_COLOR, 255))


def make_sdf(layer: Image.Image) -> Image.Image:
    """由层的 alpha 生成轮廓遮罩（膨胀 − 腐蚀）。

    注意：SDF 文件的确切编码**不在官方分层图标文档的覆盖范围内**。
    这里按脚手架自带样例观察到的形态生成（层轮廓、灰色、透明底）。
    如果日后发现 PICO 对该文件有明确规范，应以规范为准。
    """
    alpha = layer.split()[3]
    binary = alpha.point(lambda v: 255 if v > 128 else 0)
    dilated = binary.filter(ImageFilter.MaxFilter(SDF_EDGE_WIDTH * 2 + 1))
    eroded = binary.filter(ImageFilter.MinFilter(SDF_EDGE_WIDTH * 2 + 1))

    # 轮廓 = 膨胀区减去腐蚀区
    ring = Image.eval(
        Image.merge("L", [dilated]),
        lambda v: v,
    )
    ring = Image.composite(Image.new("L", alpha.size, 0), dilated, eroded)

    result = Image.new("RGBA", alpha.size, (0, 0, 0, 0))
    result.paste(Image.new("RGBA", alpha.size, (*SDF_COLOR, 255)), mask=ring)
    return result


def write(image: Image.Image, path: Path) -> None:
    path.parent.mkdir(parents=True, exist_ok=True)
    image.save(path, "PNG")
    print(f"  {path}  {image.width}x{image.height}  {path.stat().st_size / 1024:.0f} KB")


def assert_background_opaque(image: Image.Image) -> None:
    """背景层内切圆内必须全不透明，否则商店审核不通过。"""
    alpha = image.split()[3]
    if alpha.getextrema()[0] < 255:
        raise SystemExit("背景层存在透明像素——会导致商店审核不通过")


def main() -> int:
    parser = argparse.ArgumentParser(description="生成 PICO 应用图标")
    parser.add_argument("--source", required=True, type=Path, help="原图（带透明通道）")
    parser.add_argument("--res", type=Path, default=Path("app/src/main/res"))
    parser.add_argument("--preview", type=Path, help="额外输出一张预览拼图")
    args = parser.parse_args()

    content = load_source(args.source)
    print(f"原图内容 {content.width}x{content.height}")

    background = make_background()
    assert_background_opaque(background)
    foreground = fit_into_circle(content, LAYER_SIZE)

    drawable = args.res / "drawable"
    write(background, drawable / "icon_3d_layer_0.png")
    write(foreground, drawable / "icon_3d_layer_1.png")
    write(make_sdf(background), drawable / "icon_3d_sdf_0.png")
    write(make_sdf(foreground), drawable / "icon_3d_sdf_1.png")

    # 平面启动图标：与分层图标同一套视觉
    flat = Image.new("RGBA", (LAUNCHER_SIZE, LAUNCHER_SIZE), (*BACKGROUND_COLOR, 255))
    flat.alpha_composite(fit_into_circle(content, LAUNCHER_SIZE))
    write(flat, args.res / "mipmap-xxxhdpi" / "ic_spatial_launcher.png")

    # adaptive icon 的前景层：透明底、主体居中
    write(
        fit_into_circle(content, LAUNCHER_SIZE),
        drawable / "ic_launcher_foreground.png",
    )

    if args.preview:
        sheet = Image.new("RGB", (LAYER_SIZE * 2, LAYER_SIZE), (245, 245, 245))
        composed = background.copy()
        composed.alpha_composite(foreground)
        sheet.paste(composed.convert("RGB"), (0, 0))
        checker = Image.new("RGB", (LAYER_SIZE, LAYER_SIZE), (235, 235, 235))
        checker.paste(foreground.convert("RGB"), mask=foreground.split()[3])
        sheet.paste(checker, (LAYER_SIZE, 0))
        args.preview.parent.mkdir(parents=True, exist_ok=True)
        sheet.resize((900, 450)).save(args.preview)
        print(f"预览: {args.preview}")

    return 0


if __name__ == "__main__":
    raise SystemExit(main())
