package com.example.gestion_restaurant.model;

import java.math.BigDecimal;

public class RestaurantOrder {
    private long id;
    private String clientName;
    private String customerPhone;
    private String serviceType;
    private String status;
    private BigDecimal total;
    private String createdAt;
    private String items;
    private int tableNumber;

    public long getId() { return id; }
    public void setId(long id) { this.id = id; }
    public String getClientName() { return clientName; }
    public void setClientName(String clientName) { this.clientName = clientName; }
    public String getCustomerPhone() { return customerPhone; }
    public void setCustomerPhone(String customerPhone) { this.customerPhone = customerPhone; }
    public String getServiceType() { return serviceType; }
    public void setServiceType(String serviceType) { this.serviceType = serviceType; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public BigDecimal getTotal() { return total; }
    public void setTotal(BigDecimal total) { this.total = total; }
    public String getCreatedAt() { return createdAt; }
    public void setCreatedAt(String createdAt) { this.createdAt = createdAt; }
    public String getItems() { return items; }
    public void setItems(String items) { this.items = items; }
    public int getTableNumber() { return tableNumber; }
    public void setTableNumber(int tableNumber) { this.tableNumber = tableNumber; }
}
