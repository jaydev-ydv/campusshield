package edu.campusshield.util;

import edu.campusshield.exception.ApiExceptions;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.Set;
import javax.imageio.ImageIO;

/**
 * Validates magic bytes (JPEG, PNG, WebP), checks dimensions/pixels against
 * decompression bombs, and strips EXIF, GPS, XMP, ICC profiles, and thumbnails.
 */
public final class ImageSanitizer {

    private static final long DEFAULT_MAX_PIXELS = 50_000_000L;
    private static final int DEFAULT_MAX_DIMENSION = 12_000;
    private static final Set<String> WEBP_PIXEL_CHUNKS = Set.of("VP8X", "VP8 ", "VP8L", "ALPH", "ANIM", "ANMF");

    private ImageSanitizer() {}

    public record SanitisedImage(
            byte[] data,
            String contentType,
            int width,
            int height,
            String sha256,
            String originalSha256) {}

    public static SanitisedImage sanitise(byte[] rawBytes, long maxBytes) {
        if (rawBytes == null || rawBytes.length == 0) {
            throw ApiExceptions.evidenceRejected("The file is empty.", "empty");
        }
        if (rawBytes.length > maxBytes) {
            long mb = Math.max(1L, maxBytes / (1024L * 1024L));
            throw ApiExceptions.evidenceRejected(
                    "The image is larger than the " + mb + " MB limit.", "too_large");
        }

        String contentType = sniffContentType(rawBytes);
        if (contentType == null) {
            throw ApiExceptions.evidenceRejected(
                    "That file is not a JPEG, PNG or WebP image.", "unsupported_format");
        }

        if ("image/webp".equals(contentType)) {
            return sanitiseWebp(rawBytes);
        }

        BufferedImage source;
        try {
            source = ImageIO.read(new ByteArrayInputStream(rawBytes));
        } catch (IOException ex) {
            throw ApiExceptions.evidenceRejected(
                    "That image could not be read. It may be corrupt.", "corrupt");
        }
        if (source == null) {
            throw ApiExceptions.evidenceRejected(
                    "That image could not be read. It may be corrupt.", "corrupt");
        }

        int width = source.getWidth();
        int height = source.getHeight();
        validateDimensions(width, height);

        int targetType = "image/jpeg".equals(contentType)
                ? BufferedImage.TYPE_INT_RGB
                : BufferedImage.TYPE_INT_ARGB;
        BufferedImage stripped = new BufferedImage(width, height, targetType);
        Graphics2D g = stripped.createGraphics();
        try {
            g.drawImage(source, 0, 0, null);
        } finally {
            g.dispose();
        }

        ByteArrayOutputStream out = new ByteArrayOutputStream();
        String format = "image/jpeg".equals(contentType) ? "jpg" : "png";
        try {
            if (!ImageIO.write(stripped, format, out)) {
                throw ApiExceptions.evidenceRejected(
                        "That image could not be processed.", "sanitisation_failed");
            }
        } catch (IOException ex) {
            throw ApiExceptions.evidenceRejected(
                    "That image could not be processed.", "sanitisation_failed");
        }

        byte[] cleanBytes = out.toByteArray();
        return new SanitisedImage(
                cleanBytes,
                contentType,
                width,
                height,
                CryptoAndTimeUtils.sha256Hex(cleanBytes),
                CryptoAndTimeUtils.sha256Hex(rawBytes));
    }

