from io import BytesIO

from PIL import Image, ImageOps, UnidentifiedImageError

MAX_UPLOAD_BYTES = 5 * 1024**2
MAX_IMAGE_PIXELS = 16_000_000
MAX_EDGE = 1280
MAX_JPEG_BYTES = 512 * 1024
FORMATS = ("JPEG", "PNG", "WEBP")


class InvalidRecipePhoto(ValueError):
    pass


def normalized_recipe_photo(data: bytes) -> bytes:
    try:
        with Image.open(BytesIO(data), formats=FORMATS) as image:
            if image.width * image.height > MAX_IMAGE_PIXELS or getattr(image, "is_animated", False):
                raise InvalidRecipePhoto()
            image.verify()
        with Image.open(BytesIO(data), formats=FORMATS) as image:
            sanitized = ImageOps.exif_transpose(image)
            sanitized.thumbnail((MAX_EDGE, MAX_EDGE))
            if "A" in sanitized.getbands() or "transparency" in sanitized.info:
                rgba = sanitized.convert("RGBA")
                rgb = Image.new("RGB", rgba.size, "white")
                rgb.paste(rgba, mask=rgba.getchannel("A"))
            else:
                rgb = sanitized.convert("RGB")
                rgb.info.clear()
            for edge in (MAX_EDGE, 1024, 800, 640, 480):
                rgb.thumbnail((edge, edge))
                for quality in (85, 72, 60):
                    output = BytesIO()
                    rgb.save(output, "JPEG", quality=quality)
                    if output.tell() <= MAX_JPEG_BYTES:
                        return output.getvalue()
            raise InvalidRecipePhoto()
    except (UnidentifiedImageError, OSError, SyntaxError, Image.DecompressionBombError, ValueError, OverflowError) as error:
        raise InvalidRecipePhoto() from error
