package com.example.smartstore;

import android.content.ContentValues;
import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Typeface;
import android.net.Uri;
import android.os.Build;
import android.os.Environment;
import android.provider.MediaStore;
import android.widget.Toast;

import java.io.File;
import java.io.FileOutputStream;
import java.io.OutputStream;
import java.util.Locale;

public class ReceiptHelper {

    public static void shareReceiptAnyApp(Context ctx, String storeName, String textBody) {
        try {
            Intent sendIntent = new Intent(Intent.ACTION_SEND);
            sendIntent.setType("text/plain");
            sendIntent.putExtra(Intent.EXTRA_SUBJECT, storeName + " - Digital Receipt");
            sendIntent.putExtra(Intent.EXTRA_TEXT, textBody);
            ctx.startActivity(Intent.createChooser(sendIntent, "Share Receipt via"));
        } catch (Exception e) {
            Toast.makeText(ctx, "Unable to open share options", Toast.LENGTH_SHORT).show();
        }
    }

    public static Bitmap generateReceiptBitmap(String storeName, String productName, String customerName,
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

    public static void saveReceiptToGallery(Context ctx, Bitmap bitmap) {
        String filename = "Receipt_" + System.currentTimeMillis() + ".jpg";
        OutputStream fos = null;
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                ContentValues values = new ContentValues();
                values.put(MediaStore.Images.Media.DISPLAY_NAME, filename);
                values.put(MediaStore.Images.Media.MIME_TYPE, "image/jpeg");
                values.put(MediaStore.Images.Media.RELATIVE_PATH, Environment.DIRECTORY_PICTURES + "/SmartStore_Receipts");
                Uri imageUri = ctx.getContentResolver().insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values);
                if (imageUri != null) {
                    fos = ctx.getContentResolver().openOutputStream(imageUri);
                }
            } else {
                File dir = new File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_PICTURES), "SmartStore_Receipts");
                if (!dir.exists()) dir.mkdirs();
                File imageFile = new File(dir, filename);
                fos = new FileOutputStream(imageFile);
                ctx.sendBroadcast(new Intent(Intent.ACTION_MEDIA_SCANNER_SCAN_FILE, Uri.fromFile(imageFile)));
            }

            if (fos != null) {
                bitmap.compress(Bitmap.CompressFormat.JPEG, 95, fos);
                fos.flush();
                fos.close();
                Toast.makeText(ctx, "Receipt saved to Gallery", Toast.LENGTH_SHORT).show();
            } else {
                Toast.makeText(ctx, "Could not save receipt to Gallery", Toast.LENGTH_SHORT).show();
            }
        } catch (Exception e) {
            Toast.makeText(ctx, "Failed to save receipt", Toast.LENGTH_SHORT).show();
        }
    }

    private static String money(double value) {
        return String.format(Locale.US, "%.2f", value);
    }
}