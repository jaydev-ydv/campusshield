package edu.campusshield.util;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import edu.campusshield.exception.ApiException;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import javax.imageio.ImageIO;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;

class ImageSanitizerTest {

    private static final long FIVE_MB = 5L * 1024 * 1024;

    @Test
    void sanitisesJpegAndPngImages() throws Exception {
        byte[] jpeg = createImage("jpg");
        ImageSanitizer.SanitisedImage cleanJpeg = ImageSanitizer.sanitise(jpeg, FIVE_MB);
        assertThat(cleanJpeg.contentType()).isEqualTo("image/jpeg");
        assertThat(cleanJpeg.width()).isEqualTo(24);
        assertThat(cleanJpeg.height()).isEqualTo(18);
        assertThat(cleanJpeg.sha256()).hasSize(64);

        byte[] png = createImage("png");
        ImageSanitizer.SanitisedImage cleanPng = ImageSanitizer.sanitise(png, FIVE_MB);
        assertThat(cleanPng.contentType()).isEqualTo("image/png");
        assertThat(cleanPng.width()).isEqualTo(24);
        assertThat(cleanPng.height()).isEqualTo(18);
    }

    @Test
    void sanitisesWebpAndStripsExifAndXmpChunks() {
        byte[] webpWithMetadata = buildMinimalLosslessWebpWithExif();
        ImageSanitizer.SanitisedImage clean = ImageSanitizer.sanitise(webpWithMetadata, FIVE_MB);

        assertThat(clean.contentType()).isEqualTo("image/webp");
        assertThat(clean.width()).isEqualTo(16);
        assertThat(clean.height()).isEqualTo(12);
        String asAscii = new String(clean.data(), StandardCharsets.US_ASCII);
        assertThat(asAscii).doesNotContain("EXIF");
        assertThat(asAscii).doesNotContain("SecretGPS");
        assertThat(clean.data().length).isLessThan(webpWithMetadata.length);
    }

    @Test
    void rejectsUnsupportedMimeOrSvgContent() {
        byte[] svg = "<svg xmlns=\"http://www.w3.org/2000/svg\"><script>alert(1)</script></svg>"
                .getBytes(StandardCharsets.UTF_8);

        assertThatThrownBy(() -> ImageSanitizer.sanitise(svg, FIVE_MB))
                .isInstanceOf(ApiException.class)
                .satisfies(ex -> {
                    ApiException apiEx = (ApiException) ex;
                    assertThat(apiEx.getStatus()).isEqualTo(HttpStatus.BAD_REQUEST);
                    assertThat(apiEx.getCode()).isEqualTo("EVIDENCE_REJECTED");
                    assertThat(apiEx.getDetails()).containsEntry("reason", "unsupported_format");
                });
    }

    @Test
    void rejectsFilesLargerThanFiveMegabytes() {
        byte[] oversized = new byte[(int) FIVE_MB + 1];
        oversized[0] = (byte) 0xFF;
        oversized[1] = (byte) 0xD8;
        oversized[2] = (byte) 0xFF;

        assertThatThrownBy(() -> ImageSanitizer.sanitise(oversized, FIVE_MB))
                .isInstanceOf(ApiException.class)
                .satisfies(ex -> {
                    ApiException apiEx = (ApiException) ex;
                    assertThat(apiEx.getStatus()).isEqualTo(HttpStatus.BAD_REQUEST);
                    assertThat(apiEx.getCode()).isEqualTo("EVIDENCE_REJECTED");
                    assertThat(apiEx.getDetails()).containsEntry("reason", "too_large");
                });
    }

    private byte[] createImage(String format) throws Exception {
        BufferedImage img = new BufferedImage(24, 18, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = img.createGraphics();
        g.setColor(Color.GREEN);
        g.fillRect(0, 0, 24, 18);
        g.dispose();
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        ImageIO.write(img, format, out);
        return out.toByteArray();
    }

    private byte[] buildMinimalLosslessWebpWithExif() {
        // VP8L payload for 16x12: signature 0x2F + packed (width-1=15, height-1=11)
        int bits = 15 | (11 << 14);
        byte[] vp8l = new byte[] {
                0x2F,
                (byte) (bits & 0xFF),
                (byte) ((bits >> 8) & 0xFF),
                (byte) ((bits >> 16) & 0xFF),
                (byte) ((bits >> 24) & 0xFF),
                0x00, 0x00, 0x00
        };
        byte[] exifPayload = "SecretGPSData!!".getBytes(StandardCharsets.US_ASCII); // 15 bytes + 1 pad

        ByteArrayOutputStream out = new ByteArrayOutputStream();
        // RIFF header placeholder
        out.writeBytes(new byte[] {'R', 'I', 'F', 'F', 0, 0, 0, 0, 'W', 'E', 'B', 'P'});
        // VP8L chunk (8 bytes)
        out.writeBytes("VP8L".getBytes(StandardCharsets.US_ASCII));
        writeUInt32LE(out, vp8l.length);
        out.writeBytes(vp8l);
        // EXIF chunk (15 bytes + 1 pad)
        out.writeBytes("EXIF".getBytes(StandardCharsets.US_ASCII));
        writeUInt32LE(out, exifPayload.length);
        out.writeBytes(exifPayload);
        out.write(0);

        byte[] bytes = out.toByteArray();
        int riffSize = bytes.length - 8;
        bytes[4] = (byte) (riffSize & 0xFF);
        bytes[5] = (byte) ((riffSize >> 8) & 0xFF);
        bytes[6] = (byte) ((riffSize >> 16) & 0xFF);
        bytes[7] = (byte) ((riffSize >> 24) & 0xFF);
        return bytes;
    }

    private void writeUInt32LE(ByteArrayOutputStream out, int val) {
        out.write(val & 0xFF);
        out.write((val >> 8) & 0xFF);
        out.write((val >> 16) & 0xFF);
        out.write((val >> 24) & 0xFF);
    }
}
