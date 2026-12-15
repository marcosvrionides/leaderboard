package com.leaderboard.backend;

import org.springframework.http.HttpStatus;

import javax.imageio.IIOImage;
import javax.imageio.ImageIO;
import javax.imageio.ImageReader;
import javax.imageio.ImageWriteParam;
import javax.imageio.ImageWriter;
import javax.imageio.stream.ImageInputStream;
import javax.imageio.stream.ImageOutputStream;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.Iterator;

/**
 * Checks and normalises uploaded photos. The browser already shrinks photos
 * before uploading; this is the server's own guard. Every photo is decoded
 * and re-encoded as a JPEG, which drops hidden metadata such as GPS
 * location, and anything that isn't really a JPEG or PNG is rejected.
 */
public final class PhotoProcessor {

    /** Largest upload accepted, before processing. */
    public static final int MAX_UPLOAD_BYTES = 6 * 1024 * 1024;
    /** Longest side of a stored photo: plenty for phone screens, and small to store. */
    public static final int MAX_SIDE = 1280;
    static final float JPEG_QUALITY = 0.8f;
    /** Refuse images that would need huge amounts of memory to decode. */
    private static final long MAX_PIXELS = 50_000_000L;

    private PhotoProcessor() {
    }

    public record Processed(byte[] jpeg, int width, int height) {
    }

    /** Reads at most MAX_UPLOAD_BYTES, so an oversized upload can't fill memory. */
    public static byte[] readLimited(InputStream in) throws IOException {
        byte[] bytes = in.readNBytes(MAX_UPLOAD_BYTES + 1);
        if (bytes.length > MAX_UPLOAD_BYTES) {
            throw new ApiException(HttpStatus.PAYLOAD_TOO_LARGE, "Photos must be under 6 MB.");
        }
        return bytes;
    }

    public static Processed process(byte[] input) {
        if (!isJpeg(input) && !isPng(input)) {
            throw new ApiException(HttpStatus.UNSUPPORTED_MEDIA_TYPE, "Only JPEG and PNG photos can be uploaded.");
        }
        BufferedImage source = decode(input);
        int w = source.getWidth();
        int h = source.getHeight();
        double scale = Math.min(1.0, (double) MAX_SIDE / Math.max(w, h));
        int width = Math.max(1, (int) Math.round(w * scale));
        int height = Math.max(1, (int) Math.round(h * scale));

        // Draw onto a plain RGB canvas: resizes, flattens transparency onto
        // white, and leaves every bit of the original metadata behind.
        BufferedImage out = new BufferedImage(width, height, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = out.createGraphics();
        try {
            g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
            g.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
            g.setColor(Color.WHITE);
            g.fillRect(0, 0, width, height);
            g.drawImage(source, 0, 0, width, height, null);
        } finally {
            g.dispose();
        }
        return new Processed(encodeJpeg(out), width, height);
    }

    /** Longest side of a board logo. */
    public static final int LOGO_SIDE = 256;

    /**
     * Logos keep their transparency, so they're stored as PNG (at most
     * 256px), re-encoded like photos so no hidden metadata survives.
     */
    public static Processed processLogo(byte[] input) {
        if (!isJpeg(input) && !isPng(input)) {
            throw new ApiException(HttpStatus.UNSUPPORTED_MEDIA_TYPE, "Logos must be a JPEG or PNG image.");
        }
        BufferedImage source = decode(input);
        double scale = Math.min(1.0, (double) LOGO_SIDE / Math.max(source.getWidth(), source.getHeight()));
        int width = Math.max(1, (int) Math.round(source.getWidth() * scale));
        int height = Math.max(1, (int) Math.round(source.getHeight() * scale));
        BufferedImage out = new BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = out.createGraphics();
        try {
            g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
            g.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
            g.drawImage(source, 0, 0, width, height, null);
        } finally {
            g.dispose();
        }
        try (ByteArrayOutputStream bytes = new ByteArrayOutputStream()) {
            ImageIO.write(out, "png", bytes);
            return new Processed(bytes.toByteArray(), width, height);
        } catch (IOException e) {
            throw new ApiException(HttpStatus.INTERNAL_SERVER_ERROR, "Couldn't save that logo.");
        }
    }

    static boolean isJpeg(byte[] b) {
        return b.length > 3 && (b[0] & 0xFF) == 0xFF && (b[1] & 0xFF) == 0xD8 && (b[2] & 0xFF) == 0xFF;
    }

    static boolean isPng(byte[] b) {
        return b.length > 8 && (b[0] & 0xFF) == 0x89 && b[1] == 'P' && b[2] == 'N' && b[3] == 'G';
    }

    private static BufferedImage decode(byte[] input) {
        try (ImageInputStream stream = ImageIO.createImageInputStream(new ByteArrayInputStream(input))) {
            Iterator<ImageReader> readers = ImageIO.getImageReaders(stream);
            if (!readers.hasNext()) {
                throw unreadable();
            }
            ImageReader reader = readers.next();
            try {
                reader.setInput(stream, true, true);
                // Check the size from the header before decoding any pixels.
                long pixels = (long) reader.getWidth(0) * reader.getHeight(0);
                if (pixels > MAX_PIXELS) {
                    throw new ApiException(HttpStatus.BAD_REQUEST, "That photo is too large. Try a smaller one.");
                }
                BufferedImage image = reader.read(0);
                if (image == null) {
                    throw unreadable();
                }
                return image;
            } finally {
                reader.dispose();
            }
        } catch (IOException | RuntimeException e) {
            if (e instanceof ApiException api) {
                throw api;
            }
            throw unreadable();
        }
    }

    private static ApiException unreadable() {
        return new ApiException(HttpStatus.BAD_REQUEST, "Couldn't read that photo. Try a JPEG or PNG.");
    }

    private static byte[] encodeJpeg(BufferedImage image) {
        ImageWriter writer = ImageIO.getImageWritersByFormatName("jpeg").next();
        try (ByteArrayOutputStream bytes = new ByteArrayOutputStream();
             ImageOutputStream out = ImageIO.createImageOutputStream(bytes)) {
            writer.setOutput(out);
            ImageWriteParam param = writer.getDefaultWriteParam();
            param.setCompressionMode(ImageWriteParam.MODE_EXPLICIT);
            param.setCompressionQuality(JPEG_QUALITY);
            writer.write(null, new IIOImage(image, null, null), param);
            out.flush();
            return bytes.toByteArray();
        } catch (IOException e) {
            throw new ApiException(HttpStatus.INTERNAL_SERVER_ERROR, "Couldn't save that photo.");
        } finally {
            writer.dispose();
        }
    }
}
