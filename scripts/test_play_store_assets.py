import tempfile
import unittest
from pathlib import Path
from unittest.mock import patch

import play_store_assets as assets


class FoldableSelectionTests(unittest.TestCase):
    def test_selects_installed_foldable_without_creatable_profile(self):
        catalog = {
            "Pixel_8a": ("Offline", None),
            "Pixel_Fold": ("Offline", None),
        }
        self.assertEqual(assets.select_foldable_avd(catalog, set()), "Pixel_Fold")

    def test_prefers_running_foldable_over_offline_and_creatable(self):
        catalog = {
            "A_Fold": ("Offline", None),
            "Pixel_Fold": ("Running", "emulator-5554"),
        }
        self.assertEqual(
            assets.select_foldable_avd(catalog, {"foldable_1_1"}), "Pixel_Fold"
        )

    def test_matches_case_insensitively_and_selects_deterministically(self):
        catalog = {
            "Z_FOLD": ("Offline", None),
            "A_foldable": ("Offline", None),
        }
        self.assertEqual(assets.select_foldable_avd(catalog, set()), "A_foldable")

    def test_falls_back_to_creatable_profile(self):
        self.assertEqual(
            assets.select_foldable_avd({}, {"medium_phone", "foldable_4_3"}),
            "foldable_4_3",
        )

    def test_reports_missing_foldable(self):
        with self.assertRaisesRegex(RuntimeError, "No installed foldable"):
            assets.select_foldable_avd(
                {"Pixel_8a": ("Offline", None)}, {"medium_phone"}
            )

    def test_capture_preserves_explicit_override(self):
        args = assets.build_parser().parse_args(
            ["capture", "--foldable-avd", "Custom_Device"]
        )
        with (
            patch.object(assets, "find_sdk_root", return_value=assets.ROOT),
            patch.object(assets, "find_android_cli", return_value=assets.ROOT / "android"),
            patch.object(assets, "supported_profiles", return_value=set()),
            patch.object(assets, "select_foldable_avd") as select,
            patch.object(assets, "ensure_avd") as ensure,
            patch.object(assets, "run_command", side_effect=RuntimeError("stop")),
        ):
            with self.assertRaisesRegex(RuntimeError, "stop"):
                assets.capture_and_generate(args)
        select.assert_not_called()
        self.assertEqual(ensure.call_args_list[-1].args[2], "Custom_Device")


class FoldableScreenshotTests(unittest.TestCase):
    def test_orders_required_aspects_and_prefixes_output_names(self):
        Image, _, _, ImageOps = assets.require_pillow()
        with tempfile.TemporaryDirectory() as temporary:
            root = Path(temporary)
            dimensions = {
                "square.png": (1200, 1200),
                "outer.png": (1200, 1920),
                "unfolded.png": (1600, 1200),
            }
            sources = []
            for name, size in dimensions.items():
                source = root / name
                Image.new("RGB", size).save(source)
                sources.append(source)

            ordered = assets.order_foldable_screenshots(sources, Image, ImageOps)

        self.assertEqual(
            [name for _, name in ordered],
            ["f01.jpg", "f02.jpg", "f03.jpg"],
        )
        self.assertEqual(
            [source.name for source, _ in ordered],
            ["square.png", "unfolded.png", "outer.png"],
        )

    def test_rejects_missing_screenshot(self):
        Image, _, _, ImageOps = assets.require_pillow()
        with self.assertRaisesRegex(ValueError, "exactly 3"):
            assets.order_foldable_screenshots([], Image, ImageOps)

    def test_rejects_wrong_dimensions_and_aspect_ratio(self):
        Image, _, _, ImageOps = assets.require_pillow()
        with tempfile.TemporaryDirectory() as temporary:
            root = Path(temporary)
            invalid = []
            for name, size in (
                ("small.png", (800, 800)),
                ("wrong-ratio.png", (1200, 1600)),
                ("square.png", (1200, 1200)),
            ):
                source = root / name
                Image.new("RGB", size).save(source)
                invalid.append(source)

            with self.assertRaisesRegex(ValueError, "960-3840"):
                assets.order_foldable_screenshots(invalid, Image, ImageOps)

            Image.new("RGB", (1200, 1200)).save(invalid[0])
            with self.assertRaisesRegex(ValueError, "aspect ratio"):
                assets.order_foldable_screenshots(invalid, Image, ImageOps)


if __name__ == "__main__":
    unittest.main()
