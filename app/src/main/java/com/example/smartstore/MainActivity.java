package com.example.smartstore;

import android.content.res.ColorStateList;
import android.os.Bundle;
import android.text.InputType;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.View;
import android.graphics.drawable.GradientDrawable;
import android.widget.*;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;

import com.google.android.material.button.MaterialButton;
import com.google.firebase.auth.EmailAuthProvider;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.DocumentReference;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.ListenerRegistration;
import com.google.firebase.firestore.QuerySnapshot;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.FieldValue;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public class MainActivity extends AppCompatActivity {

    // ---------- THEME ----------
    private static final int BG = 0xFFF5F0FF;          // soft lavender background
    private static final int INK = 0xFF14233B;
    private static final int MUTED = 0xFF64748B;
    private static final int ACCENT = 0xFFC026D3;      // magenta
    private static final int ACCENT_SOFT = 0xFFFBE8F8;
    private static final int DANGER = 0xFFDC2626;
    private static final int DANGER_SOFT = 0xFFFEECEF;
    private static final int DIVIDER = 0xFFF1E9FA;
    private static final int[] G_PURPLE = {0xFFB58CF2, 0xFFF9B28F};
    private static final int[] G_ORANGE = {0xFFF59E8B, 0xFFFCC79A};
    private static final int[] G_TEAL = {0xFF7FB8C4, 0xFF8FD1A8};
    private static final int[] G_BLUE = {0xFF8EA8F5, 0xFFA9D6F2};
    private static final int[] G_PROFILE = {0xFF6D28D9, 0xFFC026D3, 0xFFF472B6};
    private static final int[][] PALETTE = {G_PURPLE, G_ORANGE, G_TEAL, G_BLUE};

    private final FirebaseRepository repo = new FirebaseRepository();
    private final AuthManager authManager = new AuthManager();
    private final FirebaseFirestore db = FirebaseFirestore.getInstance();

    private LinearLayout root, content, listContainer, notesContainer;
    private TextView productCountView;
    private ScrollView mainScroll;

    // AI chat history (kept here so it survives tab changes)
    private final List<String[]> chat = new ArrayList<>();
    private AiScreen aiScreen;

    private final List<StoreModels.Product> products = new ArrayList<>();
    private final Map<String, String> customerIds = new LinkedHashMap<>();

    private String storeName = "My Store";
    private String storeType = "General";
    private String currentScreen = "auth";
    private String noteSearch = "";
    private String productSearch = "";

    private ListenerRegistration productsRegistration;
    private ListenerRegistration customersRegistration;
    private ListenerRegistration salesRegistration;
    private ListenerRegistration notesRegistration;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);

        if (authManager.isSignedIn()) {
            loadStore();
        } else {
            showAuth();
        }
    }

    private void loadStore() {
        repo.getStore(task -> {
            if (task.isSuccessful() && task.getResult() != null) {
                DocumentSnapshot d = task.getResult();

                if (d.exists()) {
                    String savedName = d.getString("storeName");
                    String savedType = d.getString("storeType");

                    if (savedName != null && !savedName.trim().isEmpty()) storeName = savedName;
                    if (savedType != null && !savedType.trim().isEmpty()) storeType = savedType;

                    showHome();
                } else {
                    showSetup();
                }
            } else {
                msg("Store information could not load. Check internet.");
                showHome();
            }
        });
    }

    private void stopListeners() {
        if (productsRegistration != null) {
            productsRegistration.remove();
            productsRegistration = null;
        }
        if (customersRegistration != null) {
            customersRegistration.remove();
            customersRegistration = null;
        }
        if (salesRegistration != null) {
            salesRegistration.remove();
            salesRegistration = null;
        }
        if (notesRegistration != null) {
            notesRegistration.remove();
            notesRegistration = null;
        }
        if (aiScreen != null) {
            aiScreen.stop();
            aiScreen = null;
        }
    }

    // ---------- BASE LAYOUT ----------
    private void base(String title) {
        root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(14), dp(10), dp(14), dp(6));
        root.setBackgroundColor(BG);

        LinearLayout header = new LinearLayout(this);
        header.setOrientation(LinearLayout.HORIZONTAL);
        header.setGravity(Gravity.CENTER_VERTICAL);

        if (!"home".equals(currentScreen) && !"auth".equals(currentScreen)) {
            TextView back = new TextView(this);
            back.setText("←");
            back.setTextSize(22);
            back.setTextColor(INK);
            back.setGravity(Gravity.CENTER);
            back.setElevation(dp(2));

            GradientDrawable backBg = new GradientDrawable();
            backBg.setColor(0xFFFFFFFF);
            backBg.setCornerRadius(dp(14));
            back.setBackground(backBg);
            back.setOnClickListener(v -> goBack());

            LinearLayout.LayoutParams backLp = new LinearLayout.LayoutParams(dp(42), dp(42));
            header.addView(back, backLp);
        } else {
            header.addView(new View(this), new LinearLayout.LayoutParams(dp(42), dp(42)));
        }

        TextView heading = new TextView(this);
        heading.setText(title);
        heading.setTextSize(19);
        heading.setTextColor(INK);
        heading.setTypeface(null, 1);
        heading.setLetterSpacing(0.04f);
        heading.setGravity(Gravity.CENTER);
        heading.setSingleLine(true);
        heading.setPadding(dp(4), dp(10), dp(4), dp(10));
        header.addView(heading, new LinearLayout.LayoutParams(0, -2, 1));
        header.addView(new View(this), new LinearLayout.LayoutParams(dp(42), dp(42)));
        root.addView(header);

        ScrollView scroll = new ScrollView(this);
        scroll.setVerticalScrollBarEnabled(false);
        mainScroll = scroll;
        content = new LinearLayout(this);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setGravity(Gravity.CENTER_HORIZONTAL);
        content.setPadding(dp(4), dp(8), dp(4), dp(18));
        scroll.addView(content);
        root.addView(scroll, new LinearLayout.LayoutParams(-1, 0, 1));

        if (!"auth".equals(currentScreen)) addBottomNavigation();
        setContentView(root);
    }

    private void goBack() {
        if ("setup".equals(currentScreen)) {
            // user is already signed in at this point, so going back means signing out
            confirmSignOut();
        } else if ("account_info".equals(currentScreen)
                || "change_password".equals(currentScreen)) {
            showProfile();
        } else if ("product_list".equals(currentScreen)) {
            showProducts();
        } else if (!"home".equals(currentScreen) && !"auth".equals(currentScreen)) {
            showHome();
        }
    }

    private void addBottomNavigation() {
        LinearLayout nav = new LinearLayout(this);
        nav.setOrientation(LinearLayout.HORIZONTAL);
        nav.setGravity(Gravity.CENTER);
        nav.setElevation(dp(8));
        nav.setPadding(dp(8), dp(7), dp(8), dp(7));

        GradientDrawable navBg = new GradientDrawable();
        navBg.setColor(0xFFFFFFFF);
        navBg.setCornerRadius(dp(22));
        nav.setBackground(navBg);

        nav.addView(navItem("⌂", "Home", "home", this::showHome));
        nav.addView(navItem("✦", "AI Features", "insights", this::showInsights));
        nav.addView(navItem("▤", "Notes", "notes", this::showNotes));
        nav.addView(navItem("♙", "My Profile", "profile", this::showProfile));

        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, dp(68));
        lp.setMargins(0, dp(6), 0, dp(4));
        root.addView(nav, lp);
    }

    private View navItem(String icon, String label, String screen, Runnable action) {
        LinearLayout item = new LinearLayout(this);
        item.setOrientation(LinearLayout.VERTICAL);
        item.setGravity(Gravity.CENTER);
        item.setPadding(dp(3), dp(3), dp(3), dp(3));

        boolean selected = currentScreen.equals(screen);

        GradientDrawable itemBackground = new GradientDrawable();
        itemBackground.setColor(selected ? ACCENT_SOFT : 0xFFFFFFFF);
        itemBackground.setCornerRadius(dp(16));
        item.setBackground(itemBackground);
        item.setClickable(true);
        item.setFocusable(true);
        item.setOnClickListener(v -> action.run());

        TextView iconView = new TextView(this);
        iconView.setText(icon);
        iconView.setTextSize(22);
        iconView.setGravity(Gravity.CENTER);
        iconView.setTextColor(selected ? ACCENT : MUTED);
        iconView.setTypeface(null, 1);

        TextView labelView = new TextView(this);
        labelView.setText(label);
        labelView.setTextSize(11);
        labelView.setGravity(Gravity.CENTER);
        labelView.setSingleLine(true);
        labelView.setTextColor(selected ? ACCENT : MUTED);
        labelView.setTypeface(null, selected ? 1 : 0);

        item.addView(iconView, new LinearLayout.LayoutParams(-1, dp(29)));
        item.addView(labelView, new LinearLayout.LayoutParams(-1, dp(19)));

        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, -1, 1);
        lp.setMargins(dp(3), 0, dp(3), 0);
        item.setLayoutParams(lp);

        return item;
    }

    private int dp(float value) {
        return (int) (value * getResources().getDisplayMetrics().density + 0.5f);
    }

    // ---------- STYLE HELPERS ----------
    private GradientDrawable grad(int[] colors, float radiusDp) {
        GradientDrawable g = new GradientDrawable(GradientDrawable.Orientation.TL_BR, colors);
        g.setCornerRadius(dp(radiusDp));
        return g;
    }

    private LinearLayout whiteCard() {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(dp(16), dp(14), dp(16), dp(14));
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(0xFFFFFFFF);
        bg.setCornerRadius(dp(20));
        card.setBackground(bg);
        card.setElevation(dp(2));
        return card;
    }

    private LinearLayout gradientCard(int[] colors) {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(dp(16), dp(14), dp(16), dp(14));
        card.setBackground(grad(colors, 20));
        card.setElevation(dp(2));
        return card;
    }

    private void addToContent(View v, int topDp, int bottomDp) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.setMargins(dp(4), dp(topDp), dp(4), dp(bottomDp));
        content.addView(v, lp);
    }

    private void sectionLabel(String label) {
        TextView t = text(label, 12, MUTED);
        t.setTypeface(null, 1);
        t.setLetterSpacing(0.1f);
        t.setPadding(dp(8), dp(8), dp(8), dp(4));
        add(t);
    }

    /** Small coloured circle with an emoji / symbol inside. */
    private TextView iconCircle(String icon, int tint, int sizeDp) {
        TextView ic = new TextView(this);
        ic.setText(icon);
        ic.setTextSize(sizeDp * 0.42f);
        ic.setTextColor(tint);
        ic.setGravity(Gravity.CENTER);
        GradientDrawable bg = new GradientDrawable();
        bg.setShape(GradientDrawable.OVAL);
        bg.setColor((tint & 0x00FFFFFF) | 0x22000000);
        ic.setBackground(bg);
        ic.setLayoutParams(new LinearLayout.LayoutParams(dp(sizeDp), dp(sizeDp)));
        return ic;
    }

    /** One tappable row (icon + title + subtitle + arrow) inside a white card. */
    private void settingRow(LinearLayout card, String icon, int tint, String title,
                            String subtitle, Runnable action, boolean divider) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(dp(10), dp(12), dp(10), dp(12));
        row.setClickable(true);
        row.setFocusable(true);
        row.setOnClickListener(v -> action.run());

        TextView ic = iconCircle(icon, tint, 44);
        row.addView(ic);

        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        TextView t = text(title, 15, INK);
        t.setTypeface(null, 1);
        t.setPadding(0, 0, 0, 0);
        col.addView(t);
        if (subtitle != null && !subtitle.isEmpty()) {
            TextView s = text(subtitle, 12, MUTED);
            s.setPadding(0, dp(2), 0, 0);
            s.setSingleLine(true);
            col.addView(s);
        }
        LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(0, -2, 1);
        clp.setMargins(dp(14), 0, dp(8), 0);
        row.addView(col, clp);

        TextView arrow = text("›", 26, 0xFFB8A9CC);
        arrow.setPadding(0, 0, dp(4), 0);
        row.addView(arrow);

        card.addView(row, new LinearLayout.LayoutParams(-1, -2));

        if (divider) {
            View line = new View(this);
            line.setBackgroundColor(DIVIDER);
            LinearLayout.LayoutParams llp = new LinearLayout.LayoutParams(-1, dp(1));
            llp.setMargins(dp(68), 0, dp(10), 0);
            card.addView(line, llp);
        }
    }

    /** Card that holds several setting rows. */
    private LinearLayout rowsCard() {
        LinearLayout card = whiteCard();
        card.setPadding(dp(6), dp(4), dp(6), dp(4));
        return card;
    }

    private MaterialButton outlineButton(String label, int color) {
        MaterialButton b = styledButton(label, 0xFFFFFFFF);
        b.setTextColor(color);
        b.setStrokeColor(ColorStateList.valueOf(color));
        b.setStrokeWidth(dp(1));
        b.setRippleColor(ColorStateList.valueOf((color & 0x00FFFFFF) | 0x22000000));
        return b;
    }

    // ---------- AUTH (login UI lives in AuthScreen.java) ----------
    private void showAuth() {
        stopListeners();
        currentScreen = "auth";
        base("SMART STORE");
        content.addView(
                new AuthScreen(this, authManager, this::loadStore).createView(),
                new LinearLayout.LayoutParams(-1, -2));
    }

    private void showSetup() {
        stopListeners();
        currentScreen = "setup";
        base("SET UP YOUR STORE");

        LinearLayout banner = gradientCard(G_ORANGE);
        banner.setGravity(Gravity.CENTER);
        banner.setPadding(dp(16), dp(22), dp(16), dp(22));
        TextView logo = text("🏬", 42, 0xFFFFFFFF);
        logo.setGravity(Gravity.CENTER);
        banner.addView(logo);
        TextView sub = text("Tell us about your store", 15, 0xFFFFFFFF);
        sub.setGravity(Gravity.CENTER);
        banner.addView(sub);
        addToContent(banner, 6, 14);

        LinearLayout form = whiteCard();
        TextView ft = text("Store Information", 17, INK);
        ft.setTypeface(null, 1);
        form.addView(ft);

        EditText name = field("Enter your store name", 0);
        EditText type = field("Store type (Grocery, Clothing etc.)", 0);
        form.addView(name);
        form.addView(type);

        MaterialButton save = styledButton("SAVE STORE DETAILS", ACCENT);
        save.setOnClickListener(v -> {
            String n = name.getText().toString().trim();
            String t = type.getText().toString().trim();

            if (n.isEmpty()) {
                msg("Please enter store name");
                return;
            }

            if (t.isEmpty()) t = "General";
            String finalType = t;

            repo.saveStore(n, finalType, task -> {
                if (task.isSuccessful()) {
                    storeName = n;
                    storeType = finalType;
                    showHome();
                } else {
                    msg("Could not save store details");
                }
            });
        });
        form.addView(save, btnLp());
        addToContent(form, 0, 10);
    }

    // ---------- HOME ----------
    private void showHome() {
        stopListeners();
        currentScreen = "home";
        base("Smart Store");

        TextView welcome = text("Welcome to " + storeName, 24, INK);
        welcome.setGravity(Gravity.START);
        add(welcome);
        add(text(storeType + " Store Management", 14, MUTED));

        homeFeatureCard("Products & Inventory", "Add, edit and track stock", "📦",
                G_PURPLE, this::showProducts);
        homeFeatureCard("Record a Sale", "Quick billing with credit option", "🛒",
                G_ORANGE, this::showSale);
        homeFeatureCard("Customers & Credit", "Manage balances and payments", "👥",
                G_TEAL, this::showCustomers);
        homeFeatureCard("Sales & Profit Report", "Revenue, credit and profit", "📊",
                G_BLUE, this::showReports);

        // Overall overview card
        LinearLayout overview = whiteCard();
        TextView ot = text("Overall Overview", 16, INK);
        ot.setTypeface(null, 1);
        overview.addView(ot);

        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        TextView productsNum = statColumn(row, "0", "Products");
        TextView salesNum = statColumn(row, "0", "Total Sales");
        TextView lowNum = statColumn(row, "0", "Low Stock");
        overview.addView(row);

        TextView stockLabel = text("Stock health", 12, MUTED);
        overview.addView(stockLabel);
        ProgressBar bar = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
        bar.setMax(100);
        bar.setProgress(0);
        bar.setProgressTintList(ColorStateList.valueOf(ACCENT));
        bar.setProgressBackgroundTintList(ColorStateList.valueOf(0xFFEDE3F7));
        overview.addView(bar, new LinearLayout.LayoutParams(-1, dp(8)));
        addToContent(overview, 6, 10);

        productsRegistration = repo.listenProducts((snap, err) -> {
            if (err != null || snap == null || !"home".equals(currentScreen)) return;
            int total = 0, low = 0;
            for (DocumentSnapshot d : snap.getDocuments()) {
                StoreModels.Product p = d.toObject(StoreModels.Product.class);
                if (p == null) continue;
                total++;
                if (p.quantity <= p.lowStockThreshold) low++;
            }
            productsNum.setText(String.valueOf(total));
            lowNum.setText(String.valueOf(low));
            bar.setProgress(total == 0 ? 0 : (int) (((total - low) * 100f) / total));
        });

        salesRegistration = repo.listenSales((snap, err) -> {
            if (err != null || snap == null || !"home".equals(currentScreen)) return;
            salesNum.setText(String.valueOf(snap.size()));
        });
    }

    private TextView statColumn(LinearLayout parent, String value, String label) {
        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setGravity(Gravity.CENTER);
        col.setPadding(0, dp(10), 0, dp(10));

        TextView v = text(value, 24, INK);
        v.setGravity(Gravity.CENTER);
        v.setTypeface(null, 1);
        col.addView(v);

        TextView l = text(label, 12, MUTED);
        l.setGravity(Gravity.CENTER);
        col.addView(l);

        parent.addView(col, new LinearLayout.LayoutParams(0, -2, 1));
        return v;
    }

    private void homeFeatureCard(String title, String subtitle, String emoji,
                                 int[] colors, Runnable action) {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.HORIZONTAL);
        card.setGravity(Gravity.CENTER_VERTICAL);
        card.setPadding(dp(18), dp(16), dp(14), dp(16));
        card.setBackground(grad(colors, 22));
        card.setElevation(dp(3));
        card.setClickable(true);
        card.setOnClickListener(v -> action.run());

        LinearLayout left = new LinearLayout(this);
        left.setOrientation(LinearLayout.VERTICAL);
        TextView t = text(title, 18, 0xFFFFFFFF);
        t.setTypeface(null, 1);
        t.setPadding(0, 0, 0, dp(2));
        left.addView(t);
        TextView s = text(subtitle, 13, 0xEEFFFFFF);
        s.setPadding(0, 0, 0, 0);
        left.addView(s);
        card.addView(left, new LinearLayout.LayoutParams(0, -2, 1));

        TextView e = text(emoji, 40, 0xFFFFFFFF);
        e.setGravity(Gravity.CENTER);
        card.addView(e, new LinearLayout.LayoutParams(dp(64), dp(64)));

        addToContent(card, 6, 6);
    }

    // ---------- PROFILE ----------
    private void showProfile() {
        stopListeners();
        currentScreen = "profile";
        base("MY PROFILE");

        FirebaseUser user = repo.auth().getCurrentUser();
        String email = user == null || user.getEmail() == null ? "" : user.getEmail();
        boolean google = authManager.isGoogleUser();
        boolean hasPassword = authManager.hasPassword();

        // ----- hero -----
        LinearLayout hero = new LinearLayout(this);
        hero.setOrientation(LinearLayout.VERTICAL);
        hero.setGravity(Gravity.CENTER_HORIZONTAL);
        hero.setPadding(dp(16), dp(26), dp(16), dp(22));
        hero.setBackground(grad(G_PROFILE, 28));
        hero.setElevation(dp(4));

        String initial = storeName == null || storeName.trim().isEmpty()
                ? "S" : storeName.trim().substring(0, 1).toUpperCase();
        TextView avatar = new TextView(this);
        avatar.setText(initial);
        avatar.setTextSize(32);
        avatar.setTypeface(null, 1);
        avatar.setTextColor(0xFF6D28D9);
        avatar.setGravity(Gravity.CENTER);
        GradientDrawable avatarBg = new GradientDrawable();
        avatarBg.setShape(GradientDrawable.OVAL);
        avatarBg.setColor(0xFFFFFFFF);
        avatarBg.setStroke(dp(4), 0x55FFFFFF);
        avatar.setBackground(avatarBg);
        avatar.setElevation(dp(4));
        LinearLayout.LayoutParams alp = new LinearLayout.LayoutParams(dp(84), dp(84));
        alp.setMargins(0, 0, 0, dp(10));
        hero.addView(avatar, alp);

        TextView nameView = text(storeName, 22, 0xFFFFFFFF);
        nameView.setGravity(Gravity.CENTER);
        hero.addView(nameView);

        TextView emailView = text(email, 13, 0xEEFFFFFF);
        emailView.setGravity(Gravity.CENTER);
        hero.addView(emailView);

        LinearLayout chips = new LinearLayout(this);
        chips.setOrientation(LinearLayout.HORIZONTAL);
        chips.setGravity(Gravity.CENTER);
        chips.addView(heroChip("🏷  " + storeType + " Store"));
        chips.addView(heroChip(google ? "G  Google account" : "✉  Email account"));
        LinearLayout.LayoutParams chipsLp = new LinearLayout.LayoutParams(-2, -2);
        chipsLp.setMargins(0, dp(12), 0, 0);
        hero.addView(chips, chipsLp);
        addToContent(hero, 6, 10);

        // ----- live stats -----
        LinearLayout stats = whiteCard();
        stats.setOrientation(LinearLayout.HORIZONTAL);
        stats.setGravity(Gravity.CENTER_VERTICAL);
        stats.setPadding(dp(6), dp(4), dp(6), dp(4));
        TextView pNum = statColumn(stats, "0", "Products");
        pNum.setTextColor(0xFF7C3AED);
        stats.addView(statDivider());
        TextView sNum = statColumn(stats, "0", "Sales");
        sNum.setTextColor(ACCENT);
        stats.addView(statDivider());
        TextView cNum = statColumn(stats, "0", "Customers");
        cNum.setTextColor(0xFF0D9488);
        addToContent(stats, 0, 6);

        productsRegistration = repo.listenProducts((snap, err) -> {
            if (err != null || snap == null || !"profile".equals(currentScreen)) return;
            pNum.setText(String.valueOf(snap.size()));
        });
        salesRegistration = repo.listenSales((snap, err) -> {
            if (err != null || snap == null || !"profile".equals(currentScreen)) return;
            sNum.setText(String.valueOf(snap.size()));
        });
        customersRegistration = repo.listenCustomers((snap, err) -> {
            if (err != null || snap == null || !"profile".equals(currentScreen)) return;
            cNum.setText(String.valueOf(snap.size()));
        });

        // ----- account -----
        sectionLabel("ACCOUNT");
        LinearLayout accountCard = rowsCard();
        settingRow(accountCard, "👤", 0xFF7C3AED, "Account Information",
                email.isEmpty() ? "View your account details" : email,
                this::showAccountInformation, false);
        addToContent(accountCard, 0, 8);

        // ----- store settings -----
        sectionLabel("STORE SETTINGS");
        LinearLayout storeCard = rowsCard();
        settingRow(storeCard, "🏪", ACCENT, "Store Name", storeName,
                this::changeStoreName, true);
        settingRow(storeCard, "🏷", 0xFFEA580C, "Store Type", storeType,
                this::changeStoreType, false);
        addToContent(storeCard, 0, 8);

        // ----- security -----
        sectionLabel("SECURITY");
        LinearLayout securityCard = rowsCard();
        if (hasPassword) {
            settingRow(securityCard, "🔒", 0xFF0D9488, "Change Password",
                    "Keep your account safe", this::showChangePassword, false);
        } else {
            settingRow(securityCard, "🛡", 0xFF4285F4, "Google Account",
                    "Your login is secured by Google",
                    () -> msg("Your password is managed by your Google account."), false);
        }
        addToContent(securityCard, 0, 14);

        // ----- sign out -----
        LinearLayout out = new LinearLayout(this);
        out.setOrientation(LinearLayout.HORIZONTAL);
        out.setGravity(Gravity.CENTER);
        out.setPadding(dp(16), dp(14), dp(16), dp(14));
        GradientDrawable outBg = new GradientDrawable();
        outBg.setColor(DANGER_SOFT);
        outBg.setCornerRadius(dp(18));
        outBg.setStroke(dp(1), 0x33DC2626);
        out.setBackground(outBg);
        out.setClickable(true);
        out.setOnClickListener(v -> confirmSignOut());
        TextView outText = text("🚪  Sign Out", 16, DANGER);
        outText.setTypeface(null, 1);
        out.addView(outText);
        addToContent(out, 0, 8);

        TextView footer = text("Smart Store • Manage your business smartly", 11, MUTED);
        footer.setGravity(Gravity.CENTER);
        add(footer);
    }

    private TextView heroChip(String label) {
        TextView t = text(label, 12, 0xFFFFFFFF);
        t.setTypeface(null, 1);
        t.setGravity(Gravity.CENTER);
        t.setPadding(dp(14), dp(6), dp(14), dp(6));
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(0x33FFFFFF);
        bg.setCornerRadius(dp(20));
        bg.setStroke(dp(1), 0x66FFFFFF);
        t.setBackground(bg);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-2, -2);
        lp.setMargins(dp(4), 0, dp(4), 0);
        t.setLayoutParams(lp);
        return t;
    }

    private View statDivider() {
        View v = new View(this);
        v.setBackgroundColor(DIVIDER);
        v.setLayoutParams(new LinearLayout.LayoutParams(dp(1), dp(36)));
        return v;
    }

    private void showAccountInformation() {
        stopListeners();
        currentScreen = "account_info";
        base("ACCOUNT INFORMATION");

        FirebaseUser user = repo.auth().getCurrentUser();
        String email = user == null || user.getEmail() == null
                ? "Not available" : user.getEmail();

        LinearLayout banner = gradientCard(G_BLUE);
        banner.setGravity(Gravity.CENTER);
        banner.setPadding(dp(16), dp(20), dp(16), dp(20));
        TextView ic = text("🛡", 38, 0xFFFFFFFF);
        ic.setGravity(Gravity.CENTER);
        banner.addView(ic);
        TextView st = text("Your account details", 15, 0xFFFFFFFF);
        st.setGravity(Gravity.CENTER);
        banner.addView(st);
        addToContent(banner, 6, 12);

        addInfoCard("📧", 0xFF7C3AED, "REGISTERED EMAIL", email);
        addInfoCard("🔑", 0xFF0D9488, "SIGN-IN METHOD",
                authManager.isGoogleUser() ? "Google" : "Email & Password");
        addInfoCard("🏪", ACCENT, "STORE NAME", storeName);
        addInfoCard("🏷", 0xFFEA580C, "STORE TYPE", storeType);

        TextView note = text("These details are linked to your Smart Store account.", 13, MUTED);
        note.setGravity(Gravity.CENTER);
        add(note);
    }

    private void addInfoCard(String icon, int tint, String heading, String value) {
        LinearLayout card = whiteCard();
        card.setOrientation(LinearLayout.HORIZONTAL);
        card.setGravity(Gravity.CENTER_VERTICAL);

        card.addView(iconCircle(icon, tint, 46));

        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);

        TextView label = text(heading, 11, MUTED);
        label.setTypeface(null, 1);
        label.setLetterSpacing(0.08f);
        label.setPadding(0, 0, 0, 0);
        col.addView(label);

        TextView valueView = text(
                value == null || value.trim().isEmpty() ? "Not available" : value,
                16, INK);
        valueView.setTypeface(null, 1);
        valueView.setPadding(0, dp(2), 0, 0);
        col.addView(valueView);

        LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(0, -2, 1);
        clp.setMargins(dp(14), 0, 0, 0);
        card.addView(col, clp);

        addToContent(card, 0, 10);
    }

    private void changeStoreName() {
        EditText input = field("New store name", 0);
        input.setText(storeName);

        new AlertDialog.Builder(this)
                .setTitle("Change Store Name")
                .setView(wrap(input))
                .setPositiveButton("SAVE", (d, w) -> {
                    String newName = input.getText().toString().trim();

                    if (newName.isEmpty()) {
                        msg("Store name cannot be empty");
                        return;
                    }

                    repo.saveStore(newName, storeType, task -> {
                        if (task.isSuccessful()) {
                            storeName = newName;
                            msg("Store name updated");
                            showProfile();
                        } else {
                            msg("Could not update store name");
                        }
                    });
                })
                .setNegativeButton("CANCEL", null)
                .show();
    }

    private void changeStoreType() {
        EditText input = field("New store type", 0);
        input.setText(storeType);

        new AlertDialog.Builder(this)
                .setTitle("Change Store Type")
                .setView(wrap(input))
                .setPositiveButton("SAVE", (d, w) -> {
                    String newType = input.getText().toString().trim();

                    if (newType.isEmpty()) {
                        msg("Store type cannot be empty");
                        return;
                    }

                    repo.saveStore(storeName, newType, task -> {
                        if (task.isSuccessful()) {
                            storeType = newType;
                            msg("Store type updated");
                            showProfile();
                        } else {
                            msg("Could not update store type");
                        }
                    });
                })
                .setNegativeButton("CANCEL", null)
                .show();
    }

    private void showChangePassword() {
        // Google accounts have no password of their own
        if (!authManager.hasPassword()) {
            msg("Password change is not available for Google accounts.");
            showProfile();
            return;
        }

        stopListeners();
        currentScreen = "change_password";
        base("CHANGE PASSWORD");

        LinearLayout banner = gradientCard(G_TEAL);
        banner.setGravity(Gravity.CENTER);
        banner.setPadding(dp(16), dp(20), dp(16), dp(20));
        TextView ic = text("🔒", 38, 0xFFFFFFFF);
        ic.setGravity(Gravity.CENTER);
        banner.addView(ic);
        TextView st = text("For your security, enter your current password first.", 13, 0xFFFFFFFF);
        st.setGravity(Gravity.CENTER);
        banner.addView(st);
        addToContent(banner, 6, 12);

        LinearLayout form = whiteCard();

        EditText oldPassword = field("Old password",
                InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
        EditText newPassword = field("New password (minimum 6 characters)",
                InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
        EditText confirmPassword = field("Confirm new password",
                InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);

        form.addView(oldPassword);
        form.addView(newPassword);
        form.addView(confirmPassword);

        MaterialButton update = styledButton("UPDATE PASSWORD", ACCENT);
        update.setOnClickListener(v -> {
            String oldValue = oldPassword.getText().toString();
            String newValue = newPassword.getText().toString();
            String confirmValue = confirmPassword.getText().toString();

            if (oldValue.isEmpty() || newValue.isEmpty() || confirmValue.isEmpty()) {
                msg("Please fill all three password fields");
                return;
            }

            if (newValue.length() < 6) {
                msg("New password must be at least 6 characters");
                return;
            }

            if (!newValue.equals(confirmValue)) {
                msg("New password and confirmation do not match");
                return;
            }

            if (oldValue.equals(newValue)) {
                msg("New password must be different from old password");
                return;
            }

            FirebaseUser user = repo.auth().getCurrentUser();

            if (user == null || user.getEmail() == null) {
                msg("Please sign in again");
                return;
            }

            com.google.firebase.auth.AuthCredential credential =
                    EmailAuthProvider.getCredential(user.getEmail(), oldValue);

            user.reauthenticate(credential)
                    .addOnSuccessListener(result -> user.updatePassword(newValue)
                            .addOnSuccessListener(x -> {
                                msg("Password changed successfully");
                                showProfile();
                            })
                            .addOnFailureListener(error ->
                                    msg("Password update failed: " + error.getMessage())))
                    .addOnFailureListener(error ->
                            msg("Old password is incorrect or could not be verified."));
        });
        form.addView(update, btnLp());
        addToContent(form, 0, 10);
    }

    private void confirmSignOut() {
        new AlertDialog.Builder(this)
                .setTitle("Sign Out")
                .setMessage("Are you sure you want to sign out? Your store data will remain saved.")
                .setPositiveButton("SIGN OUT", (d, w) -> {
                    stopListeners();
                    authManager.signOut(this);
                    chat.clear();
                    storeName = "My Store";
                    storeType = "General";
                    showAuth();
                })
                .setNegativeButton("CANCEL", null)
                .show();
    }

    // ---------- PRODUCTS: ADD SCREEN ----------
    private void showProducts() {
        stopListeners();
        currentScreen = "products";
        base("PRODUCTS & INVENTORY");

        // Big gradient button -> product history screen
        LinearLayout historyCard = new LinearLayout(this);
        historyCard.setOrientation(LinearLayout.HORIZONTAL);
        historyCard.setGravity(Gravity.CENTER_VERTICAL);
        historyCard.setPadding(dp(18), dp(14), dp(14), dp(14));
        historyCard.setBackground(grad(G_PURPLE, 20));
        historyCard.setElevation(dp(3));
        historyCard.setClickable(true);
        historyCard.setOnClickListener(v -> showProductList());
        TextView ht = text("📋  View Product History", 16, 0xFFFFFFFF);
        ht.setTypeface(null, 1);
        historyCard.addView(ht, new LinearLayout.LayoutParams(0, -2, 1));
        historyCard.addView(text("›", 28, 0xFFFFFFFF));
        addToContent(historyCard, 4, 10);

        LinearLayout form = whiteCard();
        TextView formTitle = text("Add New Product", 17, INK);
        formTitle.setTypeface(null, 1);
        form.addView(formTitle);

        EditText name = field("Product name", 0);
        EditText sku = field("SKU (optional)", 0);
        EditText category = field("Category", 0);
        EditText cost = field("Cost price",
                InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL);
        EditText price = field("Selling price",
                InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL);
        EditText qty = field("Quantity", InputType.TYPE_CLASS_NUMBER);
        EditText low = field("Low-stock threshold", InputType.TYPE_CLASS_NUMBER);

        form.addView(name);
        form.addView(sku);
        form.addView(category);

        MaterialButton suggest = outlineButton("✦ Suggest category", 0xFF7C3AED);
        suggest.setOnClickListener(v ->
                category.setText(AiInsights.categorize(name.getText().toString())));
        form.addView(suggest, btnLp());

        form.addView(cost);
        form.addView(price);
        form.addView(qty);
        form.addView(low);

        MaterialButton addBtn = styledButton("ADD PRODUCT", ACCENT);
        addBtn.setOnClickListener(v -> {
            try {
                StoreModels.Product p = new StoreModels.Product(
                        name.getText().toString().trim(),
                        category.getText().toString().trim(),
                        sku.getText().toString().trim(),
                        Double.parseDouble(cost.getText().toString()),
                        Double.parseDouble(price.getText().toString()),
                        Long.parseLong(qty.getText().toString()),
                        Long.parseLong(low.getText().toString()));

                if (p.name.isEmpty() || p.costPrice < 0 || p.salePrice < 0
                        || p.quantity < 0 || p.lowStockThreshold < 0) {
                    msg("Check product values");
                    return;
                }

                repo.addProduct(p, t -> {
                    if (t.isSuccessful()) {
                        msg("Product added");
                        name.setText("");
                        sku.setText("");
                        category.setText("");
                        cost.setText("");
                        price.setText("");
                        qty.setText("");
                        low.setText("");
                    } else {
                        msg("Could not add product");
                    }
                });

            } catch (Exception e) {
                msg("Enter valid product details");
            }
        });
        form.addView(addBtn, btnLp());

        addToContent(form, 0, 10);
    }

    // ---------- PRODUCTS: HISTORY / LIST SCREEN ----------
    private void showProductList() {
        stopListeners();
        currentScreen = "product_list";
        productSearch = "";
        base("PRODUCT HISTORY");

        productCountView = text("Loading products...", 14, MUTED);
        add(productCountView);

        EditText search = field("🔍  Search products...", 0);
        add(search);

        listContainer = new LinearLayout(this);
        listContainer.setOrientation(LinearLayout.VERTICAL);
        content.addView(listContainer, new LinearLayout.LayoutParams(-1, -2));

        search.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {}

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
                productSearch = s.toString().replace("🔍", "").trim().toLowerCase();
                renderProductList();
            }

            @Override
            public void afterTextChanged(Editable s) {}
        });

        productsRegistration = repo.listenProducts((snap, e) -> {
            if (e != null) {
                msg(e.getMessage());
                return;
            }

            products.clear();

            if (snap != null) {
                for (DocumentSnapshot d : snap.getDocuments()) {
                    StoreModels.Product p = d.toObject(StoreModels.Product.class);
                    if (p == null) continue;
                    p.id = d.getId();
                    products.add(p);
                }
            }

            renderProductList();
        });
    }

    private void renderProductList() {
        if (listContainer == null || !"product_list".equals(currentScreen)) return;

        listContainer.removeAllViews();
        int shown = 0;

        for (StoreModels.Product p : products) {
            String hay = (String.valueOf(p.name) + " " + String.valueOf(p.category)).toLowerCase();
            if (!productSearch.isEmpty() && !hay.contains(productSearch)) continue;

            boolean lowStock = p.quantity <= p.lowStockThreshold;
            LinearLayout card = gradientCard(lowStock ? G_ORANGE : PALETTE[shown % PALETTE.length]);

            TextView title = text(p.name, 18, 0xFFFFFFFF);
            title.setTypeface(null, 1);
            title.setPadding(0, 0, 0, 0);
            card.addView(title);

            TextView cat = text(String.valueOf(p.category), 13, 0xEEFFFFFF);
            cat.setPadding(0, 0, 0, dp(6));
            card.addView(cat);

            TextView info = text("Stock: " + p.quantity
                    + "   |   Sale: " + money(p.salePrice)
                    + "   |   Cost: " + money(p.costPrice), 14, 0xFFFFFFFF);
            info.setPadding(0, 0, 0, 0);
            card.addView(info);

            if (lowStock) {
                TextView warn = text("⚠ LOW STOCK", 12, 0xFFFFFFFF);
                warn.setTypeface(null, 1);
                warn.setPadding(0, dp(4), 0, 0);
                card.addView(warn);
            }

            LinearLayout actions = new LinearLayout(this);
            actions.setOrientation(LinearLayout.HORIZONTAL);
            chip(actions, "✏ EDIT", () -> editProduct(p));
            chip(actions, "🗑 DELETE", () ->
                    new AlertDialog.Builder(this)
                            .setTitle("Delete product?")
                            .setMessage("Delete " + p.name + "?")
                            .setPositiveButton("Delete", (a, b) ->
                                    repo.deleteProduct(p.id,
                                            t -> msg(t.isSuccessful() ? "Deleted" : "Delete failed")))
                            .setNegativeButton("Cancel", null)
                            .show());
            card.addView(actions);

            addCard(listContainer, card);
            shown++;
        }

        if (productCountView != null) {
            productCountView.setText(products.size() + " products in inventory");
        }

        if (shown == 0) {
            listContainer.addView(text(products.isEmpty()
                    ? "No products yet. Add your first product!"
                    : "No matching products found.", 15, MUTED));
        }
    }

    private void chip(LinearLayout parent, String label, Runnable action) {
        TextView t = text(label, 13, 0xFFFFFFFF);
        t.setTypeface(null, 1);
        t.setGravity(Gravity.CENTER);

        GradientDrawable bg = new GradientDrawable();
        bg.setColor(0x33FFFFFF);
        bg.setCornerRadius(dp(12));
        bg.setStroke(dp(1), 0x66FFFFFF);
        t.setBackground(bg);
        t.setOnClickListener(v -> action.run());

        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, dp(40), 1);
        lp.setMargins(dp(3), dp(10), dp(3), 0);
        parent.addView(t, lp);
    }

    private void editProduct(StoreModels.Product p) {
        EditText price = field("New selling price",
                InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL);
        EditText qty = field("New quantity", InputType.TYPE_CLASS_NUMBER);

        price.setText(String.valueOf(p.salePrice));
        qty.setText(String.valueOf(p.quantity));

        new AlertDialog.Builder(this)
                .setTitle("Update " + p.name)
                .setView(wrap(price, qty))
                .setPositiveButton("SAVE", (d, w) -> {
                    try {
                        Map<String, Object> m = new HashMap<>();
                        m.put("salePrice", Double.parseDouble(price.getText().toString()));
                        m.put("quantity", Long.parseLong(qty.getText().toString()));

                        repo.updateProduct(p.id, m,
                                t -> msg(t.isSuccessful() ? "Updated" : "Update failed"));

                    } catch (Exception e) {
                        msg("Enter valid values");
                    }
                })
                .setNegativeButton("CANCEL", null)
                .show();
    }

    // ---------- SALE ----------
    private void showSale() {
        stopListeners();
        currentScreen = "sale";
        base("RECORD SALE");

        LinearLayout form = whiteCard();
        TextView ft = text("🛒  New Sale", 17, INK);
        ft.setTypeface(null, 1);
        form.addView(ft);

        EditText product = field("Exact product name", 0);
        EditText qty = field("Quantity", InputType.TYPE_CLASS_NUMBER);
        EditText paid = field("Amount paid now",
                InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL);
        EditText customer = field("Customer name for credit (optional)", 0);

        form.addView(product);
        form.addView(qty);
        form.addView(paid);
        form.addView(customer);

        MaterialButton complete = styledButton("COMPLETE SALE", ACCENT);
        complete.setOnClickListener(v -> {
            StoreModels.Product p = null;

            for (StoreModels.Product x : products) {
                if (x.name.equalsIgnoreCase(product.getText().toString().trim())) {
                    p = x;
                    break;
                }
            }

            if (p == null) {
                msg("Product not found. Check the exact product name.");
                return;
            }

            try {
                long q = Long.parseLong(qty.getText().toString());
                double pay = Double.parseDouble(paid.getText().toString());

                if (q <= 0 || pay < 0 || pay > q * p.salePrice) {
                    msg("Check quantity and payment");
                    return;
                }

                String cname = customer.getText().toString().trim();
                String cid = null;

                if (q * p.salePrice - pay > 0) {
                    for (Map.Entry<String, String> entry : customerIds.entrySet()) {
                        if (entry.getValue().equalsIgnoreCase(cname)) {
                            cid = entry.getKey();
                            break;
                        }
                    }

                    if (cid == null) {
                        msg("Add the customer first");
                        return;
                    }
                }

                repo.sell(p.id, p.name, cid, q, p.salePrice, p.costPrice, pay,
                        t -> msg(t.isSuccessful() ? "Sale recorded" :
                                (t.getException() == null ? "Sale failed" : t.getException().getMessage())));

            } catch (Exception e) {
                msg("Enter valid sale details");
            }
        });
        form.addView(complete, btnLp());
        addToContent(form, 4, 10);

        productsRegistration = repo.listenProducts((snap, e) -> {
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

        // customers are needed for credit sales
        customersRegistration = repo.listenCustomers((snap, e) -> {
            if (e != null || snap == null) return;
            customerIds.clear();
            for (DocumentSnapshot d : snap.getDocuments()) {
                String n = d.getString("name");
                customerIds.put(d.getId(), n == null ? "Unknown" : n);
            }
        });
    }

    // ---------- CUSTOMERS ----------
    private void showCustomers() {
        stopListeners();
        currentScreen = "customers";
        base("CUSTOMERS & CREDIT");

        LinearLayout form = whiteCard();
        TextView ft = text("👥  Add Customer", 17, INK);
        ft.setTypeface(null, 1);
        form.addView(ft);

        EditText name = field("Customer name", 0);
        EditText phone = field("Phone", InputType.TYPE_CLASS_PHONE);

        form.addView(name);
        form.addView(phone);

        MaterialButton addBtn = styledButton("ADD CUSTOMER", ACCENT);
        addBtn.setOnClickListener(v -> {
            if (name.getText().toString().trim().isEmpty()) {
                msg("Enter customer name");
                return;
            }

            Map<String, Object> c = new HashMap<>();
            c.put("name", name.getText().toString().trim());
            c.put("phone", phone.getText().toString().trim());
            c.put("balance", 0d);

            repo.addCustomer(c, t -> {
                if (t.isSuccessful()) {
                    msg("Customer added");
                    name.setText("");
                    phone.setText("");
                } else {
                    msg("Could not add customer");
                }
            });
        });
        form.addView(addBtn, btnLp());
        addToContent(form, 4, 10);

        listContainer = new LinearLayout(this);
        listContainer.setOrientation(LinearLayout.VERTICAL);
        content.addView(listContainer, new LinearLayout.LayoutParams(-1, -2));

        customersRegistration = repo.listenCustomers((snap, e) -> {
            if (e != null) {
                msg(e.getMessage());
                return;
            }

            customerIds.clear();
            listContainer.removeAllViews();

            if (snap == null || snap.isEmpty()) {
                listContainer.addView(text("No customers found.", 15, MUTED));
                return;
            }

            int idx = 0;
            for (DocumentSnapshot d : snap.getDocuments()) {
                String n = d.getString("name");
                String phoneValue = d.getString("phone");

                if (n == null) n = "Unknown";
                if (phoneValue == null) phoneValue = "";

                customerIds.put(d.getId(), n);

                double bal = FirebaseRepository.number(d.get("balance"));

                LinearLayout card = gradientCard(PALETTE[idx % PALETTE.length]);
                idx++;

                LinearLayout top = new LinearLayout(this);
                top.setOrientation(LinearLayout.HORIZONTAL);
                top.setGravity(Gravity.CENTER_VERTICAL);

                TextView details = text(
                        n + (phoneValue.isEmpty() ? "" : " · " + phoneValue)
                                + "\nOutstanding credit: " + money(bal),
                        15, 0xFFFFFFFF);

                top.addView(details, new LinearLayout.LayoutParams(0, -2, 1));

                TextView menuButton = text("⋮", 28, 0xFFFFFFFF);
                menuButton.setGravity(Gravity.CENTER);
                menuButton.setOnClickListener(v -> showCustomerMenu(v, d));
                top.addView(menuButton, new LinearLayout.LayoutParams(dp(42), dp(45)));

                card.addView(top);

                LinearLayout actions = new LinearLayout(this);
                actions.setOrientation(LinearLayout.HORIZONTAL);
                chip(actions, "💰 RECORD PAYMENT", () -> showPaymentDialog(d));
                card.addView(actions);

                card.setOnLongClickListener(v -> {
                    showCustomerMenu(v, d);
                    return true;
                });

                addCard(listContainer, card);
            }
        });
    }

    private void showCustomerDialog(DocumentSnapshot existing) {
        boolean editing = existing != null;

        EditText name = field("Customer name", 0);
        EditText phone = field("Phone", InputType.TYPE_CLASS_PHONE);

        if (editing) {
            name.setText(existing.getString("name"));
            phone.setText(existing.getString("phone"));
        }

        new AlertDialog.Builder(this)
                .setTitle(editing ? "Edit Customer" : "New Customer")
                .setView(wrap(name, phone))
                .setPositiveButton("SAVE", (dialog, which) -> {
                    String customerName = name.getText().toString().trim();
                    String customerPhone = phone.getText().toString().trim();

                    if (customerName.isEmpty()) {
                        msg("Enter customer name");
                        return;
                    }

                    Map<String, Object> data = new HashMap<>();
                    data.put("name", customerName);
                    data.put("phone", customerPhone);

                    if (editing) {
                        repo.updateCustomer(existing.getId(), data, task ->
                                msg(task.isSuccessful()
                                        ? "Customer updated"
                                        : "Could not update customer"));
                    } else {
                        data.put("balance", 0d);
                        repo.addCustomer(data, task ->
                                msg(task.isSuccessful()
                                        ? "Customer added"
                                        : "Could not add customer"));
                    }
                })
                .setNegativeButton("CANCEL", null)
                .show();
    }

    private void showPaymentDialog(DocumentSnapshot customer) {
        EditText amount = field("Payment amount",
                InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL);

        new AlertDialog.Builder(this)
                .setTitle("Receive Payment")
                .setView(wrap(amount))
                .setPositiveButton("SAVE", (dialog, which) -> {
                    try {
                        double value = Double.parseDouble(amount.getText().toString());

                        repo.recordPayment(customer.getId(), value, task -> {
                            if (task.isSuccessful()) {
                                msg("Payment recorded successfully");
                            } else {
                                Exception error = task.getException();
                                msg("Payment failed: " +
                                        (error == null ? "Unknown error" : error.getMessage()));
                            }
                        });

                    } catch (Exception e) {
                        msg("Enter a valid amount");
                    }
                })
                .setNegativeButton("CANCEL", null)
                .show();
    }

    private void showCustomerMenu(View anchor, DocumentSnapshot customer) {
        PopupMenu menu = new PopupMenu(this, anchor);

        menu.getMenu().add("New Customer");
        menu.getMenu().add("Edit");
        menu.getMenu().add("Record Payment");
        menu.getMenu().add("Delete");

        menu.setOnMenuItemClickListener(item -> {
            String action = item.getTitle().toString();

            if (action.equals("New Customer")) {
                showCustomerDialog(null);
            } else if (action.equals("Edit")) {
                showCustomerDialog(customer);
            } else if (action.equals("Record Payment")) {
                showPaymentDialog(customer);
            } else if (action.equals("Delete")) {
                new AlertDialog.Builder(this)
                        .setTitle("Delete Customer?")
                        .setMessage("Are you sure you want to delete this customer?")
                        .setPositiveButton("DELETE", (dialog, which) ->
                                repo.deleteCustomer(customer.getId(), task -> {
                                    if (task.isSuccessful()) {
                                        msg("Customer deleted");
                                    } else {
                                        Exception error = task.getException();
                                        msg(error == null
                                                ? "Could not delete customer"
                                                : error.getMessage());
                                    }
                                }))
                        .setNegativeButton("CANCEL", null)
                        .show();
            }

            return true;
        });

        menu.show();
    }

    // ---------- REPORTS ----------
    private void showReports() {
        stopListeners();
        currentScreen = "reports";
        base("SALES & PROFIT REPORT");

        add(text("Your store performance is shown below in clear steps.",
                14, MUTED));

        button("＋ NEW SALE", this::showSale);

        TextView loading = text("Loading report...", 14, MUTED);
        add(loading);

        LinearLayout metrics = new LinearLayout(this);
        metrics.setOrientation(LinearLayout.VERTICAL);
        content.addView(metrics, new LinearLayout.LayoutParams(-1, -2));

        TextView salesHeading = text("RECENT SALES", 18, INK);
        salesHeading.setTypeface(null, 1);
        add(salesHeading);

        LinearLayout salesList = new LinearLayout(this);
        salesList.setOrientation(LinearLayout.VERTICAL);
        content.addView(salesList, new LinearLayout.LayoutParams(-1, -2));

        salesRegistration = repo.listenSales((snap, e) -> {
            if (e != null) {
                loading.setText("Report could not load: " + e.getMessage());
                return;
            }

            double revenue = 0, profit = 0, paid = 0, credit = 0;
            int count = 0;

            metrics.removeAllViews();
            salesList.removeAllViews();

            if (snap != null) {
                for (DocumentSnapshot d : snap.getDocuments()) {
                    Map<String, Object> row = d.getData();
                    if (row == null) continue;

                    double qty = FirebaseRepository.number(row.get("quantity"));
                    double unitPrice = FirebaseRepository.number(row.get("unitPrice"));
                    double unitCost = FirebaseRepository.number(row.get("unitCost"));

                    double saleTotal = row.containsKey("total")
                            ? FirebaseRepository.number(row.get("total"))
                            : qty * unitPrice;

                    double saleProfit = row.containsKey("grossProfit")
                            ? FirebaseRepository.number(row.get("grossProfit"))
                            : qty * (unitPrice - unitCost);

                    double salePaid = FirebaseRepository.number(row.get("paid"));

                    double saleCredit = row.containsKey("credit")
                            ? FirebaseRepository.number(row.get("credit"))
                            : Math.max(0, saleTotal - salePaid);

                    revenue += saleTotal;
                    profit += saleProfit;
                    paid += salePaid;
                    credit += saleCredit;

                    String productName = row.get("productName") == null
                            ? "Unknown product" : String.valueOf(row.get("productName"));

                    LinearLayout card = gradientCard(PALETTE[count % PALETTE.length]);
                    count++;

                    LinearLayout top = new LinearLayout(this);
                    top.setOrientation(LinearLayout.HORIZONTAL);
                    top.setGravity(Gravity.CENTER_VERTICAL);

                    TextView pTitle = text(productName, 17, 0xFFFFFFFF);
                    pTitle.setTypeface(null, 1);
                    pTitle.setPadding(0, 0, 0, 0);
                    top.addView(pTitle, new LinearLayout.LayoutParams(0, -2, 1));

                    TextView menuButton = text("⋮", 28, 0xFFFFFFFF);
                    menuButton.setGravity(Gravity.CENTER);
                    menuButton.setOnClickListener(v -> showSaleMenu(v, d));
                    top.addView(menuButton, new LinearLayout.LayoutParams(dp(42), dp(40)));
                    card.addView(top);

                    TextView details = text(
                            "Quantity: " + qtyText(qty)
                                    + "\nTotal: " + money(saleTotal)
                                    + "   |   Paid: " + money(salePaid)
                                    + "\nCredit: " + money(saleCredit)
                                    + "   |   Profit: " + money(saleProfit),
                            14, 0xFFFFFFFF);
                    details.setPadding(0, dp(2), 0, 0);
                    card.addView(details);

                    LinearLayout actions = new LinearLayout(this);
                    actions.setOrientation(LinearLayout.HORIZONTAL);
                    chip(actions, "🗑 DELETE SALE", () -> confirmDeleteSale(d));
                    card.addView(actions);

                    card.setOnLongClickListener(v -> {
                        showSaleMenu(v, d);
                        return true;
                    });

                    addCard(salesList, card);
                }
            }

            loading.setText("Report updated successfully.");

            addReportMetric(metrics, "1. TOTAL TRANSACTIONS",
                    String.valueOf(count),
                    "This is the total number of sales recorded in your store.", 0);

            addReportMetric(metrics, "2. SALES REVENUE",
                    money(revenue),
                    "This is the total value of all products sold, before subtracting product costs.", 1);

            addReportMetric(metrics, "3. AMOUNT RECEIVED",
                    money(paid),
                    "This is the money customers have already paid to your store.", 2);

            addReportMetric(metrics, "4. OUTSTANDING CREDIT",
                    money(credit),
                    "This is the remaining amount customers still owe for these sales.", 3);

            addReportMetric(metrics, "5. ESTIMATED GROSS PROFIT",
                    money(profit),
                    "This is the estimated earning after subtracting product cost from sales revenue. Other store expenses are not included.", 0);

            if (count == 0) {
                salesList.addView(text("No sales recorded yet.", 15, MUTED));
            }
        });
    }

    private void showSaleMenu(View anchor, DocumentSnapshot sale) {
        PopupMenu menu = new PopupMenu(this, anchor);

        menu.getMenu().add("New Sale");
        menu.getMenu().add("Delete");

        menu.setOnMenuItemClickListener(item -> {
            String action = item.getTitle().toString();

            if (action.equals("New Sale")) {
                showSale();
            } else if (action.equals("Delete")) {
                confirmDeleteSale(sale);
            }

            return true;
        });

        menu.show();
    }

    private void confirmDeleteSale(DocumentSnapshot sale) {
        Map<String, Object> row = sale.getData();
        String name = row == null || row.get("productName") == null
                ? "this sale" : String.valueOf(row.get("productName"));

        new AlertDialog.Builder(this)
                .setTitle("Delete Sale?")
                .setMessage("Delete the sale of \"" + name + "\"?\n\n"
                        + "Stock will be added back and any customer credit "
                        + "from this sale will be reversed.")
                .setPositiveButton("DELETE", (dialog, which) -> deleteSaleSafely(sale))
                .setNegativeButton("CANCEL", null)
                .show();
    }

    /**
     * Deletes the sale directly from Firestore using the document's own reference
     * (so the path is always correct). In one transaction it also:
     *  - gives the sold quantity back to the product stock
     *  - reduces the customer's outstanding balance by the sale's credit
     * If the stock / customer documents cannot be found, the sale is still deleted.
     */
    private void deleteSaleSafely(DocumentSnapshot sale) {
        final DocumentReference saleRef = sale.getReference();
        final DocumentReference userRef =
                saleRef.getParent() == null ? null : saleRef.getParent().getParent();

        Map<String, Object> row = sale.getData();
        final String productId = row == null || row.get("productId") == null
                ? null : String.valueOf(row.get("productId"));
        final String customerId = row == null || row.get("customerId") == null
                ? null : String.valueOf(row.get("customerId"));

        double qty = row == null ? 0 : FirebaseRepository.number(row.get("quantity"));
        double unitPrice = row == null ? 0 : FirebaseRepository.number(row.get("unitPrice"));
        double total = row == null ? 0 : (row.containsKey("total")
                                          ? FirebaseRepository.number(row.get("total")) : qty * unitPrice);
        double paid = row == null ? 0 : FirebaseRepository.number(row.get("paid"));
        double creditValue = row == null ? 0 : (row.containsKey("credit")
                                                ? FirebaseRepository.number(row.get("credit")) : Math.max(0, total - paid));

        final long qtyBack = Math.round(qty);
        final double credit = creditValue;

        db.runTransaction(tr -> {
                    // ---- all reads first ----
                    DocumentReference pRef = null;
                    DocumentReference cRef = null;
                    DocumentSnapshot pSnap = null;
                    DocumentSnapshot cSnap = null;

                    if (userRef != null && productId != null && !productId.isEmpty()) {
                        pRef = userRef.collection("products").document(productId);
                        pSnap = tr.get(pRef);
                    }
                    if (userRef != null && customerId != null && !customerId.isEmpty() && credit > 0) {
                        cRef = userRef.collection("customers").document(customerId);
                        cSnap = tr.get(cRef);
                    }

                    // ---- then writes ----
                    if (pSnap != null && pSnap.exists() && qtyBack > 0) {
                        tr.update(pRef, "quantity", FieldValue.increment(qtyBack));
                    }
                    if (cSnap != null && cSnap.exists() && credit > 0) {
                        tr.update(cRef, "balance", FieldValue.increment(-credit));
                    }
                    tr.delete(saleRef);
                    return null;
                }).addOnSuccessListener(x -> msg("Sale deleted and stock updated"))
                .addOnFailureListener(err ->
                        // fallback: at least remove the sale record itself
                        saleRef.delete()
                                .addOnSuccessListener(y -> msg("Sale deleted"))
                                .addOnFailureListener(err2 ->
                                        msg("Could not delete sale: " + err2.getMessage())));
    }

    private void addCard(LinearLayout parent, View card) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.setMargins(dp(2), dp(5), dp(2), dp(8));
        parent.addView(card, lp);
    }

    private void addReportMetric(LinearLayout parent, String heading,
                                 String value, String explanation, int colorIdx) {
        LinearLayout card = gradientCard(PALETTE[colorIdx % PALETTE.length]);

        TextView title = text(heading, 14, 0xFFFFFFFF);
        title.setTypeface(null, 1);
        title.setPadding(0, 0, 0, dp(4));
        card.addView(title);

        TextView amount = text(value, 26, 0xFFFFFFFF);
        amount.setTypeface(null, 1);
        amount.setPadding(0, 0, 0, dp(4));
        card.addView(amount);

        TextView detail = text(explanation, 13, 0xEEFFFFFF);
        detail.setPadding(0, 0, 0, 0);
        card.addView(detail);

        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.setMargins(dp(2), 0, dp(2), dp(10));
        parent.addView(card, lp);
    }

    // ---------- AI ASSISTANT (UI + logic live in AiScreen.java) ----------
    private void showInsights() {
        stopListeners();
        currentScreen = "insights";
        base("AI ASSISTANT");

        aiScreen = new AiScreen(this, repo, storeName, storeType, chat);

        // replace the normal ScrollView (child 1) with the chat screen
        root.removeViewAt(1);
        root.addView(aiScreen.createView(), 1, new LinearLayout.LayoutParams(-1, 0, 1));
    }

    // ---------- NOTES ----------
    private void showNotes() {
        stopListeners();
        currentScreen = "notes";
        noteSearch = "";
        base("MY NOTES");

        FirebaseUser user = repo.auth().getCurrentUser();

        if (user == null) {
            msg("Please sign in again");
            showAuth();
            return;
        }

        String uid = user.getUid();

        add(text("Save your important store notes here.", 14, MUTED));

        EditText search = field("🔍  Search notes...", 0);
        add(search);

        button("＋  ADD NEW NOTE", () -> showNoteDialog(null, uid));

        notesContainer = new LinearLayout(this);
        notesContainer.setOrientation(LinearLayout.VERTICAL);
        content.addView(notesContainer, new LinearLayout.LayoutParams(-1, -2));

        search.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {}

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
                noteSearch = s.toString().replace("🔍", "").trim().toLowerCase();
                displayNotesFromCurrentData(uid);
            }

            @Override
            public void afterTextChanged(Editable s) {}
        });

        notesRegistration = db.collection("users")
                .document(uid)
                .collection("notes")
                .addSnapshotListener((snap, error) -> {
                    if (error != null) {
                        msg("Notes could not load: " + error.getMessage());
                        return;
                    }
                    displayNotes(snap, uid);
                });
    }

    private QuerySnapshot currentNotes;

    private void displayNotesFromCurrentData(String uid) {
        displayNotes(currentNotes, uid);
    }

    private void displayNotes(QuerySnapshot snap, String uid) {
        currentNotes = snap;

        if (notesContainer == null || snap == null) return;

        notesContainer.removeAllViews();

        if (snap.isEmpty()) {
            notesContainer.addView(
                    text("No notes found. Add your first note!", 15, MUTED));
            return;
        }

        int count = 0;

        for (DocumentSnapshot d : snap.getDocuments()) {
            String title = d.getString("title");
            String description = d.getString("description");

            if (title == null) title = "Untitled";
            if (description == null) description = "";

            String combined = (title + " " + description).toLowerCase();

            if (!noteSearch.isEmpty() && !combined.contains(noteSearch)) {
                continue;
            }

            LinearLayout card = gradientCard(PALETTE[count % PALETTE.length]);
            count++;

            TextView heading = text(title, 18, 0xFFFFFFFF);
            heading.setTypeface(null, 1);
            card.addView(heading);

            TextView body = text(description, 14, 0xF2FFFFFF);
            card.addView(body);

            LinearLayout actions = new LinearLayout(this);
            actions.setOrientation(LinearLayout.HORIZONTAL);
            chip(actions, "✏ EDIT", () -> showNoteDialog(d, uid));
            chip(actions, "🗑 DELETE", () -> confirmDeleteNote(d, uid));
            card.addView(actions);

            addCard(notesContainer, card);
        }

        if (count == 0) {
            notesContainer.addView(
                    text("No matching notes found.", 15, MUTED));
        }
    }

    private void showNoteDialog(DocumentSnapshot existing, String uid) {
        EditText title = field("Note title", 0);
        EditText description = field("Write your note here...", 0);

        description.setSingleLine(false);
        description.setMinLines(4);
        description.setGravity(Gravity.TOP);
        description.setInputType(
                InputType.TYPE_CLASS_TEXT
                        | InputType.TYPE_TEXT_FLAG_MULTI_LINE
                        | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES
        );

        boolean editing = existing != null;

        if (editing) {
            title.setText(existing.getString("title"));
            description.setText(existing.getString("description"));
        }

        new AlertDialog.Builder(this)
                .setTitle(editing ? "Edit Note" : "Add New Note")
                .setView(wrap(title, description))
                .setPositiveButton("SAVE", (dialog, which) -> {
                    String noteTitle = title.getText().toString().trim();
                    String noteDescription = description.getText().toString().trim();

                    if (noteTitle.isEmpty()) {
                        msg("Please enter note title");
                        return;
                    }

                    if (noteDescription.isEmpty()) {
                        msg("Please write your note");
                        return;
                    }

                    Map<String, Object> data = new HashMap<>();
                    data.put("title", noteTitle);
                    data.put("description", noteDescription);
                    data.put("updatedAt", FieldValue.serverTimestamp());

                    if (editing) {
                        db.collection("users")
                                .document(uid)
                                .collection("notes")
                                .document(existing.getId())
                                .update(data)
                                .addOnSuccessListener(v -> msg("Note updated"))
                                .addOnFailureListener(e ->
                                        msg("Could not update note: " + e.getMessage()));
                    } else {
                        data.put("createdAt", FieldValue.serverTimestamp());

                        db.collection("users")
                                .document(uid)
                                .collection("notes")
                                .add(data)
                                .addOnSuccessListener(v -> msg("Note saved"))
                                .addOnFailureListener(e ->
                                        msg("Could not save note: " + e.getMessage()));
                    }
                })
                .setNegativeButton("CANCEL", null)
                .show();
    }

    private void confirmDeleteNote(DocumentSnapshot note, String uid) {
        new AlertDialog.Builder(this)
                .setTitle("Delete Note")
                .setMessage("Are you sure you want to delete this note?")
                .setPositiveButton("DELETE", (dialog, which) -> {
                    db.collection("users")
                            .document(uid)
                            .collection("notes")
                            .document(note.getId())
                            .delete()
                            .addOnSuccessListener(v -> msg("Note deleted"))
                            .addOnFailureListener(e ->
                                    msg("Could not delete note: " + e.getMessage()));
                })
                .setNegativeButton("CANCEL", null)
                .show();
    }

    // ---------- WIDGET HELPERS ----------
    private EditText field(String hint, int type) {
        EditText e = new EditText(this);
        e.setSingleLine(true);
        e.setHint(hint);
        e.setHintTextColor(0xFF9AA5B5);
        e.setTextColor(INK);
        e.setTextSize(15);
        e.setPadding(dp(14), dp(12), dp(14), dp(12));

        GradientDrawable fieldBg = new GradientDrawable();
        fieldBg.setColor(0xFFFAF7FF);
        fieldBg.setCornerRadius(dp(14));
        fieldBg.setStroke(dp(1), 0xFFE0D4F2);
        e.setBackground(fieldBg);

        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.setMargins(0, dp(5), 0, dp(7));
        e.setLayoutParams(lp);

        if (type != 0) e.setInputType(type);
        return e;
    }

    private TextView text(String value, int size, int color) {
        TextView t = new TextView(this);
        t.setText(value);
        t.setTextSize(size);
        t.setTextColor(color);
        t.setPadding(dp(4), dp(5), dp(4), dp(5));

        if (size >= 22) t.setTypeface(null, 1);
        return t;
    }

    private void add(View v) {
        content.addView(v, new LinearLayout.LayoutParams(-1, -2));
    }

    private LinearLayout.LayoutParams btnLp() {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.setMargins(0, dp(6), 0, dp(6));
        return lp;
    }

    private MaterialButton styledButton(String label, int color) {
        MaterialButton b = new MaterialButton(this);
        b.setText(label);
        b.setTextSize(14);
        b.setTextColor(0xFFFFFFFF);
        b.setTypeface(null, 1);
        b.setAllCaps(false);
        b.setCornerRadius(dp(16));
        b.setInsetTop(0);
        b.setInsetBottom(0);
        b.setMinHeight(dp(52));
        b.setBackgroundTintList(ColorStateList.valueOf(color));
        b.setRippleColor(ColorStateList.valueOf(0x33FFFFFF));
        return b;
    }

    private void button(String label, Runnable action) {
        buttonIn(content, label, action);
    }

    private void buttonIn(LinearLayout parent, String label, Runnable action) {
        MaterialButton b = styledButton(label, ACCENT);
        b.setOnClickListener(v -> action.run());
        parent.addView(b, btnLp());
    }

    private View wrap(View... views) {
        LinearLayout l = new LinearLayout(this);
        l.setPadding(dp(20), dp(10), dp(20), dp(10));
        l.setOrientation(LinearLayout.VERTICAL);

        for (View v : views) l.addView(v);
        return l;
    }

    private String qtyText(double q) {
        return q == Math.floor(q) ? String.valueOf((long) q) : money(q);
    }

    private String money(double value) {
        return String.format(java.util.Locale.getDefault(), "%.2f", value);
    }

    private void msg(String s) {
        Toast.makeText(this,
                s == null ? "Something went wrong" : s,
                Toast.LENGTH_LONG).show();
    }

    @Override
    public void onBackPressed() {
        if ("home".equals(currentScreen) || "auth".equals(currentScreen)) {
            super.onBackPressed();
        } else {
            goBack();
        }
    }

    @Override
    protected void onDestroy() {
        stopListeners();
        super.onDestroy();
    }
}
