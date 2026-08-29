"""Generate redistribution-safe placeholder art for the public source tree."""

from pathlib import Path

from PIL import Image, ImageDraw


ROOT = Path(__file__).resolve().parents[1]
RES = ROOT / "app" / "src" / "main" / "res"
NAVY = (9, 11, 24, 255)
RED = (220, 63, 81, 255)
RED_DARK = (94, 35, 55, 255)
PURPLE = (74, 66, 163, 255)
CREAM = (247, 238, 231, 255)
BLACK = (8, 9, 14, 255)


def mascot_frame(size: int, phase: int, chibi: bool) -> Image.Image:
    image = Image.new("RGBA", (size, size), (0, 0, 0, 0))
    draw = ImageDraw.Draw(image)
    bob = (phase % 3 - 1) * max(2, size // 70)
    flip = -1 if phase % 2 else 1
    cx = size // 2 + flip * (size // 60)
    head_r = size // (6 if chibi else 7)
    head_y = size * (37 if chibi else 34) // 100 + bob
    body_top = head_y + head_r * 3 // 4
    body_bottom = size * 78 // 100 + bob

    draw.ellipse(
        (cx - head_r, head_y - head_r, cx + head_r, head_y + head_r),
        fill=BLACK,
        outline=PURPLE,
        width=max(2, size // 90),
    )
    eye_r = max(2, size // 75)
    eye_y = head_y
    for dx in (-head_r // 3, head_r // 3):
        draw.ellipse(
            (cx + dx - eye_r, eye_y - eye_r, cx + dx + eye_r, eye_y + eye_r),
            fill=CREAM,
        )

    shoulder = size // (5 if chibi else 6)
    draw.rounded_rectangle(
        (cx - shoulder, body_top, cx + shoulder, body_bottom),
        radius=size // 18,
        fill=(28, 29, 38, 255),
        outline=PURPLE,
        width=max(2, size // 100),
    )
    scarf_y = body_top + size // 30
    draw.rounded_rectangle(
        (cx - shoulder - size // 40, scarf_y, cx + shoulder + size // 40, scarf_y + size // 12),
        radius=size // 30,
        fill=RED,
    )
    draw.polygon(
        [
            (cx + shoulder // 2, scarf_y + size // 18),
            (cx + shoulder + size // 8, scarf_y + size // 4),
            (cx + shoulder // 4, scarf_y + size // 5),
        ],
        fill=RED_DARK,
    )
    leg_w = size // 18
    foot_y = min(size - size // 12, body_bottom + size // 5)
    for dx in (-shoulder // 2, shoulder // 2):
        draw.rounded_rectangle(
            (cx + dx - leg_w, body_bottom - size // 30, cx + dx + leg_w, foot_y),
            radius=leg_w,
            fill=BLACK,
        )
    return image


def sprite_sheet(path: Path, frame_size: int, columns: int, rows: int, chibi: bool) -> None:
    sheet = Image.new("RGBA", (frame_size * columns, frame_size * rows), (0, 0, 0, 0))
    for phase in range(columns * rows):
        frame = mascot_frame(frame_size, phase, chibi)
        sheet.alpha_composite(frame, ((phase % columns) * frame_size, (phase // columns) * frame_size))
    path.parent.mkdir(parents=True, exist_ok=True)
    sheet.save(path, optimize=True)


def square_icon(size: int) -> Image.Image:
    image = Image.new("RGBA", (size, size), NAVY)
    draw = ImageDraw.Draw(image)
    pad = size // 8
    draw.rounded_rectangle(
        (pad, pad, size - pad, size - pad),
        radius=size // 5,
        fill=(20, 20, 35, 255),
        outline=RED,
        width=max(2, size // 32),
    )
    cx, cy = size // 2, size // 2
    draw.ellipse((cx - size // 5, cy - size // 5, cx + size // 5, cy + size // 5), fill=PURPLE)
    draw.ellipse((cx - size // 18, cy - size // 18, cx + size // 18, cy + size // 18), fill=RED)
    draw.line((cx - size // 4, cy + size // 4, cx + size // 4, cy + size // 4), fill=CREAM, width=max(2, size // 28))
    return image


def launcher_assets() -> None:
    drawable = RES / "drawable"
    drawable.mkdir(parents=True, exist_ok=True)
    square_icon(2048).convert("RGB").save(drawable / "ic_launcher_background.jpg", quality=92)

    foreground = Image.new("RGBA", (432, 432), (0, 0, 0, 0))
    mark = square_icon(300)
    foreground.alpha_composite(mark, (66, 66))
    foreground.convert("RGB").save(drawable / "ic_launcher_foreground.png", optimize=True)

    densities = {
        "mdpi": (48, 108),
        "hdpi": (72, 162),
        "xhdpi": (96, 216),
        "xxhdpi": (144, 324),
        "xxxhdpi": (192, 432),
    }
    for density, (icon_size, foreground_size) in densities.items():
        directory = RES / f"mipmap-{density}"
        directory.mkdir(parents=True, exist_ok=True)
        icon = square_icon(icon_size).convert("RGB")
        icon.save(directory / "ic_launcher.png", optimize=True)
        icon.save(directory / "ic_launcher_round.png", optimize=True)
        square_icon(foreground_size).convert("RGB").save(
            directory / "ic_launcher_foreground.png", optimize=True
        )


def main() -> None:
    nodpi = RES / "drawable-nodpi"
    sprite_sheet(nodpi / "komichi_normal_15_sheet.png", 320, 5, 3, False)
    sprite_sheet(nodpi / "komichi_q_15_sheet.png", 320, 5, 3, True)
    sprite_sheet(nodpi / "komichi_qver_sheet.png", 600, 6, 3, True)
    sprite_sheet(nodpi / "komichi_walk_sheet.png", 528, 6, 2, False)
    sprite_sheet(nodpi / "komichi_sprite.png", 595, 1, 1, True)
    launcher_assets()
    print("Generated public placeholder assets.")


if __name__ == "__main__":
    main()
