package com.careflow.model;

import com.careflow.enums.StockStatus;

import java.math.BigDecimal;

/** A pharmacy inventory item. */
public class Medication implements Identifiable {

    private String id;
    private String name;
    private String form;
    private String strength;
    private int stockQuantity;
    private int reorderThreshold;
    private BigDecimal unitPrice;

    private Medication() {
        // used by the JSON mapper
    }

    public Medication(String id, String name, String form, String strength,
                      int stockQuantity, int reorderThreshold, BigDecimal unitPrice) {
        this.id = id;
        this.name = name;
        this.form = form;
        this.strength = strength;
        this.stockQuantity = stockQuantity;
        this.reorderThreshold = reorderThreshold;
        this.unitPrice = unitPrice;
    }

    public StockStatus getStockStatus() {
        return StockStatus.of(stockQuantity, reorderThreshold);
    }

    public boolean hasStock(int quantity) {
        return quantity <= stockQuantity;
    }

    public void removeStock(int quantity) {
        if (quantity > stockQuantity) {
            throw new IllegalStateException("Not enough stock of " + name);
        }
        stockQuantity -= quantity;
    }

    public void addStock(int quantity) {
        stockQuantity += quantity;
    }

    /** "Amoxicillin 500 mg capsule" */
    public String getDisplayName() {
        return name + " " + strength + " " + form.toLowerCase();
    }

    @Override
    public String getId() {
        return id;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public String getForm() {
        return form;
    }

    public void setForm(String form) {
        this.form = form;
    }

    public String getStrength() {
        return strength;
    }

    public void setStrength(String strength) {
        this.strength = strength;
    }

    public int getStockQuantity() {
        return stockQuantity;
    }

    public int getReorderThreshold() {
        return reorderThreshold;
    }

    public void setReorderThreshold(int reorderThreshold) {
        this.reorderThreshold = reorderThreshold;
    }

    public BigDecimal getUnitPrice() {
        return unitPrice;
    }

    public void setUnitPrice(BigDecimal unitPrice) {
        this.unitPrice = unitPrice;
    }

    @Override
    public String toString() {
        return getDisplayName();
    }
}
