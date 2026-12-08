
package com.example.smartstore;

import com.google.android.gms.tasks.OnCompleteListener;
import com.google.android.gms.tasks.Task;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.CollectionReference;
import com.google.firebase.firestore.DocumentReference;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.EventListener;
import com.google.firebase.firestore.FieldValue;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.ListenerRegistration;
import com.google.firebase.firestore.QuerySnapshot;
import com.google.firebase.firestore.SetOptions;

import java.util.HashMap;
import java.util.Map;

public class FirebaseRepository {

    private final FirebaseFirestore db = FirebaseFirestore.getInstance();
    private final FirebaseAuth auth = FirebaseAuth.getInstance();

    private String uid() {
        if (auth.getCurrentUser() == null) {
            throw new IllegalStateException("Please sign in again.");
        }
        return auth.getCurrentUser().getUid();
    }

    private CollectionReference col(String name) {
        return db.collection("users").document(uid()).collection(name);
    }

    public FirebaseAuth auth() {
        return auth;
    }

    // ---------------- STORE ----------------

    public void saveStore(String storeName, String storeType,
                          OnCompleteListener<Void> done) {
        Map<String, Object> data = new HashMap<>();
        data.put("storeName", storeName);
        data.put("storeType", storeType);
        data.put("updatedAt", FieldValue.serverTimestamp());

        db.collection("users").document(uid())
                .set(data, SetOptions.merge())
                .addOnCompleteListener(done);
    }

    public void getStore(OnCompleteListener<DocumentSnapshot> done) {
        db.collection("users").document(uid()).get()
                .addOnCompleteListener(done);
    }

    // ---------------- HISTORY HELPER ----------------

    private void addHistory(String section, String action,
                            String title, String details) {
        Map<String, Object> data = new HashMap<>();
        data.put("section", section);
        data.put("action", action);
        data.put("title", title);
        data.put("details", details);
        data.put("createdAt", FieldValue.serverTimestamp());

        col("history").add(data);
    }

    public ListenerRegistration listenHistory(
            EventListener<QuerySnapshot> listener) {
        return col("history")
                .orderBy("createdAt",
                        com.google.firebase.firestore.Query.Direction.DESCENDING)
                .addSnapshotListener(listener);
    }

    // ---------------- PRODUCTS ----------------

    public void addProduct(StoreModels.Product p,
                           OnCompleteListener<DocumentReference> done) {
        col("products").add(p).addOnCompleteListener(task -> {
            if (task.isSuccessful()) {
                addHistory("products", "Added",
                        p.name, "New product added. Quantity: " + p.quantity);
            }
            done.onComplete(task);
        });
    }

    public void updateProduct(String id, Map<String, Object> changes,
                              OnCompleteListener<Void> done) {
        col("products").document(id).update(changes)
                .addOnCompleteListener(task -> {
                    if (task.isSuccessful()) {
                        Object name = changes.get("name");
                        addHistory("products", "Updated",
                                name == null ? "Product" : name.toString(),
                                "Product information updated.");
                    }
                    done.onComplete(task);
                });
    }

    public void deleteProduct(String id, OnCompleteListener<Void> done) {
        DocumentReference ref = col("products").document(id);

        ref.get().addOnSuccessListener(snapshot -> {
            String name = snapshot.getString("name");

            ref.delete().addOnCompleteListener(task -> {
                if (task.isSuccessful()) {
                    addHistory("products", "Deleted",
                            name == null ? "Product" : name,
                            "Product removed from inventory.");
                }
                done.onComplete(task);
            });
        }).addOnFailureListener(error -> {
            done.onComplete(
                    com.google.android.gms.tasks.Tasks.forException(error));
        });
    }

    public ListenerRegistration listenProducts(
            EventListener<QuerySnapshot> listener) {
        return col("products").orderBy("name")
                .addSnapshotListener(listener);
    }

    // ---------------- CUSTOMERS ----------------

    public void addCustomer(Map<String, Object> customer,
                            OnCompleteListener<DocumentReference> done) {
        col("customers").add(customer).addOnCompleteListener(task -> {
            if (task.isSuccessful()) {
                Object name = customer.get("name");
                addHistory("customers", "Added",
                        name == null ? "Customer" : name.toString(),
                        "New customer added.");
            }
            done.onComplete(task);
        });
    }

