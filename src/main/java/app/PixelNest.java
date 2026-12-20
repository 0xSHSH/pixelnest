package app;

import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.concurrent.Callable;
import java.util.concurrent.Executors;
import java.util.concurrent.ExecutorService;
import java.util.function.Consumer;
import javafx.animation.PauseTransition;
import javafx.application.Application;
import javafx.application.Platform;
import javafx.geometry.Pos;
import javafx.scene.Scene;
import javafx.scene.control.*;
import javafx.scene.input.TransferMode;
import javafx.scene.layout.*;
import javafx.stage.FileChooser;
import javafx.stage.Stage;
import javafx.util.Duration;

public final class PixelNest extends Application {
    private final ImageProcessor processor = new ImageProcessor();
    private final ExecutorService queue = Executors.newSingleThreadExecutor(r -> {
        Thread thread = new Thread(r,"pixelnest-worker");
        thread.setDaemon(true);
        return thread;
    });
    private final PauseTransition debounce = new PauseTransition(Duration.millis(110));
    private Stage window;
    private Comparison comparison;
    private Label status, dimensions, percent;
    private Slider amount;
    private Button open, save, reset;
    private BufferedImage original, preview;
    private Path source;
    private int revision;
    private boolean busy;
    private String screenshot;

    @Override public void start(Stage stage) {
        window = stage;
        screenshot = getParameters().getNamed().get("screenshot");
        comparison = new Comparison();
        open = new Button("Open image");
        save = new Button("Export…");
        reset = new Button("Reset");
        save.setId("primary");
        open.setOnAction(e -> choose());
        save.setOnAction(e -> export());
        reset.setOnAction(e -> { amount.setValue(100); comparison.split(.5); });

        var logo = new Label("◈");
        logo.setId("logo");
        var name = new Label("PixelNest");
        name.setId("brand");
        var title = bar(logo,name,space(),open,save);
        status = new Label("Opening sample…");
        dimensions = new Label();
        var meta = bar(status,space(),dimensions);
        meta.setId("meta");
        HBox.setHgrow(status,Priority.SOMETIMES);
        var editor = new VBox(12,comparison,meta);
        VBox.setVgrow(comparison,Priority.ALWAYS);
        editor.setId("editor");

        amount = new Slider(0,100,100);
        amount.setAccessibleText("Grayscale intensity");
        amount.setBlockIncrement(5);
        HBox.setHgrow(amount,Priority.ALWAYS);
        percent = new Label("100%");
        percent.setId("percent");
        amount.valueProperty().addListener((obs,old,v) -> {
            percent.setText(Math.round(v.doubleValue())+"%");
            revision++;
            debounce.playFromStart();
        });
        debounce.setOnFinished(e -> refresh());
        var controls = bar(new Label("Grayscale intensity"),amount,percent,reset);
        controls.setId("controls");
        var root = new BorderPane(editor,title,null,controls,null);
        root.setOnDragOver(e -> {
            if (!busy && e.getDragboard().hasFiles() && e.getDragboard().getFiles().size()==1)
                e.acceptTransferModes(TransferMode.COPY);
            e.consume();
        });
        root.setOnDragDropped(e -> {
            boolean ok = !busy && e.getDragboard().hasFiles() && e.getDragboard().getFiles().size()==1;
            if (ok) load(e.getDragboard().getFiles().get(0).toPath());
            e.setDropCompleted(ok);
            e.consume();
        });
        Scene scene = new Scene(root,1060,760);
        scene.getStylesheets().add(getClass().getResource("/style.css").toExternalForm());
        window.setTitle("PixelNest");
        window.setMinWidth(590);
        window.setMinHeight(420);
        window.setScene(scene);
        window.show();
        load(null);
    }

    private HBox bar(javafx.scene.Node... children) {
        HBox box = new HBox(14,children);
        box.setAlignment(Pos.CENTER_LEFT);
        box.getStyleClass().add("bar");
        return box;
    }

    private Region space() {
        var node = new Region();
        HBox.setHgrow(node,Priority.ALWAYS);
        return node;
    }

    private void choose() {
        var chooser = new FileChooser();
        chooser.setTitle("Open image");
        chooser.getExtensionFilters().add(new FileChooser.ExtensionFilter(
                "PNG or JPEG","*.jpg","*.jpeg","*.png","*.JPG","*.JPEG","*.PNG"));
        File file = chooser.showOpenDialog(window);
        if (file != null) load(file.toPath());
    }

    private record Loaded(BufferedImage image, BufferedImage preview, BufferedImage gray) {}

