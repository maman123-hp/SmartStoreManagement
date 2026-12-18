package com.example.smartstore;

import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.text.InputType;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.PopupMenu;
import android.widget.ScrollView;
import android.widget.TextView;

import androidx.appcompat.app.AlertDialog;

import com.google.android.material.bottomsheet.BottomSheetDialog;
import com.google.android.material.button.MaterialButton;
import com.google.firebase.Timestamp;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.ListenerRegistration;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

@SuppressWarnings({"rawtypes", "unchecked"})
public class CustomersScreen {

    private static final int BG = 0xFFF8FAFC;
    private static final int SURFACE = 0xFFFFFFFF;
    private static final int BORDER = 0xFFE2E8F0;
    private static final int INK = 0xFF0F172A;
    private static final int MUTED = 0xFF64748B;
    private static final int ACCENT = 0xFF4F46E5;
    private static final int ACCENT_SOFT = 0xFFEEF2FF;
    private static final int SUCCESS = 0xFF16A34A;
    private static final int SUCCESS_SOFT = 0xFFDCFCE7;
    private static final int DANGER = 0xFFDC2626;
    private static final int DANGER_SOFT = 0xFFFEE2E2;

    public interface Callback {
        void onTap(View v, Runnable action);
        void onVibrate(View v);
        void onMsg(String message);
    }

    private final Context ctx;
    private final FirebaseRepository repo;
    private final FirebaseFirestore db;
    private final String storeName;
    private final Map customerIds;
    private final Callback callback;

    public CustomersScreen(Context ctx, FirebaseRepository repo, FirebaseFirestore db,
                           String storeName, Map customerIds, Callback callback) {
        this.ctx = ctx;
        this.repo = repo;
        this.db = db;
        this.storeName = storeName;
        this.customerIds = customerIds;
        this.callback = callback;
    }

    public ListenerRegistration renderInto(LinearLayout content) {
        LinearLayout form = card(ctx);
        TextView ft = text(ctx, "Register Customer", 16, INK);
        ft.setTypeface(Typeface.DEFAULT_BOLD);
        ft.setPadding(0, 0, 0, dp(ctx, 6));
        form.addView(ft);

        EditText name = input("Customer name", 0);
        EditText phone = input("Phone number", InputType.TYPE_CLASS_PHONE);
        form.addView(name);
        form.addView(phone);

        MaterialButton addBtn = filledButton("Add Customer", ACCENT);
        callback.onTap(addBtn, () -> {
            if (name.getText().toString().trim().isEmpty()) {
                callback.onMsg("Enter customer name");
                return;
            }
            Map c = new HashMap();
            c.put("name", name.getText().toString().trim());
            c.put("phone", phone.getText().toString().trim());
            c.put("balance", 0d);
            repo.addCustomer(c, t -> {
                if (t.isSuccessful()) {
                    callback.onMsg("Customer added");
                    name.setText("");
                    phone.setText("");
                } else {
                    callback.onMsg("Could not add customer");
                }
            });
        });
        form.addView(addBtn, lp(ctx, 6, 4));
        content.addView(form, lp(ctx, 0, 12));

        sectionHeader(content, "CUSTOMER LEDGER");
        LinearLayout listContainer = new LinearLayout(ctx);
        listContainer.setOrientation(LinearLayout.VERTICAL);
        content.addView(listContainer, new LinearLayout.LayoutParams(-1, -2));

        return repo.listenCustomers((snap, e) -> {
            if (e != null) {
                callback.onMsg(e.getMessage());
                return;
            }
            customerIds.clear();
            listContainer.removeAllViews();
            if (snap == null || snap.isEmpty()) {
                listContainer.addView(emptyState("No customers registered yet."));
                return;
            }

            for (DocumentSnapshot d : snap.getDocuments()) {
                String n = d.getString("name") == null ? "Unknown" : d.getString("name");
                String phoneValue = d.getString("phone") == null ? "" : d.getString("phone");
                customerIds.put(d.getId(), n);
                double bal = FirebaseRepository.number(d.get("balance"));
                boolean hasDebt = bal > 0.005d;

                LinearLayout c = card(ctx);
                callback.onTap(c, () -> showCustomerLedgerSheet(d));

                LinearLayout top = new LinearLayout(ctx);
                top.setOrientation(LinearLayout.HORIZONTAL);
                top.setGravity(Gravity.CENTER_VERTICAL);

                LinearLayout infoCol = new LinearLayout(ctx);
                infoCol.setOrientation(LinearLayout.VERTICAL);
                TextView nameTv = text(ctx, n, 16, INK);
                nameTv.setTypeface(Typeface.DEFAULT_BOLD);
                infoCol.addView(nameTv);
                if (!phoneValue.isEmpty()) infoCol.addView(text(ctx, phoneValue, 12, MUTED));
                top.addView(infoCol, new LinearLayout.LayoutParams(0, -2, 1));

                top.addView(hasDebt
                        ? badge(ctx, "DUE: " + money(bal), DANGER, DANGER_SOFT)
                        : badge(ctx, "SETTLED", SUCCESS, SUCCESS_SOFT));

                TextView menuButton = text(ctx, "⋮", 22, MUTED);
                menuButton.setGravity(Gravity.CENTER);
                callback.onTap(menuButton, () -> showCustomerMenu(menuButton, d));
                top.addView(menuButton, new LinearLayout.LayoutParams(dp(ctx, 36), dp(ctx, 36)));
                c.addView(top);

                LinearLayout actions = new LinearLayout(ctx);
                actions.setOrientation(LinearLayout.HORIZONTAL);
                actions.setPadding(0, dp(ctx, 12), 0, 0);
                actionPill(actions, "View Ledger", ACCENT, ACCENT_SOFT, () -> showCustomerLedgerSheet(d), true);
                actionPill(actions, "Receive Payment", SUCCESS, SUCCESS_SOFT, () -> showPaymentSheet(d), false);
                c.addView(actions);

                listContainer.addView(c, lp(ctx, 0, 10));
            }
        });
    }

