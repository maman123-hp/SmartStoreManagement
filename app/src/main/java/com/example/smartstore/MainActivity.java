package com.example.smartstore;

import android.content.ContentValues;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.res.ColorStateList;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.ColorFilter;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PixelFormat;
import android.graphics.PorterDuff;
import android.graphics.PorterDuffXfermode;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Environment;
import android.os.Handler;
import android.os.Looper;
import android.os.VibrationEffect;
import android.os.Vibrator;
import android.provider.MediaStore;
import android.text.Editable;
import android.text.InputType;
import android.text.TextWatcher;
import android.util.Base64;
import android.view.Gravity;
import android.view.HapticFeedbackConstants;
import android.view.View;
import android.view.WindowManager;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.PopupMenu;
import android.widget.ProgressBar;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;

import com.google.android.material.bottomsheet.BottomSheetDialog;
import com.google.android.material.button.MaterialButton;
import com.google.firebase.Timestamp;
import com.google.firebase.auth.EmailAuthProvider;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FieldValue;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.ListenerRegistration;
import com.google.firebase.firestore.QuerySnapshot;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Date;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import static com.example.smartstore.UiKit.*;

@SuppressWarnings({"rawtypes", "unchecked"})
public class MainActivity extends AppCompatActivity {

    private static final int REQ_PICK_DP = 401;

    private final FirebaseRepository repo = new FirebaseRepository();
    private final AuthManager authManager = new AuthManager();
    private final FirebaseFirestore db = FirebaseFirestore.getInstance();
    private final Handler mainHandler = new Handler(Looper.getMainLooper());

    private LinearLayout root, content, listContainer, notesContainer;
    private FrameLayout bodyFrame;
    private TextView productCountView;

    private final List chat = new ArrayList();
    private AiScreen aiScreen;

    private final List products = new ArrayList();
    private final Map customerIds = new LinkedHashMap();

    private String storeName = "My Store";
    private String storeType = "General";
    private String currentScreen = "auth";

    private String productListReturnScreen = "products";
    private String customersReturnScreen = "home";
    private String reportsReturnScreen = "home";

    private String noteSearch = "";
    private String productSearch = "";
    private boolean lowStockOnlyFilter = false;
    private String salesFilter = "ALL";

