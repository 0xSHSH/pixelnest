package app;

import java.awt.Color;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import javax.imageio.ImageIO;

final class ImageFiles {
    static BufferedImage read(InputStream source) throws IOException {
        if (source == null) throw new IOException("Image unavailable.");
        try (source; var stream = ImageIO.createImageInputStream(source)) {
            var readers = ImageIO.getImageReaders(stream);
            if (!readers.hasNext()) throw new IOException("Choose a readable PNG or JPEG file.");
            var reader = readers.next();
            try {
                if (!reader.getFormatName().matches("(?i)png|jpeg|jpg"))
                    throw new IOException("Only PNG and JPEG images are supported.");
                reader.setInput(stream);
                if ((long) reader.getWidth(0) * reader.getHeight(0) > 24_000_000)
                    throw new IOException("Choose a smaller image (24 megapixels maximum).");
                return reader.read(0);
            } finally {
                reader.dispose();
            }
        }
    }

    static void write(BufferedImage image, Path output) throws IOException {
        boolean jpg = output.toString().matches("(?is).*\\.jpe?g");
        if (!jpg && !output.toString().matches("(?is).*\\.png"))
            throw new IOException("Save as PNG or JPEG.");
        if (jpg) {
            var flat = new BufferedImage(image.getWidth(), image.getHeight(), BufferedImage.TYPE_INT_RGB);
            var g = flat.createGraphics();
            try {
                g.drawImage(image, 0, 0, Color.WHITE, null);
            } finally {
                g.dispose();
            }
            image = flat;
        }
        Path tmp = Files.createTempFile(output.toAbsolutePath().getParent(), ".export-", ".tmp");
        try {
            if (!ImageIO.write(image, jpg ? "jpeg" : "png", tmp.toFile()))
                throw new IOException("Image encoder unavailable.");
            Files.move(tmp, output, StandardCopyOption.REPLACE_EXISTING);
        } finally {
            Files.deleteIfExists(tmp);
        }
    }
}
