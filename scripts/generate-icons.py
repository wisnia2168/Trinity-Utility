#!/usr/bin/env python3
"""Generuje ikony aplikacji Trinity Utility z dostarczonego znaku (złoty krzyż)."""
from pathlib import Path
from PIL import Image, ImageDraw

ROOT = Path(__file__).resolve().parent.parent
SYMBOL = ROOT / "app/icons/trinity-symbol.png"
OUT = ROOT / "app/icons"
CORE_OUT = ROOT / "core/src/main/resources/icons"


def radial_gradient(size: int, inner=(38, 43, 48), outer=(15, 18, 21)):
    img = Image.new("RGB", (size, size))
    px = img.load()
    cx = cy = (size - 1) / 2
    max_d = (cx * cx + cy * cy) ** 0.5
    for y in range(size):
        for x in range(size):
            d = ((x - cx) ** 2 + (y - cy) ** 2) ** 0.5 / max_d
            d = min(1.0, d)
            px[x, y] = tuple(int(inner[i] + (outer[i] - inner[i]) * d) for i in range(3))
    return img


def build_icon(size: int = 1024) -> Image.Image:
    canvas = Image.new("RGBA", (size, size), (0, 0, 0, 0))
    # Zaokrąglone tło w ciemnym atramencie z delikatnym przejściem.
    grad = radial_gradient(size)
    mask = Image.new("L", (size, size), 0)
    draw_mask = ImageDraw.Draw(mask)
    pad = int(size * 0.03)
    radius = int(size * 0.22)
    draw_mask.rounded_rectangle([pad, pad, size - pad - 1, size - pad - 1], radius=radius, fill=255)
    canvas.paste(grad, (0, 0), mask)

    # Delikatna złota obwódka.
    border = Image.new("RGBA", (size, size), (0, 0, 0, 0))
    bdraw = ImageDraw.Draw(border)
    bdraw.rounded_rectangle(
        [pad, pad, size - pad - 1, size - pad - 1],
        radius=radius,
        outline=(168, 151, 123, 120),
        width=max(2, int(size * 0.007)),
    )
    canvas = Image.alpha_composite(canvas, border)

    symbol = Image.open(SYMBOL).convert("RGBA")
    target_w = int(size * 0.70)
    target_h = round(symbol.height * target_w / symbol.width)
    symbol = symbol.resize((target_w, target_h), Image.LANCZOS)
    x = (size - target_w) // 2
    y = (size - target_h) // 2
    canvas.alpha_composite(symbol, (x, y))
    return canvas


def main() -> None:
    master = build_icon(1024)
    OUT.mkdir(parents=True, exist_ok=True)
    CORE_OUT.mkdir(parents=True, exist_ok=True)

    master.resize((512, 512), Image.LANCZOS).save(OUT / "trinity-utility.png")
    master.resize((512, 512), Image.LANCZOS).save(CORE_OUT / "trinity-app-icon.png")
    master.save(OUT / "trinity-utility-1024.png")

    ico_sizes = [(256, 256), (128, 128), (64, 64), (48, 48), (32, 32), (16, 16)]
    master.save(OUT / "trinity-utility.ico", format="ICO", sizes=ico_sizes)
    master.save(OUT / "trinity-utility.icns", format="ICNS")

    # Kopia znaku używana w interfejsie (sidebar).
    Image.open(SYMBOL).save(CORE_OUT / "trinity-symbol.png")
    print("Ikony zapisane w", OUT, "oraz", CORE_OUT)


if __name__ == "__main__":
    main()