    private ListenerRegistration productsRegistration;
    private ListenerRegistration customersRegistration;
    private ListenerRegistration salesRegistration;
    private ListenerRegistration notesRegistration;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        getWindow().setStatusBarColor(SURFACE);
        getWindow().getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR);
        getWindow().setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_PAN);

        if (authManager.isSignedIn()) {
            loadStoreFast();
        } else {
            showAuth();
        }
    }

    // ---------- SUBTLE MICRO-VIBRATION ON CLICK ----------
    private void vibrateLight(View v) {
        try {
            if (v != null) {
                v.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP,
                        HapticFeedbackConstants.FLAG_IGNORE_GLOBAL_SETTING);
            }
            Vibrator vib = (Vibrator) getSystemService(Context.VIBRATOR_SERVICE);
            if (vib != null && vib.hasVibrator()) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    vib.vibrate(VibrationEffect.createOneShot(12, 45));
                } else {
                    vib.vibrate(12);
                }
            }
        } catch (Exception ignored) {
        }
    }

    private void onTap(View v, Runnable action) {
        if (v == null) return;
        v.setClickable(true);
        v.setOnClickListener(view -> {
            vibrateLight(view);
            if (action != null) action.run();
        });
    }

    // ---------- INSTANT STARTUP ----------
    private void loadStoreFast() {
        FirebaseUser u = repo.auth().getCurrentUser();
        String uid = u == null ? "default" : u.getUid();
        SharedPreferences prefs = getSharedPreferences("smart_store_prefs", MODE_PRIVATE);
        String cachedName = prefs.getString("store_name_" + uid, null);
        String cachedType = prefs.getString("store_type_" + uid, "General");

        if (cachedName != null && !cachedName.trim().isEmpty()) {
            storeName = cachedName;
            storeType = cachedType;
            showHome();

            repo.getStore(task -> {
                if (isFinishing() || isDestroyed()) return;
                if (task.isSuccessful() && task.getResult() != null && task.getResult().exists()) {
                    String n = task.getResult().getString("storeName");
                    String t = task.getResult().getString("storeType");
                    if (n != null && !n.trim().isEmpty()) {
                        storeName = n;
                        storeType = (t == null || t.trim().isEmpty()) ? "General" : t;
                        prefs.edit()
                                .putString("store_name_" + uid, storeName)
                                .putString("store_type_" + uid, storeType)
                                .apply();
                    }
                }
            });
            return;
        }

        repo.getStore(task -> {
            if (isFinishing() || isDestroyed()) return;
            if (task.isSuccessful() && task.getResult() != null) {
                DocumentSnapshot d = task.getResult();
                if (d.exists()) {
                    String savedName = d.getString("storeName");
                    String savedType = d.getString("storeType");
                    if (savedName != null && !savedName.trim().isEmpty()) storeName = savedName;
                    if (savedType != null && !savedType.trim().isEmpty()) storeType = savedType;
                    prefs.edit()
                            .putString("store_name_" + uid, storeName)
                            .putString("store_type_" + uid, storeType)
                            .apply();
                    showHome();
                } else {
                    showSetup();
                }
            } else {
                showHome();
            }
        });
    }

    private void cacheStoreLocally(String name, String type) {
        FirebaseUser u = repo.auth().getCurrentUser();
        String uid = u == null ? "default" : u.getUid();
        getSharedPreferences("smart_store_prefs", MODE_PRIVATE).edit()
                .putString("store_name_" + uid, name)
                .putString("store_type_" + uid, type)
                .apply();
    }

    private void stopListeners() {
        if (productsRegistration != null) { productsRegistration.remove(); productsRegistration = null; }
        if (customersRegistration != null) { customersRegistration.remove(); customersRegistration = null; }
        if (salesRegistration != null) { salesRegistration.remove(); salesRegistration = null; }
        if (notesRegistration != null) { notesRegistration.remove(); notesRegistration = null; }
        if (aiScreen != null) { aiScreen.stop(); aiScreen = null; }
    }

    // ---------- SAFE NUMBER PARSING ----------
    private double parseSafeDouble(String raw, double fallback) {
        if (raw == null) return fallback;
        String cleaned = raw.trim().replace(",", ".");
        if (cleaned.isEmpty()) return fallback;
        try {
            double v = Double.parseDouble(cleaned);
            return Double.isFinite(v) ? v : fallback;
        } catch (Exception e) {
            return fallback;
        }
    }

    private long parseSafeLong(String raw, long fallback) {
        if (raw == null) return fallback;
        String cleaned = raw.trim();
        if (cleaned.isEmpty()) return fallback;
        try {
            return Long.parseLong(cleaned);
        } catch (Exception e) {
            return fallback;
        }
    }

    private StoreModels.Product productFromDoc(DocumentSnapshot d) {
        if (d == null || !d.exists()) return null;
        StoreModels.Product p = new StoreModels.Product();
        p.id = d.getId();
        p.name = d.getString("name");
        if (p.name == null) p.name = "";
        p.category = d.getString("category");
        if (p.category == null) p.category = "";
        p.sku = d.getString("sku");
        if (p.sku == null) p.sku = "";
        p.costPrice = FirebaseRepository.number(d.get("costPrice"));
        p.salePrice = FirebaseRepository.number(d.get("salePrice"));
        p.quantity = Math.round(FirebaseRepository.number(d.get("quantity")));
        p.lowStockThreshold = Math.round(FirebaseRepository.number(d.get("lowStockThreshold")));
        return p;
    }

    private EditText safeSaleInput(String hint, int inputType) {
        EditText et = new EditText(this);
        et.setHint(hint);
        et.setHintTextColor(MUTED);
        et.setTextColor(INK);
        et.setTextSize(15);
        et.setSingleLine(true);
        if (inputType != 0) {
            et.setInputType(inputType);
        }
        et.setPadding(dp(this, 14), dp(this, 13), dp(this, 14), dp(this, 13));
        et.setBackground(outlined(this, SURFACE, BORDER, 12));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.setMargins(0, dp(this, 4), 0, dp(this, 8));
        et.setLayoutParams(lp);
        return et;
    }

    // ---------- BASE LAYOUT ----------
    private void base(String title) {
        root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(BG);
        root.setFitsSystemWindows(true);

        LinearLayout header = new LinearLayout(this);
        header.setOrientation(LinearLayout.HORIZONTAL);
        header.setGravity(Gravity.CENTER_VERTICAL);
        header.setBackgroundColor(SURFACE);
        header.setPadding(dp(this, 8), dp(this, 14), dp(this, 16), dp(this, 12));

        boolean showBack = !"home".equals(currentScreen) && !"auth".equals(currentScreen);

        if (showBack) {
            ImageView backBtn = new ImageView(this);
            backBtn.setImageDrawable(backArrowDrawable(this, INK, 22));
            backBtn.setScaleType(ImageView.ScaleType.CENTER);
            backBtn.setBackground(circularRipple(this));
            onTap(backBtn, this::goBack);
            header.addView(backBtn, new LinearLayout.LayoutParams(dp(this, 44), dp(this, 44)));
        }

        TextView heading = new TextView(this);
        heading.setText(title);
        heading.setTextSize(19);
        heading.setTextColor(INK);
        heading.setTypeface(Typeface.DEFAULT_BOLD);
        heading.setSingleLine(true);
        heading.setGravity(showBack ? Gravity.START : Gravity.CENTER);
        heading.setPadding(dp(this, showBack ? 8 : 0), 0, 0, 0);
        header.addView(heading, new LinearLayout.LayoutParams(0, -2, 1));

        root.addView(header);

        View topDivider = new View(this);
        topDivider.setBackgroundColor(BORDER);
        root.addView(topDivider, new LinearLayout.LayoutParams(-1, dp(this, 1)));

        bodyFrame = new FrameLayout(this);

        ScrollView scroll = new ScrollView(this);
        scroll.setVerticalScrollBarEnabled(false);
        scroll.setClipToPadding(false);

        content = new LinearLayout(this);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setPadding(dp(this, 16), dp(this, 14), dp(this, 16), dp(this, 88));
        scroll.addView(content);
        bodyFrame.addView(scroll, new LinearLayout.LayoutParams(-1, -1));

        if (!"auth".equals(currentScreen) && !"insights".equals(currentScreen) && !"setup".equals(currentScreen)) {
            bodyFrame.addView(buildFloatingAiButton());
        }

        root.addView(bodyFrame, new LinearLayout.LayoutParams(-1, 0, 1));

        if (!"auth".equals(currentScreen) && !"insights".equals(currentScreen)) {
            addBottomNavigation();
        }
        setContentView(root);
    }

    private View buildFloatingAiButton() {
        FrameLayout outerRing = new FrameLayout(this);
        GradientDrawable ringBg = new GradientDrawable(
                GradientDrawable.Orientation.TL_BR,
                new int[]{0xFF00C6FF, 0xFF7C3AED, 0xFFEC4899});
        ringBg.setShape(GradientDrawable.OVAL);
        outerRing.setBackground(ringBg);
        outerRing.setElevation(dp(this, 8));
        outerRing.setPadding(dp(this, 4), dp(this, 4), dp(this, 4), dp(this, 4));
        onTap(outerRing, this::showInsights);

        LinearLayout inner = new LinearLayout(this);
        inner.setOrientation(LinearLayout.VERTICAL);
        inner.setGravity(Gravity.CENTER);
        GradientDrawable innerBg = new GradientDrawable();
        innerBg.setShape(GradientDrawable.OVAL);
        innerBg.setColor(SURFACE);
        inner.setBackground(innerBg);

        TextView icon = text(this, "✦", 19, 0xFF7C3AED);
        icon.setTypeface(Typeface.DEFAULT_BOLD);
        icon.setGravity(Gravity.CENTER);
        inner.addView(icon);

        TextView lbl = text(this, "AI", 9, INK);
        lbl.setTypeface(Typeface.DEFAULT_BOLD);
        lbl.setGravity(Gravity.CENTER);
        inner.addView(lbl);

        outerRing.addView(inner, new FrameLayout.LayoutParams(-1, -1));

        FrameLayout.LayoutParams flp = new FrameLayout.LayoutParams(dp(this, 56), dp(this, 56));
        flp.gravity = Gravity.BOTTOM | Gravity.END;
        flp.setMargins(0, 0, dp(this, 18), dp(this, 18));
        outerRing.setLayoutParams(flp);
        return outerRing;
    }

    private void goBack() {
        if ("setup".equals(currentScreen)) {
            confirmSignOut();
        } else if ("profile_details".equals(currentScreen) || "profile_settings".equals(currentScreen)) {
            showProfile();
        } else if ("change_password".equals(currentScreen)) {
            showProfileSettings();
        } else if ("product_list".equals(currentScreen)) {
            if ("home".equals(productListReturnScreen)) {
                showHome();
            } else if ("profile".equals(productListReturnScreen)) {
                showProfile();
            } else if ("profile_details".equals(productListReturnScreen)) {
                showProfileDetails();
            } else {
                showProducts();
            }
        } else if ("customers".equals(currentScreen)) {
            if ("profile".equals(customersReturnScreen)) {
                showProfile();
            } else if ("profile_details".equals(customersReturnScreen)) {
                showProfileDetails();
            } else {
                showHome();
            }
        } else if ("reports".equals(currentScreen)) {
            if ("profile".equals(reportsReturnScreen)) {
                showProfile();
            } else if ("profile_details".equals(reportsReturnScreen)) {
                showProfileDetails();
            } else {
                showHome();
            }
        } else if (!"home".equals(currentScreen) && !"auth".equals(currentScreen)) {
            showHome();
        }
    }

    private void addBottomNavigation() {
        View divider = new View(this);
        divider.setBackgroundColor(BORDER);
        root.addView(divider, new LinearLayout.LayoutParams(-1, dp(this, 1)));

        LinearLayout nav = new LinearLayout(this);
        nav.setOrientation(LinearLayout.HORIZONTAL);
        nav.setGravity(Gravity.CENTER);
        nav.setBackgroundColor(SURFACE);
        nav.setPadding(dp(this, 12), dp(this, 6), dp(this, 12), dp(this, 8));
        nav.setElevation(dp(this, 8));

        nav.addView(navItem("⌂", "Home", "home", this::showHome));
        nav.addView(navItem("▤", "Notes", "notes", this::showNotes));
        nav.addView(navItem("♙", "My Profile", "profile", this::showProfile));

        root.addView(nav, new LinearLayout.LayoutParams(-1, dp(this, 64)));
    }

    private View navItem(String icon, String label, String screen, Runnable action) {
        LinearLayout item = new LinearLayout(this);
        item.setOrientation(LinearLayout.VERTICAL);
        item.setGravity(Gravity.CENTER);
        item.setPadding(dp(this, 6), dp(this, 4), dp(this, 6), dp(this, 4));

        boolean isProfileBranch = "profile".equals(screen) &&
                ("profile".equals(currentScreen) || "profile_details".equals(currentScreen)
                        || "profile_settings".equals(currentScreen) || "change_password".equals(currentScreen));
        boolean selected = currentScreen.equals(screen) || isProfileBranch;

        item.setBackground(ripple(this, selected ? ACCENT_SOFT : SURFACE, selected ? ACCENT : 0, 14));
        onTap(item, () -> {
            if (!currentScreen.equals(screen)) action.run();
        });

        TextView iconView = new TextView(this);
        iconView.setText(icon);
        iconView.setTextSize(20);
        iconView.setGravity(Gravity.CENTER);
        iconView.setTextColor(selected ? ACCENT : MUTED);
        iconView.setTypeface(selected ? Typeface.DEFAULT_BOLD : Typeface.DEFAULT);

        TextView labelView = new TextView(this);
        labelView.setText(label);
        labelView.setTextSize(11);
        labelView.setGravity(Gravity.CENTER);
        labelView.setSingleLine(true);
        labelView.setTextColor(selected ? ACCENT : MUTED);
        labelView.setTypeface(selected ? Typeface.DEFAULT_BOLD : Typeface.DEFAULT);

        item.addView(iconView, new LinearLayout.LayoutParams(-1, dp(this, 26)));
        item.addView(labelView, new LinearLayout.LayoutParams(-1, dp(this, 18)));

        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, -1, 1);
        lp.setMargins(dp(this, 4), 0, dp(this, 4), 0);
        item.setLayoutParams(lp);
        return item;
    }

    // ---------- SAFE BOTTOM SHEET HELPER ----------
    private static class SheetHolder {
        final BottomSheetDialog dialog;
        final LinearLayout container;
        SheetHolder(BottomSheetDialog d, LinearLayout c) {
            this.dialog = d;
            this.container = c;
        }
    }

    private SheetHolder openSheet(String titleText) {
        BottomSheetDialog sheet = new BottomSheetDialog(this);
        LinearLayout rootSheet = new LinearLayout(this);
        rootSheet.setOrientation(LinearLayout.VERTICAL);
        rootSheet.setPadding(dp(this, 20), dp(this, 14), dp(this, 20), dp(this, 24));
        rootSheet.setBackgroundColor(SURFACE);

        View handle = new View(this);
        handle.setBackground(rounded(this, BORDER, 4));
        LinearLayout.LayoutParams hlp = new LinearLayout.LayoutParams(dp(this, 40), dp(this, 4));
        hlp.gravity = Gravity.CENTER_HORIZONTAL;
        hlp.setMargins(0, 0, 0, dp(this, 14));
        rootSheet.addView(handle, hlp);

        if (titleText != null && !titleText.isEmpty()) {
            TextView title = new TextView(this);
            title.setText(titleText);
            title.setTextSize(18);
            title.setTextColor(INK);
            title.setTypeface(Typeface.DEFAULT_BOLD);
            title.setPadding(0, 0, 0, dp(this, 12));
            rootSheet.addView(title);
        }

        sheet.setContentView(rootSheet);
        return new SheetHolder(sheet, rootSheet);
    }

    // ---------- PROFESSIONAL VECTOR DRAWABLES ----------
    private Drawable googleLogoDrawable(int sizeDp) {
        final int px = dp(this, sizeDp);
        return new Drawable() {
            @Override
            public void draw(Canvas canvas) {
                float cx = px / 2f;
                float cy = px / 2f;
                float r = px * 0.38f;
                float stroke = px * 0.16f;
                RectF oval = new RectF(cx - r, cy - r, cx + r, cy + r);

                Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
                p.setStyle(Paint.Style.STROKE);
                p.setStrokeWidth(stroke);
                p.setStrokeCap(Paint.Cap.BUTT);

                p.setColor(0xFFEA4335);
                canvas.drawArc(oval, -145f, 105f, false, p);

                p.setColor(0xFFFBBC05);
                canvas.drawArc(oval, 155f, 60f, false, p);

                p.setColor(0xFF34A853);
                canvas.drawArc(oval, 45f, 110f, false, p);

                p.setColor(0xFF4285F4);
                canvas.drawArc(oval, -8f, 55f, false, p);

                Paint barPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
                barPaint.setColor(0xFF4285F4);
                barPaint.setStyle(Paint.Style.FILL);
                canvas.drawRect(cx, cy - stroke * 0.48f, cx + r + stroke * 0.42f, cy + stroke * 0.48f, barPaint);
            }
            @Override public void setAlpha(int alpha) {}
            @Override public void setColorFilter(ColorFilter colorFilter) {}
            @Override public int getOpacity() { return PixelFormat.TRANSLUCENT; }
            @Override public int getIntrinsicWidth() { return px; }
            @Override public int getIntrinsicHeight() { return px; }
        };
    }

    private Drawable mailVectorDrawable(int tint, int sizeDp) {
        final int px = dp(this, sizeDp);
        return new Drawable() {
            @Override
            public void draw(Canvas canvas) {
                Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
                p.setColor(tint);
                p.setStyle(Paint.Style.STROKE);
                p.setStrokeWidth(px * 0.08f);
                p.setStrokeJoin(Paint.Join.ROUND);
                p.setStrokeCap(Paint.Cap.ROUND);

                float padX = px * 0.16f;
                float padY = px * 0.24f;
                RectF box = new RectF(padX, padY, px - padX, px - padY);
                canvas.drawRoundRect(box, px * 0.08f, px * 0.08f, p);

                Path flap = new Path();
                flap.moveTo(padX, padY + px * 0.04f);
                flap.lineTo(px / 2f, px * 0.54f);
                flap.lineTo(px - padX, padY + px * 0.04f);
                canvas.drawPath(flap, p);
            }
            @Override public void setAlpha(int alpha) {}
            @Override public void setColorFilter(ColorFilter colorFilter) {}
            @Override public int getOpacity() { return PixelFormat.TRANSLUCENT; }
            @Override public int getIntrinsicWidth() { return px; }
            @Override public int getIntrinsicHeight() { return px; }
        };
    }

    private Drawable gearVectorDrawable(int tint, int sizeDp) {
        final int px = dp(this, sizeDp);
        return new Drawable() {
            @Override
            public void draw(Canvas canvas) {
                float cx = px / 2f;
                float cy = px / 2f;

                Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
                p.setColor(tint);
                p.setStyle(Paint.Style.STROKE);
                p.setStrokeWidth(px * 0.085f);
                p.setStrokeJoin(Paint.Join.ROUND);
                p.setStrokeCap(Paint.Cap.ROUND);

                Path gearPath = new Path();
                int teeth = 6;
                float rOuter = px * 0.37f;
                float rInner = px * 0.27f;

                for (int i = 0; i < teeth; i++) {
                    double baseAngle = Math.toRadians(i * (360.0 / teeth) - 90.0);
                    double step = Math.toRadians(360.0 / teeth);

                    double a1 = baseAngle - step * 0.24;
                    double a2 = baseAngle - step * 0.14;
                    double a3 = baseAngle + step * 0.14;
                    double a4 = baseAngle + step * 0.24;

                    float x1 = (float) (cx + Math.cos(a1) * rInner);
                    float y1 = (float) (cy + Math.sin(a1) * rInner);
                    float x2 = (float) (cx + Math.cos(a2) * rOuter);
                    float y2 = (float) (cy + Math.sin(a2) * rOuter);
                    float x3 = (float) (cx + Math.cos(a3) * rOuter);
                    float y3 = (float) (cy + Math.sin(a3) * rOuter);
                    float x4 = (float) (cx + Math.cos(a4) * rInner);
                    float y4 = (float) (cy + Math.sin(a4) * rInner);

                    if (i == 0) {
                        gearPath.moveTo(x1, y1);
                    } else {
                        gearPath.lineTo(x1, y1);
                    }
                    gearPath.lineTo(x2, y2);
                    gearPath.lineTo(x3, y3);
                    gearPath.lineTo(x4, y4);
                }
                gearPath.close();
                canvas.drawPath(gearPath, p);
                canvas.drawCircle(cx, cy, px * 0.11f, p);
            }
            @Override public void setAlpha(int alpha) {}
            @Override public void setColorFilter(ColorFilter colorFilter) {}
            @Override public int getOpacity() { return PixelFormat.TRANSLUCENT; }
            @Override public int getIntrinsicWidth() { return px; }
            @Override public int getIntrinsicHeight() { return px; }
        };
    }

    private Drawable storeVectorDrawable(int tint, int sizeDp) {
        final int px = dp(this, sizeDp);
        return new Drawable() {
            @Override
            public void draw(Canvas canvas) {
                Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
                p.setColor(tint);
                p.setStyle(Paint.Style.STROKE);
                p.setStrokeWidth(px * 0.08f);
                p.setStrokeJoin(Paint.Join.ROUND);
                p.setStrokeCap(Paint.Cap.ROUND);

                Path roof = new Path();
                roof.moveTo(px * 0.16f, px * 0.40f);
                roof.lineTo(px * 0.24f, px * 0.22f);
                roof.lineTo(px * 0.76f, px * 0.22f);
                roof.lineTo(px * 0.84f, px * 0.40f);
                roof.close();
                canvas.drawPath(roof, p);

                canvas.drawRect(px * 0.22f, px * 0.40f, px * 0.78f, px * 0.78f, p);
                canvas.drawRect(px * 0.43f, px * 0.56f, px * 0.57f, px * 0.78f, p);
            }
            @Override public void setAlpha(int alpha) {}
            @Override public void setColorFilter(ColorFilter colorFilter) {}
            @Override public int getOpacity() { return PixelFormat.TRANSLUCENT; }
            @Override public int getIntrinsicWidth() { return px; }
            @Override public int getIntrinsicHeight() { return px; }
        };
    }

    private Drawable categoryTagVectorDrawable(int tint, int sizeDp) {
        final int px = dp(this, sizeDp);
        return new Drawable() {
            @Override
            public void draw(Canvas canvas) {
                Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
                p.setColor(tint);
                p.setStyle(Paint.Style.STROKE);
                p.setStrokeWidth(px * 0.08f);
                p.setStrokeJoin(Paint.Join.ROUND);
                p.setStrokeCap(Paint.Cap.ROUND);

                Path tag = new Path();
                tag.moveTo(px * 0.22f, px * 0.22f);
                tag.lineTo(px * 0.52f, px * 0.22f);
                tag.lineTo(px * 0.80f, px * 0.50f);
                tag.lineTo(px * 0.50f, px * 0.80f);
                tag.lineTo(px * 0.22f, px * 0.52f);
                tag.close();
                canvas.drawPath(tag, p);

                Paint dot = new Paint(Paint.ANTI_ALIAS_FLAG);
                dot.setColor(tint);
                dot.setStyle(Paint.Style.FILL);
                canvas.drawCircle(px * 0.36f, px * 0.36f, px * 0.045f, dot);
            }
            @Override public void setAlpha(int alpha) {}
            @Override public void setColorFilter(ColorFilter colorFilter) {}
            @Override public int getOpacity() { return PixelFormat.TRANSLUCENT; }
            @Override public int getIntrinsicWidth() { return px; }
            @Override public int getIntrinsicHeight() { return px; }
        };
    }

    private Drawable imageVectorDrawable(int tint, int sizeDp) {
        final int px = dp(this, sizeDp);
        return new Drawable() {
            @Override
            public void draw(Canvas canvas) {
                Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
                p.setColor(tint);
                p.setStyle(Paint.Style.STROKE);
                p.setStrokeWidth(px * 0.08f);
                p.setStrokeJoin(Paint.Join.ROUND);
                p.setStrokeCap(Paint.Cap.ROUND);

                RectF frame = new RectF(px * 0.20f, px * 0.22f, px * 0.80f, px * 0.78f);
                canvas.drawRoundRect(frame, px * 0.09f, px * 0.09f, p);

                Path hills = new Path();
                hills.moveTo(px * 0.24f, px * 0.70f);
                hills.lineTo(px * 0.42f, px * 0.50f);
                hills.lineTo(px * 0.55f, px * 0.63f);
                hills.lineTo(px * 0.64f, px * 0.54f);
                hills.lineTo(px * 0.76f, px * 0.70f);
                canvas.drawPath(hills, p);

                Paint sun = new Paint(Paint.ANTI_ALIAS_FLAG);
                sun.setColor(tint);
                sun.setStyle(Paint.Style.FILL);
                canvas.drawCircle(px * 0.63f, px * 0.37f, px * 0.05f, sun);
            }
            @Override public void setAlpha(int alpha) {}
            @Override public void setColorFilter(ColorFilter colorFilter) {}
            @Override public int getOpacity() { return PixelFormat.TRANSLUCENT; }
            @Override public int getIntrinsicWidth() { return px; }
            @Override public int getIntrinsicHeight() { return px; }
        };
    }

    private Drawable lockVectorDrawable(int tint, int sizeDp) {
        final int px = dp(this, sizeDp);
        return new Drawable() {
            @Override
            public void draw(Canvas canvas) {
                Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
                p.setColor(tint);
                p.setStyle(Paint.Style.STROKE);
                p.setStrokeWidth(px * 0.08f);
                p.setStrokeJoin(Paint.Join.ROUND);
                p.setStrokeCap(Paint.Cap.ROUND);

                RectF body = new RectF(px * 0.25f, px * 0.46f, px * 0.75f, px * 0.80f);
                canvas.drawRoundRect(body, px * 0.08f, px * 0.08f, p);

                RectF shackle = new RectF(px * 0.35f, px * 0.22f, px * 0.65f, px * 0.52f);
                canvas.drawArc(shackle, 180f, 180f, false, p);
                canvas.drawLine(px * 0.35f, px * 0.37f, px * 0.35f, px * 0.46f, p);
                canvas.drawLine(px * 0.65f, px * 0.37f, px * 0.65f, px * 0.46f, p);

                Paint dot = new Paint(Paint.ANTI_ALIAS_FLAG);
                dot.setColor(tint);
                canvas.drawCircle(px * 0.50f, px * 0.63f, px * 0.05f, dot);
            }
            @Override public void setAlpha(int alpha) {}
            @Override public void setColorFilter(ColorFilter colorFilter) {}
            @Override public int getOpacity() { return PixelFormat.TRANSLUCENT; }
            @Override public int getIntrinsicWidth() { return px; }
            @Override public int getIntrinsicHeight() { return px; }
        };
    }

    private Drawable shareVectorDrawable(int tint, int sizeDp) {
        final int px = dp(this, sizeDp);
        return new Drawable() {
            @Override
            public void draw(Canvas canvas) {
                Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
                p.setColor(tint);
                p.setStyle(Paint.Style.STROKE);
                p.setStrokeWidth(px * 0.085f);
                p.setStrokeCap(Paint.Cap.ROUND);

                float lx = px * 0.28f, ly = px * 0.50f;
                float rx = px * 0.70f, ty = px * 0.26f, by = px * 0.74f;
                canvas.drawLine(lx, ly, rx, ty, p);
                canvas.drawLine(lx, ly, rx, by, p);

                Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
                fill.setColor(tint);
                fill.setStyle(Paint.Style.FILL);
                float r = px * 0.10f;
                canvas.drawCircle(lx, ly, r, fill);
                canvas.drawCircle(rx, ty, r, fill);
                canvas.drawCircle(rx, by, r, fill);
            }
            @Override public void setAlpha(int alpha) {}
            @Override public void setColorFilter(ColorFilter colorFilter) {}
            @Override public int getOpacity() { return PixelFormat.TRANSLUCENT; }
            @Override public int getIntrinsicWidth() { return px; }
            @Override public int getIntrinsicHeight() { return px; }
        };
    }

    private Drawable galleryDownloadVectorDrawable(int tint, int sizeDp) {
        final int px = dp(this, sizeDp);
        return new Drawable() {
            @Override
            public void draw(Canvas canvas) {
                Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
                p.setColor(tint);
                p.setStyle(Paint.Style.STROKE);
                p.setStrokeWidth(px * 0.085f);
                p.setStrokeCap(Paint.Cap.ROUND);
                p.setStrokeJoin(Paint.Join.ROUND);

                canvas.drawLine(px * 0.50f, px * 0.20f, px * 0.50f, px * 0.58f, p);
                Path arrow = new Path();
                arrow.moveTo(px * 0.35f, px * 0.45f);
                arrow.lineTo(px * 0.50f, px * 0.60f);
                arrow.lineTo(px * 0.65f, px * 0.45f);
                canvas.drawPath(arrow, p);

                Path tray = new Path();
                tray.moveTo(px * 0.22f, px * 0.64f);
                tray.lineTo(px * 0.22f, px * 0.78f);
                tray.lineTo(px * 0.78f, px * 0.78f);
                tray.lineTo(px * 0.78f, px * 0.64f);
                canvas.drawPath(tray, p);
            }
            @Override public void setAlpha(int alpha) {}
            @Override public void setColorFilter(ColorFilter colorFilter) {}
            @Override public int getOpacity() { return PixelFormat.TRANSLUCENT; }
            @Override public int getIntrinsicWidth() { return px; }
            @Override public int getIntrinsicHeight() { return px; }
        };
    }

    private View vectorBadgeBox(Drawable iconDrawable, int softBg, int sizeDp) {
        FrameLayout box = new FrameLayout(this);
        box.setBackground(rounded(this, softBg, 12));
        ImageView iv = new ImageView(this);
        iv.setImageDrawable(iconDrawable);
        iv.setScaleType(ImageView.ScaleType.CENTER);
        box.addView(iv, new FrameLayout.LayoutParams(-1, -1));
        box.setLayoutParams(new LinearLayout.LayoutParams(dp(this, sizeDp), dp(this, sizeDp)));
        return box;
    }

    private View authProviderBadge(boolean isGoogle) {
        LinearLayout pill = new LinearLayout(this);
        pill.setOrientation(LinearLayout.HORIZONTAL);
        pill.setGravity(Gravity.CENTER_VERTICAL);
        pill.setPadding(dp(this, 10), dp(this, 4), dp(this, 12), dp(this, 4));
        pill.setBackground(rounded(this, isGoogle ? 0xFFF1F5F9 : SUCCESS_SOFT, 10));

        ImageView icon = new ImageView(this);
        icon.setImageDrawable(isGoogle ? googleLogoDrawable(15) : mailVectorDrawable(SUCCESS, 15));
        LinearLayout.LayoutParams ilp = new LinearLayout.LayoutParams(dp(this, 15), dp(this, 15));
        ilp.setMargins(0, 0, dp(this, 6), 0);
        pill.addView(icon, ilp);

        TextView label = text(this, isGoogle ? "Google" : "Mail", 12, isGoogle ? INK : SUCCESS);
        label.setTypeface(Typeface.DEFAULT_BOLD);
        pill.addView(label);
        return pill;
    }

    // ---------- GENERAL SHARE + SAVE TO GALLERY HELPERS ----------
    private void shareReceiptAnyApp(String textBody) {
        try {
            Intent sendIntent = new Intent(Intent.ACTION_SEND);
            sendIntent.setType("text/plain");
            sendIntent.putExtra(Intent.EXTRA_SUBJECT, storeName + " - Digital Receipt");
            sendIntent.putExtra(Intent.EXTRA_TEXT, textBody);
            startActivity(Intent.createChooser(sendIntent, "Share Receipt via"));
        } catch (Exception e) {
            msg("Unable to open share options");
        }
    }

    private Bitmap generateReceiptBitmap(String productName, String customerName,
                                         long qty, double unitPrice, double total,
                                         double paid, double credit, String dateStr) {
        int width = 900;
        int height = 1080;
        Bitmap bmp = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(bmp);
        canvas.drawColor(Color.WHITE);

        Paint borderPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        borderPaint.setColor(0xFFE2E8F0);
        borderPaint.setStyle(Paint.Style.STROKE);
        borderPaint.setStrokeWidth(4f);
        canvas.drawRect(36, 36, width - 36, height - 36, borderPaint);

        Paint headerPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        headerPaint.setColor(0xFF0F172A);
        headerPaint.setTextSize(42f);
        headerPaint.setTypeface(Typeface.DEFAULT_BOLD);
        headerPaint.setTextAlign(Paint.Align.CENTER);
        canvas.drawText(storeName.toUpperCase(Locale.ROOT), width / 2f, 125f, headerPaint);

        Paint subPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        subPaint.setColor(0xFF64748B);
        subPaint.setTextSize(26f);
        subPaint.setTextAlign(Paint.Align.CENTER);
        canvas.drawText("DIGITAL SALES RECEIPT", width / 2f, 170f, subPaint);
        canvas.drawText(dateStr, width / 2f, 210f, subPaint);

        Paint linePaint = new Paint();
        linePaint.setColor(0xFFCBD5E1);
        linePaint.setStrokeWidth(2f);
        canvas.drawLine(75, 250, width - 75, 250, linePaint);

        Paint leftPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        leftPaint.setColor(0xFF475569);
        leftPaint.setTextSize(30f);
        leftPaint.setTextAlign(Paint.Align.LEFT);

        Paint rightPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        rightPaint.setColor(0xFF0F172A);
        rightPaint.setTextSize(30f);
        rightPaint.setTypeface(Typeface.DEFAULT_BOLD);
        rightPaint.setTextAlign(Paint.Align.RIGHT);

        float y = 320f;
        canvas.drawText("Customer:", 80f, y, leftPaint);
        canvas.drawText(customerName, width - 80f, y, rightPaint);

        y += 70f;
        canvas.drawText("Product:", 80f, y, leftPaint);
        canvas.drawText(productName, width - 80f, y, rightPaint);

        y += 70f;
        canvas.drawText("Quantity:", 80f, y, leftPaint);
        canvas.drawText(String.valueOf(qty), width - 80f, y, rightPaint);

        y += 70f;
        canvas.drawText("Unit Price:", 80f, y, leftPaint);
        canvas.drawText(money(unitPrice), width - 80f, y, rightPaint);

        y += 50f;
        canvas.drawLine(75, y, width - 75, y, linePaint);

        y += 75f;
        leftPaint.setColor(0xFF0F172A);
        leftPaint.setTypeface(Typeface.DEFAULT_BOLD);
        leftPaint.setTextSize(34f);
        rightPaint.setTextSize(36f);
        canvas.drawText("Total Bill:", 80f, y, leftPaint);
        canvas.drawText(money(total), width - 80f, y, rightPaint);

        y += 75f;
        leftPaint.setTextSize(31f);
        rightPaint.setTextSize(32f);
        rightPaint.setColor(0xFF16A34A);
        canvas.drawText("Amount Paid:", 80f, y, leftPaint);
        canvas.drawText(money(paid), width - 80f, y, rightPaint);

        y += 75f;
        if (credit > 0.005d) {
            rightPaint.setColor(0xFFDC2626);
            canvas.drawText("Balance Due (Credit):", 80f, y, leftPaint);
            canvas.drawText(money(credit), width - 80f, y, rightPaint);
        } else {
            rightPaint.setColor(0xFF16A34A);
            canvas.drawText("Payment Status:", 80f, y, leftPaint);
            canvas.drawText("PAID IN FULL", width - 80f, y, rightPaint);
        }

        y += 65f;
        canvas.drawLine(75, y, width - 75, y, linePaint);

        y += 70f;
        subPaint.setTextSize(26f);
        canvas.drawText("Thank you for your business!", width / 2f, y, subPaint);
        return bmp;
    }

    private void saveReceiptToGallery(Bitmap bitmap) {
        String filename = "Receipt_" + System.currentTimeMillis() + ".jpg";
        OutputStream fos = null;
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                ContentValues values = new ContentValues();
                values.put(MediaStore.Images.Media.DISPLAY_NAME, filename);
                values.put(MediaStore.Images.Media.MIME_TYPE, "image/jpeg");
                values.put(MediaStore.Images.Media.RELATIVE_PATH, Environment.DIRECTORY_PICTURES + "/SmartStore_Receipts");
                Uri imageUri = getContentResolver().insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values);
                if (imageUri != null) {
                    fos = getContentResolver().openOutputStream(imageUri);
                }
            } else {
                File dir = new File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_PICTURES), "SmartStore_Receipts");
                if (!dir.exists()) dir.mkdirs();
                File imageFile = new File(dir, filename);
                fos = new FileOutputStream(imageFile);
                sendBroadcast(new Intent(Intent.ACTION_MEDIA_SCANNER_SCAN_FILE, Uri.fromFile(imageFile)));
            }

            if (fos != null) {
                bitmap.compress(Bitmap.CompressFormat.JPEG, 95, fos);
                fos.flush();
                fos.close();
                msg("Receipt saved to Gallery");
            } else {
                msg("Could not save receipt to Gallery");
            }
        } catch (Exception e) {
            msg("Failed to save receipt: " + (e.getMessage() == null ? "Storage error" : e.getMessage()));
        }
    }

    // ---------- HELPERS ----------
    private LinearLayout heroCard() {
        LinearLayout c = new LinearLayout(this);
        c.setOrientation(LinearLayout.VERTICAL);
        c.setPadding(dp(this, 20), dp(this, 20), dp(this, 20), dp(this, 20));
        c.setBackground(gradient(this, G_BRAND, 18));
        c.setElevation(dp(this, 4));
        return c;
    }

    private void addToContent(View v, int topDp, int bottomDp) {
        content.addView(v, lp(this, topDp, bottomDp));
    }

    private void sectionHeader(String label) {
        TextView t = new TextView(this);
        t.setText(label);
        t.setTextSize(11);
        t.setTextColor(MUTED);
        t.setTypeface(Typeface.DEFAULT_BOLD);
        t.setLetterSpacing(0.08f);
        t.setPadding(dp(this, 2), dp(this, 12), dp(this, 2), dp(this, 6));
        content.addView(t);
    }

    private TextView fieldLabel(String label) {
        TextView t = text(this, label, 12, SUB_INK);
        t.setTypeface(Typeface.DEFAULT_BOLD);
        t.setPadding(dp(this, 2), dp(this, 6), 0, dp(this, 2));
        return t;
    }

    private TextView iconBox(String icon, int tint, int softBg, int sizeDp) {
        TextView ic = new TextView(this);
        ic.setText(icon);
        ic.setTextSize(Math.round(sizeDp * 0.42f));
        ic.setTextColor(tint);
        ic.setGravity(Gravity.CENTER);
        ic.setBackground(rounded(this, softBg, 12));
        ic.setLayoutParams(new LinearLayout.LayoutParams(dp(this, sizeDp), dp(this, sizeDp)));
        return ic;
    }

    // ---------- AUTH & SETUP ----------
    private void showAuth() {
        stopListeners();
        currentScreen = "auth";
        base("SMART STORE");
        content.addView(
                new AuthScreen(this, authManager, this::loadStoreFast).createView(),
                new LinearLayout.LayoutParams(-1, -2));
    }

    private void showSetup() {
        stopListeners();
        currentScreen = "setup";
        base("Store Setup");

        LinearLayout banner = heroCard();
        banner.addView(text(this, "Configure Your Workspace", 20, 0xFFFFFFFF));
        TextView sub = text(this, "Enter your store details to initialize inventory and POS.", 13, 0xFFCBD5E1);
        sub.setPadding(0, dp(this, 6), 0, 0);
        banner.addView(sub);
        addToContent(banner, 0, 14);

        LinearLayout form = card(this);
        form.addView(fieldLabel("Store / Business Name"));
        EditText name = safeSaleInput("e.g., Al-Madina Super Store", 0);
        form.addView(name);

        form.addView(fieldLabel("Business Category"));
        EditText type = safeSaleInput("e.g., Grocery, Pharmacy, Electronics", 0);
        form.addView(type);

        MaterialButton save = filledButton(this, "Complete Setup", ACCENT);
        onTap(save, () -> {
            String n = name.getText().toString().trim();
            String t = type.getText().toString().trim();
            if (n.isEmpty()) { msg("Please enter store name"); return; }
            if (t.isEmpty()) t = "General";
            String finalType = t;

            repo.saveStore(n, finalType, task -> {
                if (isFinishing() || isDestroyed()) return;
                if (task.isSuccessful()) {
                    storeName = n;
                    storeType = finalType;
                    cacheStoreLocally(storeName, storeType);
                    showHome();
                } else {
                    msg("Could not save store details");
                }
            });
        });
        form.addView(save, lp(this, 8, 4));
        addToContent(form, 0, 10);
    }

    // ---------- HOME ----------
    private void showHome() {
        stopListeners();
        currentScreen = "home";
        base("Smart Store");

        LinearLayout headerCard = heroCard();
        LinearLayout topRow = new LinearLayout(this);
        topRow.setOrientation(LinearLayout.HORIZONTAL);
        topRow.setGravity(Gravity.CENTER_VERTICAL);

        LinearLayout titleCol = new LinearLayout(this);
        titleCol.setOrientation(LinearLayout.VERTICAL);
        titleCol.addView(text(this, storeName, 22, 0xFFFFFFFF));
        TextView storeSub = text(this, storeType + " • Live Store Overview", 13, 0xFFCBD5E1);
        storeSub.setPadding(0, dp(this, 3), 0, 0);
        titleCol.addView(storeSub);
        topRow.addView(titleCol, new LinearLayout.LayoutParams(0, -2, 1));

        TextView quickPos = text(this, "+ New Sale", 13, ACCENT);
        quickPos.setTypeface(Typeface.DEFAULT_BOLD);
        quickPos.setPadding(dp(this, 14), dp(this, 9), dp(this, 14), dp(this, 9));
        quickPos.setBackground(ripple(this, SURFACE, 0, 12));
        onTap(quickPos, this::showSale);
        topRow.addView(quickPos);

        headerCard.addView(topRow);
        addToContent(headerCard, 0, 12);

        LinearLayout overview = card(this);
        TextView ot = new TextView(this);
        ot.setText("LIVE STORE PULSE (TAP TO VIEW)");
        ot.setTextSize(11);
        ot.setTextColor(MUTED);
        ot.setTypeface(Typeface.DEFAULT_BOLD);
        ot.setLetterSpacing(0.08f);
        overview.addView(ot);

        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setPadding(0, dp(this, 12), 0, dp(this, 12));
        TextView productsNum = statColumn(row, "0", "Total Items", ACCENT, () -> showProductList(false, "home"));
        row.addView(verticalDivider());
        TextView salesNum = statColumn(row, "0", "Sales Done", SUCCESS, () -> showReports("home"));
        row.addView(verticalDivider());
        TextView lowNum = statColumn(row, "0", "Low Stock", WARNING, () -> showProductList(true, "home"));
        overview.addView(row);

        LinearLayout healthRow = new LinearLayout(this);
        healthRow.setOrientation(LinearLayout.HORIZONTAL);
        TextView stockLabel = text(this, "Inventory Health", 12, SUB_INK);
        stockLabel.setTypeface(Typeface.DEFAULT_BOLD);
        healthRow.addView(stockLabel, new LinearLayout.LayoutParams(0, -2, 1));

        TextView stockPct = text(this, "0%", 12, ACCENT);
        stockPct.setTypeface(Typeface.DEFAULT_BOLD);
        healthRow.addView(stockPct);
        overview.addView(healthRow);

        ProgressBar bar = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
        bar.setMax(100);
        bar.setProgress(0);
        bar.setProgressTintList(ColorStateList.valueOf(ACCENT));
        bar.setProgressBackgroundTintList(ColorStateList.valueOf(ACCENT_SOFT));
        LinearLayout.LayoutParams barLp = new LinearLayout.LayoutParams(-1, dp(this, 8));
        barLp.setMargins(0, dp(this, 6), 0, 0);
        overview.addView(bar, barLp);
        addToContent(overview, 0, 8);

        sectionHeader("STORE OPERATIONS");

        LinearLayout gridRow1 = new LinearLayout(this);
        gridRow1.setOrientation(LinearLayout.HORIZONTAL);
        gridRow1.addView(moduleTile("Record Sale", "Billing & receipt", "🛒",
                ACCENT, ACCENT_SOFT, this::showSale), gridLeftLp());
        gridRow1.addView(moduleTile("Inventory", "Products & stock", "📦",
                INFO, INFO_SOFT, this::showProducts), gridRightLp());
        addToContent(gridRow1, 0, 10);

        LinearLayout gridRow2 = new LinearLayout(this);
        gridRow2.setOrientation(LinearLayout.HORIZONTAL);
        gridRow2.addView(moduleTile("Customers", "Ledger & payments", "👥",
                SUCCESS, SUCCESS_SOFT, () -> showCustomers("home")), gridLeftLp());
        gridRow2.addView(moduleTile("Reports", "Receipts & analytics", "📊",
                WARNING, WARNING_SOFT, () -> showReports("home")), gridRightLp());
        addToContent(gridRow2, 0, 10);

        productsRegistration = repo.listenProducts((snap, err) -> {
            if (err != null || snap == null || !"home".equals(currentScreen)) return;
            int total = 0, low = 0;
            for (DocumentSnapshot d : snap.getDocuments()) {
                StoreModels.Product p = productFromDoc(d);
                if (p == null) continue;
                total++;
                if (p.quantity <= p.lowStockThreshold) low++;
            }
            productsNum.setText(String.valueOf(total));
            lowNum.setText(String.valueOf(low));
            int health = total == 0 ? 0 : (int) (((total - low) * 100f) / total);
            bar.setProgress(health);
            stockPct.setText(health + "%");
        });

        salesRegistration = repo.listenSales((snap, err) -> {
            if (err != null || snap == null || !"home".equals(currentScreen)) return;
            salesNum.setText(String.valueOf(snap.size()));
        });
    }

    private LinearLayout.LayoutParams gridLeftLp() {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, -2, 1);
        lp.setMargins(0, 0, dp(this, 5), 0);
        return lp;
    }

    private LinearLayout.LayoutParams gridRightLp() {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, -2, 1);
        lp.setMargins(dp(this, 5), 0, 0, 0);
        return lp;
    }

    private View moduleTile(String title, String subtitle, String icon,
                            int tint, int softBg, Runnable action) {
        LinearLayout tile = new LinearLayout(this);
        tile.setOrientation(LinearLayout.VERTICAL);
        tile.setPadding(dp(this, 16), dp(this, 16), dp(this, 16), dp(this, 16));
        tile.setBackground(ripple(this, SURFACE, BORDER, 16));
        tile.setElevation(dp(this, 2));
        onTap(tile, action);

        tile.addView(iconBox(icon, tint, softBg, 46));

        TextView t = text(this, title, 16, INK);
        t.setTypeface(Typeface.DEFAULT_BOLD);
        t.setPadding(0, dp(this, 12), 0, dp(this, 2));
        tile.addView(t);

        TextView s = text(this, subtitle, 12, MUTED);
        s.setSingleLine(true);
        tile.addView(s);
        return tile;
    }

    private TextView statColumn(LinearLayout parent, String value, String label, int color, Runnable onClick) {
        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setGravity(Gravity.CENTER);
        col.setPadding(dp(this, 4), dp(this, 6), dp(this, 4), dp(this, 6));
        if (onClick != null) {
            col.setBackground(ripple(this, SURFACE, 0, 10));
            onTap(col, onClick);
        }

        TextView v = text(this, value, 22, color);
        v.setTypeface(Typeface.DEFAULT_BOLD);
        v.setGravity(Gravity.CENTER);
        col.addView(v);

        TextView l = text(this, label, 11, MUTED);
        l.setGravity(Gravity.CENTER);
        l.setPadding(0, dp(this, 2), 0, 0);
        col.addView(l);

        parent.addView(col, new LinearLayout.LayoutParams(0, -2, 1));
        return v;
    }

    private View verticalDivider() {
        View v = new View(this);
        v.setBackgroundColor(BORDER);
        v.setLayoutParams(new LinearLayout.LayoutParams(dp(this, 1), dp(this, 42)));
        return v;
    }

    // ---------- POINT OF SALE (CLEAN & FOCUSED UI) ----------
    private void showSale() {
        stopListeners();
        currentScreen = "sale";
        base("Record Sale");

        LinearLayout form = card(this);
        TextView ft = text(this, "New Sale Transaction", 16, INK);
        ft.setTypeface(Typeface.DEFAULT_BOLD);
        ft.setPadding(0, 0, 0, dp(this, 6));
        form.addView(ft);

        LinearLayout prodRow = new LinearLayout(this);
        prodRow.setOrientation(LinearLayout.HORIZONTAL);
        prodRow.setGravity(Gravity.CENTER_VERTICAL);
        prodRow.setPadding(0, dp(this, 4), 0, dp(this, 6));

        EditText product = new EditText(this);
        product.setHint("Product name");
        product.setHintTextColor(MUTED);
        product.setTextColor(INK);
        product.setTextSize(15);
        product.setSingleLine(true);
        product.setInputType(InputType.TYPE_CLASS_TEXT);
        product.setPadding(dp(this, 14), dp(this, 13), dp(this, 14), dp(this, 13));
        product.setBackground(outlined(this, SURFACE, BORDER, 12));
        LinearLayout.LayoutParams pInLp = new LinearLayout.LayoutParams(0, -2, 1);
        pInLp.setMargins(0, 0, dp(this, 8), 0);
        prodRow.addView(product, pInLp);

        TextView prodDotsBtn = text(this, "⋮", 22, ACCENT);
        prodDotsBtn.setTypeface(Typeface.DEFAULT_BOLD);
        prodDotsBtn.setGravity(Gravity.CENTER);
        prodDotsBtn.setBackground(ripple(this, ACCENT_SOFT, ACCENT, 12));
        prodRow.addView(prodDotsBtn, new LinearLayout.LayoutParams(dp(this, 48), dp(this, 48)));
        form.addView(prodRow);

        LinearLayout itemInfoBar = new LinearLayout(this);
        itemInfoBar.setOrientation(LinearLayout.HORIZONTAL);
        itemInfoBar.setGravity(Gravity.CENTER_VERTICAL);
        itemInfoBar.setPadding(dp(this, 12), dp(this, 8), dp(this, 12), dp(this, 8));
        itemInfoBar.setBackground(rounded(this, BG, 10));
        itemInfoBar.setVisibility(View.GONE);

        TextView itemRateTv = text(this, "Unit Price: 0.00", 12, INK);
        itemRateTv.setTypeface(Typeface.DEFAULT_BOLD);
        itemInfoBar.addView(itemRateTv, new LinearLayout.LayoutParams(0, -2, 1));

        TextView itemStockTv = text(this, "In Stock: 0", 12, SUCCESS);
        itemStockTv.setTypeface(Typeface.DEFAULT_BOLD);
        itemInfoBar.addView(itemStockTv);
        form.addView(itemInfoBar, lp(this, 0, 6));

        form.addView(fieldLabel("Quantity"));
        LinearLayout qtyRow = new LinearLayout(this);
        qtyRow.setOrientation(LinearLayout.HORIZONTAL);
        qtyRow.setGravity(Gravity.CENTER_VERTICAL);
        qtyRow.setPadding(0, dp(this, 2), 0, dp(this, 8));

        TextView minusBtn = text(this, "−", 20, INK);
        minusBtn.setTypeface(Typeface.DEFAULT_BOLD);
        minusBtn.setGravity(Gravity.CENTER);
        minusBtn.setBackground(ripple(this, BG, BORDER, 12));
        qtyRow.addView(minusBtn, new LinearLayout.LayoutParams(dp(this, 48), dp(this, 48)));

        EditText qty = new EditText(this);
        qty.setHint("1");
        qty.setHintTextColor(MUTED);
        qty.setTextColor(INK);
        qty.setTextSize(16);
        qty.setGravity(Gravity.CENTER);
        qty.setSingleLine(true);
        qty.setInputType(InputType.TYPE_CLASS_NUMBER);
        qty.setPadding(dp(this, 10), dp(this, 12), dp(this, 10), dp(this, 12));
        qty.setBackground(outlined(this, SURFACE, BORDER, 12));
        LinearLayout.LayoutParams qLp = new LinearLayout.LayoutParams(0, dp(this, 48), 1);
        qLp.setMargins(dp(this, 8), 0, dp(this, 8), 0);
        qtyRow.addView(qty, qLp);

        TextView plusBtn = text(this, "+", 20, ACCENT);
        plusBtn.setTypeface(Typeface.DEFAULT_BOLD);
        plusBtn.setGravity(Gravity.CENTER);
        plusBtn.setBackground(ripple(this, ACCENT_SOFT, ACCENT, 12));
        qtyRow.addView(plusBtn, new LinearLayout.LayoutParams(dp(this, 48), dp(this, 48)));
        form.addView(qtyRow);

        form.addView(fieldLabel("Amount Paid Now (Leave empty or 0 for Credit)"));
        EditText paid = safeSaleInput("Enter amount received",
                InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL);
        form.addView(paid);

        LinearLayout custRow = new LinearLayout(this);
        custRow.setOrientation(LinearLayout.HORIZONTAL);
        custRow.setGravity(Gravity.CENTER_VERTICAL);
        custRow.setPadding(0, dp(this, 4), 0, dp(this, 10));

        EditText customer = new EditText(this);
        customer.setHint("Customer name (required for credit)");
        customer.setHintTextColor(MUTED);
        customer.setTextColor(INK);
        customer.setTextSize(15);
        customer.setSingleLine(true);
        customer.setInputType(InputType.TYPE_CLASS_TEXT);
        customer.setPadding(dp(this, 14), dp(this, 13), dp(this, 14), dp(this, 13));
        customer.setBackground(outlined(this, SURFACE, BORDER, 12));
        LinearLayout.LayoutParams cInLp = new LinearLayout.LayoutParams(0, -2, 1);
        cInLp.setMargins(0, 0, dp(this, 8), 0);
        custRow.addView(customer, cInLp);

        TextView custDotsBtn = text(this, "⋮", 22, SUCCESS);
        custDotsBtn.setTypeface(Typeface.DEFAULT_BOLD);
        custDotsBtn.setGravity(Gravity.CENTER);
        custDotsBtn.setBackground(ripple(this, SUCCESS_SOFT, SUCCESS, 12));
        custRow.addView(custDotsBtn, new LinearLayout.LayoutParams(dp(this, 48), dp(this, 48)));
        form.addView(custRow);

        LinearLayout billBox = new LinearLayout(this);
        billBox.setOrientation(LinearLayout.VERTICAL);
        billBox.setPadding(dp(this, 12), dp(this, 10), dp(this, 12), dp(this, 10));
        billBox.setBackground(outlined(this, ACCENT_SOFT, ACCENT, 12));

        LinearLayout totalsRow = new LinearLayout(this);
        totalsRow.setOrientation(LinearLayout.HORIZONTAL);

        TextView totalValTv = statColumn(totalsRow, "0.00", "Total Bill", INK, null);
        totalsRow.addView(verticalDivider());
        TextView paidValTv = statColumn(totalsRow, "0.00", "Paid Now", SUCCESS, null);
        totalsRow.addView(verticalDivider());
        TextView dueValTv = statColumn(totalsRow, "0.00", "Balance Due", DANGER, null);
        billBox.addView(totalsRow);

        form.addView(billBox, lp(this, 2, 10));

        MaterialButton complete = filledButton(this, "Complete Sale & Generate Receipt", SUCCESS);
        form.addView(complete, lp(this, 2, 4));
        addToContent(form, 0, 10);

        Runnable updatePreviewOnly = () -> {
            StoreModels.Product matched = null;
            String pName = product.getText().toString().trim();
            for (Object obj : products) {
                StoreModels.Product x = (StoreModels.Product) obj;
                if (x != null && x.name != null && x.name.equalsIgnoreCase(pName)) {
                    matched = x;
                    break;
                }
            }
            if (matched == null) {
                itemInfoBar.setVisibility(View.GONE);
                totalValTv.setText("0.00");
                paidValTv.setText("0.00");
                dueValTv.setText("0.00");
                dueValTv.setTextColor(MUTED);
                return;
            }

            itemInfoBar.setVisibility(View.VISIBLE);
            itemRateTv.setText("Unit Price: " + money(matched.salePrice));
            itemStockTv.setText("In Stock: " + matched.quantity);
            itemStockTv.setTextColor(matched.quantity <= matched.lowStockThreshold ? WARNING : SUCCESS);

            long q = parseSafeLong(qty.getText().toString(), 0L);
            double totalBill = q * matched.salePrice;
            double pay = parseSafeDouble(paid.getText().toString(), 0d);
            double creditDue = Math.max(0d, totalBill - pay);

            totalValTv.setText(money(totalBill));
            paidValTv.setText(money(pay));
            dueValTv.setText(money(creditDue));
            dueValTv.setTextColor(creditDue > 0.005d ? DANGER : MUTED);
        };

        onTap(prodDotsBtn, () -> {
            if (products.isEmpty()) {
                msg("No products available in inventory.");
                return;
            }
            PopupMenu menu = new PopupMenu(this, prodDotsBtn);
            for (int i = 0; i < products.size(); i++) {
                StoreModels.Product p = (StoreModels.Product) products.get(i);
                if (p != null) {
                    menu.getMenu().add(0, i, i, p.name + "  (" + money(p.salePrice) + " • Stock: " + p.quantity + ")");
                }
            }
            menu.setOnMenuItemClickListener(item -> {
                vibrateLight(prodDotsBtn);
                int idx = item.getItemId();
                if (idx >= 0 && idx < products.size()) {
                    StoreModels.Product selected = (StoreModels.Product) products.get(idx);
                    if (selected != null) {
                        product.setText(selected.name);
                        if (qty.getText().toString().trim().isEmpty()) {
                            qty.setText("1");
                        }
                        updatePreviewOnly.run();
                    }
                }
                return true;
            });
            menu.show();
        });

        onTap(custDotsBtn, () -> {
            if (customerIds.isEmpty()) {
                msg("No registered customers found.");
                return;
            }
            PopupMenu menu = new PopupMenu(this, custDotsBtn);
            List<String> namesList = new ArrayList<String>(customerIds.values());
            for (int i = 0; i < namesList.size(); i++) {
                menu.getMenu().add(0, i, i, namesList.get(i));
            }
            menu.setOnMenuItemClickListener(item -> {
                vibrateLight(custDotsBtn);
                int idx = item.getItemId();
                if (idx >= 0 && idx < namesList.size()) {
                    customer.setText(namesList.get(idx));
                }
                return true;
            });
            menu.show();
        });

        onTap(minusBtn, () -> {
            long cur = parseSafeLong(qty.getText().toString(), 1L);
            if (cur > 1) {
                qty.setText(String.valueOf(cur - 1));
                qty.setSelection(qty.getText().length());
            }
        });

        onTap(plusBtn, () -> {
            long cur = parseSafeLong(qty.getText().toString(), 0L);
            qty.setText(String.valueOf(cur + 1));
            qty.setSelection(qty.getText().length());
        });

        TextWatcher previewWatcher = new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {}
            @Override public void afterTextChanged(Editable s) {
                updatePreviewOnly.run();
            }
        };
        product.addTextChangedListener(previewWatcher);
        qty.addTextChangedListener(previewWatcher);
        paid.addTextChangedListener(previewWatcher);

        onTap(complete, () -> {
            StoreModels.Product p = null;
            String enteredName = product.getText().toString().trim();
            for (Object obj : products) {
                StoreModels.Product x = (StoreModels.Product) obj;
                if (x != null && x.name != null && x.name.equalsIgnoreCase(enteredName)) {
                    p = x;
                    break;
                }
            }
            if (p == null || p.id == null || p.id.trim().isEmpty()) {
                msg("Please select a valid product from your inventory first.");
                return;
            }

            long q = parseSafeLong(qty.getText().toString(), 0L);
            if (q <= 0) {
                msg("Please enter a valid quantity (at least 1).");
                return;
            }
            if (q > p.quantity) {
                msg("Only " + p.quantity + " units available in stock.");
                return;
            }

            double totalBill = q * p.salePrice;
            double pay = parseSafeDouble(paid.getText().toString(), 0d);
            double dueAmount = Math.max(0d, totalBill - pay);
            if (dueAmount < 0.005d) dueAmount = 0d;

            if (pay < 0 || pay > totalBill + 0.01d) {
                msg("Paid amount cannot be negative or exceed the total bill (" + money(totalBill) + ").");
                return;
            }

            String cname = customer.getText().toString().trim();
            String cid = null;
            if (!cname.isEmpty()) {
                for (Object obj : customerIds.entrySet()) {
                    Map.Entry entry = (Map.Entry) obj;
                    if (String.valueOf(entry.getValue()).equalsIgnoreCase(cname)) {
                        cid = String.valueOf(entry.getKey());
                        break;
                    }
                }
            }

            if (dueAmount > 0d && cid == null) {
                msg("Please select or register a customer before recording credit balance (" + money(dueAmount) + ").");
                return;
            }

            final String finalProductName = p.name;
            final double finalUnitPrice = p.salePrice;
            final String finalCustName = cname.isEmpty() ? "Walk-in Customer" : cname;
            final double finalDueAmount = dueAmount;
            final String dateStr = new SimpleDateFormat("dd MMM yyyy • hh:mm a", Locale.US).format(new Date());

            complete.setEnabled(false);
            complete.setText("Processing Sale...");

            final boolean[] completedFlag = new boolean[]{false};

            Runnable timeoutWatchdog = () -> {
                if (!completedFlag[0] && !isFinishing() && !isDestroyed()) {
                    completedFlag[0] = true;
                    complete.setEnabled(true);
                    complete.setText("Complete Sale & Generate Receipt");
                    msg("Network is slow — check connection and try again.");
                }
            };
            mainHandler.postDelayed(timeoutWatchdog, 8000L);

            repo.sell(p.id, p.name, cid, q, p.salePrice, p.costPrice, pay, t -> {
                if (completedFlag[0]) return;
                completedFlag[0] = true;
                mainHandler.removeCallbacks(timeoutWatchdog);

                if (isFinishing() || isDestroyed()) return;
                complete.setEnabled(true);
                complete.setText("Complete Sale & Generate Receipt");
                if (t.isSuccessful()) {
                    product.setText("");
                    qty.setText("");
                    paid.setText("");
                    customer.setText("");
                    showDigitalReceiptSheet(finalProductName, finalCustName, q, finalUnitPrice, totalBill, pay, finalDueAmount, dateStr);
                } else {
                    String errText = t.getException() == null ? "Failed to record sale" : t.getException().getMessage();
                    msg(errText);
                }
            });
        });

        productsRegistration = repo.listenProducts((snap, e) -> {
            if (e != null || snap == null || !"sale".equals(currentScreen)) return;
            products.clear();
            for (DocumentSnapshot d : snap.getDocuments()) {
                StoreModels.Product p = productFromDoc(d);
                if (p != null) products.add(p);
            }
        });

        customersRegistration = repo.listenCustomers((snap, e) -> {
            if (e != null || snap == null || !"sale".equals(currentScreen)) return;
            customerIds.clear();
            for (DocumentSnapshot d : snap.getDocuments()) {
                String n = d.getString("name");
                String safeName = n == null ? "Unknown" : n;
                customerIds.put(d.getId(), safeName);
            }
        });
    }

    // ---------- CLEAN RECEIPT ACTION BUTTONS ("Share" & "Save" ONLY) ----------
    private View buildReceiptActionTile(Drawable iconDrawable, int tint, int softBg,
                                        String titleText, Runnable action) {
        LinearLayout tile = new LinearLayout(this);
        tile.setOrientation(LinearLayout.HORIZONTAL);
        tile.setGravity(Gravity.CENTER);
        tile.setPadding(dp(this, 12), dp(this, 12), dp(this, 12), dp(this, 12));
        tile.setBackground(ripple(this, SURFACE, BORDER, 14));
        tile.setElevation(dp(this, 2));
        onTap(tile, action);

        tile.addView(vectorBadgeBox(iconDrawable, softBg, 36));

        TextView t = text(this, titleText, 15, tint);
        t.setTypeface(Typeface.DEFAULT_BOLD);
        t.setSingleLine(true);
        LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(-2, -2);
        tlp.setMargins(dp(this, 10), 0, 0, 0);
        tile.addView(t, tlp);

        return tile;
    }

    private void showDigitalReceiptSheet(String productName, String customerName,
                                         long qty, double unitPrice, double total,
                                         double paid, double credit, String dateStr) {
        if (isFinishing() || isDestroyed()) return;
        try {
            SheetHolder sh = openSheet("");

            LinearLayout topHdr = new LinearLayout(this);
            topHdr.setOrientation(LinearLayout.VERTICAL);
            topHdr.setGravity(Gravity.CENTER);
            topHdr.setPadding(0, 0, 0, dp(this, 12));

            ImageView checkIcon = new ImageView(this);
            checkIcon.setImageDrawable(receiptCheckDrawable(this, SUCCESS, 46));
            topHdr.addView(checkIcon, new LinearLayout.LayoutParams(dp(this, 46), dp(this, 46)));

            TextView doneTitle = text(this, "Digital Receipt", 19, INK);
            doneTitle.setTypeface(Typeface.DEFAULT_BOLD);
            doneTitle.setPadding(0, dp(this, 6), 0, dp(this, 2));
            topHdr.addView(doneTitle);

            topHdr.addView(text(this, storeName + "  |  " + dateStr, 12, MUTED));
            sh.container.addView(topHdr);

            LinearLayout box = new LinearLayout(this);
            box.setOrientation(LinearLayout.VERTICAL);
            box.setPadding(dp(this, 16), dp(this, 14), dp(this, 16), dp(this, 14));
            box.setBackground(outlined(this, BG, BORDER, 14));

            addReceiptRow(box, "Customer", customerName, INK, false);
            addReceiptRow(box, "Item", productName + " (×" + qty + ")", INK, false);
            addReceiptRow(box, "Unit Rate", money(unitPrice), SUB_INK, false);

            View div = new View(this);
            div.setBackgroundColor(BORDER);
            LinearLayout.LayoutParams dlp = new LinearLayout.LayoutParams(-1, dp(this, 1));
            dlp.setMargins(0, dp(this, 8), 0, dp(this, 8));
            box.addView(div, dlp);

            addReceiptRow(box, "Total Bill", money(total), INK, true);
            addReceiptRow(box, "Amount Paid", money(paid), SUCCESS, true);
            if (credit > 0.005d) {
                addReceiptRow(box, "Balance Due (Credit)", money(credit), DANGER, true);
            } else {
                addReceiptRow(box, "Status", "PAID IN FULL", SUCCESS, true);
            }
            sh.container.addView(box, lp(this, 0, 14));

            String statusLine;
            if (credit > 0.005d && paid > 0.005d) {
                statusLine = "Balance Due (Credit): " + money(credit) + " (Partial Payment)\n";
            } else if (credit > 0.005d) {
                statusLine = "Balance Due (Credit): " + money(credit) + " (Full Credit)\n";
            } else {
                statusLine = "Status: PAID IN FULL\n";
            }

            String receiptMessage = storeName.toUpperCase(Locale.ROOT) + " — DIGITAL RECEIPT\n"
                    + "Date: " + dateStr + "\n"
                    + "Customer: " + customerName + "\n"
                    + "------------------------\n"
                    + "Item: " + productName + " x " + qty + "\n"
                    + "Rate: " + money(unitPrice) + "\n"
                    + "Total Bill: " + money(total) + "\n"
                    + "Amount Paid: " + money(paid) + "\n"
                    + statusLine
                    + "------------------------\n"
                    + "Thank you for your business!";

            LinearLayout btnRow = new LinearLayout(this);
            btnRow.setOrientation(LinearLayout.HORIZONTAL);

            View shareTile = buildReceiptActionTile(
                    shareVectorDrawable(ACCENT, 20), ACCENT, ACCENT_SOFT,
                    "Share",
                    () -> shareReceiptAnyApp(receiptMessage));
            LinearLayout.LayoutParams sLp = new LinearLayout.LayoutParams(0, -2, 1);
            sLp.setMargins(0, 0, dp(this, 6), 0);
            btnRow.addView(shareTile, sLp);

            View saveTile = buildReceiptActionTile(
                    galleryDownloadVectorDrawable(SUCCESS, 20), SUCCESS, SUCCESS_SOFT,
                    "Save",
                    () -> {
                        Bitmap receiptBmp = generateReceiptBitmap(productName, customerName, qty, unitPrice, total, paid, credit, dateStr);
                        saveReceiptToGallery(receiptBmp);
                    });
            LinearLayout.LayoutParams gLp = new LinearLayout.LayoutParams(0, -2, 1);
            gLp.setMargins(dp(this, 6), 0, 0, 0);
            btnRow.addView(saveTile, gLp);

            sh.container.addView(btnRow, lp(this, 0, 12));

            TextView closePill = text(this, "Done", 14, SUB_INK);
            closePill.setTypeface(Typeface.DEFAULT_BOLD);
            closePill.setGravity(Gravity.CENTER);
            closePill.setPadding(dp(this, 16), dp(this, 12), dp(this, 16), dp(this, 12));
            closePill.setBackground(ripple(this, BG, BORDER, 12));
            onTap(closePill, sh.dialog::dismiss);
            sh.container.addView(closePill, lp(this, 0, 4));

            sh.dialog.show();
        } catch (Exception e) {
            msg("Sale recorded! Total: " + money(total));
        }
    }

    private void addReceiptRow(LinearLayout parent, String label, String value, int valColor, boolean bold) {
        LinearLayout r = new LinearLayout(this);
        r.setOrientation(LinearLayout.HORIZONTAL);
        r.setPadding(0, dp(this, 4), 0, dp(this, 4));

        TextView l = text(this, label, 13, MUTED);
        r.addView(l, new LinearLayout.LayoutParams(0, -2, 1));

        TextView v = text(this, value, bold ? 14 : 13, valColor);
        if (bold) v.setTypeface(Typeface.DEFAULT_BOLD);
        r.addView(v);

        parent.addView(r);
    }

    // ---------- INVENTORY ----------
    private void showProducts() {
        stopListeners();
        currentScreen = "products";
        base("Inventory");

        LinearLayout catalogBanner = new LinearLayout(this);
        catalogBanner.setOrientation(LinearLayout.HORIZONTAL);
        catalogBanner.setGravity(Gravity.CENTER_VERTICAL);
        catalogBanner.setPadding(dp(this, 16), dp(this, 14), dp(this, 16), dp(this, 14));
        catalogBanner.setBackground(ripple(this, ACCENT_SOFT, ACCENT, 14));
        onTap(catalogBanner, () -> showProductList(false, "products"));

        catalogBanner.addView(iconBox("📦", ACCENT, SURFACE, 42));

        TextView bt = text(this, "View Product Catalog", 15, ACCENT_DARK);
        bt.setTypeface(Typeface.DEFAULT_BOLD);
        LinearLayout.LayoutParams bLp = new LinearLayout.LayoutParams(0, -2, 1);
        bLp.setMargins(dp(this, 12), 0, dp(this, 8), 0);
        catalogBanner.addView(bt, bLp);

        TextView arrow = text(this, "›", 24, ACCENT);
        catalogBanner.addView(arrow);
        addToContent(catalogBanner, 0, 12);

        LinearLayout form = card(this);
        TextView formTitle = text(this, "Add New Product", 17, INK);
        formTitle.setTypeface(Typeface.DEFAULT_BOLD);
        formTitle.setPadding(0, 0, 0, dp(this, 6));
        form.addView(formTitle);

        form.addView(fieldLabel("1. Product Name"));
        EditText name = safeSaleInput("Enter product name", 0);
        form.addView(name);

        form.addView(fieldLabel("2. SKU / Barcode (Optional)"));
        EditText sku = safeSaleInput("Enter SKU or barcode", 0);
        form.addView(sku);

        form.addView(fieldLabel("3. Category"));
        EditText category = safeSaleInput("Enter category", 0);
        form.addView(category);

        MaterialButton suggest = outlineButton(this, "✦ Suggest Category Automatically", ACCENT);
        onTap(suggest, () -> category.setText(AiInsights.categorize(name.getText().toString())));
        form.addView(suggest, lp(this, 2, 8));

        form.addView(fieldLabel("4. Cost Price (Purchase Rate)"));
        EditText cost = safeSaleInput("0.00",
                InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL);
        form.addView(cost);

        form.addView(fieldLabel("5. Selling Price (Retail Rate)"));
        EditText price = safeSaleInput("0.00",
                InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL);
        form.addView(price);

        form.addView(fieldLabel("6. Initial Stock Quantity"));
        EditText qty = safeSaleInput("0", InputType.TYPE_CLASS_NUMBER);
        form.addView(qty);

        form.addView(fieldLabel("7. Low-Stock Alert Limit"));
        EditText low = safeSaleInput("e.g., 5", InputType.TYPE_CLASS_NUMBER);
        form.addView(low);

        MaterialButton addBtn = filledButton(this, "Save Product", ACCENT);
        onTap(addBtn, () -> {
            try {
                String n = name.getText().toString().trim();
                double cVal = parseSafeDouble(cost.getText().toString(), -1);
                double pVal = parseSafeDouble(price.getText().toString(), -1);
                long qVal = parseSafeLong(qty.getText().toString(), -1);
                long lVal = parseSafeLong(low.getText().toString(), -1);

                if (n.isEmpty() || cVal < 0 || pVal < 0 || qVal < 0 || lVal < 0) {
                    msg("Please fill all required fields with valid numbers");
                    return;
                }

                StoreModels.Product p = new StoreModels.Product(
                        n, category.getText().toString().trim(), sku.getText().toString().trim(),
                        cVal, pVal, qVal, lVal);

                repo.addProduct(p, t -> {
                    if (isFinishing() || isDestroyed()) return;
                    if (t.isSuccessful()) {
                        msg("Product saved to inventory");
                        name.setText(""); sku.setText(""); category.setText("");
                        cost.setText(""); price.setText(""); qty.setText(""); low.setText("");
                    } else {
                        msg("Could not add product");
                    }
                });
            } catch (Exception e) {
                msg("Please fill all required fields with valid numbers");
            }
        });
        form.addView(addBtn, lp(this, 8, 4));
        addToContent(form, 0, 10);
    }

    // ---------- PRODUCT CATALOG ----------
    private void showProductList(boolean startWithLowStock, String returnToScreen) {
        stopListeners();
        currentScreen = "product_list";
        productListReturnScreen = returnToScreen == null ? "products" : returnToScreen;
        productSearch = "";
        lowStockOnlyFilter = startWithLowStock;
        base(startWithLowStock ? "Low Stock Items" : "Product Catalog");

        productCountView = text(this, "Loading...", 13, MUTED);
        productCountView.setPadding(0, 0, 0, dp(this, 6));
        content.addView(productCountView);

        EditText search = safeSaleInput("Search products...", 0);
        content.addView(search);

        LinearLayout filters = new LinearLayout(this);
        filters.setOrientation(LinearLayout.HORIZONTAL);
        filters.setPadding(0, dp(this, 4), 0, dp(this, 10));

        TextView tabAll = filterTab("All Products", !startWithLowStock);
        TextView tabLow = filterTab("Low Stock Only", startWithLowStock);

        onTap(tabAll, () -> {
            lowStockOnlyFilter = false;
            styleFilterTab(tabAll, true);
            styleFilterTab(tabLow, false);
            renderProductList();
        });
        onTap(tabLow, () -> {
            lowStockOnlyFilter = true;
            styleFilterTab(tabAll, false);
            styleFilterTab(tabLow, true);
            renderProductList();
        });

        filters.addView(tabAll);
        filters.addView(tabLow);
        content.addView(filters);

        listContainer = new LinearLayout(this);
        listContainer.setOrientation(LinearLayout.VERTICAL);
        content.addView(listContainer, new LinearLayout.LayoutParams(-1, -2));

        search.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {
                productSearch = s.toString().trim().toLowerCase();
                renderProductList();
            }
            @Override public void afterTextChanged(Editable s) {}
        });

        productsRegistration = repo.listenProducts((snap, e) -> {
            if (e != null) { msg(e.getMessage()); return; }
            products.clear();
            if (snap != null) {
                for (DocumentSnapshot d : snap.getDocuments()) {
                    StoreModels.Product p = productFromDoc(d);
                    if (p != null) products.add(p);
                }
            }
            renderProductList();
        });
    }

    private TextView filterTab(String label, boolean active) {
        TextView t = text(this, label, 12, active ? SURFACE : SUB_INK);
        t.setTypeface(Typeface.DEFAULT_BOLD);
        t.setPadding(dp(this, 16), dp(this, 8), dp(this, 16), dp(this, 8));
        t.setClickable(true);
        styleFilterTab(t, active);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-2, -2);
        lp.setMargins(0, 0, dp(this, 8), 0);
        t.setLayoutParams(lp);
        return t;
    }

    private void styleFilterTab(TextView t, boolean active) {
        t.setTextColor(active ? SURFACE : SUB_INK);
        t.setBackground(active ? rounded(this, ACCENT, 20) : outlined(this, SURFACE, BORDER, 20));
    }

    private void renderProductList() {
        if (listContainer == null || !"product_list".equals(currentScreen)) return;
        listContainer.removeAllViews();
        int shown = 0;

        for (Object obj : products) {
            StoreModels.Product p = (StoreModels.Product) obj;
            boolean lowStock = p.quantity <= p.lowStockThreshold;
            if (lowStockOnlyFilter && !lowStock) continue;

            String hay = (String.valueOf(p.name) + " " + String.valueOf(p.category)).toLowerCase();
            if (!productSearch.isEmpty() && !hay.contains(productSearch)) continue;

            LinearLayout c = card(this);

            LinearLayout top = new LinearLayout(this);
            top.setOrientation(LinearLayout.HORIZONTAL);
            top.setGravity(Gravity.CENTER_VERTICAL);

            TextView title = text(this, p.name, 16, INK);
            title.setTypeface(Typeface.DEFAULT_BOLD);
            top.addView(title, new LinearLayout.LayoutParams(0, -2, 1));

            top.addView(lowStock
                    ? badge(this, "LOW • " + p.quantity, DANGER, DANGER_SOFT)
                    : badge(this, "STOCK • " + p.quantity, SUCCESS, SUCCESS_SOFT));
            c.addView(top);

            TextView cat = text(this, (p.category == null || p.category.isEmpty() ? "General" : p.category), 12, MUTED);
            cat.setPadding(0, dp(this, 3), 0, dp(this, 10));
            c.addView(cat);

            LinearLayout metricsRow = new LinearLayout(this);
            metricsRow.setOrientation(LinearLayout.HORIZONTAL);
            metricsRow.setPadding(dp(this, 12), dp(this, 8), dp(this, 12), dp(this, 8));
            metricsRow.setBackground(rounded(this, BG, 10));

            TextView saleTv = text(this, "Sale: " + money(p.salePrice), 13, INK);
            saleTv.setTypeface(Typeface.DEFAULT_BOLD);
            metricsRow.addView(saleTv, new LinearLayout.LayoutParams(0, -2, 1));

            TextView costTv = text(this, "Cost: " + money(p.costPrice), 13, MUTED);
            metricsRow.addView(costTv);
            c.addView(metricsRow);

            LinearLayout actions = new LinearLayout(this);
            actions.setOrientation(LinearLayout.HORIZONTAL);
            actions.setPadding(0, dp(this, 10), 0, 0);
            actionPill(actions, "Edit Stock / Price", ACCENT, ACCENT_SOFT, () -> editProductBottomSheet(p), true);
            actionPill(actions, "Delete", DANGER, DANGER_SOFT, () ->
                    new AlertDialog.Builder(this)
                            .setTitle("Delete Product")
                            .setMessage("Remove \"" + p.name + "\"?")
                            .setPositiveButton("Delete", (a, b) ->
                                    repo.deleteProduct(p.id, t -> msg(t.isSuccessful() ? "Deleted" : "Failed")))
                            .setNegativeButton("Cancel", null)
                            .show(), false);
            c.addView(actions);

            addCard(listContainer, c);
            shown++;
        }

        if (productCountView != null) {
            productCountView.setText("Showing " + shown + " of " + products.size() + " items");
        }
        if (shown == 0) {
            listContainer.addView(emptyState("No matching products found."));
        }
    }

    private void editProductBottomSheet(StoreModels.Product p) {
        SheetHolder sh = openSheet("Update " + p.name);

        EditText price = safeSaleInput("Selling price",
                InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL);
        EditText qty = safeSaleInput("Stock quantity", InputType.TYPE_CLASS_NUMBER);
        price.setText(String.valueOf(p.salePrice));
        qty.setText(String.valueOf(p.quantity));

        sh.container.addView(price);
        sh.container.addView(qty);

        MaterialButton save = filledButton(this, "Save Changes", ACCENT);
        onTap(save, () -> {
            double pVal = parseSafeDouble(price.getText().toString(), -1);
            long qVal = parseSafeLong(qty.getText().toString(), -1);
            if (pVal < 0 || qVal < 0) {
                msg("Enter valid numbers");
                return;
            }
            Map m = new HashMap();
            m.put("salePrice", pVal);
            m.put("quantity", qVal);
            repo.updateProduct(p.id, m, t -> msg(t.isSuccessful() ? "Updated" : "Failed"));
            sh.dialog.dismiss();
        });
        sh.container.addView(save, lp(this, 8, 4));
        sh.dialog.show();
    }

    // ---------- CUSTOMERS & LEDGER HISTORY ----------
    private void showCustomers(String returnToScreen) {
        stopListeners();
        currentScreen = "customers";
        customersReturnScreen = returnToScreen == null ? "home" : returnToScreen;
        base("Customers & Ledger");

        LinearLayout form = card(this);
        TextView ft = text(this, "Register Customer", 16, INK);
        ft.setTypeface(Typeface.DEFAULT_BOLD);
        ft.setPadding(0, 0, 0, dp(this, 6));
        form.addView(ft);

        EditText name = safeSaleInput("Customer name", 0);
        EditText phone = safeSaleInput("Phone number", InputType.TYPE_CLASS_PHONE);
        form.addView(name);
        form.addView(phone);

        MaterialButton addBtn = filledButton(this, "Add Customer", ACCENT);
        onTap(addBtn, () -> {
            if (name.getText().toString().trim().isEmpty()) { msg("Enter customer name"); return; }
            Map c = new HashMap();
            c.put("name", name.getText().toString().trim());
            c.put("phone", phone.getText().toString().trim());
            c.put("balance", 0d);

            repo.addCustomer(c, t -> {
                if (isFinishing() || isDestroyed()) return;
                if (t.isSuccessful()) {
                    msg("Customer added");
                    name.setText(""); phone.setText("");
                } else {
                    msg("Could not add customer");
                }
            });
        });
        form.addView(addBtn, lp(this, 6, 4));
        addToContent(form, 0, 12);

        sectionHeader("CUSTOMER LEDGER");

        listContainer = new LinearLayout(this);
        listContainer.setOrientation(LinearLayout.VERTICAL);
        content.addView(listContainer, new LinearLayout.LayoutParams(-1, -2));

        customersRegistration = repo.listenCustomers((snap, e) -> {
            if (e != null) { msg(e.getMessage()); return; }
            customerIds.clear();
            listContainer.removeAllViews();

            if (snap == null || snap.isEmpty()) {
                listContainer.addView(emptyState("No customers registered yet."));
                return;
            }

            for (DocumentSnapshot d : snap.getDocuments()) {
                String n = d.getString("name");
                String phoneValue = d.getString("phone");
                if (n == null) n = "Unknown";
                if (phoneValue == null) phoneValue = "";
                customerIds.put(d.getId(), n);

                double bal = FirebaseRepository.number(d.get("balance"));
                boolean hasDebt = bal > 0.005d;

                LinearLayout c = card(this);
                onTap(c, () -> showCustomerLedgerSheet(d));

                LinearLayout top = new LinearLayout(this);
                top.setOrientation(LinearLayout.HORIZONTAL);
                top.setGravity(Gravity.CENTER_VERTICAL);

                LinearLayout infoCol = new LinearLayout(this);
                infoCol.setOrientation(LinearLayout.VERTICAL);
                TextView nameTv = text(this, n, 16, INK);
                nameTv.setTypeface(Typeface.DEFAULT_BOLD);
                infoCol.addView(nameTv);

                if (!phoneValue.isEmpty()) {
                    infoCol.addView(text(this, phoneValue, 12, MUTED));
                }
                top.addView(infoCol, new LinearLayout.LayoutParams(0, -2, 1));

                top.addView(hasDebt
                        ? badge(this, "DUE: " + money(bal), DANGER, DANGER_SOFT)
                        : badge(this, "SETTLED", SUCCESS, SUCCESS_SOFT));

                TextView menuButton = text(this, "⋮", 22, MUTED);
                menuButton.setGravity(Gravity.CENTER);
                onTap(menuButton, () -> showCustomerMenu(menuButton, d));
                top.addView(menuButton, new LinearLayout.LayoutParams(dp(this, 36), dp(this, 36)));
                c.addView(top);

                LinearLayout actions = new LinearLayout(this);
                actions.setOrientation(LinearLayout.HORIZONTAL);
                actions.setPadding(0, dp(this, 12), 0, 0);
                actionPill(actions, "View Ledger", ACCENT, ACCENT_SOFT,
                        () -> showCustomerLedgerSheet(d), true);
                actionPill(actions, "Receive Payment", SUCCESS, SUCCESS_SOFT,
                        () -> showPaymentSheet(d), false);
                c.addView(actions);

                addCard(listContainer, c);
            }
        });
    }

    private void showCustomerLedgerSheet(DocumentSnapshot customer) {
        if (isFinishing() || isDestroyed()) return;
        String name = customer.getString("name") == null ? "Customer" : customer.getString("name");
        double currentBal = FirebaseRepository.number(customer.get("balance"));

        SheetHolder sh = openSheet(name + " — Ledger History");

        LinearLayout balCard = new LinearLayout(this);
        balCard.setOrientation(LinearLayout.HORIZONTAL);
        balCard.setGravity(Gravity.CENTER_VERTICAL);
        balCard.setPadding(dp(this, 14), dp(this, 12), dp(this, 14), dp(this, 12));
        balCard.setBackground(outlined(this, currentBal > 0.005d ? DANGER_SOFT : SUCCESS_SOFT,
                currentBal > 0.005d ? DANGER : SUCCESS, 12));

        TextView bLbl = text(this, "Current Pending Balance", 13, INK);
        bLbl.setTypeface(Typeface.DEFAULT_BOLD);
        balCard.addView(bLbl, new LinearLayout.LayoutParams(0, -2, 1));

        TextView bVal = text(this, money(currentBal), 17, currentBal > 0.005d ? DANGER : SUCCESS);
        bVal.setTypeface(Typeface.DEFAULT_BOLD);
        balCard.addView(bVal);
        sh.container.addView(balCard, lp(this, 0, 10));

        ScrollView sv = new ScrollView(this);
        sv.setVerticalScrollBarEnabled(false);
        LinearLayout entriesList = new LinearLayout(this);
        entriesList.setOrientation(LinearLayout.VERTICAL);
        entriesList.addView(text(this, "Loading transaction history...", 13, MUTED));
        sv.addView(entriesList);

        LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(-1, dp(this, 240));
        slp.setMargins(0, 0, 0, dp(this, 12));
        sh.container.addView(sv, slp);

        SimpleDateFormat sdf = new SimpleDateFormat("dd MMM yyyy • hh:mm a", Locale.US);
        StringBuilder shareLedger = new StringBuilder();
        shareLedger.append(storeName.toUpperCase(Locale.ROOT)).append(" — ACCOUNT STATEMENT\n")
                .append("Customer: ").append(name).append("\n")
                .append("Current Due Balance: ").append(money(currentBal)).append("\n")
                .append("------------------------\n");

        ListenerRegistration reg = repo.listenCustomerLedger(customer.getId(), (snap, err) -> {
            entriesList.removeAllViews();
            if (err != null || snap == null || snap.isEmpty()) {
                entriesList.addView(emptyState("No credit or payment records found yet."));
                return;
            }
            int idx = 0;
            for (DocumentSnapshot d : snap.getDocuments()) {
                String type = d.getString("type");
                String title = d.getString("title");
                double amt = FirebaseRepository.number(d.get("amount"));
                double balAfter = FirebaseRepository.number(d.get("balanceAfter"));
                Timestamp ts = d.getTimestamp("createdAt");
                String when = ts != null ? sdf.format(ts.toDate()) : "Recent";
                boolean isCredit = "CREDIT".equals(type);

                if (idx < 8) {
                    shareLedger.append(isCredit ? "+ Credit: " : "- Paid: ")
                            .append(money(amt)).append(" (").append(title == null ? "" : title).append(")\n");
                }
                idx++;

                LinearLayout row = new LinearLayout(this);
                row.setOrientation(LinearLayout.HORIZONTAL);
                row.setGravity(Gravity.CENTER_VERTICAL);
                row.setPadding(dp(this, 12), dp(this, 10), dp(this, 12), dp(this, 10));
                row.setBackground(outlined(this, BG, BORDER, 10));

                LinearLayout left = new LinearLayout(this);
                left.setOrientation(LinearLayout.VERTICAL);
                TextView t1 = text(this, title == null ? (isCredit ? "Credit Sale" : "Payment") : title, 14, INK);
                t1.setTypeface(Typeface.DEFAULT_BOLD);
                left.addView(t1);
                left.addView(text(this, when + " • Bal: " + money(balAfter), 11, MUTED));
                row.addView(left, new LinearLayout.LayoutParams(0, -2, 1));

                TextView amtTv = text(this, (isCredit ? "+" : "-") + money(amt), 14, isCredit ? DANGER : SUCCESS);
                amtTv.setTypeface(Typeface.DEFAULT_BOLD);
                row.addView(amtTv);

                entriesList.addView(row, lp(this, 0, 8));
            }
        });

        sh.dialog.setOnDismissListener(dialog -> {
            if (reg != null) reg.remove();
        });

        MaterialButton shareStmtBtn = filledButton(this, "Share Statement", ACCENT);
        onTap(shareStmtBtn, () -> shareReceiptAnyApp(shareLedger.toString()));
        sh.container.addView(shareStmtBtn, lp(this, 0, 4));
        sh.dialog.show();
    }

    private void showPaymentSheet(DocumentSnapshot customer) {
        String name = customer.getString("name");
        SheetHolder sh = openSheet("Receive Payment • " + (name == null ? "" : name));

        EditText amount = safeSaleInput("Enter amount received",
                InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL);
        sh.container.addView(amount);

        MaterialButton confirm = filledButton(this, "Record Payment", SUCCESS);
        onTap(confirm, () -> {
            double value = parseSafeDouble(amount.getText().toString(), -1);
            if (value <= 0) {
                msg("Enter a valid amount");
                return;
            }
            repo.recordPayment(customer.getId(), value, task -> {
                if (task.isSuccessful()) {
                    applyCollectedPaymentToSales(customer.getId(), value);
                    msg("Payment recorded and updated in Reports");
                } else {
                    msg("Failed: " + (task.getException() == null ? "Error" : task.getException().getMessage()));
                }
            });
            sh.dialog.dismiss();
        });
        sh.container.addView(confirm, lp(this, 8, 4));
        sh.dialog.show();
    }

    private void applyCollectedPaymentToSales(String customerId, double paymentAmount) {
        FirebaseUser user = repo.auth().getCurrentUser();
        if (user == null || customerId == null || customerId.isEmpty() || paymentAmount <= 0) return;

        db.collection("users").document(user.getUid())
                .collection("sales")
                .whereEqualTo("customerId", customerId)
                .get()
                .addOnSuccessListener(snap -> {
                    if (snap == null || snap.isEmpty()) return;

                    List<DocumentSnapshot> creditSales = new ArrayList<DocumentSnapshot>();
                    for (DocumentSnapshot d : snap.getDocuments()) {
                        Map row = d.getData();
                        if (row == null) continue;
                        double qty = FirebaseRepository.number(row.get("quantity"));
                        double unitPrice = FirebaseRepository.number(row.get("unitPrice"));
                        double total = row.containsKey("total") ? FirebaseRepository.number(row.get("total")) : qty * unitPrice;
                        double paid = FirebaseRepository.number(row.get("paid"));
                        double credit = row.containsKey("credit") ? FirebaseRepository.number(row.get("credit")) : Math.max(0d, total - paid);
                        if (credit > 0.005d) {
                            creditSales.add(d);
                        }
                    }

                    Collections.sort(creditSales, (a, b) -> {
                        Timestamp t1 = a.getTimestamp("createdAt");
                        Timestamp t2 = b.getTimestamp("createdAt");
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
                        double qty = FirebaseRepository.number(row.get("quantity"));
                        double unitPrice = FirebaseRepository.number(row.get("unitPrice"));
                        double total = row.containsKey("total") ? FirebaseRepository.number(row.get("total")) : qty * unitPrice;
                        double paid = FirebaseRepository.number(row.get("paid"));
                        double credit = row.containsKey("credit") ? FirebaseRepository.number(row.get("credit")) : Math.max(0d, total - paid);

                        double settle = Math.min(remaining, credit);
                        double newPaid = paid + settle;
                        double newCredit = Math.max(0d, credit - settle);
                        if (newCredit < 0.005d) newCredit = 0d;

                        Map upd = new HashMap();
                        upd.put("paid", newPaid);
                        upd.put("credit", newCredit);
                        d.getReference().update(upd);

                        remaining -= settle;
                    }
                });
    }

    private void showCustomerMenu(View anchor, DocumentSnapshot customer) {
        PopupMenu menu = new PopupMenu(this, anchor);
        menu.getMenu().add("View Ledger History");
        menu.getMenu().add("Receive Payment");
        menu.getMenu().add("Delete Customer");
        menu.setOnMenuItemClickListener(item -> {
            vibrateLight(anchor);
            String title = item.getTitle().toString();
            if ("View Ledger History".equals(title)) {
                showCustomerLedgerSheet(customer);
            } else if ("Receive Payment".equals(title)) {
                showPaymentSheet(customer);
            } else {
                new AlertDialog.Builder(this)
                        .setTitle("Delete Customer")
                        .setMessage("Remove this customer?")
                        .setPositiveButton("Delete", (d, w) ->
                                repo.deleteCustomer(customer.getId(), t -> msg(t.isSuccessful() ? "Deleted" : (t.getException() == null ? "Failed" : t.getException().getMessage()))))
                        .setNegativeButton("Cancel", null)
                        .show();
            }
            return true;
        });
        menu.show();
    }

    // ---------- REPORTS ----------
    private void showReports(String returnToScreen) {
        stopListeners();
        currentScreen = "reports";
        reportsReturnScreen = returnToScreen == null ? "home" : returnToScreen;
        salesFilter = "ALL";
        base("Reports & Analytics");

        LinearLayout metrics = new LinearLayout(this);
        metrics.setOrientation(LinearLayout.VERTICAL);
        content.addView(metrics, new LinearLayout.LayoutParams(-1, -2));

        sectionHeader("TRANSACTION HISTORY");

        LinearLayout filters = new LinearLayout(this);
        filters.setOrientation(LinearLayout.HORIZONTAL);
        filters.setPadding(0, dp(this, 2), 0, dp(this, 10));

        TextView fAll = filterTab("All", true);
        TextView fPaid = filterTab("Paid", false);
        TextView fCred = filterTab("Credit", false);
        filters.addView(fAll);
        filters.addView(fPaid);
        filters.addView(fCred);
        content.addView(filters);

        LinearLayout salesList = new LinearLayout(this);
        salesList.setOrientation(LinearLayout.VERTICAL);
        content.addView(salesList, new LinearLayout.LayoutParams(-1, -2));

        Runnable[] rerender = new Runnable[1];
        onTap(fAll, () -> {
            salesFilter = "ALL";
            styleFilterTab(fAll, true); styleFilterTab(fPaid, false); styleFilterTab(fCred, false);
            if (rerender[0] != null) rerender[0].run();
        });
        onTap(fPaid, () -> {
            salesFilter = "PAID";
            styleFilterTab(fAll, false); styleFilterTab(fPaid, true); styleFilterTab(fCred, false);
            if (rerender[0] != null) rerender[0].run();
        });
        onTap(fCred, () -> {
            salesFilter = "CREDIT";
            styleFilterTab(fAll, false); styleFilterTab(fPaid, false); styleFilterTab(fCred, true);
            if (rerender[0] != null) rerender[0].run();
        });

        salesRegistration = repo.listenSales((snap, e) -> {
            if (e != null) { msg("Error: " + e.getMessage()); return; }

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
                        double saleTotal = row.containsKey("total") ? FirebaseRepository.number(row.get("total")) : qty * unitPrice;
                        double saleProfit = row.containsKey("grossProfit") ? FirebaseRepository.number(row.get("grossProfit")) : qty * (unitPrice - unitCost);
                        double salePaid = FirebaseRepository.number(row.get("paid"));
                        double saleCredit = row.containsKey("credit") ? FirebaseRepository.number(row.get("credit")) : Math.max(0, saleTotal - salePaid);
                        if (saleCredit < 0.005d) saleCredit = 0d;

                        revenue += saleTotal; profit += saleProfit; paid += salePaid; credit += saleCredit;
                        count++;

                        if ("PAID".equals(salesFilter) && saleCredit > 0) continue;
                        if ("CREDIT".equals(salesFilter) && saleCredit <= 0) continue;
                        shown++;

                        String productName = row.get("productName") == null ? "Unknown" : String.valueOf(row.get("productName"));
                        LinearLayout c = card(this);
                        onTap(c, () -> openSavedReceiptFromDoc(d));

                        LinearLayout top = new LinearLayout(this);
                        top.setOrientation(LinearLayout.HORIZONTAL);
                        top.setGravity(Gravity.CENTER_VERTICAL);

                        TextView pTitle = text(this, productName + " (×" + qtyText(qty) + ")", 15, INK);
                        pTitle.setTypeface(Typeface.DEFAULT_BOLD);
                        top.addView(pTitle, new LinearLayout.LayoutParams(0, -2, 1));

                        top.addView(saleCredit > 0
                                ? badge(this, "DUE: " + money(saleCredit), WARNING, WARNING_SOFT)
                                : badge(this, "PAID", SUCCESS, SUCCESS_SOFT));

                        TextView menuBtn = text(this, "⋮", 22, MUTED);
                        menuBtn.setGravity(Gravity.CENTER);
                        onTap(menuBtn, () -> showSaleOptionsMenu(menuBtn, d));
                        top.addView(menuBtn, new LinearLayout.LayoutParams(dp(this, 34), dp(this, 34)));
                        c.addView(top);

                        LinearLayout breakdown = new LinearLayout(this);
                        breakdown.setOrientation(LinearLayout.HORIZONTAL);
                        breakdown.setPadding(dp(this, 12), dp(this, 8), dp(this, 12), dp(this, 8));
                        breakdown.setBackground(rounded(this, BG, 10));
                        LinearLayout.LayoutParams bLp = lp(this, 8, 0);

                        TextView t1 = text(this, "Bill: " + money(saleTotal) + "  |  Paid: " + money(salePaid), 12, INK);
                        t1.setTypeface(Typeface.DEFAULT_BOLD);
                        breakdown.addView(t1, new LinearLayout.LayoutParams(0, -2, 1));

                        TextView t2 = text(this, "Profit: +" + money(saleProfit), 12, SUCCESS);
                        t2.setTypeface(Typeface.DEFAULT_BOLD);
                        breakdown.addView(t2);
                        c.addView(breakdown, bLp);

                        addCard(salesList, c);
                    }
                }

                LinearLayout r1 = new LinearLayout(this);
                r1.setOrientation(LinearLayout.HORIZONTAL);
                r1.addView(kpiBox("REVENUE", money(revenue), count + " sales", ACCENT), gridLeftLp());
                r1.addView(kpiBox("GROSS PROFIT", money(profit), "Net margin", SUCCESS), gridRightLp());
                metrics.addView(r1);

                LinearLayout r2 = new LinearLayout(this);
                r2.setOrientation(LinearLayout.HORIZONTAL);
                r2.addView(kpiBox("CASH RECEIVED", money(paid), "Settled", INFO), gridLeftLp());
                r2.addView(kpiBox("PENDING CREDIT", money(credit), "Receivables", DANGER), gridRightLp());
                metrics.addView(r2, lp(this, 10, 6));

                if (shown == 0) salesList.addView(emptyState("No transactions in this category."));
            };
            rerender[0].run();
        });
    }

    private void showSaleOptionsMenu(View anchor, DocumentSnapshot sale) {
        PopupMenu menu = new PopupMenu(this, anchor);
        menu.getMenu().add("View Receipt");
        menu.getMenu().add("Delete");
        menu.getMenu().add("Cancel");
        menu.setOnMenuItemClickListener(item -> {
            vibrateLight(anchor);
            String choice = item.getTitle().toString();
            if ("View Receipt".equals(choice)) {
                openSavedReceiptFromDoc(sale);
            } else if ("Delete".equals(choice)) {
                confirmDeleteSale(sale);
            }
            return true;
        });
        menu.show();
    }

    private void openSavedReceiptFromDoc(DocumentSnapshot sale) {
        Map row = sale.getData();
        if (row == null) return;

        String productName = row.get("productName") == null ? "Unknown Product" : String.valueOf(row.get("productName"));
        long qty = Math.round(FirebaseRepository.number(row.get("quantity")));
        double unitPrice = FirebaseRepository.number(row.get("unitPrice"));
        double total = row.containsKey("total") ? FirebaseRepository.number(row.get("total")) : qty * unitPrice;
        double paid = FirebaseRepository.number(row.get("paid"));
        double credit = row.containsKey("credit") ? FirebaseRepository.number(row.get("credit")) : Math.max(0d, total - paid);
        if (credit < 0.005d) credit = 0d;

        Timestamp ts = sale.getTimestamp("createdAt");
        String dateStr = ts != null
                ? new SimpleDateFormat("dd MMM yyyy • hh:mm a", Locale.US).format(ts.toDate())
                : "Recorded Transaction";

        String customerId = row.get("customerId") == null ? null : String.valueOf(row.get("customerId"));
        if (customerId != null && !customerId.isEmpty()) {
            FirebaseUser user = repo.auth().getCurrentUser();
            if (user != null) {
                final double finalCredit = credit;
                db.collection("users").document(user.getUid())
                        .collection("customers").document(customerId).get()
                        .addOnSuccessListener(cDoc -> {
                            String cName = (cDoc != null && cDoc.exists() && cDoc.getString("name") != null)
                                    ? cDoc.getString("name") : "Customer";
                            showDigitalReceiptSheet(productName, cName, qty, unitPrice, total, paid, finalCredit, dateStr);
                        })
                        .addOnFailureListener(err ->
                                showDigitalReceiptSheet(productName, "Customer", qty, unitPrice, total, paid, finalCredit, dateStr));
                return;
            }
        }
        showDigitalReceiptSheet(productName, "Walk-in Customer", qty, unitPrice, total, paid, credit, dateStr);
    }

    private LinearLayout kpiBox(String label, String value, String sub, int accent) {
        LinearLayout box = card(this);
        TextView l = text(this, label, 10, MUTED);
        l.setTypeface(Typeface.DEFAULT_BOLD);
        l.setLetterSpacing(0.06f);
        box.addView(l);

        TextView v = text(this, value, 20, accent);
        v.setTypeface(Typeface.DEFAULT_BOLD);
        v.setPadding(0, dp(this, 4), 0, dp(this, 2));
        box.addView(v);

        box.addView(text(this, sub, 11, MUTED));
        return box;
    }

    private void confirmDeleteSale(DocumentSnapshot sale) {
        Map row = sale.getData();
        double qty = row == null ? 0 : FirebaseRepository.number(row.get("quantity"));
        double unitPrice = row == null ? 0 : FirebaseRepository.number(row.get("unitPrice"));
        double total = row == null ? 0 : (row.containsKey("total") ? FirebaseRepository.number(row.get("total")) : qty * unitPrice);
        double paid = row == null ? 0 : FirebaseRepository.number(row.get("paid"));
        double creditValue = row == null ? 0 : (row.containsKey("credit") ? FirebaseRepository.number(row.get("credit")) : Math.max(0, total - paid));

        if (creditValue > 0.005d) {
            new AlertDialog.Builder(this)
                    .setTitle("Cannot Delete Receipt")
                    .setMessage("A balance of " + money(creditValue) + " is still unpaid on this receipt. Please collect the due payment from Customers first before deleting.")
                    .setPositiveButton("OK", null)
                    .show();
            return;
        }

        String name = row == null || row.get("productName") == null ? "this receipt" : String.valueOf(row.get("productName"));
        new AlertDialog.Builder(this)
                .setTitle("Delete Receipt")
                .setMessage("Delete \"" + name + "\" receipt? Sold stock will remain deducted from inventory.")
                .setPositiveButton("Delete", (d, w) -> deleteSaleWithoutStockRestore(sale))
                .setNegativeButton("Cancel", null)
                .show();
    }

    private void deleteSaleWithoutStockRestore(DocumentSnapshot sale) {
        sale.getReference().delete()
                .addOnSuccessListener(x -> msg("Receipt deleted"))
                .addOnFailureListener(err -> msg("Failed to delete receipt"));
    }

    // ---------- AI ASSISTANT ----------
    private void showInsights() {
        stopListeners();
        currentScreen = "insights";
        base("Store Intelligence");

        aiScreen = new AiScreen(this, repo, storeName, storeType, chat);
        root.removeViewAt(2);
        root.addView(aiScreen.createView(), 2, new LinearLayout.LayoutParams(-1, 0, 1));
    }

    // ---------- NOTES ----------
    private void showNotes() {
        stopListeners();
        currentScreen = "notes";
        noteSearch = "";
        base("Store Notes");

        FirebaseUser user = repo.auth().getCurrentUser();
        if (user == null) { msg("Please sign in again"); showAuth(); return; }
        String uid = user.getUid();

        EditText search = safeSaleInput("Search notes...", 0);
        content.addView(search);

        MaterialButton newNoteBtn = filledButton(this, "+ Create New Note", ACCENT);
        onTap(newNoteBtn, () -> showNoteBottomSheet(null, uid));
        addToContent(newNoteBtn, 2, 12);

        notesContainer = new LinearLayout(this);
        notesContainer.setOrientation(LinearLayout.VERTICAL);
        content.addView(notesContainer, new LinearLayout.LayoutParams(-1, -2));

        search.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {
                noteSearch = s.toString().trim().toLowerCase();
                displayNotes(currentNotes, uid);
            }
            @Override public void afterTextChanged(Editable s) {}
        });

        notesRegistration = db.collection("users").document(uid).collection("notes")
                .addSnapshotListener((snap, error) -> {
                    if (error != null) { msg("Error: " + error.getMessage()); return; }
                    displayNotes(snap, uid);
                });
    }

    private QuerySnapshot currentNotes;

    private void displayNotes(QuerySnapshot snap, String uid) {
        currentNotes = snap;
        if (notesContainer == null || snap == null) return;
        notesContainer.removeAllViews();

        if (snap.isEmpty()) {
            notesContainer.addView(emptyState("No notes yet. Tap \"Create New Note\" to add one."));
            return;
        }

        int count = 0;
        for (DocumentSnapshot d : snap.getDocuments()) {
            String title = d.getString("title");
            String description = d.getString("description");
            if (title == null) title = "Untitled";
            if (description == null) description = "";

            if (!noteSearch.isEmpty() && !(title + " " + description).toLowerCase().contains(noteSearch)) continue;
            count++;

            LinearLayout c = card(this);
            TextView heading = text(this, title, 16, INK);
            heading.setTypeface(Typeface.DEFAULT_BOLD);
            c.addView(heading);

            TextView body = text(this, description, 14, SUB_INK);
            body.setPadding(0, dp(this, 6), 0, dp(this, 12));
            c.addView(body);

            LinearLayout actions = new LinearLayout(this);
            actions.setOrientation(LinearLayout.HORIZONTAL);
            actionPill(actions, "Edit", ACCENT, ACCENT_SOFT, () -> showNoteBottomSheet(d, uid), true);
            actionPill(actions, "Delete", DANGER, DANGER_SOFT, () ->
                    new AlertDialog.Builder(this)
                            .setTitle("Delete Note")
                            .setMessage("Delete this note?")
                            .setPositiveButton("Delete", (dialog, which) ->
                                    db.collection("users").document(uid).collection("notes")
                                            .document(d.getId()).delete())
                            .setNegativeButton("Cancel", null)
                            .show(), false);
            c.addView(actions);
            addCard(notesContainer, c);
        }
        if (count == 0) notesContainer.addView(emptyState("No matching notes found."));
    }

    private void showNoteBottomSheet(DocumentSnapshot existing, String uid) {
        boolean editing = existing != null;
        SheetHolder sh = openSheet(editing ? "Edit Note" : "New Store Note");

        EditText title = safeSaleInput("Note title", 0);
        EditText description = safeSaleInput("Write details...", 0);
        description.setSingleLine(false);
        description.setMinLines(4);
        description.setGravity(Gravity.TOP);
        description.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);

        if (editing) {
            title.setText(existing.getString("title"));
            description.setText(existing.getString("description"));
        }
        sh.container.addView(title);
        sh.container.addView(description);

        MaterialButton save = filledButton(this, "Save Note", ACCENT);
        onTap(save, () -> {
            String noteTitle = title.getText().toString().trim();
            String noteDescription = description.getText().toString().trim();
            if (noteTitle.isEmpty() || noteDescription.isEmpty()) { msg("Please fill both fields"); return; }

            Map data = new HashMap();
            data.put("title", noteTitle);
            data.put("description", noteDescription);
            data.put("updatedAt", FieldValue.serverTimestamp());

            if (editing) {
                db.collection("users").document(uid).collection("notes").document(existing.getId()).update(data)
                        .addOnSuccessListener(x -> msg("Note updated"));
            } else {
                data.put("createdAt", FieldValue.serverTimestamp());
                db.collection("users").document(uid).collection("notes").add(data)
                        .addOnSuccessListener(x -> msg("Note saved"));
            }
            sh.dialog.dismiss();
        });
        sh.container.addView(save, lp(this, 8, 4));
        sh.dialog.show();
    }

    // ---------- AVATAR VIEW BUILDER ----------
    private View buildStoreAvatarView(int sizeDp, boolean allowDirectDpTap) {
        FrameLayout dpFrame = new FrameLayout(this);
        Bitmap savedDp = loadProfileBitmap();
        if (savedDp != null) {
            ImageView dpImg = new ImageView(this);
            dpImg.setImageBitmap(getCircularBitmap(savedDp));
            dpImg.setScaleType(ImageView.ScaleType.CENTER_CROP);
            dpFrame.addView(dpImg, new LinearLayout.LayoutParams(dp(this, sizeDp), dp(this, sizeDp)));
        } else {
            String initial = storeName == null || storeName.trim().isEmpty() ? "S" : storeName.trim().substring(0, 1).toUpperCase();
            TextView avatar = text(this, initial, Math.round(sizeDp * 0.34f), SURFACE);
            avatar.setTypeface(Typeface.DEFAULT_BOLD);
            avatar.setGravity(Gravity.CENTER);
            GradientDrawable circleBg = gradient(this, G_BRAND, sizeDp / 2);
            circleBg.setShape(GradientDrawable.OVAL);
            avatar.setBackground(circleBg);
            dpFrame.addView(avatar, new LinearLayout.LayoutParams(dp(this, sizeDp), dp(this, sizeDp)));
        }

        if (allowDirectDpTap) {
            ImageView camBadge = new ImageView(this);
            camBadge.setImageDrawable(cameraIconDrawable(this, SURFACE, 14));
            camBadge.setScaleType(ImageView.ScaleType.CENTER);
            GradientDrawable camBg = new GradientDrawable();
            camBg.setShape(GradientDrawable.OVAL);
            camBg.setColor(ACCENT);
            camBg.setStroke(dp(this, 2), SURFACE);
            camBadge.setBackground(camBg);
            camBadge.setElevation(dp(this, 3));
            FrameLayout.LayoutParams cLp = new FrameLayout.LayoutParams(dp(this, 26), dp(this, 26));
            cLp.gravity = Gravity.BOTTOM | Gravity.END;
            dpFrame.addView(camBadge, cLp);
            onTap(dpFrame, () -> showDpOptions(savedDp != null));
        }

        dpFrame.setLayoutParams(new LinearLayout.LayoutParams(dp(this, sizeDp), dp(this, sizeDp)));
        return dpFrame;
    }

    // ---------- MY PROFILE ----------
    private void showProfile() {
        stopListeners();
        currentScreen = "profile";
        base("My Profile");

        FirebaseUser user = repo.auth().getCurrentUser();
        String email = user == null || user.getEmail() == null ? "" : user.getEmail();
        boolean google = authManager.isGoogleUser();

        // 1. Top Profile Card: Auto-adjusting height so Full Store Name is clearly visible + "Google" or "Mail" badge below
        LinearLayout headerCard = new LinearLayout(this);
        headerCard.setOrientation(LinearLayout.HORIZONTAL);
        headerCard.setGravity(Gravity.CENTER_VERTICAL);
        headerCard.setPadding(dp(this, 18), dp(this, 18), dp(this, 16), dp(this, 18));
        headerCard.setBackground(ripple(this, SURFACE, BORDER, 18));
        headerCard.setElevation(dp(this, 2));
        onTap(headerCard, this::showProfileDetails);

        headerCard.addView(buildStoreAvatarView(66, false));

        LinearLayout infoCol = new LinearLayout(this);
        infoCol.setOrientation(LinearLayout.VERTICAL);

        TextView nameTv = new TextView(this);
        nameTv.setText(storeName);
        nameTv.setTextSize(19);
        nameTv.setTextColor(INK);
        nameTv.setTypeface(Typeface.DEFAULT_BOLD);
        nameTv.setSingleLine(false);
        nameTv.setMaxLines(3);
        nameTv.setLineSpacing(dp(this, 2), 1.0f);
        infoCol.addView(nameTv, new LinearLayout.LayoutParams(-1, -2));

        // Clean "Google" or "Mail" Badge right below Store Name
        LinearLayout badgeWrapper = new LinearLayout(this);
        badgeWrapper.setOrientation(LinearLayout.HORIZONTAL);
        badgeWrapper.setPadding(0, dp(this, 7), 0, 0);
        badgeWrapper.addView(authProviderBadge(google));
        infoCol.addView(badgeWrapper, new LinearLayout.LayoutParams(-2, -2));

        LinearLayout.LayoutParams nlp = new LinearLayout.LayoutParams(0, -2, 1);
        nlp.setMargins(dp(this, 15), 0, dp(this, 8), 0);
        headerCard.addView(infoCol, nlp);

        headerCard.addView(text(this, "›", 26, MUTED));
        addToContent(headerCard, 0, 12);

        // 2. Separate Settings Card
        addToContent(standaloneActionCard(
                gearVectorDrawable(ACCENT, 22),
                ACCENT_SOFT,
                "Settings",
                "Manage store name, category & logo",
                this::showProfileSettings), 0, 10);

        // 3. Separate Google / Mail Card
        if (google) {
            addToContent(standaloneActionCard(
                    googleLogoDrawable(22),
                    0xFFF1F5F9,
                    "Google",
                    email.isEmpty() ? "View connected Google account" : email,
                    this::showConnectedAccountSheet), 0, 16);
        } else {
            addToContent(standaloneActionCard(
                    mailVectorDrawable(SUCCESS, 22),
                    SUCCESS_SOFT,
                    "Mail",
                    email.isEmpty() ? "View connected email account" : email,
                    this::showConnectedAccountSheet), 0, 16);
        }

        MaterialButton signOutBtn = outlineButton(this, "Sign Out", DANGER);
        onTap(signOutBtn, this::confirmSignOut);
        addToContent(signOutBtn, 0, 10);
    }

    private View standaloneActionCard(Drawable vectorIcon, int softBg, String title, String subtitle, Runnable action) {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.HORIZONTAL);
        box.setGravity(Gravity.CENTER_VERTICAL);
        box.setPadding(dp(this, 14), dp(this, 14), dp(this, 16), dp(this, 14));
        box.setBackground(ripple(this, SURFACE, BORDER, 16));
        box.setElevation(dp(this, 2));
        onTap(box, action);

        box.addView(vectorBadgeBox(vectorIcon, softBg, 44));

        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);

        TextView t = text(this, title, 16, INK);
        t.setTypeface(Typeface.DEFAULT_BOLD);
        col.addView(t);

        if (subtitle != null && !subtitle.isEmpty()) {
            TextView s = text(this, subtitle, 12, MUTED);
            s.setSingleLine(true);
            s.setPadding(0, dp(this, 2), 0, 0);
            col.addView(s);
        }

        LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(0, -2, 1);
        tlp.setMargins(dp(this, 14), 0, dp(this, 8), 0);
        box.addView(col, tlp);

        box.addView(text(this, "›", 24, MUTED));
        return box;
    }

    // ---------- FULL PROFILE DETAILS SCREEN ----------
    private void showProfileDetails() {
        stopListeners();
        currentScreen = "profile_details";
        base("Store Profile");

        FirebaseUser user = repo.auth().getCurrentUser();
        String email = user == null || user.getEmail() == null ? "Not available" : user.getEmail();
        String displayName = (user != null && user.getDisplayName() != null && !user.getDisplayName().trim().isEmpty())
                ? user.getDisplayName() : storeName;
        boolean google = authManager.isGoogleUser();

        LinearLayout hero = card(this);
        hero.setGravity(Gravity.CENTER_HORIZONTAL);
        hero.setPadding(dp(this, 20), dp(this, 22), dp(this, 20), dp(this, 20));

        hero.addView(buildStoreAvatarView(84, true));

        TextView sName = text(this, storeName, 21, INK);
        sName.setTypeface(Typeface.DEFAULT_BOLD);
        sName.setGravity(Gravity.CENTER);
        sName.setPadding(0, dp(this, 12), 0, dp(this, 2));
        hero.addView(sName);

        TextView sEmail = text(this, email, 13, MUTED);
        sEmail.setGravity(Gravity.CENTER);
        sEmail.setPadding(0, 0, 0, dp(this, 10));
        hero.addView(sEmail);

        LinearLayout badgesRow = new LinearLayout(this);
        badgesRow.setOrientation(LinearLayout.HORIZONTAL);
        badgesRow.setGravity(Gravity.CENTER);
        badgesRow.addView(badge(this, storeType + " Store", ACCENT, ACCENT_SOFT));
        badgesRow.addView(new View(this), new LinearLayout.LayoutParams(dp(this, 8), dp(this, 1)));
        badgesRow.addView(authProviderBadge(google));
        hero.addView(badgesRow);

        addToContent(hero, 0, 12);

        LinearLayout stats = card(this);
        stats.setOrientation(LinearLayout.HORIZONTAL);
        TextView pNum = statColumn(stats, "0", "Products", ACCENT, () -> showProductList(false, "profile_details"));
        stats.addView(verticalDivider());
        TextView sNum = statColumn(stats, "0", "Sales", SUCCESS, () -> showReports("profile_details"));
        stats.addView(verticalDivider());
        TextView cNum = statColumn(stats, "0", "Customers", INFO, () -> showCustomers("profile_details"));
        addToContent(stats, 0, 12);

        productsRegistration = repo.listenProducts((snap, err) -> { if (err == null && snap != null && "profile_details".equals(currentScreen)) pNum.setText(String.valueOf(snap.size())); });
        salesRegistration = repo.listenSales((snap, err) -> { if (err == null && snap != null && "profile_details".equals(currentScreen)) sNum.setText(String.valueOf(snap.size())); });
        customersRegistration = repo.listenCustomers((snap, err) -> { if (err == null && snap != null && "profile_details".equals(currentScreen)) cNum.setText(String.valueOf(snap.size())); });

        sectionHeader("BUSINESS & OWNER DETAILS");
        LinearLayout detailsCard = card(this);
        addDetailInfoRow(detailsCard, "Store Name", storeName, true);
        addDetailInfoRow(detailsCard, "Category", storeType, true);
        addDetailInfoRow(detailsCard, "Owner / Account", displayName, true);
        addDetailInfoRow(detailsCard, "Registered Email", email, true);
        addDetailInfoRow(detailsCard, "Sign-In Method", google ? "Google Sign-In" : "Email & Password", false);
        addToContent(detailsCard, 0, 12);

        MaterialButton editBtn = filledButton(this, "Edit Profile in Settings", ACCENT);
        onTap(editBtn, this::showProfileSettings);
        addToContent(editBtn, 0, 10);
    }

    private void addDetailInfoRow(LinearLayout parent, String label, String val, boolean divider) {
        LinearLayout r = new LinearLayout(this);
        r.setOrientation(LinearLayout.HORIZONTAL);
        r.setPadding(0, dp(this, 10), 0, dp(this, 10));

        TextView l = text(this, label, 13, MUTED);
        r.addView(l, new LinearLayout.LayoutParams(0, -2, 1));

        TextView v = text(this, val, 14, INK);
        v.setTypeface(Typeface.DEFAULT_BOLD);
        r.addView(v);
        parent.addView(r);

        if (divider) {
            View line = new View(this);
            line.setBackgroundColor(BORDER);
            parent.addView(line, new LinearLayout.LayoutParams(-1, dp(this, 1)));
        }
    }

    // ---------- SETTINGS SCREEN (SEPARATE CARDS FOR EACH OPTION) ----------
    private void showProfileSettings() {
        stopListeners();
        currentScreen = "profile_settings";
        base("Settings");

        boolean google = authManager.isGoogleUser();
        boolean hasPassword = authManager.hasPassword();
        Bitmap savedDp = loadProfileBitmap();

        addToContent(standaloneActionCard(
                storeVectorDrawable(ACCENT, 22),
                ACCENT_SOFT,
                "Change Store Name",
                storeName,
                () -> editStoreField(true)), 0, 10);

        addToContent(standaloneActionCard(
                categoryTagVectorDrawable(WARNING, 22),
                WARNING_SOFT,
                "Change Store Category",
                storeType,
                () -> editStoreField(false)), 0, 10);

        addToContent(standaloneActionCard(
                imageVectorDrawable(INFO, 22),
                INFO_SOFT,
                "Store Logo / DP",
                savedDp != null ? "Update or remove photo" : "Upload store photo",
                () -> showDpOptions(savedDp != null)), 0, 10);

        if (!google || hasPassword) {
            addToContent(standaloneActionCard(
                    lockVectorDrawable(SUCCESS, 22),
                    SUCCESS_SOFT,
                    "Change Password",
                    "Update login password",
                    this::showChangePassword), 0, 10);
        }
    }

    // ---------- CONNECTED GOOGLE / EMAIL ACCOUNT SHEET ----------
    private void showConnectedAccountSheet() {
        FirebaseUser user = repo.auth().getCurrentUser();
        if (user == null) {
            msg("No active account found");
            return;
        }
        boolean google = authManager.isGoogleUser();
        String email = user.getEmail() == null ? "Not available" : user.getEmail();
        String name = (user.getDisplayName() != null && !user.getDisplayName().trim().isEmpty())
                ? user.getDisplayName() : storeName;
        String uid = user.getUid();
        String shortUid = uid.length() > 14 ? uid.substring(0, 14) + "..." : uid;

        SheetHolder sh = openSheet(google ? "Connected Google Account" : "Connected Email Account");

        LinearLayout headerBox = new LinearLayout(this);
        headerBox.setOrientation(LinearLayout.HORIZONTAL);
        headerBox.setGravity(Gravity.CENTER_VERTICAL);
        headerBox.setPadding(dp(this, 14), dp(this, 14), dp(this, 14), dp(this, 14));
        headerBox.setBackground(outlined(this, BG, BORDER, 14));

        headerBox.addView(vectorBadgeBox(
                google ? googleLogoDrawable(24) : mailVectorDrawable(SUCCESS, 24),
                google ? 0xFFF1F5F9 : SUCCESS_SOFT,
                46));

        LinearLayout infoCol = new LinearLayout(this);
        infoCol.setOrientation(LinearLayout.VERTICAL);
        TextView titleTv = text(this, name, 16, INK);
        titleTv.setTypeface(Typeface.DEFAULT_BOLD);
        infoCol.addView(titleTv);

        TextView mailTv = text(this, email, 13, SUB_INK);
        mailTv.setPadding(0, dp(this, 2), 0, 0);
        infoCol.addView(mailTv);

        LinearLayout.LayoutParams ilp = new LinearLayout.LayoutParams(0, -2, 1);
        ilp.setMargins(dp(this, 12), 0, 0, 0);
        headerBox.addView(infoCol, ilp);

        headerBox.addView(badge(this, "ACTIVE", SUCCESS, SUCCESS_SOFT));
        sh.container.addView(headerBox, lp(this, 0, 12));

        LinearLayout details = new LinearLayout(this);
        details.setOrientation(LinearLayout.VERTICAL);
        details.setPadding(dp(this, 14), dp(this, 10), dp(this, 14), dp(this, 10));
        details.setBackground(outlined(this, SURFACE, BORDER, 12));

        addReceiptRow(details, "Provider", google ? "Google Sign-In" : "Email & Password", INK, true);
        addReceiptRow(details, "Email Address", email, INK, false);
        addReceiptRow(details, "Account ID", shortUid, MUTED, false);
        addReceiptRow(details, "Verification", user.isEmailVerified() || google ? "Verified" : "Standard", SUCCESS, true);
        sh.container.addView(details, lp(this, 0, 14));

        MaterialButton closeBtn = filledButton(this, "Close", ACCENT);
        onTap(closeBtn, sh.dialog::dismiss);
        sh.container.addView(closeBtn, lp(this, 0, 4));
        sh.dialog.show();
    }

    private void showDpOptions(boolean hasPhoto) {
        String[] options = hasPhoto
                ? new String[]{"Choose Photo from Gallery", "Remove Current Photo"}
                : new String[]{"Choose Photo from Gallery"};
        new AlertDialog.Builder(this)
                .setTitle("Store Profile Picture")
                .setItems(options, (dialog, which) -> {
                    if (which == 0) {
                        Intent intent = new Intent(Intent.ACTION_PICK, MediaStore.Images.Media.EXTERNAL_CONTENT_URI);
                        intent.setType("image/*");
                        startActivityForResult(intent, REQ_PICK_DP);
                    } else {
                        clearProfileBitmap();
                        msg("Profile picture removed");
                        if ("profile_details".equals(currentScreen)) showProfileDetails();
                        else if ("profile_settings".equals(currentScreen)) showProfileSettings();
                        else showProfile();
                    }
                })
                .show();
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == REQ_PICK_DP && resultCode == RESULT_OK && data != null && data.getData() != null) {
            try {
                Uri uri = data.getData();
                InputStream is = getContentResolver().openInputStream(uri);
                Bitmap raw = BitmapFactory.decodeStream(is);
                if (is != null) is.close();
                if (raw != null) {
                    Bitmap scaled = Bitmap.createScaledBitmap(raw, 240, 240, true);
                    saveProfileBitmap(scaled);
                    msg("Store DP updated!");
                    if ("profile_details".equals(currentScreen)) showProfileDetails();
                    else if ("profile_settings".equals(currentScreen)) showProfileSettings();
                    else if ("profile".equals(currentScreen)) showProfile();
                }
            } catch (Exception e) {
                msg("Could not load selected image");
            }
        }
    }

    private void saveProfileBitmap(Bitmap bmp) {
        FirebaseUser user = repo.auth().getCurrentUser();
        String key = "dp_" + (user == null ? "default" : user.getUid());
        ByteArrayOutputStream baos = new ByteArrayOutputStream();
        bmp.compress(Bitmap.CompressFormat.JPEG, 85, baos);
        String encoded = Base64.encodeToString(baos.toByteArray(), Base64.DEFAULT);
        SharedPreferences prefs = getSharedPreferences("smart_store_prefs", MODE_PRIVATE);
        prefs.edit().putString(key, encoded).apply();
    }

    private Bitmap loadProfileBitmap() {
        FirebaseUser user = repo.auth().getCurrentUser();
        String key = "dp_" + (user == null ? "default" : user.getUid());
        SharedPreferences prefs = getSharedPreferences("smart_store_prefs", MODE_PRIVATE);
        String encoded = prefs.getString(key, null);
        if (encoded == null) return null;
        try {
            byte[] bytes = Base64.decode(encoded, Base64.DEFAULT);
            return BitmapFactory.decodeByteArray(bytes, 0, bytes.length);
        } catch (Exception e) {
            return null;
        }
    }

    private void clearProfileBitmap() {
        FirebaseUser user = repo.auth().getCurrentUser();
        String key = "dp_" + (user == null ? "default" : user.getUid());
        getSharedPreferences("smart_store_prefs", MODE_PRIVATE).edit().remove(key).apply();
    }

    private Bitmap getCircularBitmap(Bitmap bitmap) {
        int size = Math.min(bitmap.getWidth(), bitmap.getHeight());
        Bitmap output = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(output);
        Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        Rect rect = new Rect(0, 0, size, size);
        canvas.drawCircle(size / 2f, size / 2f, size / 2f, paint);
        paint.setXfermode(new PorterDuffXfermode(PorterDuff.Mode.SRC_IN));
        canvas.drawBitmap(bitmap, rect, rect, paint);
        return output;
    }

    private void editStoreField(boolean isName) {
        SheetHolder sh = openSheet(isName ? "Edit Store Name" : "Edit Store Category");

        EditText input = safeSaleInput(isName ? "Store name" : "Store category", 0);
        input.setText(isName ? storeName : storeType);
        sh.container.addView(input);

        MaterialButton save = filledButton(this, "Save Changes", ACCENT);
        onTap(save, () -> {
            String val = input.getText().toString().trim();
            if (val.isEmpty()) { msg("Field cannot be empty"); return; }
            String newName = isName ? val : storeName;
            String newType = isName ? storeType : val;
            repo.saveStore(newName, newType, t -> {
                if (t.isSuccessful()) {
                    storeName = newName;
                    storeType = newType;
                    cacheStoreLocally(storeName, storeType);
                    msg("Updated successfully");
                    if ("profile_settings".equals(currentScreen)) showProfileSettings();
                    else if ("profile".equals(currentScreen)) showProfile();
                } else {
                    msg("Could not update");
                }
            });
            sh.dialog.dismiss();
        });
        sh.container.addView(save, lp(this, 8, 4));
        sh.dialog.show();
    }

    // ---------- AESTHETIC CHANGE PASSWORD SCREEN ----------
    private void showChangePassword() {
        stopListeners();
        currentScreen = "change_password";
        base("Change Password");

        LinearLayout hero = new LinearLayout(this);
        hero.setOrientation(LinearLayout.HORIZONTAL);
        hero.setGravity(Gravity.CENTER_VERTICAL);
        hero.setPadding(dp(this, 16), dp(this, 16), dp(this, 16), dp(this, 16));
        hero.setBackground(outlined(this, ACCENT_SOFT, ACCENT, 16));

        hero.addView(vectorBadgeBox(lockVectorDrawable(ACCENT, 24), SURFACE, 44));

        TextView ht = text(this, "Account Password Security", 15, ACCENT_DARK);
        ht.setTypeface(Typeface.DEFAULT_BOLD);
        LinearLayout.LayoutParams hlp = new LinearLayout.LayoutParams(0, -2, 1);
        hlp.setMargins(dp(this, 12), 0, 0, 0);
        hero.addView(ht, hlp);
        addToContent(hero, 0, 12);

        LinearLayout form = card(this);
        form.addView(fieldLabel("Current Password"));
        EditText oldPass = safeSaleInput("Enter current password", InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
        form.addView(oldPass);

        form.addView(fieldLabel("New Password"));
        EditText newPass = safeSaleInput("Enter new password (min 6 chars)", InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
        form.addView(newPass);

        form.addView(fieldLabel("Confirm New Password"));
        EditText confPass = safeSaleInput("Re-enter new password", InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
        form.addView(confPass);

        MaterialButton update = filledButton(this, "Update Password", ACCENT);
        onTap(update, () -> {
            String o = oldPass.getText().toString(), n = newPass.getText().toString(), c = confPass.getText().toString();
            if (o.isEmpty() || n.length() < 6 || !n.equals(c)) {
                msg("Please check your password fields (min 6 chars & must match)");
                return;
            }
            FirebaseUser user = repo.auth().getCurrentUser();
            if (user == null || user.getEmail() == null) return;

            update.setEnabled(false);
            update.setText("Updating...");

            user.reauthenticate(EmailAuthProvider.getCredential(user.getEmail(), o))
                    .addOnSuccessListener(r -> user.updatePassword(n).addOnSuccessListener(x -> {
                        msg("Password updated successfully");
                        showProfileSettings();
                    }).addOnFailureListener(err -> {
                        update.setEnabled(true);
                        update.setText("Update Password");
                        msg("Failed to update password");
                    }))
                    .addOnFailureListener(e -> {
                        update.setEnabled(true);
                        update.setText("Update Password");
                        msg("Incorrect current password");
                    });
        });
        form.addView(update, lp(this, 10, 4));
        addToContent(form, 0, 10);
    }

    private void confirmSignOut() {
        new AlertDialog.Builder(this)
                .setTitle("Sign Out")
                .setMessage("Are you sure you want to sign out?")
                .setPositiveButton("Sign Out", (d, w) -> {
                    stopListeners();
                    authManager.signOut(this);
                    chat.clear();
                    showAuth();
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    // ---------- SHARED UI HELPERS ----------
    private void actionPill(LinearLayout parent, String label, int textColor, int bgColor,
                            Runnable action, boolean marginRight) {
        TextView t = text(this, label, 12, textColor);
        t.setTypeface(Typeface.DEFAULT_BOLD);
        t.setGravity(Gravity.CENTER);
        t.setPadding(dp(this, 8), dp(this, 9), dp(this, 8), dp(this, 9));
        t.setBackground(ripple(this, bgColor, 0, 10));
        onTap(t, action);

        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, -2, 1);
        if (marginRight) lp.setMargins(0, 0, dp(this, 6), 0);
        parent.addView(t, lp);
    }

    private void addCard(LinearLayout parent, View c) {
        parent.addView(c, lp(this, 0, 10));
    }

    private View emptyState(String message) {
        LinearLayout box = card(this);
        box.setGravity(Gravity.CENTER);
        box.setPadding(dp(this, 24), dp(this, 32), dp(this, 24), dp(this, 32));
        TextView tv = text(this, message, 14, MUTED);
        tv.setGravity(Gravity.CENTER);
        box.addView(tv);
        return box;
    }

    private String qtyText(double q) {
        return q == Math.floor(q) ? String.valueOf((long) q) : money(q);
    }

    private String money(double value) {
        return String.format(Locale.US, "%.2f", value);
    }

    private void msg(String s) {
        if (!isFinishing() && !isDestroyed()) {
            Toast.makeText(this, s == null ? "Something went wrong" : s, Toast.LENGTH_SHORT).show();
        }
    }

    @Override
    public void onBackPressed() {
        if ("home".equals(currentScreen) || "auth".equals(currentScreen)) super.onBackPressed();
        else goBack();
    }

    @Override
    protected void onDestroy() {
        stopListeners();
        super.onDestroy();
    }
}