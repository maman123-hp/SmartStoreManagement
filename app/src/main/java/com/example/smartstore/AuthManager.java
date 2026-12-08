package com.example.smartstore;

import android.app.Activity;
import android.content.Context;
import android.os.CancellationSignal;

import androidx.annotation.NonNull;
import androidx.core.content.ContextCompat;
import androidx.credentials.ClearCredentialStateRequest;
import androidx.credentials.Credential;
import androidx.credentials.CredentialManager;
import androidx.credentials.CredentialManagerCallback;
import androidx.credentials.CustomCredential;
import androidx.credentials.GetCredentialRequest;
import androidx.credentials.GetCredentialResponse;
import androidx.credentials.exceptions.ClearCredentialException;
import androidx.credentials.exceptions.GetCredentialCancellationException;
import androidx.credentials.exceptions.GetCredentialException;

import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption;
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential;
import com.google.firebase.FirebaseNetworkException;
import com.google.firebase.auth.AuthCredential;
import com.google.firebase.auth.EmailAuthProvider;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseAuthInvalidCredentialsException;
import com.google.firebase.auth.FirebaseAuthInvalidUserException;
import com.google.firebase.auth.FirebaseAuthUserCollisionException;
import com.google.firebase.auth.FirebaseAuthWeakPasswordException;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.auth.GoogleAuthProvider;
import com.google.firebase.auth.UserInfo;

/**
 * All login / logout logic lives here (email+password and Google).
 * UI code never touches FirebaseAuth directly for signing in.
 */
public class AuthManager {

    public interface Callback {
        void onSuccess();
        void onError(String message);
    }

    private final FirebaseAuth auth = FirebaseAuth.getInstance();

    public FirebaseAuth auth() {
        return auth;
    }

    public boolean isSignedIn() {
        return auth.getCurrentUser() != null;
    }

    public boolean isGoogleUser() {
        return hasProvider("google.com");
    }

    /** True if the account has an email/password login (so "change password" makes sense). */
    public boolean hasPassword() {
        return hasProvider(EmailAuthProvider.PROVIDER_ID);
    }

    private boolean hasProvider(String id) {
        FirebaseUser u = auth.getCurrentUser();
        if (u == null) return false;
        for (UserInfo info : u.getProviderData()) {
            if (id.equals(info.getProviderId())) return true;
        }
        return false;
    }

    // ---------- EMAIL ----------

    public void signInWithEmail(String email, String password, Callback cb) {
        auth.signInWithEmailAndPassword(email, password)
                .addOnSuccessListener(r -> cb.onSuccess())
                .addOnFailureListener(e -> cb.onError(friendly(e)));
    }

    public void signUpWithEmail(String email, String password, Callback cb) {
        auth.createUserWithEmailAndPassword(email, password)
                .addOnSuccessListener(r -> cb.onSuccess())
                .addOnFailureListener(e -> cb.onError(friendly(e)));
    }

    public void sendPasswordReset(String email, Callback cb) {
        auth.sendPasswordResetEmail(email)
                .addOnSuccessListener(v -> cb.onSuccess())
                .addOnFailureListener(e -> cb.onError(friendly(e)));
    }

    // ---------- GOOGLE ----------

    public void signInWithGoogle(Activity activity, Callback cb) {
        String webClientId = activity.getString(R.string.default_web_client_id);

        GetSignInWithGoogleOption option =
                new GetSignInWithGoogleOption.Builder(webClientId).build();
        GetCredentialRequest request = new GetCredentialRequest.Builder()
                .addCredentialOption(option)
                .build();

        CredentialManager manager = CredentialManager.create(activity);
        manager.getCredentialAsync(
                activity,
                request,
                new CancellationSignal(),
                ContextCompat.getMainExecutor(activity),
                new CredentialManagerCallback<GetCredentialResponse, GetCredentialException>() {
                    @Override
                    public void onResult(GetCredentialResponse result) {
                        Credential credential = result.getCredential();
                        if (credential instanceof CustomCredential
                                && GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
                                .equals(credential.getType())) {
                            try {
                                GoogleIdTokenCredential google =
                                        GoogleIdTokenCredential.createFrom(credential.getData());
                                firebaseWithGoogle(google.getIdToken(), cb);
                            } catch (Exception e) {
                                cb.onError("Google sign-in failed. Please try again.");
                            }
                        } else {
                            cb.onError("Unsupported sign-in credential.");
                        }
                    }

                    @Override
                    public void onError(@NonNull GetCredentialException e) {
                        if (e instanceof GetCredentialCancellationException) {
                            cb.onError("Google sign-in was cancelled.");
                        } else {
                            cb.onError("Google sign-in failed: " + e.getMessage());
                        }
                    }
                });
    }

    private void firebaseWithGoogle(String idToken, Callback cb) {
        AuthCredential credential = GoogleAuthProvider.getCredential(idToken, null);
        auth.signInWithCredential(credential)
                .addOnSuccessListener(r -> cb.onSuccess())
                .addOnFailureListener(e -> cb.onError(friendly(e)));
    }

    // ---------- SIGN OUT ----------

    public void signOut(Context context) {
        auth.signOut();
        // Also forget the Google account choice so the picker shows next time.
        CredentialManager.create(context).clearCredentialStateAsync(
                new ClearCredentialStateRequest(),
                new CancellationSignal(),
                ContextCompat.getMainExecutor(context),
                new CredentialManagerCallback<Void, ClearCredentialException>() {
                    @Override public void onResult(Void r) {}
                    @Override public void onError(@NonNull ClearCredentialException e) {}
                });
    }

    // ---------- ERRORS ----------

    private static String friendly(Exception e) {
        if (e instanceof FirebaseNetworkException)
            return "No internet connection. Please check your network.";
        if (e instanceof FirebaseAuthWeakPasswordException)
            return "Password is too weak. Use at least 6 characters.";
        if (e instanceof FirebaseAuthUserCollisionException)
            return "This email is already registered. Try logging in.";
        if (e instanceof FirebaseAuthInvalidUserException)
            return "No account found with this email.";
        if (e instanceof FirebaseAuthInvalidCredentialsException)
            return "Incorrect email or password.";
        return e.getMessage() == null ? "Something went wrong. Please try again." : e.getMessage();
    }
}
