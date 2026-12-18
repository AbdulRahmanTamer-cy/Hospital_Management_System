package com.careflow.ui.components;

import com.careflow.ui.Ui;
import javafx.geometry.Pos;
import javafx.scene.control.Label;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.scene.text.TextAlignment;

import java.util.List;
import java.util.function.DoubleFunction;

/** Lightweight vertical bar chart drawn with styled regions so it matches the theme exactly. */
public final class BarChart extends VBox {

    /** One bar. {@code highlight} paints it white (used for "today"). */
    public record Bar(String label, double value, boolean highlight) {
    }

    private final double plotHeight;
    private final String barStyle;
    private final StackPane plot = new StackPane();
    private final HBox labels = new HBox(4);
    private final Label maxLabel = Ui.label("", "chart-axis-label");
    private DoubleFunction<String> valueFormat = v -> String.valueOf(Math.round(v));
    private String emptyMessage = "No data for this period";

    public BarChart(double plotHeight, String barStyle) {
        this.plotHeight = plotHeight;
        this.barStyle = barStyle;
        setSpacing(8);
        plot.setMinHeight(plotHeight);
        plot.setPrefHeight(plotHeight);
        plot.setMaxHeight(plotHeight);
        getChildren().addAll(Ui.hbox(6, maxLabel), plot, labels);
    }

    public BarChart valueFormat(DoubleFunction<String> format) {
        this.valueFormat = format;
        return this;
    }

    public BarChart emptyMessage(String message) {
        this.emptyMessage = message;
        return this;
    }

    public void setData(List<Bar> bars) {
        double max = bars.stream().mapToDouble(Bar::value).max().orElse(0);
        maxLabel.setText(max > 0 ? "Peak " + valueFormat.apply(max) : "");

        VBox grid = new VBox();
        grid.setMouseTransparent(true);
        for (int i = 0; i < 4; i++) {
            Region line = new Region();
            line.getStyleClass().add("chart-grid-line");
            line.setMinHeight(1);
            line.setMaxHeight(1);
            grid.getChildren().add(line);
            if (i < 3) {
                grid.getChildren().add(Ui.spacer());
            }
        }

        HBox columns = new HBox(6);
        columns.setAlignment(Pos.BOTTOM_CENTER);
        labels.getChildren().clear();
        for (int i = 0; i < bars.size(); i++) {
            Bar bar = bars.get(i);
            Region region = new Region();
            region.getStyleClass().addAll("chart-bar", barStyle);
            if (bar.highlight()) {
                region.getStyleClass().add("today");
            }
            double height = max <= 0 ? 2 : Math.max(2, bar.value() / max * (plotHeight - 6));
            region.setMinHeight(height);
            region.setPrefHeight(height);
            region.setMaxHeight(height);
            region.setMaxWidth(26);
            Ui.tooltip(region, bar.label() + ": " + valueFormat.apply(bar.value()));
            StackPane column = new StackPane(region);
            column.setAlignment(Pos.BOTTOM_CENTER);
            HBox.setHgrow(column, Priority.ALWAYS);
            column.setMaxWidth(Double.MAX_VALUE);
            columns.getChildren().add(column);

            boolean showLabel = bars.size() <= 14 || i % Math.max(1, bars.size() / 10) == 0 || i == bars.size() - 1;
            Label label = Ui.label(showLabel ? bar.label() : "", "chart-axis-label");
            label.setMaxWidth(Double.MAX_VALUE);
            label.setAlignment(Pos.CENTER);
            label.setTextAlignment(TextAlignment.CENTER);
            HBox.setHgrow(label, Priority.ALWAYS);
            labels.getChildren().add(label);
        }
        labels.setSpacing(6);

        plot.getChildren().setAll(grid, columns);
        if (max <= 0) {
            Label empty = Ui.label(emptyMessage, "text-muted");
            plot.getChildren().add(empty);
        }
    }
}
