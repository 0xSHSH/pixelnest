package app;

import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import static org.junit.jupiter.api.Assertions.*;

class PixelNestTest {
    @TempDir Path temp;

    private BufferedImage pixel(int argb) {
        var image = new BufferedImage(1,1,BufferedImage.TYPE_INT_ARGB);
        image.setRGB(0,0,argb);
        return image;
    }

    @Test void keepsOriginalAndAlpha() {
        try (var processor = new ImageProcessor()) {
            var source = pixel(0x78ff0000);
            var result = processor.process(source,100);
            assertEquals(0x78363636,result.getRGB(0,0));
            assertEquals(0x78ff0000,source.getRGB(0,0));
        }
    }

    @Test void intensityIsLinear() {
        try (var processor = new ImageProcessor()) {
            var image = pixel(0xffff0000);
            assertEquals(0xffff0000,processor.process(image,0).getRGB(0,0));
            assertEquals(0xff9b1b1b,processor.process(image,50).getRGB(0,0));
            assertThrows(IllegalArgumentException.class, () -> processor.process(image,-1));
            assertThrows(IllegalArgumentException.class, () -> processor.process(image,101));
        }
    }

    @Test void coversOddDimensionsAndEveryRow() {
        var image = new BufferedImage(117,133,BufferedImage.TYPE_INT_ARGB);
        for (int y=0; y<133; y++)
            for (int x=0; x<117; x++) image.setRGB(x,y,0xff00ff00);
        try (var processor = new ImageProcessor()) {
            var result = processor.process(image,100);
            assertEquals(117,result.getWidth());
            assertEquals(133,result.getHeight());
            for (int y=0; y<133; y++)
                for (int x=0; x<117; x++) assertEquals(0xffb6b6b6,result.getRGB(x,y));
        }
    }

    @Test void pngPreservesTransparency() throws IOException {
        var file = temp.resolve("preview.PNG");
        ImageFiles.write(pixel(0x70887766),file);
        assertEquals(0x70887766,ImageFiles.read(Files.newInputStream(file)).getRGB(0,0));
    }

    @Test void jpegHasWhiteBackground() throws IOException {
        var file = temp.resolve("preview.jpeg");
        ImageFiles.write(pixel(0x00001234),file);
        assertEquals(0xffffffff,ImageFiles.read(Files.newInputStream(file)).getRGB(0,0));
    }

    @Test void rejectsInvalidInputAndExtension() {
        assertThrows(IOException.class, () -> ImageFiles.read(new ByteArrayInputStream(new byte[]{1,2,3})));
        assertThrows(IOException.class, () -> ImageFiles.write(pixel(0),temp.resolve("photo.txt")));
    }

    @Test void sampleExportsAtFullResolution() throws IOException {
        var source = ImageFiles.read(getClass().getResourceAsStream("/sample.jpg"));
        var saved = temp.resolve("converted.png");
        try (var processor = new ImageProcessor()) {
            ImageFiles.write(processor.process(source,100),saved);
        }
        var output = ImageFiles.read(Files.newInputStream(saved));
        assertEquals(1920,output.getWidth());
        assertEquals(1080,output.getHeight());
        int last = output.getRGB(1919,1079);
        assertEquals((last >> 16) & 255, last & 255);
        assertEquals((last >> 8) & 255, last & 255);
    }
}
