package com.example.smartstore;

import android.os.Handler;
import android.os.Looper;

import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.List;

/**
 * Chat helper for the AI screen.
 *
 * TWO MODES
 * 1) PRODUCTION (recommended): set PROXY_URL to your Firebase Cloud Function (see aiChat/index.js).
 *    The real key stays on the server; the app sends its Firebase login token instead.
 * 2) QUICK TEST ONLY: leave PROXY_URL empty and paste a key in DEV_API_KEY.
 *    Never publish an app with a key inside it - APKs can be unpacked.
 */
public class AiAssistant {

    // e.g. "https://us-central1-YOUR-PROJECT.cloudfunctions.net/aiChat"
    private static final String PROXY_URL = "";
    // Testing only. Must be a real key starting with "sk-ant-".
    private static final String DEV_API_KEY = "";

    private static final String DIRECT_URL = "https://api.anthropic.com/v1/messages";
    private static final String MODEL = "claude-haiku-5-5";

    public interface Callback {
        void done(boolean ok, String text);
    }

    private static final Handler MAIN = new Handler(Looper.getMainLooper());

    /** history = list of {role, text}; roles are "user" / "assistant"; must start with "user". */
    public static void ask(String system, List<String[]> history, Callback cb) {
        if (!PROXY_URL.isEmpty()) {
            FirebaseUser user = FirebaseAuth.getInstance().getCurrentUser();
            if (user == null) {
                MAIN.post(() -> cb.done(false, "Please sign in again."));
                return;
            }
            user.getIdToken(false)
                    .addOnSuccessListener(r ->
                            send(PROXY_URL, "Bearer " + r.getToken(), null, system, history, cb))
                    .addOnFailureListener(e ->
                            cb.done(false, "Could not verify your login. Please sign in again."));
        } else if (DEV_API_KEY.startsWith("sk-ant-")) {
            send(DIRECT_URL, null, DEV_API_KEY, system, history, cb);
        } else {
            MAIN.post(() -> cb.done(false,
                    "AI is not configured yet. Set PROXY_URL (recommended) or DEV_API_KEY "
                            + "in AiAssistant.java."));
        }
    }

    private static void send(String url, String bearer, String apiKey,
                             String system, List<String[]> history, Callback cb) {
        new Thread(() -> {
            HttpURLConnection conn = null;
            try {
                JSONArray messages = new JSONArray();
                for (String[] m : history) {
                    JSONObject o = new JSONObject();
                    o.put("role", m[0]);
                    o.put("content", m[1]);
                    messages.put(o);
                }

                JSONObject body = new JSONObject();
                body.put("model", MODEL);
                body.put("max_tokens", 1000);
                body.put("system", system);
                body.put("messages", messages);

                conn = (HttpURLConnection) new URL(url).openConnection();
                conn.setRequestMethod("POST");
                conn.setConnectTimeout(20000);
                conn.setReadTimeout(60000);
                conn.setDoOutput(true);
                conn.setRequestProperty("Content-Type", "application/json");
                if (bearer != null) conn.setRequestProperty("Authorization", bearer);
                if (apiKey != null) {
                    conn.setRequestProperty("x-api-key", apiKey);
                    conn.setRequestProperty("anthropic-version", "2023-06-01");
                }

                try (OutputStream os = conn.getOutputStream()) {
                    os.write(body.toString().getBytes(StandardCharsets.UTF_8));
                }

                int code = conn.getResponseCode();
                InputStream is = code >= 200 && code < 300
                        ? conn.getInputStream() : conn.getErrorStream();
                StringBuilder sb = new StringBuilder();
                if (is != null) {
                    try (BufferedReader r = new BufferedReader(
                            new InputStreamReader(is, StandardCharsets.UTF_8))) {
                        String line;
                        while ((line = r.readLine()) != null) sb.append(line);
                    }
                }

                if (code < 200 || code >= 300) {
                    String msg = "Request failed (" + code + ")";
                    try {
                        JSONObject err = new JSONObject(sb.toString()).optJSONObject("error");
                        if (err != null && !err.optString("message").isEmpty()) {
                            msg = err.optString("message");
                        }
                    } catch (Exception ignored) {}
                    final String fm = code == 401 ? "AI key / login is not valid (401)." : msg;
                    MAIN.post(() -> cb.done(false, fm));
                    return;
                }

                JSONObject json = new JSONObject(sb.toString());
                JSONArray content = json.getJSONArray("content");
                StringBuilder out = new StringBuilder();
                for (int i = 0; i < content.length(); i++) {
                    JSONObject block = content.getJSONObject(i);
                    if ("text".equals(block.optString("type"))) out.append(block.optString("text"));
                }

                String result = out.toString().trim();
                if (result.isEmpty()) result = "I could not generate an answer. Please try again.";
                final String fr = result;
                MAIN.post(() -> cb.done(true, fr));

            } catch (Exception e) {
                String m = e.getMessage() == null
                        ? "Network error. Please check your internet." : e.getMessage();
                MAIN.post(() -> cb.done(false, m));
            } finally {
                if (conn != null) conn.disconnect();
            }
        }).start();
    }
}
