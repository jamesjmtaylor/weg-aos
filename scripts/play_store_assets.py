#!/usr/bin/env python3
"""Capture real app screens and generate Google Play listing images."""

from __future__ import annotations

import argparse
import json
import os
import re
import shutil
import subprocess
import sys
import tempfile
import time
import xml.etree.ElementTree as ET
from collections.abc import Sequence
from pathlib import Path
from typing import Any


ROOT = Path(__file__).resolve().parents[1]
PACKAGE_NAME = "com.jamesjmtaylor.weg2015"
DEFAULT_OUTPUT = ROOT / "build" / "play-store-assets"
DEFAULT_LOCALE = "en-US"
DEBUG_APK = ROOT / "app/build/outputs/apk/debug/app-debug.apk"
MAX_IMAGE_BYTES = 8 * 1024 * 1024
SOURCE_SCREENSHOT_EXTENSIONS = {".png", ".jpg", ".jpeg", ".webp"}
SCREENSHOT_GROUPS = {
    "phone": "phoneScreenshots",
    "tablet": "tenInchScreenshots",
    "foldable": "foldableScreenshots",
}
CAPTURE_LABELS = (
    ("01-land", "Land"),
    ("02-air", "Air"),
    ("03-cards-setup", "Cards"),
    ("04-cards-study", "Start set"),
)
FOLDABLE_PROFILES = ("foldable_1_1", "foldable_4_3")
FOLDABLE_SCREENSHOTS = (
    (1, 1, "f01.jpg"),
    (4, 3, "f02.jpg"),
    (10, 16, "f03.jpg"),
)
FOLDABLE_CAPTURE_STATES = (
    ("2", "1200x1200", "01-square"),
    ("2", "1600x1200", "02-four-three"),
    ("0", "1200x1920", "03-outer"),
)


def require_pillow() -> tuple[Any, Any, Any, Any]:
    try:
        from PIL import Image, ImageDraw, ImageFont, ImageOps
    except ImportError as error:
        raise RuntimeError(
            "Image generation requires Pillow. Install it with "
            "`python3 -m pip install -r scripts/requirements-play-store.txt`."
        ) from error
    return Image, ImageDraw, ImageFont, ImageOps


def find_font(ImageFont: Any, bold: bool = False) -> Any:
    candidates = (
        [
            "/System/Library/Fonts/Supplemental/Arial Bold.ttf",
            "/Library/Fonts/Arial Bold.ttf",
            "/usr/share/fonts/truetype/dejavu/DejaVuSans-Bold.ttf",
        ]
        if bold
        else [
            "/System/Library/Fonts/Supplemental/Arial.ttf",
            "/Library/Fonts/Arial.ttf",
            "/usr/share/fonts/truetype/dejavu/DejaVuSans.ttf",
        ]
    )
    for candidate in candidates:
        if Path(candidate).is_file():
            return ImageFont.truetype(candidate, 1)
    return ImageFont.load_default()


