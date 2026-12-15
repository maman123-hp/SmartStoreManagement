package com.example.smartstore;

import android.app.Activity;
import android.util.Patterns;
import android.view.LayoutInflater;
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

    private View rootView;
    private TextView titleView;
    private TextView subtitleView;
    private EditText emailField;
    private EditText passField;
    private EditText confirmField;
    private TextView forgotView;
    private MaterialButton primaryBtn;
    private LinearLayout googleBtn;
    private TextView toggleView;

    private boolean signUpMode = false;

    public AuthScreen(Activity activity, AuthManager auth, Listener listener) {
        this.a = activity;
        this.auth = auth;
        this.listener = listener;
    }

    public View createView() {
        rootView = LayoutInflater.from(a).inflate(R.layout.screen_auth, null, false);

        LinearLayout banner = rootView.findViewById(R.id.authBanner);
        TextView badgeView = rootView.findViewById(R.id.tvAuthBadge);
        LinearLayout formCard = rootView.findViewById(R.id.authFormCard);
        ImageView googleIcon = rootView.findViewById(R.id.ivGoogleIcon);

        titleView = rootView.findViewById(R.id.tvAuthTitle);
        subtitleView = rootView.findViewById(R.id.tvAuthSubtitle);
        emailField = rootView.findViewById(R.id.etAuthEmail);
        passField = rootView.findViewById(R.id.etAuthPassword);
        confirmField = rootView.findViewById(R.id.etAuthConfirmPassword);
        forgotView = rootView.findViewById(R.id.tvForgotPassword);
        primaryBtn = rootView.findViewById(R.id.btnAuthPrimary);
        googleBtn = rootView.findViewById(R.id.btnAuthGoogle);
        toggleView = rootView.findViewById(R.id.tvAuthToggle);

        // Apply UiKit rounded drawables & custom vector icons
        banner.setBackground(gradient(a, G_BRAND, 20));
        badgeView.setBackground(rounded(a, 0x26FFFFFF, 99));
        formCard.setBackground(outlined(a, SURFACE, BORDER, 16));
        emailField.setBackground(outlined(a, SURFACE, BORDER, 12));
        passField.setBackground(outlined(a, SURFACE, BORDER, 12));
        confirmField.setBackground(outlined(a, SURFACE, BORDER, 12));
        googleIcon.setImageDrawable(googleLogoDrawable(a, 20));
        googleBtn.setBackground(ripple(a, SURFACE, BORDER, 12));
        attachSpring(googleBtn);

        forgotView.setOnClickListener(v -> {
            String e = emailField.getText().toString().trim();
            if (!Patterns.EMAIL_ADDRESS.matcher(e).matches()) {
                toast("Enter your email address above first");
                return;
            }
            auth.sendPasswordReset(e, new AuthManager.Callback() {
                @Override public void onSuccess() { toast("Password reset link sent to " + e); }
                @Override public void onError(String m) { toast(m); }
            });
        });

        primaryBtn.setOnClickListener(v -> {
            String e = emailField.getText().toString().trim();
            String p = passField.getText().toString();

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
                if (!p.equals(confirmField.getText().toString())) {
                    toast("Passwords do not match");
                    return;
                }
            }

            setBusy(true);
            AuthManager.Callback cb = callback();
            if (signUpMode) auth.signUpWithEmail(e, p, cb);
            else auth.signInWithEmail(e, p, cb);
        });

        googleBtn.setOnClickListener(v -> {
            setBusy(true);
            auth.signInWithGoogle(a, callback());
        });

        toggleView.setOnClickListener(v -> {
            signUpMode = !signUpMode;
            updateMode();
        });

        updateMode();
        animateEntrance((LinearLayout) rootView);
        return rootView;
    }

    private void updateMode() {
        titleView.setText(signUpMode ? "Create your workspace" : "Welcome back");
        subtitleView.setText(signUpMode
                ? "Set up inventory, POS billing, and AI analytics in minutes."
                : "Sign in to access your store dashboard and live reports.");
        confirmField.setVisibility(signUpMode ? View.VISIBLE : View.GONE);
        forgotView.setVisibility(signUpMode ? View.GONE : View.VISIBLE);
        primaryBtn.setText(label());
        toggleView.setText(signUpMode
                ? "Already have an account? Log in"
                : "Don't have an account? Create account");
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