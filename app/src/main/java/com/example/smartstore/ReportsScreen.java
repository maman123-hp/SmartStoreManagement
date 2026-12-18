package com.example.smartstore;

import android.content.Context;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.PopupMenu;
import android.widget.TextView;

import androidx.appcompat.app.AlertDialog;

import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.ListenerRegistration;

import java.util.Locale;
import java.util.Map;

@SuppressWarnings({"rawtypes", "unchecked"})
public class ReportsScreen {

    private static final int BG = 0xFFF8FAFC;
    private static final int SURFACE = 0xFFFFFFFF;
    private static final int BORDER = 0xFFE2E8F0;
    private static final int INK = 0xFF0F172A;
    private static final int SUB_INK = 0xFF334155;
    private static final int MUTED = 0xFF64748B;
    private static final int ACCENT = 0xFF4F46E5;
    private static final int SUCCESS = 0xFF16A34A;
    private static final int SUCCESS_SOFT = 0xFFDCFCE7;
    private static final int WARNING = 0xFFD97706;
    private static final int WARNING_SOFT = 0xFFFEF3C7;
    private static final int DANGER = 0xFFDC2626;
    private static final int INFO = 0xFF0284C7;

    public interface Callback {
        void onOpenReceipt(DocumentSnapshot sale);
        void onTap(View v, Runnable action);
        void onVibrate(View v);
        void onMsg(String message);
    }

    private final Context ctx;
    private final FirebaseRepository repo;
    private final Callback callback;
    private String salesFilter = "ALL";
    private ListenerRegistration salesRegistration;

    public ReportsScreen(Context ctx, FirebaseRepository repo, Callback callback) {
        this.ctx = ctx;
        this.repo = repo;
        this.callback = callback;
    }

