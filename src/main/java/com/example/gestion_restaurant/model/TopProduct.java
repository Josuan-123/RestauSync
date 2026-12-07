package com.example.gestion_restaurant.model;

public class TopProduct {
    private String name;
    private long quantity;
    private String revenue;

    public TopProduct(String name, long quantity, String revenue) {
        this.name = name; this.quantity = quantity; this.revenue = revenue;
    }
    public String getName() { return name; }
    public long getQuantity() { return quantity; }
    public String getRevenue() { return revenue; }
}
