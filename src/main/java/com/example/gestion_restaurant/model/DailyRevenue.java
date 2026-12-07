package com.example.gestion_restaurant.model;

import java.math.BigDecimal;

public class DailyRevenue {
    private String label;
    private BigDecimal amount;

    public DailyRevenue(String label, BigDecimal amount) { this.label = label; this.amount = amount; }
    public String getLabel() { return label; }
    public BigDecimal getAmount() { return amount; }
}
