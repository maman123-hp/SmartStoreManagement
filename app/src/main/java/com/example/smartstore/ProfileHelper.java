package com.example.smartstore;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.PorterDuff;
import android.graphics.PorterDuffXfermode;
import android.graphics.Rect;
import android.util.Base64;

import com.google.firebase.auth.FirebaseUser;

import java.io.ByteArrayOutputStream;

public class ProfileHelper {

    private static final String PREFS = "smart_store_prefs";

    public static void saveProfileBitmap(Context ctx, FirebaseUser user, Bitmap bmp) {
        String key = "dp_" + (user == null ? "default" : user.getUid());
        ByteArrayOutputStream baos = new ByteArrayOutputStream();
        bmp.compress(Bitmap.CompressFormat.JPEG, 85, baos);
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                .edit()
                .putString(key, Base64.encodeToString(baos.toByteArray(), Base64.DEFAULT))
                .apply();
    }

    public static Bitmap loadProfileBitmap(Context ctx, FirebaseUser user) {
        String key = "dp_" + (user == null ? "default" : user.getUid());
        String encoded = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(key, null);
        if (encoded == null) return null;
        try {
            byte[] bytes = Base64.decode(encoded, Base64.DEFAULT);
            return BitmapFactory.decodeByteArray(bytes, 0, bytes.length);
        } catch (Exception e) {
            return null;
        }
    }

    public static void clearProfileBitmap(Context ctx, FirebaseUser user) {
        String key = "dp_" + (user == null ? "default" : user.getUid());
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                .edit()
                .remove(key)
                .apply();
    }

    public static Bitmap getCircularBitmap(Bitmap bitmap) {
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
}