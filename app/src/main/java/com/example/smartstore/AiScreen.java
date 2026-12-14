package com.example.smartstore;

import android.app.Activity;
import android.content.Context;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.view.WindowManager;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputMethodManager;
import android.widget.EditText;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.ListenerRegistration;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Date;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import static com.example.smartstore.UiKit.*;

@SuppressWarnings({"rawtypes", "unchecked"})
public class AiScreen {

    private final Activity a;
    private final FirebaseRepository repo;
    private final String storeName;
    private final String storeType;
    private final List chat;

    private final List products = new ArrayList();
    private final List sales = new ArrayList();
    private final List customers = new ArrayList();
    private String customerLines = "";
    private boolean busy = false;
    private boolean stopped = false;

    private LinearLayout chatBox;
    private ScrollView chatScroll;
    private ListenerRegistration pReg, sReg, cReg;

    public AiScreen(Activity activity, FirebaseRepository repo, String storeName,
                    String storeType, List chat) {
        this.a = activity;
        this.repo = repo;
        this.storeName = storeName;
        this.storeType = storeType;
        this.chat = chat;
    }

    public View createView() {
        a.getWindow().setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);

        LinearLayout root = new LinearLayout(a);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(BG);

        // Apply exact keyboard (IME) bottom inset so input bar ALWAYS sits above the keyboard
        ViewCompat.setOnApplyWindowInsetsListener(root, (v, windowInsets) -> {
            Insets ime = windowInsets.getInsets(WindowInsetsCompat.Type.ime());
            Insets sys = windowInsets.getInsets(WindowInsetsCompat.Type.systemBars());
            int bottomPad = Math.max(0, ime.bottom - sys.bottom);
            v.setPadding(0, 0, 0, bottomPad);
            if (ime.bottom > 0 && chatScroll != null) {
                chatScroll.post(() -> chatScroll.fullScroll(View.FOCUS_DOWN));
            }
            return windowInsets;
        });

        // Executive AI Header
        LinearLayout header = new LinearLayout(a);
        header.setOrientation(LinearLayout.HORIZONTAL);
        header.setGravity(Gravity.CENTER_VERTICAL);
        header.setPadding(dp(a, 16), dp(a, 12), dp(a, 12), dp(a, 12));
        header.setBackground(gradient(a, G_AI, 16));
        header.setElevation(dp(a, 3));

        TextView avatar = text(a, "✦", 18, 0xFFFFFFFF);
        avatar.setGravity(Gravity.CENTER);
        avatar.setBackground(rounded(a, 0x26FFFFFF, 12));
        header.addView(avatar, new LinearLayout.LayoutParams(dp(a, 38), dp(a, 38)));

        LinearLayout titles = new LinearLayout(a);
        titles.setOrientation(LinearLayout.VERTICAL);
        TextView t1 = text(a, "Store Intelligence", 15, 0xFFFFFFFF);
        t1.setTypeface(Typeface.DEFAULT_BOLD);
        TextView t2 = text(a, "Inventory, Profit & Credit Analytics", 11, 0xFFE2E8F0);
        t2.setPadding(0, dp(a, 1), 0, 0);
        titles.addView(t1);
        titles.addView(t2);
        LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(0, -2, 1);
        tlp.setMargins(dp(a, 12), 0, dp(a, 8), 0);
        header.addView(titles, tlp);

        TextView clear = text(a, "Reset", 12, 0xFFFFFFFF);
        clear.setTypeface(Typeface.DEFAULT_BOLD);
        clear.setGravity(Gravity.CENTER);
        clear.setPadding(dp(a, 10), dp(a, 6), dp(a, 10), dp(a, 6));
        clear.setBackground(ripple(a, 0x22FFFFFF, 0, 10));
        clear.setClickable(true);
        attachSpring(clear);
        clear.setOnClickListener(v -> {
            chat.clear();
            renderChat();
        });
        header.addView(clear);

        LinearLayout.LayoutParams hlp = new LinearLayout.LayoutParams(-1, -2);
        hlp.setMargins(dp(a, 14), dp(a, 8), dp(a, 14), dp(a, 4));
        root.addView(header, hlp);