    private void showCustomerLedgerSheet(DocumentSnapshot customer) {
        String name = customer.getString("name") == null ? "Customer" : customer.getString("name");
        double currentBal = FirebaseRepository.number(customer.get("balance"));
        BottomSheetDialog sheet = new BottomSheetDialog(ctx);
        LinearLayout rootSheet = createSheetRoot(sheet, name + " — Ledger History");

        LinearLayout balCard = new LinearLayout(ctx);
        balCard.setOrientation(LinearLayout.HORIZONTAL);
        balCard.setGravity(Gravity.CENTER_VERTICAL);
        balCard.setPadding(dp(ctx, 14), dp(ctx, 12), dp(ctx, 14), dp(ctx, 12));
        balCard.setBackground(outlined(ctx, currentBal > 0.005d ? DANGER_SOFT : SUCCESS_SOFT,
                currentBal > 0.005d ? DANGER : SUCCESS, 12));
        TextView bLbl = text(ctx, "Current Pending Balance", 13, INK);
        bLbl.setTypeface(Typeface.DEFAULT_BOLD);
        balCard.addView(bLbl, new LinearLayout.LayoutParams(0, -2, 1));
        TextView bVal = text(ctx, money(currentBal), 17, currentBal > 0.005d ? DANGER : SUCCESS);
        bVal.setTypeface(Typeface.DEFAULT_BOLD);
        balCard.addView(bVal);
        rootSheet.addView(balCard, lp(ctx, 0, 10));

        ScrollView sv = new ScrollView(ctx);
        sv.setVerticalScrollBarEnabled(false);
        LinearLayout entriesList = new LinearLayout(ctx);
        entriesList.setOrientation(LinearLayout.VERTICAL);
        entriesList.addView(text(ctx, "Loading transaction history...", 13, MUTED));
        sv.addView(entriesList);
        LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(-1, dp(ctx, 240));
        slp.setMargins(0, 0, 0, dp(ctx, 12));
        rootSheet.addView(sv, slp);

        SimpleDateFormat sdf = new SimpleDateFormat("dd MMM yyyy • hh:mm a", Locale.US);
        StringBuilder shareLedger = new StringBuilder();
        shareLedger.append(storeName.toUpperCase(Locale.ROOT)).append(" — ACCOUNT STATEMENT\nCustomer: ")
                .append(name).append("\nCurrent Due Balance: ").append(money(currentBal))
                .append("\n------------------------\n");

        ListenerRegistration reg = repo.listenCustomerLedger(customer.getId(), (snap, err) -> {
            entriesList.removeAllViews();
            if (err != null || snap == null || snap.isEmpty()) {
                entriesList.addView(emptyState("No credit or payment records found yet."));
                return;
            }
            int idx = 0;
            for (DocumentSnapshot d : snap.getDocuments()) {
                String type = d.getString("type"), title = d.getString("title");
                double amt = FirebaseRepository.number(d.get("amount"));
                double balAfter = FirebaseRepository.number(d.get("balanceAfter"));
                Timestamp ts = d.getTimestamp("createdAt");
                String when = ts != null ? sdf.format(ts.toDate()) : "Recent";
                boolean isCredit = "CREDIT".equals(type);
                if (idx++ < 8) {
                    shareLedger.append(isCredit ? "+ Credit: " : "- Paid: ")
                            .append(money(amt)).append(" (").append(title == null ? "" : title).append(")\n");
                }

                LinearLayout row = new LinearLayout(ctx);
                row.setOrientation(LinearLayout.HORIZONTAL);
                row.setGravity(Gravity.CENTER_VERTICAL);
                row.setPadding(dp(ctx, 12), dp(ctx, 10), dp(ctx, 12), dp(ctx, 10));
                row.setBackground(outlined(ctx, BG, BORDER, 10));
                LinearLayout left = new LinearLayout(ctx);
                left.setOrientation(LinearLayout.VERTICAL);
                TextView t1 = text(ctx, title == null ? (isCredit ? "Credit Sale" : "Payment") : title, 14, INK);
                t1.setTypeface(Typeface.DEFAULT_BOLD);
                left.addView(t1);
                left.addView(text(ctx, when + " • Bal: " + money(balAfter), 11, MUTED));
                row.addView(left, new LinearLayout.LayoutParams(0, -2, 1));
                TextView amtTv = text(ctx, (isCredit ? "+" : "-") + money(amt), 14, isCredit ? DANGER : SUCCESS);
                amtTv.setTypeface(Typeface.DEFAULT_BOLD);
                row.addView(amtTv);
                entriesList.addView(row, lp(ctx, 0, 8));
            }
        });

        sheet.setOnDismissListener(dialog -> { if (reg != null) reg.remove(); });
        MaterialButton shareStmtBtn = filledButton("Share Statement", ACCENT);
        callback.onTap(shareStmtBtn, () -> ReceiptHelper.shareReceiptAnyApp(ctx, storeName, shareLedger.toString()));
        rootSheet.addView(shareStmtBtn, lp(ctx, 0, 4));
        sheet.show();
    }

