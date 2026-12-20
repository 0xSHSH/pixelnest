# PixelNest

[![PixelNest checks](https://github.com/0xSHSH/pixelnest/actions/workflows/build.yml/badge.svg)](https://github.com/0xSHSH/pixelnest/actions/workflows/build.yml)

PixelNest is a local JavaFX editor for turning color photos into grayscale images. Slide the divider across a photo to compare the original and the edit, then export a full-resolution copy. Your photos stay on your computer.

![PixelNest comparing the color and grayscale versions of the bundled beach photograph](docs/editor.png)

## Run a packaged build

1. Install a desktop Java 17 or 21 runtime for your operating system and CPU.
2. Open [GitHub Actions](https://github.com/0xSHSH/pixelnest/actions/workflows/build.yml), select a successful run and download the PixelNest artifact matching your OS and CPU architecture. GitHub requires sign-in for artifact downloads.
3. Extract the ZIP. From that folder, run `java -jar PixelNest.jar`.

The JAR includes platform-specific JavaFX libraries. If your platform is missing or the artifact has expired, use the source instructions below.

## Edit a photo

- Open PixelNest to try the bundled example. Choose **Open image** or drop a JPEG or PNG into the window.
- Drag the white divider. The left side shows the original. The right side shows the current edit. You can also focus the image and use the left and right arrow keys.
- Adjust **Grayscale intensity** from 0% for original colors to 100% for full grayscale. **Reset** restores 100% and centers the divider.
- Select **Export** and choose a new filename ending in `.png`, `.jpg` or `.jpeg`. An explicit extension takes precedence over the format selector. The saved image includes the edit across the whole frame, without the divider or labels.

PNG preserves transparency. JPEG flattens transparent pixels onto white and uses lossy compression. The editor protects the image you opened from being overwritten.

## Build from source

Use a JDK with a Java compiler, not a runtime-only installation. JavaFX requires a graphical desktop and GTK 3 on Linux. The Maven wrapper downloads build dependencies on the first run.

**Linux and macOS**

```sh
chmod +x mvnw
./mvnw clean verify
java -jar target/PixelNest.jar
```

**Windows PowerShell**

```powershell
.\mvnw.cmd clean verify
java -jar target\PixelNest.jar
```

## Processing and tests

[ImageProcessor](src/main/java/app/ImageProcessor.java) splits work across at most eight threads. It includes partial rows at the edges and retains the original alpha value. For each pixel it calculates a weighted grayscale value using 21.26% red, 71.52% green and 7.22% blue, then blends that value with the original color according to the slider.

The preview scales large photos down to 1,800 pixels on the longest side. Export always uses the full source. Input is limited to 24 megapixels. For large files, use a 64-bit runtime and allow more heap with `java -Xmx1g -jar target/PixelNest.jar`. Export does not preserve EXIF metadata or apply EXIF orientation.

[JUnit tests](src/test/java/app/PixelNestTest.java) cover intensity, transparency, odd dimensions, decoding errors and PNG/JPEG output. CI builds platform-specific JARs on Linux, Windows and macOS. The Linux job also launches the packaged editor in a virtual display.

## Credits

Adapted from the supplied imageProcessingJava grayscale demo. The sample photograph came with that project. Its original photographer and redistribution terms were not specified. The [MIT license](LICENSE) applies to the project code.
