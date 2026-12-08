package com.example.smartstore;

import android.app.Activity;
import android.graphics.drawable.GradientDrawable;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.widget.EditText;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.ListenerRegistration;

import java.util.ArrayList;
import java.util.Date;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import static com.example.smartstore.UiKit.*;

/**
 * Self-contained AI assistant screen. It loads its own store data,
 * builds the chat UI and talks to AiAssistant. Call stop() when leaving.
 */
public class AiScreen {

    private final Activity a;
    private final FirebaseRepository repo;
    private final String storeName;
    private final String storeType;
    private final List<String[]> chat;   // owned by MainActivity so chat survives tab changes

    private final List<StoreModels.Product> products = new ArrayList<>();
    private final List<Map<String, Object>> sales = new ArrayList<>();
    private String customerLines = "";
    private boolean busy = false;
    private boolean stopped = false;

    private LinearLayout chatBox;
    private ScrollView chatScroll;
    private ListenerRegistration pReg, sReg, cReg;

    public AiScreen(Activity activity, FirebaseRepository repo, String storeName,
                    String storeType, List<String[]> chat) {
        this.a = activity;
        this.repo = repo;
        this.storeName = storeName;
        this.storeType = storeType;
        this.chat = chat;
    }

    // ------------------------------------------------------------ UI

    public View createView() {
        LinearLayout root = new LinearLayout(a);
        root.setOrientation(LinearLayout.VERTICAL);

        // header card
        LinearLayout header = new LinearLayout(a);
        header.setOrientation(LinearLayout.HORIZONTAL);
        header.setGravity(Gravity.CENTER_VERTICAL);
        header.setPadding(dp(a, 14), dp(a, 12), dp(a, 8), dp(a, 12));
        header.setBackground(gradient(a, G_AI, 20));
        header.setElevation(dp(a, 3));

        TextView avatar = text(a, "✦", 20, 0xFFFFFFFF);
        avatar.setGravity(Gravity.CENTER);
        avatar.setBackground(rounded(a, 0x33FFFFFF, 14));
        header.addView(avatar, new LinearLayout.LayoutParams(dp(a, 42), dp(a, 42)));

        LinearLayout titles = new LinearLayout(a);
        titles.setOrientation(LinearLayout.VERTICAL);
        TextView t1 = text(a, "Smart AI Assistant", 16, 0xFFFFFFFF);
        t1.setTypeface(null, 1);
        t1.setPadding(0, 0, 0, 0);
        TextView t2 = text(a, "Stock, sales, profit & udhaar insights", 12, 0xDDFFFFFF);
        t2.setPadding(0, dp(a, 2), 0, 0);
        titles.addView(t1);
        titles.addView(t2);
        LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(0, -2, 1);
        tlp.setMargins(dp(a, 12), 0, dp(a, 8), 0);
        header.addView(titles, tlp);

        TextView clear = text(a, "🗑", 18, 0xFFFFFFFF);
        clear.setGravity(Gravity.CENTER);
        clear.setOnClickListener(v -> {
            chat.clear();
            renderChat();
        });
        header.addView(clear, new LinearLayout.LayoutParams(dp(a, 42), dp(a, 42)));

        LinearLayout.LayoutParams hlp = new LinearLayout.LayoutParams(-1, -2);
        hlp.setMargins(dp(a, 2), dp(a, 8), dp(a, 2), dp(a, 6));
        root.addView(header, hlp);

        // messages
        chatScroll = new ScrollView(a);
        chatScroll.setVerticalScrollBarEnabled(false);
        chatBox = new LinearLayout(a);
        chatBox.setOrientation(LinearLayout.VERTICAL);
        chatBox.setPadding(dp(a, 2), dp(a, 4), dp(a, 2), dp(a, 8));
        chatScroll.addView(chatBox);
        root.addView(chatScroll, new LinearLayout.LayoutParams(-1, 0, 1));

        // quick prompts
        HorizontalScrollView hs = new HorizontalScrollView(a);
        hs.setHorizontalScrollBarEnabled(false);
        LinearLayout chips = new LinearLayout(a);
        chips.setOrientation(LinearLayout.HORIZONTAL);
        chips.setPadding(0, dp(a, 4), 0, dp(a, 6));

        addChip(chips, "📦 Stock forecast", () -> {
            if (busy) return;
            chat.add(new String[]{"user", "Stock forecast"});
            chat.add(new String[]{"assistant",
                    AiInsights.forecast(sales, products) + "\n\n(Basic average-based forecast)"});
            renderChat();
        });
        addChip(chips, "⚠ Restock list", () ->
                send("Which products should I restock first and why?"));
        addChip(chips, "💰 Profit summary", () ->
                send("Give me a short summary of my sales, profit and credit."));
        addChip(chips, "👥 Udhaar list", () ->
                send("Which customers owe me money? List them with amounts."));
        addChip(chips, "🏆 Best sellers", () ->
                send("Which products give me the most profit and which are slow sellers?"));
        hs.addView(chips);
        root.addView(hs, new LinearLayout.LayoutParams(-1, -2));

        // input bar
        LinearLayout bar = new LinearLayout(a);
        bar.setOrientation(LinearLayout.HORIZONTAL);
        bar.setGravity(Gravity.CENTER_VERTICAL);
        bar.setPadding(dp(a, 6), dp(a, 4), dp(a, 6), dp(a, 4));
        GradientDrawable barBg = rounded(a, 0xFFFFFFFF, 28);
        barBg.setStroke(dp(a, 1), 0xFFE0D4F2);
        bar.setBackground(barBg);

        EditText input = new EditText(a);
        input.setHint("Ask about your store...");
        input.setHintTextColor(0xFF9AA5B5);
        input.setTextColor(INK);
        input.setTextSize(15);
        input.setBackground(null);
        input.setMaxLines(3);
        input.setInputType(InputType.TYPE_CLASS_TEXT
                | InputType.TYPE_TEXT_FLAG_MULTI_LINE
                | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
        input.setPadding(dp(a, 12), dp(a, 8), dp(a, 8), dp(a, 8));
        bar.addView(input, new LinearLayout.LayoutParams(0, -2, 1));

        TextView sendBtn = text(a, "➤", 18, 0xFFFFFFFF);
        sendBtn.setGravity(Gravity.CENTER);
        GradientDrawable sbg = new GradientDrawable();
        sbg.setShape(GradientDrawable.OVAL);
        sbg.setColor(ACCENT);
        sendBtn.setBackground(sbg);
        sendBtn.setOnClickListener(v -> {
            String q = input.getText().toString().trim();
            if (q.isEmpty()) return;
            input.setText("");
            send(q);
        });
        bar.addView(sendBtn, new LinearLayout.LayoutParams(dp(a, 44), dp(a, 44)));

        LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(-1, -2);
        blp.setMargins(dp(a, 2), 0, dp(a, 2), dp(a, 4));
        root.addView(bar, blp);

        renderChat();
        startListeners();
        return root;
    }

    private void addChip(LinearLayout parent, String label, Runnable action) {
        TextView t = text(a, label, 13, ACCENT);
        t.setTypeface(null, 1);
        t.setGravity(Gravity.CENTER);
        t.setPadding(dp(a, 14), dp(a, 8), dp(a, 14), dp(a, 8));
        GradientDrawable bg = rounded(a, 0xFFFFFFFF, 20);
        bg.setStroke(dp(a, 1), 0xFFE9C6F0);
        t.setBackground(bg);
        t.setOnClickListener(v -> action.run());
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-2, -2);
        lp.setMargins(dp(a, 2), 0, dp(a, 8), 0);
        parent.addView(t, lp);
    }

