package app;

import javafx.scene.Cursor;
import javafx.scene.control.Label;
import javafx.scene.image.ImageView;
import javafx.scene.image.PixelFormat;
import javafx.scene.image.WritableImage;
import javafx.scene.input.KeyCode;
import javafx.scene.layout.Pane;
import javafx.scene.shape.Rectangle;
import javafx.scene.paint.Color;
import java.awt.image.BufferedImage;

/** Preview dimensions change with the window. Export always uses the full source. */
final class Comparison extends Pane {
    private final ImageView before = new ImageView(), after = new ImageView();
    private final Rectangle mask = new Rectangle(), reverse = new Rectangle(), line = new Rectangle(2,1,Color.WHITE);
    private final Label left = badge("ORIGINAL"), right = badge("GRAYSCALE");
    private final Label handle = badge("‹  ›");
    private double fraction = .5;
    private double x, width;

    Comparison() {
        before.setClip(mask); after.setClip(reverse);
        handle.setId("handle");
        getChildren().addAll(after, before, line, left, right, handle);
        getChildren().forEach(node -> node.setManaged(false));
        setMinSize(120,120);
        setPrefSize(940,530);
        setFocusTraversable(true);
        setAccessibleText("Image comparison. Use the left and right arrows to move the divider.");
        setCursor(Cursor.H_RESIZE);
        setOnMousePressed(e -> {
            requestFocus();
            if (width > 0) split((e.getX()-x)/width);
        });
        setOnMouseDragged(e -> { if (width > 0) split((e.getX()-x)/width); });
        setOnKeyPressed(e -> {
            if (e.getCode() == KeyCode.LEFT) split(fraction - .05);
            else if (e.getCode() == KeyCode.RIGHT) split(fraction + .05);
            else return;
            e.consume();
        });
    }

    private Label badge(String text) {
        var label = new Label(text);
        label.getStyleClass().add("badge");
        return label;
    }

    void split(double value) {
        fraction = Math.max(0,Math.min(1,value));
        requestLayout();
    }

    void show(BufferedImage source, BufferedImage result) {
        if (source != null) before.setImage(convert(source));
        after.setImage(convert(result));
        requestLayout();
    }

    private WritableImage convert(BufferedImage image) {
        int w = image.getWidth(), h = image.getHeight();
        var out = new WritableImage(w,h);
        int[] data = image.getRGB(0,0,w,h,null,0,w);
        out.getPixelWriter().setPixels(0,0,w,h,PixelFormat.getIntArgbInstance(),data,0,w);
        return out;
    }

    @Override protected void layoutChildren() {
        if (before.getImage() == null) return;
        double aspect = before.getImage().getWidth()/before.getImage().getHeight();
        width = Math.min(getWidth(), getHeight()*aspect);
        double height = width / aspect;
        x = (getWidth()-width)/2;
        double y = (getHeight()-height)/2;
        for (var view : new ImageView[]{before,after}) {
            view.setFitWidth(width);
            view.setFitHeight(height);
            view.relocate(x,y);
        }
        double edge = width*fraction;
        mask.setX(0);
        mask.setWidth(edge);
        mask.setHeight(height); reverse.setX(edge); reverse.setWidth(width-edge); reverse.setHeight(height);
        line.setHeight(height);
        line.relocate(x+edge-1,y);
        left.autosize();
        right.autosize();
        handle.autosize();
        left.setVisible(edge > 115 && height > 65);
        right.setVisible(width-edge > 115 && height > 65);
        left.relocate(x+15,y+14);
        right.relocate(x+width-right.getWidth()-15,y+14);
        handle.relocate(x+edge-handle.getWidth()/2,y+(height-handle.getHeight())/2);
        handle.setVisible(fraction>0 && fraction<1 && height>40);
        line.setVisible(fraction>0 && fraction<1);
    }
}
