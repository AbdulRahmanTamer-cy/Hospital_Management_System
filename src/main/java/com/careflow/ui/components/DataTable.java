package com.careflow.ui.components;

import javafx.beans.property.ReadOnlyObjectWrapper;
import javafx.beans.property.ReadOnlyStringWrapper;
import javafx.collections.ListChangeListener;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.TableCell;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableRow;
import javafx.scene.control.TableView;
import javafx.scene.input.MouseButton;
import javafx.scene.layout.HBox;

import java.util.List;
import java.util.function.Consumer;
import java.util.function.Function;

/**
 * Minimal dark table: transparent header, thin row dividers and cells that can hold any node
 * (avatars, badges, action buttons). Its height follows the number of rows up to a maximum, so
 * pages scroll naturally instead of showing empty table space.
 */
public final class DataTable<T> extends TableView<T> {

    private static final double HEADER_HEIGHT = 40;
    private static final double EMPTY_HEIGHT = 230;

    private double rowHeight = 54;
    private int maxVisibleRows = 10;

    public DataTable(Node placeholder) {
        getStyleClass().add("data-table");
        setPlaceholder(placeholder);
        setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_ALL_COLUMNS);
        setFixedCellSize(rowHeight);
        setFocusTraversable(false);
        getItems().addListener((ListChangeListener<T>) change -> fitHeight());
        fitHeight();
    }

    /** A sortable text column. */
    public DataTable<T> text(String title, Function<T, String> value, double width) {
        TableColumn<T, String> column = new TableColumn<>(title);
        column.setCellValueFactory(cell -> new ReadOnlyStringWrapper(value.apply(cell.getValue())));
        column.setPrefWidth(width);
        getColumns().add(column);
        return this;
    }

    /** A column whose cells show a node built for each row. */
    public DataTable<T> node(String title, Function<T, Node> factory, double width) {
        return node(title, factory, width, Pos.CENTER_LEFT);
    }

    /** Right aligned node column, typically used for row actions. */
    public DataTable<T> actions(Function<T, Node> factory, double width) {
        return node("", factory, width, Pos.CENTER_RIGHT);
    }

    public DataTable<T> node(String title, Function<T, Node> factory, double width, Pos alignment) {
        TableColumn<T, T> column = new TableColumn<>(title);
        column.setCellValueFactory(cell -> new ReadOnlyObjectWrapper<>(cell.getValue()));
        column.setCellFactory(col -> new TableCell<>() {
            @Override
            protected void updateItem(T item, boolean empty) {
                super.updateItem(item, empty);
                if (empty || item == null) {
                    setGraphic(null);
                    return;
                }
                HBox holder = new HBox(factory.apply(item));
                holder.setAlignment(alignment);
                holder.setMaxWidth(Double.MAX_VALUE);
                setGraphic(holder);
            }
        });
        column.setSortable(false);
        column.setPrefWidth(width);
        getColumns().add(column);
        return this;
    }

    public DataTable<T> onOpen(Consumer<T> handler) {
        setRowFactory(table -> {
            TableRow<T> row = new TableRow<>();
            row.setOnMouseClicked(e -> {
                if (e.getButton() == MouseButton.PRIMARY && e.getClickCount() == 2 && !row.isEmpty()) {
                    handler.accept(row.getItem());
                }
            });
            return row;
        });
        return this;
    }

    public DataTable<T> maxRows(int rows) {
        this.maxVisibleRows = rows;
        fitHeight();
        return this;
    }

    public DataTable<T> compact() {
        getStyleClass().add("compact");
        rowHeight = 42;
        setFixedCellSize(rowHeight);
        fitHeight();
        return this;
    }

    public void setRows(List<T> rows) {
        getItems().setAll(rows);
    }

    private void fitHeight() {
        int rows = getItems().size();
        double height = rows == 0 ? EMPTY_HEIGHT : HEADER_HEIGHT + Math.min(rows, maxVisibleRows) * rowHeight + 2;
        setMinHeight(height);
        setPrefHeight(height);
        setMaxHeight(height);
    }
}
