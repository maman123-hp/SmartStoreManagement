package com.example.smartstore;

public final class StoreModels {
    private StoreModels() {}
    public static class Product {
        public String id, name, category, sku;
        public double costPrice, salePrice;
        public long quantity, lowStockThreshold;
        public Product() {}
        public Product(String name, String category, String sku, double cost, double price, long qty, long threshold) {
            this.name=name; this.category=category; this.sku=sku; this.costPrice=cost;
            this.salePrice=price; this.quantity=qty; this.lowStockThreshold=threshold;
        }
    }
    public static class Customer {
        public String id, name, phone;
        public double balance;
        public Customer() {}
    }
    public static class Sale {
        public String id, productId, productName, customerId, createdAt;
        public long quantity;
        public double unitPrice, unitCost, total, grossProfit, paid, credit;
        public Sale() {}
    }
}
