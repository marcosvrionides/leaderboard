package com.leaderboard.backend;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;

import static org.junit.jupiter.api.Assertions.*;

class PhotoProcessorTests {

    private static byte[] fixture(String name) throws IOException {
        try (InputStream in = PhotoProcessorTests.class.getResourceAsStream("/photos/" + name)) {
            return in.readAllBytes();
        }
    }

    private static byte[] png(BufferedImage image) throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        ImageIO.write(image, "png", out);
        return out.toByteArray();
    }

    private static boolean contains(byte[] haystack, String needle) {
        return new String(haystack, StandardCharsets.ISO_8859_1).contains(needle);
    }

    @Test
    void phoneMetadataLikeGpsIsStripped() throws IOException {
        byte[] original = fixture("with-gps.jpg");
        assertTrue(contains(original, "Exif") && contains(original, "PhoneModel X"), "fixture has EXIF");

        PhotoProcessor.Processed out = PhotoProcessor.process(original);

        assertFalse(contains(out.jpeg(), "Exif"), "no EXIF block");
        assertFalse(contains(out.jpeg(), "PhoneModel X"), "no camera details");
        assertEquals(640, out.width());
        assertEquals(480, out.height());
        BufferedImage decoded = ImageIO.read(new ByteArrayInputStream(out.jpeg()));
        assertEquals(640, decoded.getWidth());
    }

    @Test
    void bigPhotosAreShrunkKeepingTheirShape() throws IOException {
        PhotoProcessor.Processed out = PhotoProcessor.process(png(new BufferedImage(3000, 2000, BufferedImage.TYPE_INT_RGB)));
        assertEquals(1280, out.width());
        assertEquals(853, out.height());
        assertTrue(PhotoProcessor.isJpeg(out.jpeg()), "always stored as JPEG");
    }

    @Test
    void transparentPngsBecomeJpegs() throws IOException {
        BufferedImage transparent = new BufferedImage(200, 100, BufferedImage.TYPE_INT_ARGB);
        PhotoProcessor.Processed out = PhotoProcessor.process(png(transparent));
        assertTrue(PhotoProcessor.isJpeg(out.jpeg()));
        BufferedImage decoded = ImageIO.read(new ByteArrayInputStream(out.jpeg()));
        assertEquals(0xFFFFFF, decoded.getRGB(10, 10) & 0xFFFFFF, "transparency flattened onto white");
    }

    @Test
    void nonImagesAreRejected() {
        ApiException ex = assertThrows(ApiException.class,
                () -> PhotoProcessor.process("<html>not a photo</html>".getBytes(StandardCharsets.UTF_8)));
        assertEquals(HttpStatus.UNSUPPORTED_MEDIA_TYPE, ex.getStatus());
    }

    @Test
    void corruptImagesAreRejected() {
        byte[] fake = new byte[200];
        fake[0] = (byte) 0xFF;
        fake[1] = (byte) 0xD8;
        fake[2] = (byte) 0xFF;
        ApiException ex = assertThrows(ApiException.class, () -> PhotoProcessor.process(fake));
        assertEquals(HttpStatus.BAD_REQUEST, ex.getStatus());
    }

    @Test
    void hugeImagesAreRefusedBeforeDecoding() throws IOException {
        // Tiny file, but 81 million pixels once decoded.
        byte[] bomb = png(new BufferedImage(9000, 9000, BufferedImage.TYPE_BYTE_BINARY));
        assertTrue(bomb.length < 1_000_000);
        ApiException ex = assertThrows(ApiException.class, () -> PhotoProcessor.process(bomb));
        assertTrue(ex.getMessage().contains("too large"), ex.getMessage());
    }

    @Test
    void uploadsOverTheLimitAreRefused() {
        byte[] big = new byte[PhotoProcessor.MAX_UPLOAD_BYTES + 10];
        ApiException ex = assertThrows(ApiException.class,
                () -> PhotoProcessor.readLimited(new ByteArrayInputStream(big)));
        assertEquals(HttpStatus.PAYLOAD_TOO_LARGE, ex.getStatus());
    }

    @Test
    void logosKeepTransparencyAndAreSmall() throws IOException {
        BufferedImage logo = new BufferedImage(1000, 500, BufferedImage.TYPE_INT_ARGB);
        logo.setRGB(10, 10, 0xFFFF0000);
        PhotoProcessor.Processed out = PhotoProcessor.processLogo(png(logo));
        assertTrue(PhotoProcessor.isPng(out.jpeg()), "stored as PNG");
        assertEquals(256, out.width());
        assertEquals(128, out.height());
        BufferedImage decoded = ImageIO.read(new ByteArrayInputStream(out.jpeg()));
        assertEquals(0, (decoded.getRGB(200, 100) >>> 24), "transparent areas stay transparent");
    }
}