    public ListenerRegistration renderInto(LinearLayout content) {
        salesFilter = "ALL";

        LinearLayout metrics = new LinearLayout(ctx);
        metrics.setOrientation(LinearLayout.VERTICAL);
        content.addView(metrics, new LinearLayout.LayoutParams(-1, -2));

        sectionHeader(content, "TRANSACTION HISTORY");

        LinearLayout filters = new LinearLayout(ctx);
        filters.setOrientation(LinearLayout.HORIZONTAL);
        filters.setPadding(0, dp(ctx, 2), 0, dp(ctx, 10));
        TextView fAll = filterTab("All", true);
        TextView fPaid = filterTab("Paid", false);
        TextView fCred = filterTab("Credit", false);
        filters.addView(fAll);
        filters.addView(fPaid);
        filters.addView(fCred);
        content.addView(filters);

        LinearLayout salesList = new LinearLayout(ctx);
        salesList.setOrientation(LinearLayout.VERTICAL);
        content.addView(salesList, new LinearLayout.LayoutParams(-1, -2));

        Runnable[] rerender = new Runnable[1];
        callback.onTap(fAll, () -> {
            salesFilter = "ALL";
            styleFilterTab(fAll, true);
            styleFilterTab(fPaid, false);
            styleFilterTab(fCred, false);
            if (rerender[0] != null) rerender[0].run();
        });
        callback.onTap(fPaid, () -> {
            salesFilter = "PAID";
            styleFilterTab(fAll, false);
            styleFilterTab(fPaid, true);
            styleFilterTab(fCred, false);
            if (rerender[0] != null) rerender[0].run();
        });
        callback.onTap(fCred, () -> {
            salesFilter = "CREDIT";
            styleFilterTab(fAll, false);
            styleFilterTab(fPaid, false);
            styleFilterTab(fCred, true);
            if (rerender[0] != null) rerender[0].run();
        });

        salesRegistration = repo.listenSales((snap, e) -> {
            if (e != null) {
                callback.onMsg("Error: " + e.getMessage());
                return;
            }
            rerender[0] = () -> {
                double revenue = 0, profit = 0, paid = 0, credit = 0;
                int count = 0, shown = 0;
                metrics.removeAllViews();
                salesList.removeAllViews();

                if (snap != null) {
                    for (DocumentSnapshot d : snap.getDocuments()) {
                        Map row = d.getData();
                        if (row == null) continue;
                        double qty = FirebaseRepository.number(row.get("quantity"));
                        double unitPrice = FirebaseRepository.number(row.get("unitPrice"));
                        double unitCost = FirebaseRepository.number(row.get("unitCost"));
                        double saleTotal = row.containsKey("total")
                                ? FirebaseRepository.number(row.get("total")) : qty * unitPrice;
                        double saleProfit = row.containsKey("grossProfit")
                                ? FirebaseRepository.number(row.get("grossProfit")) : qty * (unitPrice - unitCost);
                        double salePaid = FirebaseRepository.number(row.get("paid"));
                        double saleCredit = row.containsKey("credit")
                                ? FirebaseRepository.number(row.get("credit")) : Math.max(0, saleTotal - salePaid);
                        if (saleCredit < 0.005d) saleCredit = 0d;

                        revenue += saleTotal;
                        profit += saleProfit;
                        paid += salePaid;
                        credit += saleCredit;
                        count++;

                        if ("PAID".equals(salesFilter) && saleCredit > 0) continue;
                        if ("CREDIT".equals(salesFilter) && saleCredit <= 0) continue;
                        shown++;

                        String productName = row.get("productName") == null
                                ? "Unknown" : String.valueOf(row.get("productName"));
                        LinearLayout c = card(ctx);
                        callback.onTap(c, () -> callback.onOpenReceipt(d));

                        LinearLayout top = new LinearLayout(ctx);
                        top.setOrientation(LinearLayout.HORIZONTAL);
                        top.setGravity(Gravity.CENTER_VERTICAL);
                        TextView pTitle = text(ctx, productName + " (×" + qtyText(qty) + ")", 15, INK);
                        pTitle.setTypeface(Typeface.DEFAULT_BOLD);
                        top.addView(pTitle, new LinearLayout.LayoutParams(0, -2, 1));
                        top.addView(saleCredit > 0
                                ? badge(ctx, "DUE: " + money(saleCredit), WARNING, WARNING_SOFT)
                                : badge(ctx, "PAID", SUCCESS, SUCCESS_SOFT));

                        TextView menuBtn = text(ctx, "⋮", 22, MUTED);
                        menuBtn.setGravity(Gravity.CENTER);
                        callback.onTap(menuBtn, () -> showSaleOptionsMenu(menuBtn, d));
                        top.addView(menuBtn, new LinearLayout.LayoutParams(dp(ctx, 34), dp(ctx, 34)));
                        c.addView(top);

                        LinearLayout breakdown = new LinearLayout(ctx);
                        breakdown.setOrientation(LinearLayout.HORIZONTAL);
                        breakdown.setPadding(dp(ctx, 12), dp(ctx, 8), dp(ctx, 12), dp(ctx, 8));
                        breakdown.setBackground(rounded(ctx, BG, 10));
                        TextView t1 = text(ctx, "Bill: " + money(saleTotal) + "  |  Paid: " + money(salePaid), 12, INK);
                        t1.setTypeface(Typeface.DEFAULT_BOLD);
                        breakdown.addView(t1, new LinearLayout.LayoutParams(0, -2, 1));
                        TextView t2 = text(ctx, "Profit: +" + money(saleProfit), 12, SUCCESS);
                        t2.setTypeface(Typeface.DEFAULT_BOLD);
                        breakdown.addView(t2);
                        c.addView(breakdown, lp(ctx, 8, 0));

                        salesList.addView(c, lp(ctx, 0, 10));
                    }
                }

                LinearLayout r1 = new LinearLayout(ctx);
                r1.setOrientation(LinearLayout.HORIZONTAL);
                r1.addView(kpiBox("REVENUE", money(revenue), count + " sales", ACCENT), gridLeftLp());
                r1.addView(kpiBox("GROSS PROFIT", money(profit), "Net margin", SUCCESS), gridRightLp());
                metrics.addView(r1);

                LinearLayout r2 = new LinearLayout(ctx);
                r2.setOrientation(LinearLayout.HORIZONTAL);
                r2.addView(kpiBox("CASH RECEIVED", money(paid), "Settled", INFO), gridLeftLp());
                r2.addView(kpiBox("PENDING CREDIT", money(credit), "Receivables", DANGER), gridRightLp());
                metrics.addView(r2, lp(ctx, 10, 6));

                if (shown == 0) salesList.addView(emptyState("No transactions in this category."));
            };
            rerender[0].run();
        });

        return salesRegistration;
    }