        // Chat Messages Area
        chatScroll = new ScrollView(a);
        chatScroll.setVerticalScrollBarEnabled(false);
        chatBox = new LinearLayout(a);
        chatBox.setOrientation(LinearLayout.VERTICAL);
        chatBox.setPadding(dp(a, 14), dp(a, 6), dp(a, 14), dp(a, 10));
        chatScroll.addView(chatBox);
        root.addView(chatScroll, new LinearLayout.LayoutParams(-1, 0, 1));

        // Quick Analytical Prompts
        HorizontalScrollView hs = new HorizontalScrollView(a);
        hs.setHorizontalScrollBarEnabled(false);
        hs.setClipToPadding(false);
        LinearLayout chips = new LinearLayout(a);
        chips.setOrientation(LinearLayout.HORIZONTAL);
        chips.setPadding(dp(a, 14), dp(a, 4), dp(a, 14), dp(a, 6));

        addChip(chips, "Profit & Revenue", () -> send("Give me a summary of my sales, profit and credit."));
        addChip(chips, "Restock Priority", () -> send("Which products should I restock first?"));
        addChip(chips, "Pending Receivables", () -> send("Which customers owe me money?"));
        addChip(chips, "Top Margin Items", () -> send("Which products give me the most profit and which are slow?"));
        addChip(chips, "14-Day Forecast", () -> {
            if (busy) return;
            chat.add(new String[]{"user", "14-Day Demand Forecast"});
            chat.add(new String[]{"assistant", AiInsights.forecast(sales, products)});
            renderChat();
        });
        hs.addView(chips);
        root.addView(hs, new LinearLayout.LayoutParams(-1, -2));

        // Input Composer Bar
        LinearLayout bar = new LinearLayout(a);
        bar.setOrientation(LinearLayout.HORIZONTAL);
        bar.setGravity(Gravity.CENTER_VERTICAL);
        bar.setPadding(dp(a, 12), dp(a, 4), dp(a, 6), dp(a, 4));
        bar.setBackground(outlined(a, SURFACE, BORDER, 24));
        bar.setElevation(dp(a, 3));

        EditText input = new EditText(a);
        input.setHint("Ask in English, Roman Urdu, or Urdu...");
        input.setHintTextColor(MUTED);
        input.setTextColor(INK);
        input.setTextSize(15);
        input.setBackground(null);
        input.setMinHeight(dp(a, 44));
        input.setGravity(Gravity.CENTER_VERTICAL);
        input.setSingleLine(false);
        input.setMaxLines(3);
        input.setImeOptions(EditorInfo.IME_ACTION_SEND);
        input.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
        input.setPadding(dp(a, 4), dp(a, 8), dp(a, 8), dp(a, 8));

        input.setOnEditorActionListener((v, actionId, event) -> {
            if (actionId == EditorInfo.IME_ACTION_SEND) {
                String q = input.getText().toString().trim();
                if (!q.isEmpty()) {
                    input.setText("");
                    send(q);
                }
                return true;
            }
            return false;
        });

        bar.addView(input, new LinearLayout.LayoutParams(0, -2, 1));

        TextView sendBtn = text(a, "↑", 18, 0xFFFFFFFF);
        sendBtn.setTypeface(Typeface.DEFAULT_BOLD);
        sendBtn.setGravity(Gravity.CENTER);
        sendBtn.setBackground(ripple(a, ACCENT, 0, 20));
        sendBtn.setClickable(true);
        attachSpring(sendBtn);
        sendBtn.setOnClickListener(v -> {
            String q = input.getText().toString().trim();
            if (q.isEmpty()) return;
            input.setText("");
            InputMethodManager imm = (InputMethodManager) a.getSystemService(Context.INPUT_METHOD_SERVICE);
            if (imm != null) imm.hideSoftInputFromWindow(input.getWindowToken(), 0);
            send(q);
        });
        bar.addView(sendBtn, new LinearLayout.LayoutParams(dp(a, 40), dp(a, 40)));

        LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(-1, -2);
        blp.setMargins(dp(a, 14), 0, dp(a, 14), dp(a, 12));
        root.addView(bar, blp);

