package app;

import java.awt.image.BufferedImage;
import java.util.concurrent.ForkJoinPool;
import java.util.concurrent.RecursiveAction;

/** Independent row ranges include partial tiles and never mutate the input. */
public final class ImageProcessor implements AutoCloseable {
    private final ForkJoinPool workers = new ForkJoinPool(
            Math.min(8, Runtime.getRuntime().availableProcessors()));

    public BufferedImage process(BufferedImage original, int amount) {
        if (amount < 0 || amount > 100) throw new IllegalArgumentException("Invalid intensity");
        int width = original.getWidth(), height = original.getHeight();
        int[] pixels = original.getRGB(0, 0, width, height, null, 0, width);
        workers.invoke(new Rows(pixels, 0, height, width, amount));
        BufferedImage out = new BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB);
        out.setRGB(0, 0, width, height, pixels, 0, width);
        return out;
    }

    private static final class Rows extends RecursiveAction {
        private final int[] pixels;
        private final int start, end, width, amount;

        Rows(int[] pixels, int start, int end, int width, int amount) {
            this.pixels = pixels;
            this.start = start;
            this.end = end;
            this.width = width;
            this.amount = amount;
        }

        @Override protected void compute() {
            if (end - start > 64) {
                int mid = (start + end) / 2;
                invokeAll(new Rows(pixels, start, mid, width, amount),
                          new Rows(pixels, mid, end, width, amount));
                return;
            }
            for (int i = start * width; i < end * width; i++) {
                int argb = pixels[i];
                int r = (argb >> 16) & 255, g = (argb >> 8) & 255, b = argb & 255;
                int gray = (2126 * r + 7152 * g + 722 * b + 5000) / 10000;
                pixels[i] = (argb & 0xff000000) | (mix(r, gray) << 16)
                        | (mix(g, gray) << 8) | mix(b, gray);
            }
        }

        private int mix(int value, int gray) {
            return (value * (100 - amount) + gray * amount + 50) / 100;
        }
    }

    @Override public void close() { workers.shutdown(); }
}
