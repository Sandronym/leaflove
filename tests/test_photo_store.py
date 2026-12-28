"""Tests for photo_store.py (compression and safe local storage)."""

from __future__ import annotations

import io
import tempfile
import unittest
from datetime import datetime, timezone
from pathlib import Path

from PIL import Image

from photo_store import (
    MAX_HEIGHT,
    MAX_OUTPUT_BYTES,
    MAX_WIDTH,
    PhotoProcessingError,
    compress_photo,
    resolve_photo_path,
    save_photo_file,
)


def make_image(
    width: int,
    height: int,
    *,
    mode: str = "RGB",
    fmt: str = "JPEG",
    color=(40, 140, 60),
) -> bytes:
    image = Image.new(mode, (width, height), color)
    buffer = io.BytesIO()
    image.save(buffer, format=fmt)
    return buffer.getvalue()


class CompressPhotoTests(unittest.TestCase):
    def test_large_portrait_is_resized_to_1024_height_jpeg(self) -> None:
        raw = make_image(2400, 3200, fmt="PNG")
        result = compress_photo(raw)

        self.assertLess(len(result), MAX_OUTPUT_BYTES)
        self.assertTrue(result.startswith(b"\xff\xd8"))
        with Image.open(io.BytesIO(result)) as image:
            self.assertEqual(image.format, "JPEG")
            self.assertLessEqual(image.height, MAX_HEIGHT)
            self.assertLessEqual(image.width, MAX_WIDTH)
            self.assertEqual(image.height, 1024)
            self.assertEqual(image.width, 768)

    def test_landscape_is_limited_to_1024_edge(self) -> None:
        raw = make_image(4000, 3000, fmt="PNG")
        with Image.open(io.BytesIO(compress_photo(raw))) as image:
            self.assertEqual((image.width, image.height), (1024, 768))

        wide = make_image(4000, 1000, fmt="PNG")
        with Image.open(io.BytesIO(compress_photo(wide))) as image:
            self.assertEqual(image.width, 1024)
            self.assertEqual(image.height, 256)
            self.assertLessEqual(image.height, MAX_HEIGHT)

    def test_transparent_png_is_flattened_and_small_image_kept(self) -> None:
        image = Image.new("RGBA", (300, 200), (255, 0, 0, 0))
        buffer = io.BytesIO()
        image.save(buffer, format="PNG")
        result = compress_photo(buffer.getvalue())
        with Image.open(io.BytesIO(result)) as image_out:
            self.assertEqual(image_out.mode, "RGB")
            self.assertEqual(image_out.size, (300, 200))
            self.assertEqual(image_out.getpixel((10, 10)), (255, 255, 255))

    def test_invalid_input_raises_processing_error(self) -> None:
        for bad in (b"", b"kein bild", b"\x00" * 100):
            with self.assertRaises(PhotoProcessingError):
                compress_photo(bad)


class PhotoStorageTests(unittest.TestCase):
    def setUp(self) -> None:
        self._tmp = tempfile.TemporaryDirectory()
        self.base = Path(self._tmp.name)

    def tearDown(self) -> None:
        self._tmp.cleanup()

    def test_save_photo_creates_nested_file_under_base(self) -> None:
        jpeg = compress_photo(make_image(100, 100))
        rel = save_photo_file(
            jpeg,
            chat_id=42,
            plant_id=7,
            base_dir=self.base,
            now=datetime(2026, 12, 27, 21, 30, tzinfo=timezone.utc),
        )
        self.assertTrue(rel.startswith("photos/42/7/20261227T213000_"))
        self.assertTrue(rel.endswith(".jpg"))
        path = self.base / rel
        self.assertTrue(path.is_file())
        self.assertEqual(path.read_bytes(), jpeg)
        self.assertEqual(resolve_photo_path(rel, base_dir=self.base), path.resolve())

    def test_save_photo_does_not_overwrite_previous(self) -> None:
        jpeg = compress_photo(make_image(100, 100))
        first = save_photo_file(jpeg, chat_id=1, plant_id=2, base_dir=self.base)
        second = save_photo_file(jpeg, chat_id=1, plant_id=2, base_dir=self.base)
        self.assertNotEqual(first, second)
        self.assertTrue((self.base / first).is_file())
        self.assertTrue((self.base / second).is_file())

    def test_resolve_photo_path_rejects_outside_or_missing(self) -> None:
        outside = self.base.parent / "outside.jpg"
        outside.write_bytes(b"x")
        self.assertIsNone(resolve_photo_path(str(outside), base_dir=self.base))
        self.assertIsNone(resolve_photo_path("../outside.jpg", base_dir=self.base))
        self.assertIsNone(resolve_photo_path("photos/fehlt.jpg", base_dir=self.base))
        self.assertIsNone(resolve_photo_path("", base_dir=self.base))


if __name__ == "__main__":
    unittest.main()
