"""Local photo storage and JPEG compression for PlantBuddy."""

from __future__ import annotations

import io
import uuid
from datetime import datetime, timezone
from pathlib import Path

from PIL import Image, ImageOps, UnidentifiedImageError

MAX_EDGE = 1024
MAX_HEIGHT = MAX_EDGE
MAX_WIDTH = MAX_EDGE
MAX_INPUT_BYTES = 20 * 1024 * 1024
MAX_OUTPUT_BYTES = 10 * 1024 * 1024
JPEG_QUALITIES = (85, 80, 70, 60, 50)


class PhotoProcessingError(ValueError):
    """The uploaded image could not be turned into a valid JPEG."""


def _flatten_to_rgb(image: Image.Image) -> Image.Image:
    if image.mode in ("RGBA", "LA") or (
        image.mode == "P" and "transparency" in image.info
    ):
        rgba = image.convert("RGBA")
        background = Image.new("RGB", rgba.size, (255, 255, 255))
        background.paste(rgba, mask=rgba.getchannel("A"))
        return background
    if image.mode != "RGB":
        return image.convert("RGB")
    return image


def compress_photo(data: bytes) -> bytes:
    """Resize to at most 1024x1024 and return an optimized JPEG below 10 MB."""
    if not isinstance(data, (bytes, bytearray)) or not data:
        raise PhotoProcessingError("Die Bilddatei ist leer.")
    if len(data) > MAX_INPUT_BYTES:
        raise PhotoProcessingError("Das Foto ist zu groß (maximal 20 MB).")

    try:
        with Image.open(io.BytesIO(bytes(data))) as opened:
            image = ImageOps.exif_transpose(opened)
            image = _flatten_to_rgb(image)
            image.thumbnail(
                (MAX_WIDTH, MAX_HEIGHT), Image.Resampling.LANCZOS
            )
            for quality in JPEG_QUALITIES:
                buffer = io.BytesIO()
                image.save(
                    buffer,
                    format="JPEG",
                    quality=quality,
                    optimize=True,
                    progressive=True,
                )
                result = buffer.getvalue()
                if len(result) < MAX_OUTPUT_BYTES:
                    return result
            # Practically unreachable at 1024x1024, but keep the guarantee.
            while len(result) >= MAX_OUTPUT_BYTES and min(image.size) > 320:
                image.thumbnail(
                    (image.width * 3 // 4, image.height * 3 // 4),
                    Image.Resampling.LANCZOS,
                )
                buffer = io.BytesIO()
                image.save(
                    buffer,
                    format="JPEG",
                    quality=50,
                    optimize=True,
                    progressive=True,
                )
                result = buffer.getvalue()
                if len(result) < MAX_OUTPUT_BYTES:
                    return result
    except PhotoProcessingError:
        raise
    except (UnidentifiedImageError, OSError, ValueError) as exc:
        raise PhotoProcessingError(
            "Das Foto konnte nicht verarbeitet werden. Bitte schick ein "
            "gültiges Bild (JPG/PNG) erneut."
        ) from exc

    if len(result) >= MAX_OUTPUT_BYTES:
        raise PhotoProcessingError(
            "Das Foto konnte nicht unter 10 MB komprimiert werden."
        )
    return result


def save_photo_file(
    jpeg_bytes: bytes,
    *,
    chat_id: int,
    plant_id: int,
    base_dir: str | Path,
    now: datetime | None = None,
) -> str:
    """Write a JPEG under ``photos/<chat_id>/<plant_id>/`` and return its relative path."""
    base = Path(base_dir).resolve()
    moment = now or datetime.now(timezone.utc)
    if moment.tzinfo is None:
        moment = moment.replace(tzinfo=timezone.utc)
    stamp = moment.astimezone(timezone.utc).strftime("%Y%m%dT%H%M%S")
    filename = f"{stamp}_{uuid.uuid4().hex[:8]}.jpg"
    target_dir = base / "photos" / str(int(chat_id)) / str(int(plant_id))
    target_dir.mkdir(parents=True, exist_ok=True)
    target = target_dir / filename
    target.write_bytes(jpeg_bytes)
    return target.relative_to(base).as_posix()


def resolve_photo_path(
    relative_path: str, *, base_dir: str | Path
) -> Path | None:
    """Resolve a stored photo path safely under ``base_dir``."""
    if not isinstance(relative_path, str) or not relative_path.strip():
        return None
    base = Path(base_dir).resolve()
    try:
        path = Path(relative_path)
        if not path.is_absolute():
            path = base / path
        path = path.resolve()
        if not path.is_relative_to(base) or not path.is_file():
            return None
        return path
    except OSError:
        return None