    private void showPaymentSheet(DocumentSnapshot customer) {
        String name = customer.getString("name") == null ? "" : customer.getString("name");
        BottomSheetDialog sheet = new BottomSheetDialog(ctx);
        LinearLayout rootSheet = createSheetRoot(sheet, "Receive Payment • " + name);

        EditText amount = input("Enter amount received",
                InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL);
        rootSheet.addView(amount);

        MaterialButton confirm = filledButton("Record Payment", SUCCESS);
        callback.onTap(confirm, () -> {
            double value = parseSafeDouble(amount.getText().toString(), -1);
            if (value <= 0) {
                callback.onMsg("Enter a valid amount");
                return;
            }
            repo.recordPayment(customer.getId(), value, task -> {
                if (task.isSuccessful()) {
                    applyCollectedPaymentToSales(customer.getId(), value);
                    callback.onMsg("Payment recorded");
                } else {
                    callback.onMsg("Failed: " + (task.getException() == null ? "Error" : task.getException().getMessage()));
                }
            });
            sheet.dismiss();
        });
        rootSheet.addView(confirm, lp(ctx, 8, 4));
        sheet.show();
    }

    private void applyCollectedPaymentToSales(String customerId, double paymentAmount) {
        FirebaseUser user = repo.auth().getCurrentUser();
        if (user == null || customerId == null || customerId.isEmpty() || paymentAmount <= 0) return;
        db.collection("users").document(user.getUid()).collection("sales")
                .whereEqualTo("customerId", customerId).get()
                .addOnSuccessListener(snap -> {
                    if (snap == null || snap.isEmpty()) return;
                    List<DocumentSnapshot> creditSales = new ArrayList<>();
                    for (DocumentSnapshot d : snap.getDocuments()) {
                        Map row = d.getData();
                        if (row == null) continue;
                        double total = row.containsKey("total")
                                ? FirebaseRepository.number(row.get("total"))
                                : FirebaseRepository.number(row.get("quantity")) * FirebaseRepository.number(row.get("unitPrice"));
                        double credit = row.containsKey("credit")
                                ? FirebaseRepository.number(row.get("credit"))
                                : Math.max(0d, total - FirebaseRepository.number(row.get("paid")));
                        if (credit > 0.005d) creditSales.add(d);
                    }
                    Collections.sort(creditSales, (a, b) -> {
                        Timestamp t1 = a.getTimestamp("createdAt"), t2 = b.getTimestamp("createdAt");
                        if (t1 == null && t2 == null) return 0;
                        if (t1 == null) return -1;
                        if (t2 == null) return 1;
                        return t1.compareTo(t2);
                    });
                    double remaining = paymentAmount;
                    for (DocumentSnapshot d : creditSales) {
                        if (remaining <= 0.005d) break;
                        Map row = d.getData();
                        if (row == null) continue;
                        double total = row.containsKey("total")
                                ? FirebaseRepository.number(row.get("total"))
                                : FirebaseRepository.number(row.get("quantity")) * FirebaseRepository.number(row.get("unitPrice"));
                        double paid = FirebaseRepository.number(row.get("paid"));
                        double credit = row.containsKey("credit")
                                ? FirebaseRepository.number(row.get("credit"))
                                : Math.max(0d, total - paid);
                        double settle = Math.min(remaining, credit);
                        Map upd = new HashMap();
                        upd.put("paid", paid + settle);
                        double newCredit = Math.max(0d, credit - settle);
                        upd.put("credit", newCredit < 0.005d ? 0d : newCredit);
                        d.getReference().update(upd);
                        remaining -= settle;
                    }
                });
    }