    private void renderChat() {
        if (chatBox == null || stopped) return;
        chatBox.removeAllViews();

        if (chat.isEmpty()) {
            chat.add(new String[]{"assistant",
                    "Assalam o Alaikum! 👋 Main aap ka Smart Store AI assistant hoon.\n\n"
                            + "Stock, sales, profit ya udhaar ke baare mein kuch bhi poochein, "
                            + "ya neeche diye buttons use karein."});
        }

        for (String[] m : chat) addBubble(m[1], "user".equals(m[0]));
        if (busy) addBubble("● ● ●  Thinking...", false);

        chatScroll.post(() -> chatScroll.fullScroll(View.FOCUS_DOWN));
    }

    private void addBubble(String message, boolean mine) {
        TextView bubble = new TextView(a);
        bubble.setText(message);
        bubble.setTextSize(15);
        bubble.setTextColor(mine ? 0xFFFFFFFF : INK);
        bubble.setTextIsSelectable(true);
        bubble.setPadding(dp(a, 14), dp(a, 10), dp(a, 14), dp(a, 10));

        float big = dp(a, 18), small = dp(a, 4);
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(mine ? ACCENT : 0xFFFFFFFF);
        // order: top-left, top-right, bottom-right, bottom-left (x,y pairs)
        bg.setCornerRadii(mine
                ? new float[]{big, big, big, big, small, small, big, big}
                : new float[]{big, big, big, big, big, big, small, small});
        bubble.setBackground(bg);
        bubble.setElevation(dp(a, 1));

        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-2, -2);
        lp.gravity = mine ? Gravity.END : Gravity.START;
        lp.setMargins(mine ? dp(a, 48) : dp(a, 2), dp(a, 4), mine ? dp(a, 2) : dp(a, 48), dp(a, 4));
        chatBox.addView(bubble, lp);
    }

    // ------------------------------------------------------------ SENDING

    private void send(String question) {
        if (busy) {
            Toast.makeText(a, "Please wait for the previous answer", Toast.LENGTH_SHORT).show();
            return;
        }

        chat.add(new String[]{"user", question});

        List<String[]> hist = new ArrayList<>(chat);
        while (!hist.isEmpty() && !"user".equals(hist.get(0)[0])) hist.remove(0);
        while (hist.size() > 12) hist.remove(0);
        while (!hist.isEmpty() && !"user".equals(hist.get(0)[0])) hist.remove(0);

        busy = true;
        renderChat();

        AiAssistant.ask(systemPrompt(), hist, (ok, reply) -> {
            busy = false;
            chat.add(new String[]{"assistant", ok ? reply : "❌ " + reply});
            renderChat();
        });
    }

    private String systemPrompt() {
        return "You are the AI assistant inside the Smart Store app, helping the owner of a "
                + storeType + " store called \"" + storeName + "\". Today is " + new Date() + ". "
                + "Answer using ONLY the store data below; if the data is not enough, say so "
                + "and never invent numbers. Reply in the same language the user writes "
                + "(Urdu, Roman Urdu or English). Be short and practical. "
                + "Use plain text only: no markdown, no asterisks, no # headings; "
                + "use '•' for lists. Amounts are in the store's own currency.\n\n"
                + "STORE DATA:\n" + buildContext();
    }

    // ------------------------------------------------------------ DATA

    private void startListeners() {
        pReg = repo.listenProducts((snap, e) -> {
            if (e != null || snap == null) return;
            products.clear();
            for (DocumentSnapshot d : snap.getDocuments()) {
                StoreModels.Product p = d.toObject(StoreModels.Product.class);
                if (p != null) {
                    p.id = d.getId();
                    products.add(p);
                }
            }
        });

        sReg = repo.listenSales((snap, e) -> {
            if (e != null || snap == null) return;
            sales.clear();
            for (DocumentSnapshot d : snap.getDocuments()) {
                Map<String, Object> row = d.getData();
                if (row != null) sales.add(row);
            }
        });

        cReg = repo.listenCustomers((snap, e) -> {
            if (e != null || snap == null) return;
            StringBuilder sb = new StringBuilder();
            for (DocumentSnapshot d : snap.getDocuments()) {
                String n = d.getString("name");
                sb.append("- ").append(n == null ? "Unknown" : n)
                        .append(" | owes ")
                        .append(fmt(FirebaseRepository.number(d.get("balance"))))
                        .append("\n");
            }
            customerLines = sb.toString();
        });
    }

    public void stop() {
        stopped = true;
        if (pReg != null) { pReg.remove(); pReg = null; }
        if (sReg != null) { sReg.remove(); sReg = null; }
        if (cReg != null) { cReg.remove(); cReg = null; }
    }

    private String buildContext() {
        StringBuilder sb = new StringBuilder();

        sb.append("PRODUCTS (").append(products.size()).append("):\n");
        for (StoreModels.Product p : products) {
            sb.append("- ").append(p.name)
                    .append(" | category ").append(p.category)
                    .append(" | stock ").append(p.quantity)
                    .append(" | low-stock limit ").append(p.lowStockThreshold)
                    .append(" | cost ").append(fmt(p.costPrice))
                    .append(" | price ").append(fmt(p.salePrice))
                    .append("\n");
        }

        double revenue = 0, profit = 0, credit = 0;
        Map<String, double[]> perProduct = new LinkedHashMap<>(); // {qty, revenue, profit}

        for (Map<String, Object> row : sales) {
            double qty = FirebaseRepository.number(row.get("quantity"));
            double unitPrice = FirebaseRepository.number(row.get("unitPrice"));
            double unitCost = FirebaseRepository.number(row.get("unitCost"));
            double total = row.containsKey("total")
                    ? FirebaseRepository.number(row.get("total")) : qty * unitPrice;
            double gp = row.containsKey("grossProfit")
                    ? FirebaseRepository.number(row.get("grossProfit")) : qty * (unitPrice - unitCost);
            double paid = FirebaseRepository.number(row.get("paid"));
            double cr = row.containsKey("credit")
                    ? FirebaseRepository.number(row.get("credit")) : Math.max(0, total - paid);

            revenue += total;
            profit += gp;
            credit += cr;

            String name = row.get("productName") == null
                    ? "Unknown" : String.valueOf(row.get("productName"));
            double[] agg = perProduct.get(name);
            if (agg == null) {
                agg = new double[3];
                perProduct.put(name, agg);
            }
            agg[0] += qty;
            agg[1] += total;
            agg[2] += gp;
        }

        sb.append("\nSALES SUMMARY: ").append(sales.size()).append(" sales, revenue ")
                .append(fmt(revenue)).append(", gross profit ").append(fmt(profit))
                .append(", outstanding credit ").append(fmt(credit)).append("\n");

        sb.append("SALES PER PRODUCT (all time):\n");
        for (Map.Entry<String, double[]> e : perProduct.entrySet()) {
            double[] v = e.getValue();
            sb.append("- ").append(e.getKey())
                    .append(" | sold ").append(fmt(v[0]))
                    .append(" | revenue ").append(fmt(v[1]))
                    .append(" | profit ").append(fmt(v[2])).append("\n");
        }

        sb.append("\nCUSTOMERS:\n").append(customerLines.isEmpty() ? "(none)\n" : customerLines);
        return sb.toString();
    }

    private static String fmt(double v) {
        return String.format(Locale.US, "%.2f", v);
    }
}
