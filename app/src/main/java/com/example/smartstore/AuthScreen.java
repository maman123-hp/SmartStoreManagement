package com.example.smartstore;

import android.app.Activity;
import android.graphics.drawable.GradientDrawable;
import android.text.InputType;
import android.util.Patterns;
import android.view.Gravity;
import android.view.View;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import com.google.android.material.button.MaterialButton;

import static com.example.smartstore.UiKit.*;

/** Login + sign-up screen. Returns a View; MainActivity only has to show it. */
public class AuthScreen {

    public interface Listener {
        void onAuthenticated();
    }

    private final Activity a;
    private final AuthManager auth;
    private final Listener listener;

    private LinearLayout container;
    private MaterialButton primaryBtn;
    private LinearLayout googleBtn;
    private boolean signUpMode = false;
    private String savedEmail = "";

    public AuthScreen(Activity activity, AuthManager auth, Listener listener) {
        this.a = activity;
        this.auth = auth;
        this.listener = listener;
    }

    public View createView() {
        container = new LinearLayout(a);
        container.setOrientation(LinearLayout.VERTICAL);
        render();
        return container;
    }

    private void render() {
        container.removeAllViews();

        // ----- banner -----
        LinearLayout banner = new LinearLayout(a);
        banner.setOrientation(LinearLayout.VERTICAL);
        banner.setGravity(Gravity.CENTER);
        banner.setPadding(dp(a, 16), dp(a, 28), dp(a, 16), dp(a, 28));
        banner.setBackground(gradient(a, G_BRAND, 26));
        banner.setElevation(dp(a, 4));

        TextView logo = text(a, "🏪", 44, 0xFFFFFFFF);
        logo.setGravity(Gravity.CENTER);
        banner.addView(logo);

        TextView title = text(a, signUpMode ? "Create your account" : "Welcome back!", 24, 0xFFFFFFFF);
        title.setTypeface(null, 1);
        title.setGravity(Gravity.CENTER);
        banner.addView(title);

        TextView sub = text(a, signUpMode
                ? "Start managing your store in minutes"
                : "Log in to manage your store", 14, 0xEEFFFFFF);
        sub.setGravity(Gravity.CENTER);
        banner.addView(sub);
        container.addView(banner, lp(a, 10, 14));

        // ----- form card -----
        LinearLayout form = card(a);

        googleBtn = buildGoogleButton();
        form.addView(googleBtn, new LinearLayout.LayoutParams(-1, dp(a, 52)));

        form.addView(buildDivider("or use email"));

        EditText email = field(a, "Email address",
                InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS);
        email.setText(savedEmail);
        EditText pass = field(a, "Password",
                InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
        EditText confirm = field(a, "Confirm password",
                InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);

        form.addView(email);
        form.addView(pass);
        if (signUpMode) form.addView(confirm);

        if (!signUpMode) {
            TextView forgot = text(a, "Forgot password?", 13, ACCENT);
            forgot.setTypeface(null, 1);
            forgot.setGravity(Gravity.END);
            forgot.setOnClickListener(v -> {
                String e = email.getText().toString().trim();
                if (!Patterns.EMAIL_ADDRESS.matcher(e).matches()) {
                    toast("Enter your email above first");
                    return;
                }
                auth.sendPasswordReset(e, new AuthManager.Callback() {
                    @Override public void onSuccess() { toast("Reset link sent to " + e); }
                    @Override public void onError(String m) { toast(m); }
                });
            });
            form.addView(forgot);
        }

        primaryBtn = filledButton(a, label(), ACCENT);
        primaryBtn.setOnClickListener(v -> {
            String e = email.getText().toString().trim();
            String p = pass.getText().toString();
            savedEmail = e;

            if (!Patterns.EMAIL_ADDRESS.matcher(e).matches()) {
                toast("Enter a valid email address");
                return;
            }
            if (p.isEmpty()) {
                toast("Enter your password");
                return;
            }
            if (signUpMode) {
                if (p.length() < 6) {
                    toast("Password must be at least 6 characters");
                    return;
                }
                if (!p.equals(confirm.getText().toString())) {
                    toast("Passwords do not match");
                    return;
                }
            }

            setBusy(true);
            AuthManager.Callback cb = callback();
            if (signUpMode) auth.signUpWithEmail(e, p, cb);
            else auth.signInWithEmail(e, p, cb);
        });
        LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(-1, -2);
        blp.setMargins(0, dp(a, 10), 0, dp(a, 4));
        form.addView(primaryBtn, blp);

        // ----- switch mode -----
        TextView toggle = text(a, signUpMode
                ? "Already have an account?  Log in"
                : "New here?  Create an account", 14, ACCENT);
        toggle.setTypeface(null, 1);
        toggle.setGravity(Gravity.CENTER);
        toggle.setPadding(dp(a, 4), dp(a, 14), dp(a, 4), dp(a, 6));
        toggle.setOnClickListener(v -> {
            savedEmail = email.getText().toString().trim();
            signUpMode = !signUpMode;
            render();
        });
        form.addView(toggle);

        container.addView(form, lp(a, 0, 10));
    }

    private String label() {
        return signUpMode ? "CREATE ACCOUNT" : "LOG IN";
    }

    private AuthManager.Callback callback() {
        return new AuthManager.Callback() {
            @Override public void onSuccess() { listener.onAuthenticated(); }
            @Override public void onError(String message) {
                setBusy(false);
                toast(message);
            }
        };
    }

    private LinearLayout buildGoogleButton() {
        LinearLayout btn = new LinearLayout(a);
        btn.setOrientation(LinearLayout.HORIZONTAL);
        btn.setGravity(Gravity.CENTER);
        GradientDrawable bg = rounded(a, 0xFFFFFFFF, 16);
        bg.setStroke(dp(a, 1), 0xFFD9CDEB);
        btn.setBackground(bg);
        btn.setClickable(true);
        btn.setFocusable(true);

        TextView g = text(a, "G", 20, 0xFF4285F4);
        g.setTypeface(null, 1);
        btn.addView(g);
        TextView t = text(a, "Continue with Google", 15, INK);
        t.setTypeface(null, 1);
        t.setPadding(dp(a, 10), 0, 0, 0);
        btn.addView(t);

        btn.setOnClickListener(v -> {
            setBusy(true);
            auth.signInWithGoogle(a, callback());
        });
        return btn;
    }

    private View buildDivider(String label) {
        LinearLayout row = new LinearLayout(a);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(0, dp(a, 14), 0, dp(a, 8));

        View l1 = new View(a);
        l1.setBackgroundColor(DIVIDER);
        row.addView(l1, new LinearLayout.LayoutParams(0, dp(a, 1), 1));
        TextView t = text(a, label, 12, MUTED);
        t.setPadding(dp(a, 10), 0, dp(a, 10), 0);
        row.addView(t);
        View l2 = new View(a);
        l2.setBackgroundColor(DIVIDER);
        row.addView(l2, new LinearLayout.LayoutParams(0, dp(a, 1), 1));
        return row;
    }

    private void setBusy(boolean busy) {
        if (primaryBtn != null) {
            primaryBtn.setEnabled(!busy);
            primaryBtn.setText(busy ? "Please wait..." : label());
        }
        if (googleBtn != null) {
            googleBtn.setEnabled(!busy);
            googleBtn.setAlpha(busy ? 0.5f : 1f);
        }
    }

    private void toast(String m) {
        Toast.makeText(a, m == null ? "Something went wrong" : m, Toast.LENGTH_LONG).show();
    }
}