    private void showSaleOptionsMenu(View anchor, DocumentSnapshot sale) {
        PopupMenu menu = new PopupMenu(ctx, anchor);
        menu.getMenu().add("View Receipt");
        menu.getMenu().add("Delete");
        menu.getMenu().add("Cancel");
        menu.setOnMenuItemClickListener(item -> {
            callback.onVibrate(anchor);
            String choice = item.getTitle().toString();
            if ("View Receipt".equals(choice)) callback.onOpenReceipt(sale);
            else if ("Delete".equals(choice)) confirmDeleteSale(sale);
            return true;
        });
        menu.show();
    }

    private void confirmDeleteSale(DocumentSnapshot sale) {
        Map row = sale.getData();
        double total = row == null ? 0 : (row.containsKey("total")
                                          ? FirebaseRepository.number(row.get("total"))
                                          : FirebaseRepository.number(row.get("quantity")) * FirebaseRepository.number(row.get("unitPrice")));
        double creditValue = row == null ? 0 : (row.containsKey("credit")
                                                ? FirebaseRepository.number(row.get("credit"))
                                                : Math.max(0, total - FirebaseRepository.number(row.get("paid"))));

        if (creditValue > 0.005d) {
            new AlertDialog.Builder(ctx)
                    .setTitle("Cannot Delete Receipt")
                    .setMessage("A balance of " + money(creditValue) + " is still unpaid on this receipt.")
                    .setPositiveButton("OK", null)
                    .show();
            return;
        }
        String name = row == null || row.get("productName") == null ? "this receipt" : String.valueOf(row.get("productName"));
        new AlertDialog.Builder(ctx)
                .setTitle("Delete Receipt")
                .setMessage("Delete \"" + name + "\" receipt? Sold stock will remain deducted.")
                .setPositiveButton("Delete", (d, w) -> sale.getReference().delete()
                        .addOnSuccessListener(x -> callback.onMsg("Receipt deleted"))
                        .addOnFailureListener(err -> callback.onMsg("Failed")))
                .setNegativeButton("Cancel", null)
                .show();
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

    private TextView filterTab(String label, boolean active) {
        TextView t = text(ctx, label, 12, active ? SURFACE : SUB_INK);
        t.setTypeface(Typeface.DEFAULT_BOLD);
        t.setPadding(dp(ctx, 16), dp(ctx, 8), dp(ctx, 16), dp(ctx, 8));
        t.setClickable(true);
        styleFilterTab(t, active);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-2, -2);
        lp.setMargins(0, 0, dp(ctx, 8), 0);
        t.setLayoutParams(lp);
        return t;
    }

    private void styleFilterTab(TextView t, boolean active) {
        t.setTextColor(active ? SURFACE : SUB_INK);
        t.setBackground(active ? rounded(ctx, ACCENT, 20) : outlined(ctx, SURFACE, BORDER, 20));
    }

    private LinearLayout kpiBox(String label, String value, String sub, int accent) {
        LinearLayout box = card(ctx);
        TextView l = text(ctx, label, 10, MUTED);
        l.setTypeface(Typeface.DEFAULT_BOLD);
        l.setLetterSpacing(0.06f);
        box.addView(l);
        TextView v = text(ctx, value, 20, accent);
        v.setTypeface(Typeface.DEFAULT_BOLD);
        v.setPadding(0, dp(ctx, 4), 0, dp(ctx, 2));
        box.addView(v);
        box.addView(text(ctx, sub, 11, MUTED));
        return box;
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

    private LinearLayout.LayoutParams gridLeftLp() {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, -2, 1);
        lp.setMargins(0, 0, dp(ctx, 5), 0);
        return lp;
    }

    private LinearLayout.LayoutParams gridRightLp() {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, -2, 1);
        lp.setMargins(dp(ctx, 5), 0, 0, 0);
        return lp;
    }

    private String qtyText(double q) {
        return q == Math.floor(q) ? String.valueOf((long) q) : money(q);
    }

    private String money(double value) {
        return String.format(Locale.US, "%.2f", value);
    }

    private int dp(Context c, int value) {
        return Math.round(TypedValue.applyDimension(
                TypedValue.COMPLEX_UNIT_DIP,
                value,
                c.getResources().getDisplayMetrics()
        ));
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
}