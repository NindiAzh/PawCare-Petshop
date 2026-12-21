package com.budiluhur.petshop.frontend.storage;

import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Iterator;
import java.util.Locale;
import java.util.UUID;
import java.util.regex.Pattern;

import javax.imageio.ImageIO;
import javax.imageio.ImageReader;
import javax.imageio.stream.ImageInputStream;
import javax.imageio.stream.MemoryCacheImageInputStream;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.Resource;
import org.springframework.core.io.PathResource;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

@Service
public class ProductImageStorage {

    public static final int MAX_BYTES = 5 * 1024 * 1024;
    public static final String URL_PREFIX = "/uploads/products/";

    private static final Pattern STORED_NAME = Pattern.compile(
            "[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}\\.(jpg|png)");

    private final Path directory;

    public ProductImageStorage(
            @Value("${pawcare.product-images.directory:${user.home}/PawCare-Uploads/products}")
            String directory) {
        this.directory = Path.of(directory).toAbsolutePath().normalize();
    }

    public String store(MultipartFile file) throws IOException {
        if (file == null || file.isEmpty()) {
            throw new IllegalArgumentException("Pilih file gambar yang tidak kosong.");
        }
        if (file.getSize() > MAX_BYTES) {
            throw new IllegalArgumentException("Ukuran gambar maksimal 5 MB.");
        }

        byte[] bytes;
        try (InputStream input = file.getInputStream()) {
            bytes = input.readNBytes(MAX_BYTES + 1);
        }
        if (bytes.length > MAX_BYTES) {
            throw new IllegalArgumentException("Ukuran gambar maksimal 5 MB.");
        }

        String extension = validateImage(bytes);
        Files.createDirectories(directory);
        String filename = UUID.randomUUID() + "." + extension;
        Path destination = directory.resolve(filename);
        Path temporary = Files.createTempFile(directory, "pending-", ".tmp");

        try {
            Files.write(temporary, bytes);
            try {
                Files.move(temporary, destination, StandardCopyOption.ATOMIC_MOVE);
            } catch (AtomicMoveNotSupportedException ex) {
                Files.move(temporary, destination);
            }
        } finally {
            Files.deleteIfExists(temporary);
        }
        return URL_PREFIX + filename;
    }

    private String validateImage(byte[] bytes) {
        try (ImageInputStream input = new MemoryCacheImageInputStream(
                new ByteArrayInputStream(bytes))) {
            Iterator<ImageReader> readers = ImageIO.getImageReaders(input);
            if (!readers.hasNext()) {
                throw new IllegalArgumentException("Gunakan gambar JPG atau PNG yang valid.");
            }

            ImageReader reader = readers.next();
            try {
                reader.setInput(input, true, true);
                String format = reader.getFormatName().toLowerCase(Locale.ROOT);
                String extension = switch (format) {
                    case "jpeg", "jpg" -> "jpg";
                    case "png" -> "png";
                    default -> throw new IllegalArgumentException(
                            "Format gambar yang didukung adalah JPG dan PNG.");
                };

                int width = reader.getWidth(0);
                int height = reader.getHeight(0);
                if (width <= 0 || height <= 0 || width > 6000 || height > 6000
                        || (long) width * height > 16_000_000L) {
                    throw new IllegalArgumentException(
                            "Gambar terlalu besar. Gunakan maksimal 16 megapiksel "
                            + "dan panjang sisi maksimal 6.000 piksel.");
                }

                BufferedImage decoded = reader.read(0);
                if (decoded == null) {
                    throw new IllegalArgumentException("Gambar tidak dapat dibaca.");
                }
                decoded.flush();
                return extension;
            } finally {
                reader.dispose();
            }
        } catch (IOException ex) {
            throw new IllegalArgumentException(
                    "Gambar tidak dapat dibaca. Pilih file JPG atau PNG lain.", ex);
        }
    }

    public Resource load(String filename) {
        if (filename == null || !STORED_NAME.matcher(filename).matches()) {
            return null;
        }
        Path file = directory.resolve(filename);
        return Files.isRegularFile(file, LinkOption.NOFOLLOW_LINKS)
                ? new PathResource(file) : null;
    }

    public void discard(String imagePath) throws IOException {
        if (imagePath == null || !imagePath.startsWith(URL_PREFIX)) {
            return;
        }
        String filename = imagePath.substring(URL_PREFIX.length());
        if (STORED_NAME.matcher(filename).matches()) {
            Files.deleteIfExists(directory.resolve(filename));
        }
    }
}