    private void load(Path path) {
        run("Opening image…", () -> {
            var image = ImageFiles.read(path==null ? getClass().getResourceAsStream("/sample.jpg")
                    : Files.newInputStream(path));
            double scale = Math.min(1,1800.0/Math.max(image.getWidth(),image.getHeight()));
            BufferedImage thumb = image;
            if (scale<1) {
                thumb = new BufferedImage(Math.max(1,(int)Math.round(image.getWidth()*scale)),
                        Math.max(1,(int)Math.round(image.getHeight()*scale)),BufferedImage.TYPE_INT_ARGB);
                var g = thumb.createGraphics();
                try {
                    g.setRenderingHint(RenderingHints.KEY_INTERPOLATION,RenderingHints.VALUE_INTERPOLATION_BILINEAR);
                    g.drawImage(image,0,0,thumb.getWidth(),thumb.getHeight(),null);
                } finally { g.dispose(); }
            }
            return new Loaded(image,thumb,processor.process(thumb,100));
        }, data -> {
            revision++;
            source = path;
            original = data.image();
            preview = data.preview();
            amount.setValue(100);
            debounce.stop();
            comparison.show(preview,data.gray());
            comparison.split(.5);
            status.setText(path==null ? "Sample image" : path.getFileName().toString());
            dimensions.setText(original.getWidth()+" × "+original.getHeight()+" px");
            if (screenshot!=null) Platform.runLater(this::capture);
        });
    }

    private void refresh() {
        if (preview==null) return;
        BufferedImage frame = preview;
        int value = (int)Math.round(amount.getValue());
        int current = revision;
        queue.execute(() -> {
            var result = processor.process(frame,value);
            Platform.runLater(() -> {
                if (current==revision) comparison.show(null,result);
            });
        });
    }

    private void export() {
        var chooser = new FileChooser();
        chooser.setTitle("Export full-resolution image");
        var png = new FileChooser.ExtensionFilter("PNG · preserves transparency","*.png");
        var jpeg = new FileChooser.ExtensionFilter("JPEG · white background","*.jpg","*.jpeg");
        chooser.getExtensionFilters().addAll(png,jpeg);
        chooser.setInitialFileName("PixelNest");
        File file = chooser.showSaveDialog(window);
        if (file==null) return;
        String ext = chooser.getSelectedExtensionFilter()==jpeg ? ".jpg" : ".png";
        Path target = Path.of(file.getPath().matches("(?is).*\\.(png|jpe?g)") ? file.getPath() : file+ext);
        if (Files.exists(target)) {
            try {
                if (source!=null && Files.isSameFile(source,target)) {
                    status.setText("Choose a different file to keep your original.");
                    return;
                }
            } catch (IOException ex) { status.setText("Cannot check the chosen file."); return; }
            var confirm = new Alert(Alert.AlertType.CONFIRMATION,"Replace "+target.getFileName()+"?",
                    ButtonType.CANCEL,ButtonType.OK);
            confirm.initOwner(window);
            if (confirm.showAndWait().orElse(ButtonType.CANCEL)!=ButtonType.OK) return;
        }
        int intensity = (int)Math.round(amount.getValue());
        run("Exporting…", () -> {
            ImageFiles.write(processor.process(original,intensity),target);
            return target;
        }, path -> status.setText("Saved "+path.getFileName()));
    }

    private void lock(boolean on) {
        busy = on;
        open.setDisable(on);
        save.setDisable(on || original==null);
        amount.setDisable(on || original==null);
        reset.setDisable(on || original==null);
    }

    private <T> void run(String message, Callable<T> job, Consumer<T> finish) {
        lock(true);
        status.setText(message);
        queue.execute(() -> {
            try {
                T value = job.call();
                Platform.runLater(() -> { finish.accept(value); lock(false); });
            } catch (Exception ex) {
                Platform.runLater(() -> {
                    lock(false);
                    status.setText("Unable to process image. "+ex.getMessage());
                    if (screenshot!=null) Platform.exit();
                });
            }
        });
    }

    private void capture() {
        try {
            var image = window.getScene().snapshot(null);
            int width = (int)image.getWidth(), height = (int)image.getHeight();
            var out = new BufferedImage(width,height,BufferedImage.TYPE_INT_ARGB);
            int[] pixels = new int[width*height];
            image.getPixelReader().getPixels(0,0,width,height,
                    javafx.scene.image.PixelFormat.getIntArgbInstance(),pixels,0,width);
            out.setRGB(0,0,width,height,pixels,0,width);
            ImageFiles.write(out,Path.of(screenshot));
        } catch (IOException ex) {
            ex.printStackTrace();
        } finally { Platform.exit(); }
    }

    @Override public void stop() {
        debounce.stop();
        queue.shutdownNow();
        processor.close();
    }
}
