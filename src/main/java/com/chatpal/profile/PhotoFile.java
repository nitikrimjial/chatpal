package com.chatpal.profile;

import com.chatpal.common.ApiException;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.Iterator;
import javax.imageio.IIOImage;
import javax.imageio.ImageIO;
import javax.imageio.ImageReader;
import javax.imageio.ImageWriteParam;
import javax.imageio.ImageWriter;
import javax.imageio.stream.ImageInputStream;
import javax.imageio.stream.ImageOutputStream;
import javax.imageio.stream.MemoryCacheImageInputStream;
import javax.imageio.stream.MemoryCacheImageOutputStream;

/**
 * Turns an uploaded picture into the small square ChatPal keeps. Drawing it again leaves out everything else in the
 * file, such as where it was taken.
 */
final class PhotoFile {

    private static final int MAX_UPLOAD = 200 * 1024;
    /** Checked before decoding, because a tiny file can hold a picture that fills the memory. */
    private static final int MAX_SIDE = 512;
    private static final int SIDE = 256;
    private static final float[] QUALITIES = {0.85f, 0.6f, 0.3f};

    private PhotoFile() {
    }

    static byte[] shrink(InputStream upload) throws IOException {
        byte[] file = upload.readNBytes(MAX_UPLOAD + 1);
        if (file.length > MAX_UPLOAD) {
            throw unusable();
        }
        BufferedImage square = square(decode(file));
        for (float quality : QUALITIES) {
            byte[] image = encode(square, quality);
            if (image.length <= ProfilePhoto.MAX_BYTES) {
                return image;
            }
        }
        throw unusable();
    }

    private static BufferedImage decode(byte[] file) {
        ImageReader reader = ImageIO.getImageReadersByFormatName("jpeg").next();
        try (ImageInputStream input = new MemoryCacheImageInputStream(new ByteArrayInputStream(file))) {
            reader.setInput(input, true, true);
            if (reader.getWidth(0) > MAX_SIDE || reader.getHeight(0) > MAX_SIDE) {
                throw unusable();
            }
            return reader.read(0);
        } catch (IOException | IllegalArgumentException | IllegalStateException | IndexOutOfBoundsException e) {
            throw unusable();
        } finally {
            reader.dispose();
        }
    }

    /** The middle of the picture. */
    private static BufferedImage square(BufferedImage picture) {
        int side = Math.min(picture.getWidth(), picture.getHeight());
        int left = (picture.getWidth() - side) / 2;
        int top = (picture.getHeight() - side) / 2;
        BufferedImage square = new BufferedImage(SIDE, SIDE, BufferedImage.TYPE_INT_RGB);
        Graphics2D drawing = square.createGraphics();
        drawing.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
        drawing.drawImage(picture, 0, 0, SIDE, SIDE, left, top, left + side, top + side, null);
        drawing.dispose();
        return square;
    }

    private static byte[] encode(BufferedImage picture, float quality) throws IOException {
        Iterator<ImageWriter> writers = ImageIO.getImageWritersByFormatName("jpeg");
        ImageWriter writer = writers.next();
        ByteArrayOutputStream file = new ByteArrayOutputStream();
        try (ImageOutputStream output = new MemoryCacheImageOutputStream(file)) {
            ImageWriteParam settings = writer.getDefaultWriteParam();
            settings.setCompressionMode(ImageWriteParam.MODE_EXPLICIT);
            settings.setCompressionQuality(quality);
            writer.setOutput(output);
            writer.write(null, new IIOImage(picture, null, null), settings);
        } finally {
            writer.dispose();
        }
        return file.toByteArray();
    }

    private static ApiException unusable() {
        return ApiException.badRequest("This picture can't be used. Try another one.");
    }
}
