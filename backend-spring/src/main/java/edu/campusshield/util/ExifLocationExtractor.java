package edu.campusshield.util;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;

/**
 * Pure-JDK EXIF GPS and DateTimeOriginal reader for JPEG APP1 segments.
 * Runs BEFORE image bytes are re-encoded and stripped of all metadata.
 */
public final class ExifLocationExtractor {

    private static final DateTimeFormatter EXIF_DATE = DateTimeFormatter.ofPattern("yyyy:MM:dd HH:mm:ss");

    private ExifLocationExtractor() {}

    public record PhotoLocation(double latitude, double longitude, OffsetDateTime capturedAt) {}

    public static PhotoLocation extract(byte[] data) {
        if (data == null || data.length < 16) {
            return null;
        }
        try {
            if ((data[0] & 0xFF) != 0xFF || (data[1] & 0xFF) != 0xD8) {
                return null;
            }
            int pos = 2;
            while (pos + 4 <= data.length) {
                if ((data[pos] & 0xFF) != 0xFF) {
                    return null;
                }
                int marker = data[pos + 1] & 0xFF;
                if (marker == 0xDA || marker == 0xD9) {
                    break;
                }
                if (marker == 0x01 || (marker >= 0xD0 && marker <= 0xD7)) {
                    pos += 2;
                    continue;
                }
                int segLen = ((data[pos + 2] & 0xFF) << 8) | (data[pos + 3] & 0xFF);
                if (segLen < 2 || pos + 2 + segLen > data.length) {
                    return null;
                }
                if (marker == 0xE1 && segLen >= 8
                        && data[pos + 4] == 'E' && data[pos + 5] == 'x'
                        && data[pos + 6] == 'i' && data[pos + 7] == 'f'
                        && data[pos + 8] == 0 && data[pos + 9] == 0) {
                    return parseTiff(data, pos + 10, pos + 2 + segLen);
                }
                pos += 2 + segLen;
            }
        } catch (Exception ignored) {
            return null;
        }
        return null;
    }

    private static PhotoLocation parseTiff(byte[] data, int tiffStart, int tiffEnd) {
        if (tiffStart + 8 > tiffEnd) {
            return null;
        }
        ByteOrder order;
        if (data[tiffStart] == 'I' && data[tiffStart + 1] == 'I') {
            order = ByteOrder.LITTLE_ENDIAN;
        } else if (data[tiffStart] == 'M' && data[tiffStart + 1] == 'M') {
            order = ByteOrder.BIG_ENDIAN;
        } else {
            return null;
        }

        ByteBuffer buf = ByteBuffer.wrap(data, tiffStart, tiffEnd - tiffStart).order(order);
        if (buf.getShort(2) != 42) {
            return null;
        }
        int ifd0Offset = buf.getInt(4);
        if (ifd0Offset < 8 || ifd0Offset + 2 > buf.limit()) {
            return null;
        }

        Integer gpsIfdOffset = null;
        Integer exifIfdOffset = null;
        int entryCount = buf.getShort(ifd0Offset) & 0xFFFF;
        for (int i = 0; i < entryCount; i++) {
            int entry = ifd0Offset + 2 + i * 12;
            if (entry + 12 > buf.limit()) {
                break;
            }
            int tag = buf.getShort(entry) & 0xFFFF;
            if (tag == 0x8825) {
                gpsIfdOffset = buf.getInt(entry + 8);
            } else if (tag == 0x8769) {
                exifIfdOffset = buf.getInt(entry + 8);
            }
        }

        if (gpsIfdOffset == null || gpsIfdOffset < 8 || gpsIfdOffset + 2 > buf.limit()) {
            return null;
        }

        String latRef = null;
        String lonRef = null;
        Double lat = null;
        Double lon = null;

        int gpsCount = buf.getShort(gpsIfdOffset) & 0xFFFF;
        for (int i = 0; i < gpsCount; i++) {
            int entry = gpsIfdOffset + 2 + i * 12;
            if (entry + 12 > buf.limit()) {
                break;
            }
            int tag = buf.getShort(entry) & 0xFFFF;
            int type = buf.getShort(entry + 2) & 0xFFFF;
            int count = buf.getInt(entry + 4);
            if (tag == 1 && type == 2) {
                latRef = readAsciiInlineOrOffset(buf, entry, count);
            } else if (tag == 3 && type == 2) {
                lonRef = readAsciiInlineOrOffset(buf, entry, count);
            } else if (tag == 2 && type == 5 && count == 3) {
                lat = readDms(buf, buf.getInt(entry + 8));
            } else if (tag == 4 && type == 5 && count == 3) {
                lon = readDms(buf, buf.getInt(entry + 8));
            }
        }

        if (lat == null || lon == null || (!"N".equals(latRef) && !"S".equals(latRef))
                || (!"E".equals(lonRef) && !"W".equals(lonRef))) {
            return null;
        }
        if ("S".equals(latRef)) lat = -lat;
        if ("W".equals(lonRef)) lon = -lon;
        if (lat < -90 || lat > 90 || lon < -180 || lon > 180 || (lat == 0.0 && lon == 0.0)) {
            return null;
        }

        OffsetDateTime capturedAt = readDateTimeOriginal(buf, exifIfdOffset);
        return new PhotoLocation(lat, lon, capturedAt);
    }

    private static String readAsciiInlineOrOffset(ByteBuffer buf, int entry, int count) {
        if (count <= 0) return null;
        byte[] out = new byte[count];
        if (count <= 4) {
            for (int i = 0; i < count; i++) out[i] = buf.get(entry + 8 + i);
        } else {
            int offset = buf.getInt(entry + 8);
            if (offset < 0 || offset + count > buf.limit()) return null;
            for (int i = 0; i < count; i++) out[i] = buf.get(offset + i);
        }
        return new String(out, StandardCharsets.US_ASCII).replace("\0", "").trim();
    }

    private static Double readDms(ByteBuffer buf, int offset) {
        if (offset < 0 || offset + 24 > buf.limit()) return null;
        double[] parts = new double[3];
        for (int i = 0; i < 3; i++) {
            long num = buf.getInt(offset + i * 8) & 0xFFFFFFFFL;
            long den = buf.getInt(offset + i * 8 + 4) & 0xFFFFFFFFL;
            if (den == 0) return null;
            parts[i] = (double) num / (double) den;
        }
        if (parts[0] < 0 || parts[1] < 0 || parts[1] >= 60 || parts[2] < 0 || parts[2] >= 60) {
            return null;
        }
        return parts[0] + parts[1] / 60.0 + parts[2] / 3600.0;
    }

    private static OffsetDateTime readDateTimeOriginal(ByteBuffer buf, Integer exifIfdOffset) {
        if (exifIfdOffset == null || exifIfdOffset < 8 || exifIfdOffset + 2 > buf.limit()) {
            return null;
        }
        int count = buf.getShort(exifIfdOffset) & 0xFFFF;
        for (int i = 0; i < count; i++) {
            int entry = exifIfdOffset + 2 + i * 12;
            if (entry + 12 > buf.limit()) break;
            int tag = buf.getShort(entry) & 0xFFFF;
            int type = buf.getShort(entry + 2) & 0xFFFF;
            int len = buf.getInt(entry + 4);
            if (tag == 0x9003 && type == 2) {
                String raw = readAsciiInlineOrOffset(buf, entry, len);
                if (raw != null) {
                    try {
                        return LocalDateTime.parse(raw, EXIF_DATE).atOffset(ZoneOffset.UTC);
                    } catch (DateTimeParseException ignored) {
                        return null;
                    }
                }
            }
        }
        return null;
    }
}