        renderChat();
        startListeners();
        return root;
    }

    private void addChip(LinearLayout parent, String label, Runnable action) {
        TextView t = text(a, label, 12, ACCENT);
        t.setTypeface(Typeface.DEFAULT_BOLD);
        t.setGravity(Gravity.CENTER);
        t.setPadding(dp(a, 14), dp(a, 8), dp(a, 14), dp(a, 8));
        t.setBackground(ripple(a, SURFACE, BORDER, 20));
        t.setClickable(true);
        attachSpring(t);
        t.setOnClickListener(v -> action.run());

        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-2, -2);
        lp.setMargins(0, 0, dp(a, 8), 0);
        parent.addView(t, lp);
    }

    private void renderChat() {
        if (chatBox == null || stopped) return;
        chatBox.removeAllViews();

        if (chat.isEmpty()) {
            chat.add(new String[]{"assistant",
                    "Connected to " + storeName + " live database.\n\n"
                            + "Ask any question in English, Roman Urdu, or Urdu regarding sales, profit margins, stock alerts, or pending customer credit."});
        }

        for (Object obj : chat) {
            String[] m = (String[]) obj;
            addBubble(m[1], "user".equals(m[0]));
        }
        if (busy) addBubble("Analyzing store records...", false);

        chatScroll.post(() -> chatScroll.fullScroll(View.FOCUS_DOWN));
    }

    private void addBubble(String message, boolean mine) {
        TextView bubble = new TextView(a);
        bubble.setText(message);
        bubble.setTextSize(14);
        bubble.setLineSpacing(dp(a, 2), 1.06f);
        bubble.setTextColor(mine ? 0xFFFFFFFF : INK);
        bubble.setTextIsSelectable(true);
        bubble.setPadding(dp(a, 14), dp(a, 11), dp(a, 14), dp(a, 11));

        float big = dp(a, 16), small = dp(a, 4);
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(mine ? ACCENT : SURFACE);
        if (!mine) bg.setStroke(dp(a, 1), BORDER);
        bg.setCornerRadii(mine
                ? new float[]{big, big, big, big, small, small, big, big}
                : new float[]{big, big, big, big, big, big, small, small});
        bubble.setBackground(bg);

        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-2, -2);
        lp.gravity = mine ? Gravity.END : Gravity.START;
        lp.setMargins(mine ? dp(a, 44) : 0, dp(a, 4), mine ? 0 : dp(a, 44), dp(a, 4));
        chatBox.addView(bubble, lp);
    }

    // ------------------------------------------------------------ HYBRID AI ENGINE

    private void send(String question) {
        if (busy) {
            Toast.makeText(a, "Please wait for the response", Toast.LENGTH_SHORT).show();
            return;
        }

        chat.add(new String[]{"user", question});

        List hist = new ArrayList(chat);
        while (!hist.isEmpty() && !"user".equals(((String[]) hist.get(0))[0])) hist.remove(0);
        while (hist.size() > 10) hist.remove(0);
        while (!hist.isEmpty() && !"user".equals(((String[]) hist.get(0))[0])) hist.remove(0);

        busy = true;
        renderChat();

        try {
            AiAssistant.ask(systemPrompt(), hist, (ok, reply) -> {
                busy = false;
                if (ok && reply != null && !reply.trim().isEmpty()) {
                    chat.add(new String[]{"assistant", reply.trim()});
                } else {
                    chat.add(new String[]{"assistant", generateSmartLocalAnswer(question)});
                }
                renderChat();
            });
        } catch (Exception ex) {
            busy = false;
            chat.add(new String[]{"assistant", generateSmartLocalAnswer(question)});
            renderChat();
        }
    }

    private boolean isRomanUrdu(String q) {
        String[] markers = {
                "mera", "meri", "mere", "kitna", "kitni", "kitne", "konsa", "konsi", "konse",
                "kya", "kia", "hai", "hain", "ho", "hua", "hui", "maal", "udhaar", "udhar",
                "munafa", "bachat", "bikri", "kam", "zyada", "ziada", "batao", "btao", "dikhao",
                "khatam", "paisa", "paise", "raqam", "grahak", "customer", "lena", "dena", "mujhe"
        };
        String padded = " " + q.replaceAll("[^a-zA-Z0-9 ]", " ") + " ";
        int hits = 0;
        for (String m : markers) {
            if (padded.contains(" " + m + " ")) hits++;
        }
        return hits >= 1;
    }

    private String generateSmartLocalAnswer(String rawQuestion) {
        String q = rawQuestion.toLowerCase(Locale.ROOT);
        boolean roman = isRomanUrdu(q);

        double revenue = 0, profit = 0, paid = 0, credit = 0;
        Map perProduct = new LinkedHashMap();

        for (Object obj : sales) {
            Map row = (Map) obj;
            double qty = FirebaseRepository.number(row.get("quantity"));
            double unitPrice = FirebaseRepository.number(row.get("unitPrice"));
            double unitCost = FirebaseRepository.number(row.get("unitCost"));
            double total = row.containsKey("total") ? FirebaseRepository.number(row.get("total")) : qty * unitPrice;
            double gp = row.containsKey("grossProfit") ? FirebaseRepository.number(row.get("grossProfit")) : qty * (unitPrice - unitCost);
            double p = FirebaseRepository.number(row.get("paid"));
            double cr = row.containsKey("credit") ? FirebaseRepository.number(row.get("credit")) : Math.max(0, total - p);

            revenue += total;
            profit += gp;
            paid += p;
            credit += cr;

            String name = row.get("productName") == null ? "Unknown" : String.valueOf(row.get("productName"));
            double[] agg = (double[]) perProduct.get(name);
            if (agg == null) {
                agg = new double[3];
                perProduct.put(name, agg);
            }
            agg[0] += qty;
            agg[1] += total;
            agg[2] += gp;
        }

        if (q.contains("stock") || q.contains("restock") || q.contains("low") || q.contains("maal") || q.contains("khatam") || q.contains("kam")) {
            if (products.isEmpty()) {
                return roman ? "Abhi inventory mein koi product add nahi hai." : "No products found in inventory.";
            }
            List lowItems = new ArrayList();
            for (Object obj : products) {
                StoreModels.Product p = (StoreModels.Product) obj;
                if (p.quantity <= p.lowStockThreshold) lowItems.add(p);
            }
            if (lowItems.isEmpty()) {
                return roman
                        ? "Sab " + products.size() + " items ka stock bilkul theek hai, koi item khatam nahi ho raha."
                        : "All " + products.size() + " inventory items are above their low-stock alert thresholds.";
            }
            StringBuilder sb = new StringBuilder(roman ? "In items ka stock kam ho gaya hai (Restock Zaroori):\n\n" : "Priority Restock List:\n\n");
            for (Object obj : lowItems) {
                StoreModels.Product p = (StoreModels.Product) obj;
                sb.append("• ").append(p.name).append(" — ")
                        .append(roman ? "Baqi stock: " + p.quantity + " (Alert limit: " + p.lowStockThreshold + ")\n"
                                : p.quantity + " units remaining (Alert limit: " + p.lowStockThreshold + ")\n");
            }
            return sb.toString().trim();
        }

        if (q.contains("udhaar") || q.contains("udhar") || q.contains("credit") || q.contains("owe") || q.contains("customer") || q.contains("receivable") || q.contains("lena")) {
            StringBuilder sb = new StringBuilder();
            int debtors = 0;
            for (Object obj : customers) {
                Map c = (Map) obj;
                double bal = FirebaseRepository.number(c.get("balance"));
                if (bal > 0) {
                    debtors++;
                    sb.append("• ").append(c.get("name")).append(": ").append(fmt(bal)).append("\n");
                }
            }
            if (debtors == 0) {
                return roman ? "Kisi customer par koi udhaar baqi nahi hai." : "No pending customer balances. All accounts are settled.";
            }
            return (roman
                    ? "Baqi Udhaar (" + debtors + " customers • Kul Raqam: " + fmt(credit) + "):\n\n"
                    : "Pending Receivables (" + debtors + " accounts • Total: " + fmt(credit) + "):\n\n") + sb.toString().trim();
        }

        if (q.contains("best") || q.contains("top") || q.contains("slow") || q.contains("seller") || q.contains("margin") || q.contains("zyada") || q.contains("ziada")) {
            if (perProduct.isEmpty()) {
                return roman ? "Abhi tak koi sale record nahi hui." : "No sales transactions recorded yet to rank product performance.";
            }
            List keys = new ArrayList(perProduct.keySet());
            Collections.sort(keys, (x, y) -> Double.compare(((double[]) perProduct.get(y))[2], ((double[]) perProduct.get(x))[2]));

            StringBuilder sb = new StringBuilder(roman ? "Sab Se Zyada Munafa Dene Wale Products:\n\n" : "Top Performing Products by Gross Profit:\n\n");
            int limit = Math.min(5, keys.size());
            for (int i = 0; i < limit; i++) {
                String k = String.valueOf(keys.get(i));
                double[] val = (double[]) perProduct.get(k);
                sb.append("• ").append(k)
                        .append(roman ? " — Farokht: " + (long) val[0] + " | Munafa: " + fmt(val[2]) + "\n"
                                : " — Units Sold: " + (long) val[0] + " | Profit: " + fmt(val[2]) + "\n");
            }
            return sb.toString().trim();
        }

        if (roman) {
            return storeName + " — Karobari Khulasa:\n\n"
                    + "• Kul Products: " + products.size() + "\n"
                    + "• Kul Sales: " + sales.size() + "\n"
                    + "• Kul Bikri (Revenue): " + fmt(revenue) + "\n"
                    + "• Wasool Shuda Raqam: " + fmt(paid) + "\n"
                    + "• Baqi Udhaar: " + fmt(credit) + "\n"
                    + "• Kul Munafa (Gross Profit): " + fmt(profit);
        }

        return storeName + " — Executive Financial Summary:\n\n"
                + "• Active SKUs: " + products.size() + "\n"
                + "• Completed Sales: " + sales.size() + "\n"
                + "• Total Revenue: " + fmt(revenue) + "\n"
                + "• Cash Collected: " + fmt(paid) + "\n"
                + "• Pending Receivables: " + fmt(credit) + "\n"
                + "• Gross Profit: " + fmt(profit);
    }

    private String systemPrompt() {
        return "You are an executive business analyst for \"" + storeName + "\" (" + storeType + "). "
                + "Today is " + new Date() + ". "
                + "CRITICAL LANGUAGE RULE: Always detect the exact language and script of the user's latest message and reply in that EXACT same language and script:\n"
                + "- If the user writes in Roman Urdu (Urdu written in English alphabet, e.g., 'mera munafa kitna hai'), reply strictly in clean, professional Roman Urdu.\n"
                + "- If the user writes in Urdu script (اردو), reply strictly in Urdu script.\n"
                + "- If the user writes in English, reply strictly in professional English.\n"
                + "Use ONLY the store data below. Keep answers concise, accurate, and use '•' for bullet points.\n\n"
                + "STORE DATA:\n" + buildContext();
    }

    // ------------------------------------------------------------ LIVE DATA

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
                Map row = d.getData();
                if (row != null) sales.add(row);
            }
        });

        cReg = repo.listenCustomers((snap, e) -> {
            if (e != null || snap == null) return;
            customers.clear();
            StringBuilder sb = new StringBuilder();
            for (DocumentSnapshot d : snap.getDocuments()) {
                Map m = d.getData();
                if (m != null) customers.add(m);
                String n = d.getString("name");
                sb.append("- ").append(n == null ? "Unknown" : n)
                        .append(" | owes ").append(fmt(FirebaseRepository.number(d.get("balance")))).append("\n");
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
        for (Object obj : products) {
            StoreModels.Product p = (StoreModels.Product) obj;
            sb.append("- ").append(p.name).append(" | stock ").append(p.quantity)
                    .append(" | low-limit ").append(p.lowStockThreshold)
                    .append(" | cost ").append(fmt(p.costPrice))
                    .append(" | price ").append(fmt(p.salePrice)).append("\n");
        }
        sb.append("\nCUSTOMERS:\n").append(customerLines.isEmpty() ? "(none)\n" : customerLines);
        return sb.toString();
    }

    private static String fmt(double v) {
        return String.format(Locale.US, "%.2f", v);
    }
}