    public void updateCustomer(String id, Map<String, Object> changes,
                               OnCompleteListener<Void> done) {
        col("customers").document(id).update(changes)
                .addOnCompleteListener(task -> {
                    if (task.isSuccessful()) {
                        Object name = changes.get("name");
                        addHistory("customers", "Updated",
                                name == null ? "Customer" : name.toString(),
                                "Customer information updated.");
                    }
                    done.onComplete(task);
                });
    }

    public void deleteCustomer(String id, OnCompleteListener<Void> done) {
        DocumentReference customer = col("customers").document(id);

        db.<Void>runTransaction(transaction -> {
            DocumentSnapshot snapshot = transaction.get(customer);

            if (!snapshot.exists()) {
                throw new IllegalStateException("Customer not found.");
            }

            double balance = number(snapshot.get("balance"));
            if (balance > 0.000001d) {
                throw new IllegalStateException(
                        "Customer has outstanding credit. Clear the balance first.");
            }

            transaction.delete(customer);
            return null;
        }).addOnCompleteListener(task -> {
            if (task.isSuccessful()) {
                addHistory("customers", "Deleted",
                        "Customer", "Customer record deleted.");
            }
            done.onComplete(task);
        });
    }

    public ListenerRegistration listenCustomers(
            EventListener<QuerySnapshot> listener) {
        return col("customers").orderBy("name")
                .addSnapshotListener(listener);
    }

    // ---------------- PAYMENTS ----------------

    public void recordPayment(String customerId, double amount,
                              OnCompleteListener<Void> done) {
        if (customerId == null || customerId.trim().isEmpty()) {
            throw new IllegalArgumentException("Select a customer.");
        }

        if (!Double.isFinite(amount) || amount <= 0) {
            throw new IllegalArgumentException(
                    "Enter a payment amount greater than zero.");
        }

        DocumentReference customer =
                col("customers").document(customerId);
        DocumentReference payment = col("payments").document();

        db.<Void>runTransaction(transaction -> {
            DocumentSnapshot snapshot = transaction.get(customer);

            if (!snapshot.exists()) {
                throw new IllegalStateException("Customer not found.");
            }

            double balance = number(snapshot.get("balance"));

            if (balance <= 0) {
                throw new IllegalStateException(
                        "Customer has no outstanding credit.");
            }

            if (amount > balance + 0.000001d) {
                throw new IllegalArgumentException(
                        "Payment cannot be greater than outstanding credit.");
            }

            double newBalance = Math.max(0d, balance - amount);

            transaction.update(customer, "balance", newBalance);
            transaction.update(customer, "updatedAt",
                    FieldValue.serverTimestamp());

            Map<String, Object> paymentData = new HashMap<>();
            paymentData.put("customerId", customerId);
            paymentData.put("customerName", snapshot.getString("name"));
            paymentData.put("amount", amount);
            paymentData.put("createdAt", FieldValue.serverTimestamp());

            transaction.set(payment, paymentData);
            return null;
        }).addOnCompleteListener(task -> {
            if (task.isSuccessful()) {
                addHistory("payments", "Payment Received",
                        "Payment received",
                        "Amount: " + amount);
            }
            done.onComplete(task);
        });
    }

    // ---------------- SALES ----------------

