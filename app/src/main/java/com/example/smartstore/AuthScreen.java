package com.example.smartstore;

import android.app.Activity;
import android.text.InputType;
import android.util.Patterns;
import android.view.Gravity;
import android.view.View;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import com.google.android.material.button.MaterialButton;

import static com.example.smartstore.UiKit.*;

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

        // ----- Hero Header -----
        LinearLayout banner = new LinearLayout(a);
        banner.setOrientation(LinearLayout.VERTICAL);
        banner.setPadding(dp(a, 22), dp(a, 26), dp(a, 22), dp(a, 26));
        banner.setBackground(gradient(a, G_BRAND, 20));
        banner.setElevation(dp(a, 4));

        TextView pill = badge(a, "SMART STORE POS", 0xFFFFFFFF, 0x26FFFFFF);
        LinearLayout.LayoutParams pillLp = new LinearLayout.LayoutParams(-2, -2);
        pillLp.setMargins(0, 0, 0, dp(a, 12));
        banner.addView(pill, pillLp);

        TextView title = text(a, signUpMode ? "Create your workspace" : "Welcome back", 24, 0xFFFFFFFF);
        banner.addView(title);

        TextView sub = text(a, signUpMode
                ? "Set up inventory, POS billing, and AI analytics in minutes."
                : "Sign in to access your store dashboard and live reports.", 13, 0xFFCBD5E1);
        sub.setPadding(0, dp(a, 6), 0, 0);
        banner.addView(sub);
        container.addView(banner, lp(a, 4, 14));

        // ----- Form Card (Email/Password First, Google Below) -----
        LinearLayout form = card(a);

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
            forgot.setPadding(0, dp(a, 2), 0, dp(a, 8));
            forgot.setOnClickListener(v -> {
                String e = email.getText().toString().trim();
                if (!Patterns.EMAIL_ADDRESS.matcher(e).matches()) {
                    toast("Enter your email address above first");
                    return;
                }
                auth.sendPasswordReset(e, new AuthManager.Callback() {
                    @Override public void onSuccess() { toast("Password reset link sent to " + e); }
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
        form.addView(primaryBtn, lp(a, 4, 4));

        // Divider Below Primary Login Button
        form.addView(buildDivider("OR"));

        // Professional Google Button Below Login
        googleBtn = buildGoogleButton();
        form.addView(googleBtn, new LinearLayout.LayoutParams(-1, dp(a, 50)));

        // Switch Mode
        TextView toggle = text(a, signUpMode
                ? "Already have an account? Log in"
                : "Don't have an account? Create account", 13, ACCENT);
        toggle.setTypeface(null, 1);
        toggle.setGravity(Gravity.CENTER);
        toggle.setPadding(dp(a, 4), dp(a, 16), dp(a, 4), dp(a, 4));
        toggle.setOnClickListener(v -> {
            savedEmail = email.getText().toString().trim();
            signUpMode = !signUpMode;
            render();
        });
        form.addView(toggle);

        container.addView(form, lp(a, 0, 12));
        animateEntrance(container);
    }

    private String label() {
        return signUpMode ? "Create Store Account" : "Log In";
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
        btn.setBackground(ripple(a, SURFACE, BORDER, 12));
        btn.setClickable(true);
        btn.setFocusable(true);
        attachSpring(btn);

        ImageView gIcon = new ImageView(a);
        gIcon.setImageDrawable(googleLogoDrawable(a, 20));
        btn.addView(gIcon, new LinearLayout.LayoutParams(dp(a, 20), dp(a, 20)));

        TextView t = text(a, "Continue with Google", 14, INK);
        t.setTypeface(null, 1);
        t.setPadding(dp(a, 12), 0, 0, 0);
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
        row.setPadding(0, dp(a, 12), 0, dp(a, 12));

        View l1 = new View(a);
        l1.setBackgroundColor(DIVIDER);
        row.addView(l1, new LinearLayout.LayoutParams(0, dp(a, 1), 1));
        TextView t = text(a, label, 11, MUTED);
        t.setTypeface(null, 1);
        t.setPadding(dp(a, 12), 0, dp(a, 12), 0);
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
        Toast.makeText(a, m == null ? "Something went wrong" : m, Toast.LENGTH_SHORT).show();
    }
}