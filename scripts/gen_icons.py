#!/usr/bin/env python3
"""
Generate installer icon files (logo.png, logo.ico, logo.icns) from the
Audici ADS logo, used full-bleed (green monogram on black).

Usage:
  python3 scripts/gen_icons.py

Input:
  shared/src/commonMain/composeResources/drawable/logo.png — ADS logo 512x512

Outputs (written to desktopApp/src/desktopMain/resources/):
  logo.png  — 512x512 ADS (Linux .deb / .rpm / AppImage)
  logo.ico  — multi-size ICO (Windows installer)
  logo.icns — macOS icon bundle via iconutil (macOS .dmg, macOS only)
"""

import sys
import platform
import subprocess
import tempfile
from pathlib import Path

REPO_ROOT = Path(__file__).parent.parent
RESOURCES = REPO_ROOT / "desktopApp" / "src" / "desktopMain" / "resources"
SOURCE = REPO_ROOT / "shared" / "src" / "commonMain" / "composeResources" / "drawable" / "logo.png"

ICO_SIZES = [16, 32, 48, 64, 128, 256]


def make_icon(canvas: int) -> "Image.Image":
    """ADS logo resized full-bleed to the requested canvas size."""
    from PIL import Image

    img = Image.open(SOURCE).convert("RGBA")
    if img.size != (canvas, canvas):
        img = img.resize((canvas, canvas), Image.LANCZOS)
    return img


def write_linux_png():
    img = make_icon(512)
    out = RESOURCES / "logo.png"
    img.save(str(out), "PNG")
    print(f"  logo.png  -> {out}")


def write_windows_ico():
    base = make_icon(256)
    out = RESOURCES / "logo.ico"
    base.save(
        str(out),
        format="ICO",
        sizes=[(s, s) for s in ICO_SIZES],
    )
    print(f"  logo.ico  -> {out}")


def write_macos_icns():
    """Requires macOS + iconutil (ships with Xcode Command Line Tools)."""
    with tempfile.TemporaryDirectory() as td:
        iconset = Path(td) / "icon.iconset"
        iconset.mkdir()

        # macOS standard iconset requires both 1x and 2x variants
        for base_size in [16, 32, 128, 256, 512]:
            make_icon(base_size).save(
                str(iconset / f"icon_{base_size}x{base_size}.png")
            )
            make_icon(base_size * 2).save(
                str(iconset / f"icon_{base_size}x{base_size}@2x.png")
            )

        out = RESOURCES / "logo.icns"
        result = subprocess.run(
            ["iconutil", "-c", "icns", str(iconset), "-o", str(out)],
            capture_output=True,
        )
        if result.returncode != 0:
            print(
                f"  iconutil failed: {result.stderr.decode().strip()}",
                file=sys.stderr,
            )
            sys.exit(1)
        print(f"  logo.icns -> {out}")


def main():
    try:
        from PIL import Image  # noqa: F401
    except ImportError as error:
        raise SystemExit("Pillow is required; install the pinned icon-generation dependency first") from error

    os_name = platform.system()
    print(f"Generating installer icons (platform={os_name})...")

    write_linux_png()

    if os_name == "Windows":
        write_windows_ico()
    elif os_name == "Darwin":
        write_macos_icns()

    print("Done.")


if __name__ == "__main__":
    main()