    public void sell(String productId, String productName,
                     String customerId, long qty,
                     double unitPrice, double unitCost, double paid,
                     OnCompleteListener<Void> done) {

        if (qty <= 0 || !Double.isFinite(unitPrice)
                || !Double.isFinite(unitCost)
                || !Double.isFinite(paid)
                || unitPrice < 0 || unitCost < 0 || paid < 0) {
            throw new IllegalArgumentException("Invalid sale details.");
        }

        DocumentReference product =
                col("products").document(productId);
        DocumentReference sale = col("sales").document();

        DocumentReference customer =
                customerId == null || customerId.trim().isEmpty()
                        ? null : col("customers").document(customerId);

        db.<Void>runTransaction(transaction -> {
            DocumentSnapshot productSnapshot = transaction.get(product);

            if (!productSnapshot.exists()) {
                throw new IllegalStateException("Product not found.");
            }

            Long storedStock = productSnapshot.getLong("quantity");
            long stock = storedStock == null ? 0 : storedStock;

            if (stock < qty) {
                throw new IllegalStateException(
                        "Insufficient stock. Available: " + stock);
            }

            double total = qty * unitPrice;

            if (paid > total + 0.000001d) {
                throw new IllegalArgumentException(
                        "Payment cannot exceed sale total.");
            }

            double credit = Math.max(0d, total - paid);
            DocumentSnapshot customerSnapshot = null;

            if (credit > 0) {
                if (customer == null) {
                    throw new IllegalStateException(
                            "Select a customer for credit sale.");
                }

                customerSnapshot = transaction.get(customer);

                if (!customerSnapshot.exists()) {
                    throw new IllegalStateException("Customer not found.");
                }
            }

            transaction.update(product, "quantity", stock - qty);

            Map<String, Object> saleData = new HashMap<>();
            saleData.put("productId", productId);
            saleData.put("productName", productName);
            saleData.put("customerId", customerId);
            saleData.put("quantity", qty);
            saleData.put("unitPrice", unitPrice);
            saleData.put("unitCost", unitCost);
            saleData.put("total", total);
            saleData.put("grossProfit",
                    qty * (unitPrice - unitCost));
            saleData.put("paid", paid);
            saleData.put("credit", credit);
            saleData.put("createdAt", FieldValue.serverTimestamp());

            transaction.set(sale, saleData);

            if (credit > 0 && customerSnapshot != null) {
                double oldBalance =
                        number(customerSnapshot.get("balance"));

                transaction.update(customer, "balance",
                        oldBalance + credit);
            }

            return null;
        }).addOnCompleteListener(task -> {
            if (task.isSuccessful()) {
                addHistory("sales", "Sale Recorded",
                        productName,
                        "Quantity: " + qty + ", Total: " + (qty * unitPrice));
            }
            done.onComplete(task);
        });
    }

    public ListenerRegistration listenSales(
            EventListener<QuerySnapshot> listener) {
        return col("sales").addSnapshotListener(listener);
    }

    /*
     * Sale deletion:
     * Only sales with zero credit can be deleted.
     * Stock is restored in the same transaction.
     * Credit sales are blocked because payment records are not linked
     * to individual sales in the current data structure.
     */
    public void deleteSale(String saleId, OnCompleteListener<Void> done) {
        DocumentReference sale = col("sales").document(saleId);

        db.<Void>runTransaction(transaction -> {
            DocumentSnapshot saleSnapshot = transaction.get(sale);

            if (!saleSnapshot.exists()) {
                throw new IllegalStateException("Sale not found.");
            }

            double credit = number(saleSnapshot.get("credit"));

            if (credit > 0.000001d) {
                throw new IllegalStateException(
                        "This sale has customer credit. It cannot be deleted safely.");
            }

            String productId = saleSnapshot.getString("productId");
            long quantity = (long) number(saleSnapshot.get("quantity"));

            if (productId == null || productId.trim().isEmpty()) {
                throw new IllegalStateException(
                        "The original product reference is missing.");
            }

            DocumentReference product =
                    col("products").document(productId);
            DocumentSnapshot productSnapshot = transaction.get(product);

            if (!productSnapshot.exists()) {
                throw new IllegalStateException(
                        "Original product is missing. Sale cannot be deleted safely.");
            }

            long stock = (long) number(productSnapshot.get("quantity"));

            transaction.update(product, "quantity", stock + quantity);
            transaction.delete(sale);

            return null;
        }).addOnCompleteListener(task -> {
            if (task.isSuccessful()) {
                addHistory("sales", "Deleted",
                        "Sale deleted",
                        "Sale removed and stock restored.");
            }
            done.onComplete(task);
        });
    }

    // ---------------- NOTES ----------------

    public void addNote(Map<String, Object> data,
                        OnCompleteListener<DocumentReference> done) {
        col("notes").add(data).addOnCompleteListener(done);
    }

    public void updateNote(String id, Map<String, Object> data,
                           OnCompleteListener<Void> done) {
        col("notes").document(id).update(data).addOnCompleteListener(done);
    }

    public void deleteNote(String id, OnCompleteListener<Void> done) {
        col("notes").document(id).delete().addOnCompleteListener(done);
    }

    public ListenerRegistration listenNotes(
            EventListener<QuerySnapshot> listener) {
        return col("notes")
                .orderBy("createdAt",
                        com.google.firebase.firestore.Query.Direction.DESCENDING)
                .addSnapshotListener(listener);
    }

    // ---------------- HELPERS ----------------

    public static double number(Object value) {
        return value instanceof Number
                ? ((Number) value).doubleValue() : 0d;
    }
}
