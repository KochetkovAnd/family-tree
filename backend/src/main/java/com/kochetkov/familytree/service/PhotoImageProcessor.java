package com.kochetkov.familytree.service;

import com.kochetkov.familytree.exception.ApiException;
import org.springframework.http.HttpStatus;
import org.springframework.web.multipart.MultipartFile;

import javax.imageio.ImageIO;
import javax.imageio.stream.MemoryCacheImageInputStream;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.Arrays;
import java.util.Locale;

final class PhotoImageProcessor {
    private static final int MAX_PIXELS = 20_000_000;
    private static final int THUMBNAIL_SIZE = 320;
    private static final byte[] PNG_SIGNATURE = {(byte) 0x89, 0x50, 0x4e, 0x47, 0x0d, 0x0a, 0x1a, 0x0a};

    private PhotoImageProcessor() {}

    static Upload prepare(MultipartFile upload, MultipartFile preview) {
        if (upload.isEmpty()) throw invalidPhoto();
        byte[] selectedThumbnail = preview == null ? null : readPreview(preview);

        try {
            byte[] original = upload.getBytes();
            try (var input = new MemoryCacheImageInputStream(new ByteArrayInputStream(original))) {
                var readers = ImageIO.getImageReaders(input);
                if (!readers.hasNext()) throw invalidPhoto();
                var reader = readers.next();
                try {
                    String type = switch (reader.getFormatName().toLowerCase(Locale.ROOT)) {
                        case "jpg", "jpeg" -> "image/jpeg";
                        case "png" -> "image/png";
                        default -> throw invalidPhoto();
                    };
                    reader.setInput(input, true, true);
                    int width = reader.getWidth(0);
                    int height = reader.getHeight(0);
                    if (width <= 0 || height <= 0 || (long) width * height > MAX_PIXELS) {
                        throw new ApiException(HttpStatus.BAD_REQUEST, "PHOTO_DIMENSIONS",
                                "Размер фото должен быть не больше 20 мегапикселей");
                    }
                    int stride = Math.max(1, Math.max(width, height) / THUMBNAIL_SIZE);
                    var options = reader.getDefaultReadParam();
                    options.setSourceSubsampling(stride, stride, 0, 0);
                    BufferedImage decoded = reader.read(0, options);
                    byte[] thumbnail = selectedThumbnail == null ? toThumbnail(decoded) : selectedThumbnail;
                    return new Upload(type, original, thumbnail);
                } finally {
                    reader.dispose();
                }
            }
        } catch (IOException | IllegalArgumentException error) {
            throw invalidPhoto();
        }
    }

    private static byte[] readPreview(MultipartFile preview) {
        try {
            byte[] bytes = preview.getBytes();
            if (bytes.length < PNG_SIGNATURE.length
                    || !Arrays.equals(bytes, 0, PNG_SIGNATURE.length, PNG_SIGNATURE, 0, PNG_SIGNATURE.length)) {
                throw invalidPreview();
            }

            try (var input = new MemoryCacheImageInputStream(new ByteArrayInputStream(bytes))) {
                var readers = ImageIO.getImageReadersByFormatName("png");
                if (!readers.hasNext()) throw invalidPreview();
                var reader = readers.next();
                try {
                    reader.setInput(input, true, true);
                    int width = reader.getWidth(0);
                    int height = reader.getHeight(0);
                    if (width < 1 || width > THUMBNAIL_SIZE || width != height) {
                        throw new ApiException(HttpStatus.BAD_REQUEST, "PHOTO_PREVIEW_DIMENSIONS",
                                "Миниатюра должна иметь равные стороны от 1 до 320 пикселей");
                    }
                    return toThumbnail(reader.read(0));
                } finally {
                    reader.dispose();
                }
            }
        } catch (IOException | IllegalArgumentException error) {
            throw invalidPreview();
        }
    }

    private static byte[] toThumbnail(BufferedImage source) throws IOException {
        double scale = Math.min(1.0, THUMBNAIL_SIZE / (double) Math.max(source.getWidth(), source.getHeight()));
        int width = Math.max(1, (int) Math.round(source.getWidth() * scale));
        int height = Math.max(1, (int) Math.round(source.getHeight() * scale));
        var image = new BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB);
        Graphics2D graphics = image.createGraphics();
        try {
            graphics.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
            graphics.drawImage(source, 0, 0, width, height, null);
        } finally {
            graphics.dispose();
        }
        var png = new ByteArrayOutputStream();
        if (!ImageIO.write(image, "png", png)) throw new IOException("PNG writer unavailable");
        return png.toByteArray();
    }

    private static ApiException invalidPhoto() {
        return new ApiException(HttpStatus.BAD_REQUEST, "INVALID_PHOTO", "Выберите корректное изображение JPEG или PNG");
    }

    private static ApiException invalidPreview() {
        return new ApiException(HttpStatus.BAD_REQUEST, "INVALID_PHOTO_PREVIEW", "Миниатюра должна быть корректным PNG");
    }

    record Upload(String contentType, byte[] original, byte[] thumbnail) {}
}