    private void showCustomerMenu(View anchor, DocumentSnapshot customer) {
        PopupMenu menu = new PopupMenu(ctx, anchor);
        menu.getMenu().add("View Ledger History");
        menu.getMenu().add("Receive Payment");
        menu.getMenu().add("Delete Customer");
        menu.setOnMenuItemClickListener(item -> {
            callback.onVibrate(anchor);
            String title = item.getTitle().toString();
            if ("View Ledger History".equals(title)) showCustomerLedgerSheet(customer);
            else if ("Receive Payment".equals(title)) showPaymentSheet(customer);
            else new AlertDialog.Builder(ctx)
                        .setTitle("Delete Customer")
                        .setMessage("Remove this customer?")
                        .setPositiveButton("Delete", (d, w) -> repo.deleteCustomer(customer.getId(),
                                t -> callback.onMsg(t.isSuccessful() ? "Deleted" : "Failed")))
                        .setNegativeButton("Cancel", null)
                        .show();
            return true;
        });
        menu.show();
    }

    private LinearLayout createSheetRoot(BottomSheetDialog sheet, String titleText) {
        LinearLayout rootSheet = new LinearLayout(ctx);
        rootSheet.setOrientation(LinearLayout.VERTICAL);
        rootSheet.setPadding(dp(ctx, 20), dp(ctx, 14), dp(ctx, 20), dp(ctx, 24));
        rootSheet.setBackgroundColor(SURFACE);

        View handle = new View(ctx);
        handle.setBackground(rounded(ctx, BORDER, 4));
        LinearLayout.LayoutParams hlp = new LinearLayout.LayoutParams(dp(ctx, 40), dp(ctx, 4));
        hlp.gravity = Gravity.CENTER_HORIZONTAL;
        hlp.setMargins(0, 0, 0, dp(ctx, 14));
        rootSheet.addView(handle, hlp);

        TextView title = new TextView(ctx);
        title.setText(titleText);
        title.setTextSize(18);
        title.setTextColor(INK);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        title.setPadding(0, 0, 0, dp(ctx, 12));
        rootSheet.addView(title);

        sheet.setContentView(rootSheet);
        return rootSheet;
    }

    private void sectionHeader(LinearLayout parent, String label) {
        TextView t = new TextView(ctx);
        t.setText(label);
        t.setTextSize(11);
        t.setTextColor(MUTED);
        t.setTypeface(Typeface.DEFAULT_BOLD);
        t.setLetterSpacing(0.08f);
        t.setPadding(dp(ctx, 2), dp(ctx, 12), dp(ctx, 2), dp(ctx, 6));
        parent.addView(t);
    }