def draw_feature_graphic(output: Path, app_name: str, tagline: str) -> None:
    Image, ImageDraw, ImageFont, _ = require_pillow()
    width, height = 1024, 500
    image = Image.new("RGB", (width, height))
    pixels = image.load()
    for x in range(width):
        blend = x / (width - 1)
        color = tuple(
            round(start + (end - start) * blend)
            for start, end in zip((14, 42, 62), (21, 107, 120))
        )
        for y in range(height):
            pixels[x, y] = color

    draw = ImageDraw.Draw(image, "RGBA")
    draw.ellipse((690, -220, 1180, 270), fill=(255, 255, 255, 15))
    draw.ellipse((790, 285, 1160, 655), outline=(255, 255, 255, 30), width=2)
    draw.line((0, 440, 1024, 440), fill=(255, 255, 255, 25), width=1)
    draw.rounded_rectangle((710, 65, 965, 435), radius=28, fill=(8, 24, 35, 90))

    icon_path = ROOT / "app/src/main/res/mipmap-xxxhdpi/ic_launcher.png"
    if not icon_path.is_file():
        raise FileNotFoundError(f"Launcher icon not found: {icon_path}")
    icon = Image.open(icon_path).convert("RGBA")
    icon.thumbnail((225, 225), Image.Resampling.LANCZOS)
    icon_layer = Image.new("RGBA", (255, 255), (0, 0, 0, 0))
    icon_layer.alpha_composite(icon, ((255 - icon.width) // 2, (255 - icon.height) // 2))
    image.paste(icon_layer, (710, 108), icon_layer)
    draw = ImageDraw.Draw(image)

    title_font = find_font(ImageFont, bold=True)
    title_size = 42
    while title_size > 26:
        title_font = (
            ImageFont.truetype(title_font.path, title_size)
            if hasattr(title_font, "path")
            else ImageFont.load_default()
        )
        if draw.textbbox((0, 0), app_name.upper(), font=title_font)[2] <= 640:
            break
        title_size -= 2
        title_font = find_font(ImageFont, bold=True)
    tagline_font = find_font(ImageFont)
    tagline_font = (
        ImageFont.truetype(tagline_font.path, 22)
        if hasattr(tagline_font, "path")
        else ImageFont.load_default()
    )
    eyebrow_font = (
        ImageFont.truetype(title_font.path, 15)
        if hasattr(title_font, "path")
        else title_font
    )

    draw.text((64, 112), "OFFLINE FIELD REFERENCE", fill="#9FE6D5", font=eyebrow_font)
    draw.multiline_text(
        (64, 158),
        app_name.upper(),
        fill="#FFFFFF",
        font=title_font,
        spacing=8,
    )
    draw.text((64, 310), tagline, fill="#D5E4E9", font=tagline_font)
    draw.text((64, 382), "LAND   /   AIR   /   SEA", fill="#9FE6D5", font=eyebrow_font)
    image.save(output, format="PNG", optimize=True)


def clean_previous_generation(locale_dir: Path) -> None:
    manifest = locale_dir / ".generated-assets.json"
    if not manifest.exists():
        return
    try:
        entries = json.loads(manifest.read_text(encoding="utf-8"))
    except (OSError, json.JSONDecodeError) as error:
        raise RuntimeError(f"Cannot read generated-assets manifest: {manifest}") from error
    if not isinstance(entries, list) or not all(isinstance(item, str) for item in entries):
        raise RuntimeError(f"Invalid generated-assets manifest: {manifest}")

    base = locale_dir.resolve()
    for entry in entries:
        relative = Path(entry)
        if relative.is_absolute() or ".." in relative.parts:
            raise RuntimeError(f"Unsafe path in generated-assets manifest: {entry}")
        candidate = locale_dir / relative
        if candidate.is_symlink():
            raise RuntimeError(f"Refusing to remove generated symlink: {candidate}")
        try:
            candidate.resolve().relative_to(base)
        except ValueError as error:
            raise RuntimeError(f"Unsafe generated path: {candidate}") from error
        if candidate.is_file():
            candidate.unlink()


def read_screenshots(directory: Path, label: str) -> list[Path]:
    if not directory.is_dir():
        raise FileNotFoundError(f"{label} screenshot directory does not exist: {directory}")
    sources = sorted(
        (
            path
            for path in directory.iterdir()
            if path.is_file() and path.suffix.lower() in SOURCE_SCREENSHOT_EXTENSIONS
        ),
        key=lambda path: path.name.casefold(),
    )
    if label == "foldable" and len(sources) != 3:
        raise ValueError(
            f"Provide exactly 3 foldable screenshots; found {len(sources)}."
        )
    if label != "foldable" and not 2 <= len(sources) <= 8:
        raise ValueError(f"Provide 2 to 8 {label} screenshots; found {len(sources)}.")
    return sources


def order_foldable_screenshots(
    sources: list[Path],
    Image: Any,
    ImageOps: Any,
) -> list[tuple[Path, str]]:
    if len(sources) != len(FOLDABLE_SCREENSHOTS):
        raise ValueError(
            f"Provide exactly 3 foldable screenshots; found {len(sources)}."
        )

    by_aspect: dict[tuple[int, int], Path] = {}
    for source in sources:
        with Image.open(source) as opened:
            width, height = ImageOps.exif_transpose(opened).size
        if not 960 <= width <= 3840 or not 960 <= height <= 3840:
            raise ValueError(
                f"{source.name} dimensions {width}x{height} are outside "
                "Google Play's 960-3840 px range for foldable screenshots."
            )
        aspect = next(
            (
                (numerator, denominator)
                for numerator, denominator, _ in FOLDABLE_SCREENSHOTS
                if width * denominator == height * numerator
            ),
            None,
        )
        if aspect is None:
            raise ValueError(
                f"{source.name} dimensions {width}x{height} do not match a "
                "required foldable aspect ratio (1:1, 4:3, or portrait 10:16)."
            )
        if aspect in by_aspect:
            raise ValueError(
                f"Multiple foldable screenshots have aspect ratio "
                f"{aspect[0]}:{aspect[1]}."
            )
        by_aspect[aspect] = source

    missing = [
        f"{numerator}:{denominator}"
        for numerator, denominator, _ in FOLDABLE_SCREENSHOTS
        if (numerator, denominator) not in by_aspect
    ]
    if missing:
        raise ValueError(
            f"Missing foldable screenshot aspect ratio(s): {', '.join(missing)}."
        )
    return [
        (by_aspect[(numerator, denominator)], filename)
        for numerator, denominator, filename in FOLDABLE_SCREENSHOTS
    ]


def generate_assets(
    screenshot_dirs: dict[str, Path],
    output_dir: Path,
    locale: str,
    app_name: str,
    tagline: str,
) -> list[Path]:
    Image, _, _, ImageOps = require_pillow()
    sources: dict[str, list[tuple[Path, str]]] = {}
    for form_factor, directory in screenshot_dirs.items():
        paths = read_screenshots(directory, form_factor)
        if form_factor == "foldable":
            sources[form_factor] = order_foldable_screenshots(paths, Image, ImageOps)
        else:
            sources[form_factor] = [
                (path, f"{index:02d}.jpg")
                for index, path in enumerate(paths, start=1)
            ]

    locale_dir = output_dir / locale
    locale_dir.mkdir(parents=True, exist_ok=True)
    clean_previous_generation(locale_dir)

    generated: list[Path] = []
    icon_path = ROOT / "app/src/main/res/mipmap-xxxhdpi/ic_launcher.png"
    icon = Image.open(icon_path).convert("RGBA")
    icon = ImageOps.fit(icon, (512, 512), method=Image.Resampling.LANCZOS)
    output_icon = locale_dir / "icon.png"
    icon.save(output_icon, format="PNG", optimize=True)
    generated.append(output_icon)

    feature_graphic = locale_dir / "featureGraphic.png"
    draw_feature_graphic(feature_graphic, app_name, tagline)
    generated.append(feature_graphic)

    for form_factor, paths in sources.items():
        screenshot_output = locale_dir / SCREENSHOT_GROUPS[form_factor]
        screenshot_output.mkdir(parents=True, exist_ok=True)
        for source, filename in paths:
            with Image.open(source) as opened:
                screenshot = ImageOps.exif_transpose(opened)
                width, height = screenshot.size
                minimum = 960 if form_factor == "foldable" else 320
                if min(width, height) < minimum or max(width, height) > 3840:
                    raise ValueError(
                        f"{source.name} dimensions {width}x{height} are outside "
                        f"Google Play's {minimum}-3840 px range."
                    )
                if max(width, height) / min(width, height) > 2.3:
                    raise ValueError(
                        f"{source.name} aspect ratio exceeds Google Play's 2.3:1 limit."
                    )
                output = screenshot_output / filename
                screenshot.convert("RGB").save(
                    output,
                    format="JPEG",
                    quality=92,
                    optimize=True,
                )
                if output.stat().st_size > MAX_IMAGE_BYTES:
                    output.unlink()
                    raise ValueError(f"Generated screenshot exceeds 8 MB: {source.name}")
                generated.append(output)

    manifest = locale_dir / ".generated-assets.json"
    manifest.write_text(
        json.dumps(
            [path.relative_to(locale_dir).as_posix() for path in generated],
            indent=2,
        )
        + "\n",
        encoding="utf-8",
    )
    return generated


def find_sdk_root() -> Path:
    candidates = [
        os.environ.get("ANDROID_SDK_ROOT"),
        os.environ.get("ANDROID_HOME"),
        str(Path.home() / "Library/Android/sdk"),
        str(Path.home() / "Android/Sdk"),
    ]
    for candidate in candidates:
        if candidate and (Path(candidate) / "platform-tools/adb").is_file():
            return Path(candidate).expanduser().resolve()
    raise FileNotFoundError(
        "Android SDK not found. Set ANDROID_SDK_ROOT or ANDROID_HOME."
    )


def find_android_cli(sdk: Path) -> Path:
    candidates = [
        sdk / "cmdline-tools/latest/bin/android",
        sdk / "cmdline-tools/bin/android",
    ]
    for candidate in candidates:
        if candidate.is_file():
            return candidate
    located = shutil.which("android")
    if located:
        return Path(located)
    raise FileNotFoundError(
        "Android CLI not found. Install the Android command-line tools."
    )


def run_command(command: Sequence[str], *, cwd: Path = ROOT) -> str:
    result = subprocess.run(
        list(command),
        cwd=cwd,
        capture_output=True,
        text=True,
        check=False,
    )
    if result.returncode:
        detail = (result.stderr or result.stdout).strip()
        raise RuntimeError(
            f"Command failed ({result.returncode}): {' '.join(command)}"
            + (f"\n{detail}" if detail else "")
        )
    return result.stdout.strip()


def run_android(android: Path, sdk: Path, *arguments: str) -> str:
    return run_command([str(android), f"--sdk={sdk}", *arguments])


def avd_catalog(android: Path, sdk: Path) -> dict[str, tuple[str, str | None]]:
    output = run_android(android, sdk, "emulator", "list", "--long")
    catalog: dict[str, tuple[str, str | None]] = {}
    for line in output.splitlines():
        columns = re.split(r"\s{2,}", line.strip())
        if len(columns) >= 4 and columns[0] not in {"AVD ID", ""}:
            serial = columns[4] if len(columns) > 4 and columns[4] else None
            catalog[columns[0]] = (columns[3], serial)
    return catalog


def supported_profiles(android: Path, sdk: Path) -> set[str]:
    output = run_android(android, sdk, "emulator", "create", "--list-profiles")
    return {line.strip() for line in output.splitlines() if line.strip()}


def select_foldable_avd(
    catalog: dict[str, tuple[str, str | None]],
    profiles: set[str],
) -> str:
    installed = [avd_id for avd_id in catalog if "fold" in avd_id.casefold()]
    if installed:
        return min(
            installed,
            key=lambda avd_id: (
                catalog[avd_id][1] is None,
                avd_id.casefold(),
            ),
        )
    for profile in FOLDABLE_PROFILES:
        if profile in profiles:
            return profile
    raise RuntimeError(
        "No installed foldable AVD or creatable foldable profile found. Create a "
        "foldable AVD in Android Studio Device Manager, then retry. Use "
        "--foldable-avd to select an AVD whose ID does not contain 'fold'."
    )


def ensure_avd(
    android: Path,
    sdk: Path,
    avd_id: str,
    profiles: set[str],
) -> None:
    if avd_id in avd_catalog(android, sdk):
        return
    if avd_id not in profiles:
        raise RuntimeError(
            f"AVD '{avd_id}' is not installed and is not an available Android CLI profile. "
            "Create a foldable AVD in Android Studio Device Manager, then pass its AVD ID "
            "with --foldable-avd."
        )
    print(f"Creating Android virtual device: {avd_id}")
    run_android(android, sdk, "emulator", "create", avd_id)


def online_emulators(adb: Path) -> dict[str, str]:
    devices = run_command([str(adb), "devices"])
    result: dict[str, str] = {}
    for line in devices.splitlines()[1:]:
        fields = line.split()
        if len(fields) < 2 or not fields[0].startswith("emulator-") or fields[1] != "device":
            continue
        avd_name = run_command([str(adb), "-s", fields[0], "emu", "avd", "name"])
        name = next(
            (row.strip() for row in avd_name.splitlines() if row.strip() and row.strip() != "OK"),
            "",
        )
        if name:
            result[name] = fields[0]
    return result


def wait_for_avd(
    android: Path,
    sdk: Path,
    adb: Path,
    avd_id: str,
    timeout: int = 300,
) -> str:
    deadline = time.monotonic() + timeout
    while time.monotonic() < deadline:
        serial = online_emulators(adb).get(avd_id)
        if serial:
            run_command([str(adb), "-s", serial, "wait-for-device"])
            if run_command([str(adb), "-s", serial, "shell", "getprop", "sys.boot_completed"]) == "1":
                return serial
        time.sleep(2)
    raise TimeoutError(f"Emulator '{avd_id}' did not finish booting within {timeout} seconds.")


def start_avd(android: Path, sdk: Path, adb: Path, avd_id: str) -> tuple[str, bool]:
    serial = online_emulators(adb).get(avd_id)
    started_here = serial is None
    if started_here:
        print(f"Starting Android virtual device: {avd_id}")
        try:
            run_android(android, sdk, "emulator", "start", avd_id)
            serial = wait_for_avd(android, sdk, adb, avd_id)
        except Exception:
            try:
                run_android(android, sdk, "emulator", "stop", avd_id)
            except Exception as stop_error:
                print(
                    f"Warning: could not stop emulator '{avd_id}' after startup failure: "
                    f"{stop_error}",
                    file=sys.stderr,
                )
            raise
    else:
        run_command([str(adb), "-s", serial, "wait-for-device"])
    wait_for_boot(adb, serial)
    return serial, started_here


def wait_for_boot(adb: Path, serial: str, timeout: int = 180) -> None:
    deadline = time.monotonic() + timeout
    while time.monotonic() < deadline:
        result = subprocess.run(
            [str(adb), "-s", serial, "shell", "getprop", "sys.boot_completed"],
            capture_output=True,
            text=True,
            check=False,
        )
        if result.stdout.strip() == "1":
            time.sleep(3)
            return
        time.sleep(2)
    raise RuntimeError(f"Emulator {serial} did not finish booting within {timeout}s.")


def ui_hierarchy(adb: Path, serial: str) -> ET.Element:
    last_output = ""
    for attempt in range(5):
        # Dumping to /dev/tty streams the XML to stdout, avoiding sdcard path/permission issues.
        try:
            output = run_command(
                [str(adb), "-s", serial, "exec-out", "uiautomator", "dump", "/dev/tty"]
            )
        except RuntimeError as error:
            # The emulator can briefly go offline or restart adbd during capture.
            last_output = str(error)
            subprocess.run([str(adb), "-s", serial, "wait-for-device"], timeout=60, check=False)
            time.sleep(2)
            continue
        start = output.find("<?xml")
        if start == -1:
            start = output.find("<hierarchy")
        end = output.rfind("</hierarchy>")
        if start != -1 and end != -1:
            return ET.fromstring(output[start : end + len("</hierarchy>")])
        last_output = output
        time.sleep(1)
    raise RuntimeError(f"uiautomator dump produced no hierarchy: {last_output}")


def tap_text(adb: Path, serial: str, text: str, timeout: int = 60) -> None:
    deadline = time.monotonic() + timeout
    visible: set[str] = set()
    while time.monotonic() < deadline:
        root = ui_hierarchy(adb, serial)
        anr_dialog = any(
            "isn't responding" in node.attrib.get("text", "")
            for node in root.iter("node")
        )
        if anr_dialog and text != "Wait":
            # A slow emulator can raise ANR dialogs that cover the app.
            try:
                tap_text(adb, serial, "Wait", timeout=10)
            except RuntimeError:
                pass
            continue
        for node in root.iter("node"):
            for key in ("text", "content-desc"):
                value = node.attrib.get(key, "").strip()
                if value:
                    visible.add(value)
            if text.casefold() not in (
                node.attrib.get("text", "").strip().casefold(),
                node.attrib.get("content-desc", "").strip().casefold(),
            ):
                continue
            match = re.fullmatch(
                r"\[(\d+),(\d+)\]\[(\d+),(\d+)\]",
                node.attrib.get("bounds", ""),
            )
            if match:
                left, top, right, bottom = map(int, match.groups())
                run_command(
                    [
                        str(adb),
                        "-s",
                        serial,
                        "shell",
                        "input",
                        "tap",
                        str((left + right) // 2),
                        str((top + bottom) // 2),
                    ]
                )
                time.sleep(1.5)
                return
        time.sleep(1)
    raise RuntimeError(
        f"Could not find visible app text '{text}' on {serial}. "
        "Check that the app loaded and the emulator is using English. "
        f"Visible text: {sorted(visible)}"
    )


def capture_screen(adb: Path, serial: str, destination: Path) -> None:
    result = subprocess.run(
        [str(adb), "-s", serial, "exec-out", "screencap", "-p"],
        capture_output=True,
        check=False,
    )
    if result.returncode:
        detail = result.stderr.decode(errors="replace").strip()
        raise RuntimeError(f"Could not capture screen on {serial}: {detail}")
    png_start = result.stdout.find(b"\x89PNG\r\n\x1a\n")
    if png_start == -1:
        raise RuntimeError(f"Emulator returned invalid screenshot data on {serial}.")
    # Foldables print a multi-display warning before the PNG data.
    destination.write_bytes(result.stdout[png_start:])


def launch_app(
    adb: Path,
    serial: str,
    package_name: str,
    startup_wait: float,
) -> None:
    run_command(
        [
            str(adb),
            "-s",
            serial,
            "shell",
            "monkey",
            "-p",
            package_name,
            "-c",
            "android.intent.category.LAUNCHER",
            "1",
        ]
    )
    time.sleep(startup_wait)


def capture_foldable_screens(
    adb: Path,
    serial: str,
    destination: Path,
    package_name: str,
    startup_wait: float,
) -> None:
    original_state = run_command(
        [str(adb), "-s", serial, "shell", "cmd", "device_state", "print-state"]
    )
    original_display = run_command(
        [str(adb), "-s", serial, "shell", "wm", "size"]
    )
    match = re.search(r"Override size: (\d+x\d+)", original_display)
    original_size = match.group(1) if match else None
    destination.mkdir(parents=True, exist_ok=True)

    try:
        for state, size, filename in FOLDABLE_CAPTURE_STATES:
            run_command(
                [
                    str(adb),
                    "-s",
                    serial,
                    "shell",
                    "cmd",
                    "device_state",
                    "state",
                    state,
                ]
            )
            run_command(
                [
                    str(adb),
                    "-s",
                    serial,
                    "shell",
                    "wm",
                    "size",
                    size,
                ]
            )
            run_command(
                [
                    str(adb),
                    "-s",
                    serial,
                    "shell",
                    "am",
                    "force-stop",
                    package_name,
                ]
            )
            launch_app(adb, serial, package_name, max(startup_wait, 12))
            output = destination / f"{filename}.png"
            capture_screen(adb, serial, output)
            print(f"Captured {output}")
    finally:
        restore_commands = [
            [
                str(adb),
                "-s",
                serial,
                "shell",
                "wm",
                "size",
                original_size or "reset",
            ],
            [
                str(adb),
                "-s",
                serial,
                "shell",
                "cmd",
                "device_state",
                "state",
                original_state,
            ],
        ]
        for command in restore_commands:
            try:
                run_command(command)
            except RuntimeError as restore_error:
                print(
                    f"Warning: could not restore foldable display state: {restore_error}",
                    file=sys.stderr,
                )


def capture_device(
    android: Path,
    sdk: Path,
    adb: Path,
    avd_id: str,
    form_factor: str,
    package_name: str,
    apk: Path,
    destination: Path,
    startup_wait: float,
) -> None:
    serial, started_here = start_avd(android, sdk, adb, avd_id)
    try:
        print(f"Installing app on {avd_id} ({serial})")
        for attempt in range(3):
            try:
                run_command([str(adb), "-s", serial, "install", "-r", str(apk)])
                break
            except RuntimeError as error:
                if attempt == 2:
                    raise
                print(f"Install failed, retrying: {error}", file=sys.stderr)
                wait_for_boot(adb, serial)
        destination.mkdir(parents=True, exist_ok=True)
        if form_factor == "foldable":
            capture_foldable_screens(
                adb,
                serial,
                destination,
                package_name,
                startup_wait,
            )
        else:
            launch_app(adb, serial, package_name, startup_wait)
            for filename, label in CAPTURE_LABELS:
                tap_text(adb, serial, label)
                output = destination / f"{filename}.png"
                capture_screen(adb, serial, output)
                print(f"Captured {output}")
    finally:
        if started_here:
            try:
                run_android(android, sdk, "emulator", "stop", avd_id)
            except Exception as stop_error:
                print(
                    f"Warning: could not stop emulator '{avd_id}': {stop_error}",
                    file=sys.stderr,
                )


def capture_and_generate(args: argparse.Namespace) -> list[Path]:
    sdk = find_sdk_root()
    android = find_android_cli(sdk)
    adb = sdk / "platform-tools/adb"
    profiles = supported_profiles(android, sdk)
    foldable_avd = args.foldable_avd
    if foldable_avd is None:
        foldable_avd = select_foldable_avd(avd_catalog(android, sdk), profiles)

    device_ids = {
        "phone": args.phone_avd,
        "tablet": args.tablet_avd,
        "foldable": foldable_avd,
    }
    for avd_id in device_ids.values():
        ensure_avd(android, sdk, avd_id, profiles)

    if args.apk is None:
        print("Building debug APK")
        run_command(["./gradlew", ":app:assembleDebug"])
        apk = DEBUG_APK
    else:
        apk = args.apk.expanduser().resolve()
    if not apk.is_file():
        raise FileNotFoundError(f"Debug APK not found: {apk}")

    with tempfile.TemporaryDirectory(prefix="play-store-capture-") as temporary:
        root = Path(temporary)
        screenshot_dirs: dict[str, Path] = {}
        for form_factor, avd_id in device_ids.items():
            raw_dir = root / form_factor
            capture_device(
                android,
                sdk,
                adb,
                avd_id,
                form_factor,
                args.package_name,
                apk,
                raw_dir,
                args.startup_wait,
            )
            screenshot_dirs[form_factor] = raw_dir
        return generate_assets(
            screenshot_dirs,
            args.output_dir,
            args.locale,
            args.app_name,
            args.tagline,
        )


def build_parser() -> argparse.ArgumentParser:
    parser = argparse.ArgumentParser(description=__doc__)
    commands = parser.add_subparsers(dest="command", required=True)

    generate = commands.add_parser(
        "generate",
        help="Create the icon, feature graphic, and processed screenshots.",
    )
    generate.add_argument("--phone-screenshots-dir", type=Path)
    generate.add_argument("--tablet-screenshots-dir", type=Path)
    generate.add_argument("--foldable-screenshots-dir", type=Path)
    generate.add_argument("--output-dir", type=Path, default=DEFAULT_OUTPUT)
    generate.add_argument("--locale", default=DEFAULT_LOCALE)
    generate.add_argument("--app-name", default="Worldwide Equipment Guide")
    generate.add_argument("--tagline", default="Explore equipment across land, air & sea")

    capture = commands.add_parser(
        "capture",
        help="Build and run the app on phone, tablet, and foldable emulators.",
    )
    capture.add_argument("--phone-avd", default="medium_phone")
    capture.add_argument("--tablet-avd", default="medium_tablet")
    capture.add_argument(
        "--foldable-avd",
        help="Override automatic selection of an installed foldable AVD or CLI profile.",
    )
    capture.add_argument("--apk", type=Path, help="Use an existing APK instead of building.")
    capture.add_argument("--package-name", default=PACKAGE_NAME)
    capture.add_argument("--startup-wait", type=float, default=8)
    capture.add_argument("--output-dir", type=Path, default=DEFAULT_OUTPUT)
    capture.add_argument("--locale", default=DEFAULT_LOCALE)
    capture.add_argument("--app-name", default="Worldwide Equipment Guide")
    capture.add_argument("--tagline", default="Explore equipment across land, air & sea")
    return parser


def main(argv: list[str] | None = None) -> int:
    args = build_parser().parse_args(argv)
    try:
        if args.command == "generate":
            screenshot_dirs = {
                form_factor: directory
                for form_factor, directory in {
                    "phone": args.phone_screenshots_dir,
                    "tablet": args.tablet_screenshots_dir,
                    "foldable": args.foldable_screenshots_dir,
                }.items()
                if directory is not None
            }
            generated = generate_assets(
                screenshot_dirs,
                args.output_dir,
                args.locale,
                args.app_name,
                args.tagline,
            )
        else:
            generated = capture_and_generate(args)
        print(f"Generated {len(generated)} images under {args.output_dir / args.locale}.")
        for path in generated:
            print(f"  {path}")
    except Exception as error:
        print(f"Error: {error}", file=sys.stderr)
        return 1
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