    private static SanitisedImage sanitiseWebp(byte[] rawBytes) {
        if (rawBytes.length < 20) {
            throw ApiExceptions.evidenceRejected(
                    "That image could not be read. It may be corrupt.", "corrupt");
        }
        long declaredRiffSize = readUInt32LE(rawBytes, 4);
        if (declaredRiffSize < 12 || declaredRiffSize + 8 > rawBytes.length) {
            throw ApiExceptions.evidenceRejected(
                    "That image could not be read. It may be corrupt.", "corrupt");
        }
        int endLimit = (int) (declaredRiffSize + 8);
        int pos = 12;
        int width = -1;
        int height = -1;
        boolean hasImageStream = false;

        ByteArrayOutputStream out = new ByteArrayOutputStream();
        out.writeBytes(new byte[] {'R', 'I', 'F', 'F', 0, 0, 0, 0, 'W', 'E', 'B', 'P'});

        while (pos + 8 <= endLimit) {
            String fourCc = new String(rawBytes, pos, 4, StandardCharsets.US_ASCII);
            long chunkSizeLong = readUInt32LE(rawBytes, pos + 4);
            if (chunkSizeLong > Integer.MAX_VALUE || pos + 8 + chunkSizeLong > endLimit) {
                throw ApiExceptions.evidenceRejected(
                        "That image could not be read. It may be corrupt.", "corrupt");
            }
            int chunkSize = (int) chunkSizeLong;
            int payloadStart = pos + 8;

            if ("VP8X".equals(fourCc) && chunkSize >= 10) {
                width = (readUInt24LE(rawBytes, payloadStart + 4) + 1);
                height = (readUInt24LE(rawBytes, payloadStart + 7) + 1);
            } else if ("VP8 ".equals(fourCc) && chunkSize >= 10) {
                hasImageStream = true;
                if ((rawBytes[payloadStart + 3] & 0xFF) == 0x9D
                        && (rawBytes[payloadStart + 4] & 0xFF) == 0x01
                        && (rawBytes[payloadStart + 5] & 0xFF) == 0x2A) {
                    if (width < 0) {
                        width = readUInt16LE(rawBytes, payloadStart + 6) & 0x3FFF;
                        height = readUInt16LE(rawBytes, payloadStart + 8) & 0x3FFF;
                    }
                }
            } else if ("VP8L".equals(fourCc) && chunkSize >= 5 && (rawBytes[payloadStart] & 0xFF) == 0x2F) {
                hasImageStream = true;
                if (width < 0) {
                    long bits = readUInt32LE(rawBytes, payloadStart + 1);
                    width = (int) (bits & 0x3FFF) + 1;
                    height = (int) ((bits >> 14) & 0x3FFF) + 1;
                }
            } else if ("ANMF".equals(fourCc)) {
                hasImageStream = true;
            }

            if (WEBP_PIXEL_CHUNKS.contains(fourCc)) {
                out.write(rawBytes, pos, 8);
                if ("VP8X".equals(fourCc) && chunkSize >= 1) {
                    // Clear ICCP (0x20), EXIF (0x08), and XMP (0x04) metadata flags
                    out.write(rawBytes[payloadStart] & ~0x2C);
                    out.write(rawBytes, payloadStart + 1, chunkSize - 1);
                } else {
                    out.write(rawBytes, payloadStart, chunkSize);
                }
                if ((chunkSize & 1) == 1) {
                    out.write(0);
                }
            }

            pos = payloadStart + chunkSize + (chunkSize & 1);
        }

        if (!hasImageStream || width <= 0 || height <= 0) {
            throw ApiExceptions.evidenceRejected(
                    "That image could not be read. It may be corrupt.", "corrupt");
        }
        validateDimensions(width, height);

        byte[] cleanBytes = out.toByteArray();
        int riffSize = cleanBytes.length - 8;
        cleanBytes[4] = (byte) (riffSize & 0xFF);
        cleanBytes[5] = (byte) ((riffSize >> 8) & 0xFF);
        cleanBytes[6] = (byte) ((riffSize >> 16) & 0xFF);
        cleanBytes[7] = (byte) ((riffSize >> 24) & 0xFF);

        return new SanitisedImage(
                cleanBytes,
                "image/webp",
                width,
                height,
                CryptoAndTimeUtils.sha256Hex(cleanBytes),
                CryptoAndTimeUtils.sha256Hex(rawBytes));
    }

    private static void validateDimensions(int width, int height) {
        if (width <= 0 || height <= 0 || width > DEFAULT_MAX_DIMENSION || height > DEFAULT_MAX_DIMENSION) {
            throw ApiExceptions.evidenceRejected(
                    "The image is larger than " + DEFAULT_MAX_DIMENSION + "px on a side.",
                    "dimensions");
        }
        if ((long) width * height > DEFAULT_MAX_PIXELS) {
            throw ApiExceptions.evidenceRejected(
                    "The image has too many pixels to process safely.", "dimensions");
        }
    }

    private static long readUInt32LE(byte[] data, int offset) {
        return (data[offset] & 0xFFL)
                | ((data[offset + 1] & 0xFFL) << 8)
                | ((data[offset + 2] & 0xFFL) << 16)
                | ((data[offset + 3] & 0xFFL) << 24);
    }

    private static int readUInt24LE(byte[] data, int offset) {
        return (data[offset] & 0xFF)
                | ((data[offset + 1] & 0xFF) << 8)
                | ((data[offset + 2] & 0xFF) << 16);
    }

    private static int readUInt16LE(byte[] data, int offset) {
        return (data[offset] & 0xFF) | ((data[offset + 1] & 0xFF) << 8);
    }

    private static String sniffContentType(byte[] data) {
        if (data.length >= 3
                && (data[0] & 0xFF) == 0xFF
                && (data[1] & 0xFF) == 0xD8
                && (data[2] & 0xFF) == 0xFF) {
            return "image/jpeg";
        }
        if (data.length >= 8
                && (data[0] & 0xFF) == 0x89
                && data[1] == 'P'
                && data[2] == 'N'
                && data[3] == 'G'
                && (data[4] & 0xFF) == 0x0D
                && (data[5] & 0xFF) == 0x0A
                && (data[6] & 0xFF) == 0x1A
                && (data[7] & 0xFF) == 0x0A) {
            return "image/png";
        }
        if (data.length >= 12
                && data[0] == 'R' && data[1] == 'I' && data[2] == 'F' && data[3] == 'F'
                && data[8] == 'W' && data[9] == 'E' && data[10] == 'B' && data[11] == 'P') {
            return "image/webp";
        }
        return null;
    }
}