    private EditText input(String hint, int inputType) {
        EditText et = new EditText(ctx);
        et.setHint(hint);
        et.setHintTextColor(MUTED);
        et.setTextColor(INK);
        et.setTextSize(15);
        et.setSingleLine(true);
        if (inputType != 0) et.setInputType(inputType);
        et.setPadding(dp(ctx, 14), dp(ctx, 13), dp(ctx, 14), dp(ctx, 13));
        et.setBackground(outlined(ctx, SURFACE, BORDER, 12));
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-1, -2);
        p.setMargins(0, dp(ctx, 4), 0, dp(ctx, 8));
        et.setLayoutParams(p);
        return et;
    }

    private MaterialButton filledButton(String label, int color) {
        MaterialButton btn = new MaterialButton(ctx);
        btn.setText(label);
        btn.setAllCaps(false);
        btn.setTextColor(SURFACE);
        btn.setTextSize(15);
        btn.setTypeface(Typeface.DEFAULT_BOLD);
        btn.setBackgroundTintList(ColorStateList.valueOf(color));
        btn.setCornerRadius(dp(ctx, 12));
        btn.setPadding(0, dp(ctx, 12), 0, dp(ctx, 12));
        return btn;
    }

    private void actionPill(LinearLayout parent, String label, int textColor, int bgColor, Runnable action, boolean marginRight) {
        TextView t = text(ctx, label, 12, textColor);
        t.setTypeface(Typeface.DEFAULT_BOLD);
        t.setGravity(Gravity.CENTER);
        t.setPadding(dp(ctx, 8), dp(ctx, 9), dp(ctx, 8), dp(ctx, 9));
        t.setBackground(new RippleDrawable(ColorStateList.valueOf(0x22000000), rounded(ctx, bgColor, 10), null));
        callback.onTap(t, action);
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(0, -2, 1);
        if (marginRight) p.setMargins(0, 0, dp(ctx, 6), 0);
        parent.addView(t, p);
    }

    private View emptyState(String message) {
        LinearLayout box = card(ctx);
        box.setGravity(Gravity.CENTER);
        box.setPadding(dp(ctx, 24), dp(ctx, 32), dp(ctx, 24), dp(ctx, 32));
        TextView tv = text(ctx, message, 14, MUTED);
        tv.setGravity(Gravity.CENTER);
        box.addView(tv);
        return box;
    }

    private LinearLayout card(Context c) {
        LinearLayout layout = new LinearLayout(c);
        layout.setOrientation(LinearLayout.VERTICAL);
        layout.setPadding(dp(c, 16), dp(c, 16), dp(c, 16), dp(c, 16));
        layout.setBackground(outlined(c, SURFACE, BORDER, 16));
        return layout;
    }

    private TextView text(Context c, String value, float sizeSp, int color) {
        TextView tv = new TextView(c);
        tv.setText(value);
        tv.setTextSize(sizeSp);
        tv.setTextColor(color);
        return tv;
    }

    private TextView badge(Context c, String label, int textColor, int bgColor) {
        TextView tv = new TextView(c);
        tv.setText(label);
        tv.setTextSize(10);
        tv.setTextColor(textColor);
        tv.setTypeface(Typeface.DEFAULT_BOLD);
        tv.setPadding(dp(c, 8), dp(c, 4), dp(c, 8), dp(c, 4));
        tv.setBackground(rounded(c, bgColor, 8));
        return tv;
    }

    private GradientDrawable rounded(Context c, int fill, int radiusDp) {
        GradientDrawable gd = new GradientDrawable();
        gd.setColor(fill);
        gd.setCornerRadius(dp(c, radiusDp));
        return gd;
    }

    private GradientDrawable outlined(Context c, int fill, int strokeColor, int radiusDp) {
        GradientDrawable gd = new GradientDrawable();
        gd.setColor(fill);
        gd.setCornerRadius(dp(c, radiusDp));
        gd.setStroke(dp(c, 1), strokeColor);
        return gd;
    }

    private LinearLayout.LayoutParams lp(Context c, int topDp, int bottomDp) {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-1, -2);
        p.setMargins(0, dp(c, topDp), 0, dp(c, bottomDp));
        return p;
    }

    private int dp(Context c, int value) {
        return Math.round(TypedValue.applyDimension(
                TypedValue.COMPLEX_UNIT_DIP,
                value,
                c.getResources().getDisplayMetrics()
        ));
    }

    private double parseSafeDouble(String raw, double fallback) {
        if (raw == null) return fallback;
        String cleaned = raw.trim().replace(",", ".");
        if (cleaned.isEmpty()) return fallback;
        try {
            double v = Double.parseDouble(cleaned);
            return Double.isFinite(v) ? v : fallback;
        } catch (Exception e) { return fallback; }
    }

    private String money(double value) {
        return String.format(Locale.US, "%.2f", value);
    }
}