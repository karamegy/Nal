package io.github.karamegy.twa.core;

import android.app.AlertDialog;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.ContentValues;
import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.graphics.pdf.PdfDocument;
import android.net.Uri;
import android.os.Build;
import android.os.Environment;
import android.os.VibrationEffect;
import android.os.Vibrator;
import android.provider.MediaStore;
import android.text.InputType;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;

import com.google.android.material.card.MaterialCardView;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.text.NumberFormat;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;

import io.github.karamegy.twa.data.Models;

public class UiKit {

    public static final int C_PRIMARY = Color.parseColor("#4F46E5");
    public static final int C_PRIMARY_DARK = Color.parseColor("#312E81");
    public static final int C_BG = Color.parseColor("#F8FAFC");
    public static final int C_WHITE = Color.WHITE;
    public static final int C_TEXT = Color.parseColor("#0F172A");
    public static final int C_MUTED = Color.parseColor("#64748B");
    public static final int C_BORDER = Color.parseColor("#E2E8F0");
    public static final int C_EMERALD = Color.parseColor("#10B981");
    public static final int C_ROSE = Color.parseColor("#F43F5E");
    public static final int C_AMBER = Color.parseColor("#F59E0B");
    public static final int C_CYAN = Color.parseColor("#06B6D4");
    public static final int C_PURPLE = Color.parseColor("#8B5CF6");
    public static final int C_DARK_BG = Color.parseColor("#020617");
    public static final int C_DARK_CARD = Color.parseColor("#0F172A");

    public static int dp(Context ctx, int dp) {
        return (int) TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, dp, ctx.getResources().getDisplayMetrics());
    }

    public static String fmtMoney(double amount) {
        NumberFormat nf = NumberFormat.getInstance(Locale.US);
        nf.setMaximumFractionDigits(2);
        return nf.format(amount) + " ج.م";
    }

    public static String fmtQty(double q) {
        if (q == (long) q) return String.valueOf((long) q);
        NumberFormat nf = NumberFormat.getInstance(Locale.US);
        nf.setMaximumFractionDigits(2);
        return nf.format(q);
    }

    public static String today() {
        return new SimpleDateFormat("yyyy-MM-dd", Locale.US).format(new Date());
    }

    public static String nowTime() {
        return new SimpleDateFormat("HH:mm", Locale.US).format(new Date());
    }

    public static String nowIso() {
        SimpleDateFormat sdf = new SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss.SSS'Z'", Locale.US);
        sdf.setTimeZone(java.util.TimeZone.getTimeZone("UTC"));
        return sdf.format(new Date());
    }

    public static String sanitizeFileName(String raw) {
        if (raw == null || raw.trim().isEmpty()) return "EIDCO-File";
        return raw.trim().replaceAll("[\\\\/:*?\"<>|\\s]+", "_");
    }

    public static void toast(Context ctx, String msg) {
        if (ctx != null && msg != null) {
            Toast.makeText(ctx, msg, Toast.LENGTH_SHORT).show();
        }
    }

    public static void haptic(Context ctx) {
        if (ctx == null) return;
        try {
            Vibrator v = (Vibrator) ctx.getSystemService(Context.VIBRATOR_SERVICE);
            if (v != null && v.hasVibrator()) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    v.vibrate(VibrationEffect.createOneShot(25, VibrationEffect.DEFAULT_AMPLITUDE));
                } else {
                    v.vibrate(25);
                }
            }
        } catch (Exception ignored) {
        }
    }

    public static void copyText(Context ctx, String text) {
        if (ctx == null) return;
        ClipboardManager cm = (ClipboardManager) ctx.getSystemService(Context.CLIPBOARD_SERVICE);
        if (cm != null) {
            cm.setPrimaryClip(ClipData.newPlainText("EIDCO", text == null ? "" : text));
            toast(ctx, "✓ تم النسخ إلى الحافظة");
        }
    }

    public static void shareText(Context ctx, String title, String body) {
        if (ctx == null) return;
        haptic(ctx);
        try {
            Intent send = new Intent(Intent.ACTION_SEND);
            send.setType("text/plain");
            send.putExtra(Intent.EXTRA_SUBJECT, title == null ? "EIDCO" : title);
            send.putExtra(Intent.EXTRA_TEXT, body == null ? "" : body);
            ctx.startActivity(Intent.createChooser(send, title == null ? "مشاركة" : title));
        } catch (Exception e) {
            toast(ctx, "تعذر فتح تطبيق المشاركة على هذا الجهاز");
        }
    }

    public static void saveToDownloads(Context ctx, String fileName, String mimeType, byte[] bytes) {
        if (ctx == null || bytes == null) return;
        haptic(ctx);
        String safeName = sanitizeFileName(fileName);
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                ContentValues cv = new ContentValues();
                cv.put(MediaStore.MediaColumns.DISPLAY_NAME, safeName);
                cv.put(MediaStore.MediaColumns.MIME_TYPE, mimeType);
                cv.put(MediaStore.MediaColumns.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS);
                Uri uri = ctx.getContentResolver().insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, cv);
                if (uri == null) {
                    toast(ctx, "❌ تعذر إنشاء الملف في مجلد التنزيلات");
                    return;
                }
                try (OutputStream os = ctx.getContentResolver().openOutputStream(uri)) {
                    if (os == null) {
                        toast(ctx, "❌ تعذر فتح مجرى الكتابة للملف");
                        return;
                    }
                    os.write(bytes);
                    os.flush();
                }
                toast(ctx, "✓ تم الحفظ في التنزيلات: " + safeName);
            } else {
                File dir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS);
                if (dir == null || (!dir.exists() && !dir.mkdirs()) || !dir.canWrite()) {
                    dir = ctx.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS);
                    if (dir == null) dir = ctx.getFilesDir();
                }
                if (!dir.exists()) dir.mkdirs();
                File f = new File(dir, safeName);
                try (FileOutputStream fos = new FileOutputStream(f)) {
                    fos.write(bytes);
                    fos.flush();
                }
                toast(ctx, "✓ تم حفظ الملف: " + f.getName());
            }
        } catch (Exception e) {
            toast(ctx, "خطأ حفظ الملف: " + e.getMessage());
        }
    }

    public static void saveTextFile(Context ctx, String fileName, String content) {
        saveToDownloads(ctx, fileName, "text/plain", (content == null ? "" : content).getBytes(StandardCharsets.UTF_8));
    }

    public static void saveJsonFile(Context ctx, String fileName, String json) {
        saveToDownloads(ctx, fileName, "application/json", (json == null ? "{}" : json).getBytes(StandardCharsets.UTF_8));
    }

    public static Bitmap renderViewToBitmap(Context ctx, View view) {
        boolean attached = view.isAttachedToWindow();
        int origLeft = view.getLeft(), origTop = view.getTop(), origRight = view.getRight(), origBottom = view.getBottom();
        int width = view.getWidth();
        if (width <= 0) {
            width = dp(ctx, 360);
        }
        int widthSpec = View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.EXACTLY);
        int heightSpec = View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED);
        view.measure(widthSpec, heightSpec);
        int h = Math.max(view.getMeasuredHeight(), dp(ctx, 100));
        int maxH = 8000;
        float downScale = h > maxH ? ((float) maxH / (float) h) : 1f;
        int bmpW = Math.max(1, Math.round(width * downScale));
        int bmpH = Math.max(1, Math.round(h * downScale));
        view.layout(0, 0, width, h);
        Bitmap bmp = Bitmap.createBitmap(bmpW, bmpH, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(bmp);
        c.drawColor(Color.WHITE);
        if (downScale < 1f) c.scale(downScale, downScale);
        view.draw(c);
        if (attached && origRight > origLeft && origBottom > origTop) {
            view.layout(origLeft, origTop, origRight, origBottom);
            view.requestLayout();
        }
        return bmp;
    }

    public static void exportViewAsPng(Context ctx, View view, String fileName) {
        Bitmap bmp = null;
        try {
            bmp = renderViewToBitmap(ctx, view);
            ByteArrayOutputStream baos = new ByteArrayOutputStream();
            bmp.compress(Bitmap.CompressFormat.PNG, 95, baos);
            saveToDownloads(ctx, fileName, "image/png", baos.toByteArray());
        } catch (Throwable e) {
            toast(ctx, "خطأ تصدير الصورة: " + e.getMessage());
        } finally {
            if (bmp != null && !bmp.isRecycled()) bmp.recycle();
        }
    }

    public static void exportViewAsPdf(Context ctx, View view, String fileName) {
        haptic(ctx);
        Bitmap bmp = null;
        PdfDocument doc = null;
        try {
            bmp = renderViewToBitmap(ctx, view);
            int pageW = 595;
            int margin = 20;
            int usableW = pageW - margin * 2;
            float scale = (float) usableW / (float) bmp.getWidth();
            int totalScaledH = (int) (bmp.getHeight() * scale);
            int pageH = Math.max(842, totalScaledH + margin * 2);

            doc = new PdfDocument();
            PdfDocument.Page page = doc.startPage(new PdfDocument.PageInfo.Builder(pageW, pageH, 1).create());
            Canvas canvas = page.getCanvas();
            canvas.drawColor(Color.WHITE);
            canvas.save();
            canvas.translate(margin, margin);
            canvas.scale(scale, scale);
            canvas.drawBitmap(bmp, 0, 0, null);
            canvas.restore();
            doc.finishPage(page);

            ByteArrayOutputStream baos = new ByteArrayOutputStream();
            doc.writeTo(baos);
            saveToDownloads(ctx, fileName, "application/pdf", baos.toByteArray());
        } catch (Throwable e) {
            toast(ctx, "خطأ إنشاء PDF: " + e.getMessage());
        } finally {
            if (doc != null) {
                try { doc.close(); } catch (Exception ignored) {}
            }
            if (bmp != null && !bmp.isRecycled()) bmp.recycle();
        }
    }

    public static void exportLinesAsPdf(Context ctx, String fileName, String title, List<String> lines) {
        LinearLayout box = new LinearLayout(ctx);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setBackgroundColor(Color.WHITE);
        box.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        int p = dp(ctx, 18);
        box.setPadding(p, p, p, p);

        TextView tvTitle = new TextView(ctx);
        tvTitle.setText(title);
        tvTitle.setTextColor(C_PRIMARY);
        tvTitle.setTextSize(17f);
        tvTitle.setTypeface(null, Typeface.BOLD);
        tvTitle.setGravity(Gravity.RIGHT);
        box.addView(tvTitle);
        box.addView(divider(ctx));

        for (String line : lines) {
            TextView tv = new TextView(ctx);
            tv.setText(line == null ? "" : line);
            tv.setTextColor(C_TEXT);
            tv.setTextSize(12f);
            tv.setGravity(Gravity.RIGHT);
            tv.setPadding(0, dp(ctx, 3), 0, dp(ctx, 3));
            box.addView(tv);
        }
        exportViewAsPdf(ctx, box, fileName);
    }

    public static void showInvoicePreviewDialog(Context ctx, Models.Invoice inv, String companyId) {
        haptic(ctx);
        LinearLayout outer = new LinearLayout(ctx);
        outer.setOrientation(LinearLayout.VERTICAL);
        outer.setBackgroundColor(C_BG);
        outer.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        int p = dp(ctx, 12);
        outer.setPadding(p, p, p, p);

        // Printable Invoice Card
        LinearLayout printArea = new LinearLayout(ctx);
        printArea.setOrientation(LinearLayout.VERTICAL);
        printArea.setBackgroundColor(Color.WHITE);
        printArea.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        GradientDrawable cardBg = new GradientDrawable();
        cardBg.setColor(Color.WHITE);
        cardBg.setCornerRadius(dp(ctx, 16));
        cardBg.setStroke(dp(ctx, 1), C_BORDER);
        printArea.setBackground(cardBg);
        int pp = dp(ctx, 16);
        printArea.setPadding(pp, pp, pp, pp);

        // Header
        LinearLayout hdr = new LinearLayout(ctx);
        hdr.setOrientation(LinearLayout.HORIZONTAL);
        hdr.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout hRight = new LinearLayout(ctx);
        hRight.setOrientation(LinearLayout.VERTICAL);
        hRight.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        TextView tvBrand = new TextView(ctx);
        tvBrand.setText(inv.isBatch ? "EIDCO B2B // فاتورة جملة معتمدة" : "EIDCO // فاتورة مبيعات معتمدة");
        tvBrand.setTextColor(C_TEXT);
        tvBrand.setTextSize(14f);
        tvBrand.setTypeface(null, Typeface.BOLD);
        hRight.addView(tvBrand);

        TextView tvInvId = new TextView(ctx);
        tvInvId.setText("رقم الفاتورة: " + inv.id);
        tvInvId.setTextColor(C_PRIMARY);
        tvInvId.setTextSize(12f);
        tvInvId.setTypeface(Typeface.MONOSPACE, Typeface.BOLD);
        hRight.addView(tvInvId);

        TextView tvMeta = new TextView(ctx);
        tvMeta.setText("التاريخ: " + inv.date + "\n" + companyId);
        tvMeta.setTextColor(C_MUTED);
        tvMeta.setTextSize(10f);
        tvMeta.setGravity(Gravity.LEFT);

        hdr.addView(hRight);
        hdr.addView(tvMeta);
        printArea.addView(hdr);
        printArea.addView(divider(ctx));

        // Client Box
        LinearLayout cliBox = new LinearLayout(ctx);
        cliBox.setOrientation(LinearLayout.VERTICAL);
        GradientDrawable cBg = new GradientDrawable();
        cBg.setColor(Color.parseColor("#EEF2FF"));
        cBg.setCornerRadius(dp(ctx, 10));
        cliBox.setBackground(cBg);
        cliBox.setPadding(dp(ctx, 10), dp(ctx, 8), dp(ctx, 10), dp(ctx, 8));
        TextView tvCli = new TextView(ctx);
        tvCli.setText("العميل: " + inv.client
                + (inv.isBatch ? "\nالدفع: " + inv.paymentType + " | الحالة: " + inv.orderStatus : "")
                + (inv.deliveryAddress != null && !inv.deliveryAddress.isEmpty() ? "\nالعنوان: " + inv.deliveryAddress : ""));
        tvCli.setTextColor(C_PRIMARY_DARK);
        tvCli.setTextSize(12f);
        tvCli.setTypeface(null, Typeface.BOLD);
        cliBox.addView(tvCli);
        printArea.addView(cliBox);

        // Table Header
        LinearLayout th = new LinearLayout(ctx);
        th.setOrientation(LinearLayout.HORIZONTAL);
        th.setBackgroundColor(Color.parseColor("#F1F5F9"));
        th.setPadding(dp(ctx, 8), dp(ctx, 8), dp(ctx, 8), dp(ctx, 8));
        LinearLayout.LayoutParams thlp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        thlp.topMargin = dp(ctx, 10);
        th.setLayoutParams(thlp);
        th.addView(tableCell(ctx, "الصنف", 2.2f, true, C_TEXT, Gravity.RIGHT));
        th.addView(tableCell(ctx, "الكمية", 0.9f, true, C_TEXT, Gravity.CENTER));
        th.addView(tableCell(ctx, "السعر", 1.2f, true, C_TEXT, Gravity.CENTER));
        th.addView(tableCell(ctx, "الإجمالي", 1.4f, true, C_PRIMARY, Gravity.LEFT));
        printArea.addView(th);

        // Items rows
        if (inv.items != null && !inv.items.isEmpty()) {
            for (Models.InvoiceItem it : inv.items) {
                LinearLayout tr = new LinearLayout(ctx);
                tr.setOrientation(LinearLayout.HORIZONTAL);
                tr.setPadding(dp(ctx, 8), dp(ctx, 7), dp(ctx, 8), dp(ctx, 7));
                tr.addView(tableCell(ctx, it.prodName, 2.2f, true, C_TEXT, Gravity.RIGHT));
                tr.addView(tableCell(ctx, fmtQty(it.qty), 0.9f, false, C_TEXT, Gravity.CENTER));
                tr.addView(tableCell(ctx, fmtQty(it.unitPrice), 1.2f, false, C_MUTED, Gravity.CENTER));
                tr.addView(tableCell(ctx, fmtMoney(it.subtotal), 1.4f, true, C_PRIMARY, Gravity.LEFT));
                printArea.addView(tr);
                printArea.addView(divider(ctx));
            }
        } else {
            LinearLayout tr = new LinearLayout(ctx);
            tr.setOrientation(LinearLayout.HORIZONTAL);
            tr.setPadding(dp(ctx, 8), dp(ctx, 7), dp(ctx, 8), dp(ctx, 7));
            String pName = (inv.productName == null || inv.productName.isEmpty()) ? "مبيعات مباشرة" : inv.productName;
            double qty = inv.qty > 0 ? inv.qty : 1;
            double unit = inv.unitPrice > 0 ? inv.unitPrice : (inv.total / qty);
            tr.addView(tableCell(ctx, pName, 2.2f, true, C_TEXT, Gravity.RIGHT));
            tr.addView(tableCell(ctx, fmtQty(qty), 0.9f, false, C_TEXT, Gravity.CENTER));
            tr.addView(tableCell(ctx, fmtQty(unit), 1.2f, false, C_MUTED, Gravity.CENTER));
            tr.addView(tableCell(ctx, fmtMoney(inv.total), 1.4f, true, C_PRIMARY, Gravity.LEFT));
            printArea.addView(tr);
            printArea.addView(divider(ctx));
        }

        // Totals footer
        if (inv.discount > 0) {
            LinearLayout dr = row(ctx);
            dr.addView(tableCell(ctx, "الخصم:", 1f, false, C_MUTED, Gravity.RIGHT));
            dr.addView(tableCell(ctx, "-" + fmtMoney(inv.discount), 1f, true, C_ROSE, Gravity.LEFT));
            printArea.addView(dr);
        }
        LinearLayout totRow = new LinearLayout(ctx);
        totRow.setOrientation(LinearLayout.HORIZONTAL);
        totRow.setPadding(dp(ctx, 10), dp(ctx, 10), dp(ctx, 10), dp(ctx, 10));
        GradientDrawable tBg = new GradientDrawable();
        tBg.setColor(Color.parseColor("#EEF2FF"));
        tBg.setCornerRadius(dp(ctx, 10));
        totRow.setBackground(tBg);
        totRow.addView(tableCell(ctx, "الإجمالي النهائي:", 1f, true, C_TEXT, Gravity.RIGHT));
        totRow.addView(tableCell(ctx, fmtMoney(inv.total), 1f, true, C_PRIMARY, Gravity.LEFT));
        printArea.addView(totRow);

        TextView tvFoot = new TextView(ctx);
        tvFoot.setText("تم الإصدار عبر منظومة EIDCO Business OS • شكراً لتعاملكم معنا");
        tvFoot.setTextColor(C_MUTED);
        tvFoot.setTextSize(10f);
        tvFoot.setGravity(Gravity.CENTER);
        tvFoot.setPadding(0, dp(ctx, 10), 0, 0);
        printArea.addView(tvFoot);

        outer.addView(printArea);

        // Action Buttons Row
        LinearLayout btns = new LinearLayout(ctx);
        btns.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        blp.topMargin = dp(ctx, 12);
        btns.setLayoutParams(blp);

        Button bPdf = smallButton(ctx, "📄 PDF", C_PRIMARY, Color.WHITE);
        bPdf.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        bPdf.setOnClickListener(v -> exportViewAsPdf(ctx, printArea, "EIDCO-" + inv.id + ".pdf"));

        Button bPng = smallButton(ctx, "🖼️ صورة", C_EMERALD, Color.WHITE);
        LinearLayout.LayoutParams mlp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        mlp.setMarginStart(dp(ctx, 6));
        mlp.setMarginEnd(dp(ctx, 6));
        bPng.setLayoutParams(mlp);
        bPng.setOnClickListener(v -> exportViewAsPng(ctx, printArea, "EIDCO-" + inv.id + ".png"));

        Button bWa = smallButton(ctx, "💬 واتساب", Color.parseColor("#059669"), Color.WHITE);
        bWa.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        bWa.setOnClickListener(v -> {
            StringBuilder sb = new StringBuilder();
            sb.append("📄 *EIDCO // فاتورة مبيعات*\n");
            sb.append("🆔 رقم: ").append(inv.id).append("\n");
            sb.append("👤 العميل: ").append(inv.client).append("\n");
            sb.append("📅 التاريخ: ").append(inv.date).append("\n");
            if (inv.items != null && !inv.items.isEmpty()) {
                for (Models.InvoiceItem it : inv.items) {
                    sb.append("• ").append(it.prodName).append(" × ").append(fmtQty(it.qty)).append(" = ").append(fmtMoney(it.subtotal)).append("\n");
                }
            } else {
                String pName = (inv.productName == null || inv.productName.isEmpty()) ? "مبيعات مباشرة" : inv.productName;
                double q = inv.qty > 0 ? inv.qty : 1;
                sb.append("📦 الصنف: ").append(pName).append(" (الكمية: ").append(fmtQty(q)).append(")\n");
            }
            sb.append("💰 *الإجمالي النهائي: ").append(fmtMoney(inv.total)).append("*");
            shareText(ctx, "فاتورة " + inv.id, sb.toString());
        });

        btns.addView(bPdf);
        btns.addView(bPng);
        btns.addView(bWa);
        outer.addView(btns);

        ScrollView sv = new ScrollView(ctx);
        sv.addView(outer);

        if (ctx instanceof android.app.Activity && (((android.app.Activity) ctx).isFinishing() || ((android.app.Activity) ctx).isDestroyed())) {
            return;
        }
        AlertDialog dlg = new AlertDialog.Builder(ctx)
                .setView(sv)
                .setNegativeButton("إغلاق", null)
                .create();
        dlg.show();
    }

    public static TextView tableCell(Context ctx, String text, float weight, boolean bold, int color, int gravity) {
        TextView tv = new TextView(ctx);
        tv.setText(text == null ? "" : text);
        tv.setTextColor(color);
        tv.setTextSize(11f);
        tv.setGravity(gravity);
        if (bold) tv.setTypeface(null, Typeface.BOLD);
        tv.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, weight));
        return tv;
    }

    public static ScrollView pageScroll(Context ctx, LinearLayout rootOut) {
        ScrollView sv = new ScrollView(ctx);
        sv.setBackgroundColor(C_BG);
        sv.setFillViewport(true);
        sv.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        rootOut.setOrientation(LinearLayout.VERTICAL);
        rootOut.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        int p = dp(ctx, 14);
        rootOut.setPadding(p, p, p, dp(ctx, 90));
        sv.addView(rootOut, new ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        return sv;
    }

    public static MaterialCardView card(Context ctx) {
        return card(ctx, C_WHITE, C_BORDER);
    }

    public static MaterialCardView card(Context ctx, int bgColor, int strokeColor) {
        MaterialCardView card = new MaterialCardView(ctx);
        card.setRadius(dp(ctx, 16));
        card.setCardElevation(dp(ctx, 2));
        card.setCardBackgroundColor(bgColor);
        card.setStrokeColor(strokeColor);
        card.setStrokeWidth(dp(ctx, 1));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.bottomMargin = dp(ctx, 10);
        card.setLayoutParams(lp);
        return card;
    }

    public static LinearLayout cardBody(Context ctx, MaterialCardView card) {
        LinearLayout ll = new LinearLayout(ctx);
        ll.setOrientation(LinearLayout.VERTICAL);
        int p = dp(ctx, 13);
        ll.setPadding(p, p, p, p);
        card.addView(ll);
        return ll;
    }

    public static LinearLayout kpiCard(Context ctx, String label, TextView valueOut, int accentColor) {
        MaterialCardView c = card(ctx);
        LinearLayout row = new LinearLayout(ctx);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);

        View bar = new View(ctx);
        bar.setBackgroundColor(accentColor);
        bar.setLayoutParams(new LinearLayout.LayoutParams(dp(ctx, 4), ViewGroup.LayoutParams.MATCH_PARENT));
        row.addView(bar);

        LinearLayout inner = new LinearLayout(ctx);
        inner.setOrientation(LinearLayout.VERTICAL);
        int p = dp(ctx, 10);
        inner.setPadding(p, p, p, p);
        inner.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        TextView tvL = new TextView(ctx);
        tvL.setText(label);
        tvL.setTextColor(C_MUTED);
        tvL.setTextSize(10.5f);
        tvL.setTypeface(null, Typeface.BOLD);
        inner.addView(tvL);

        valueOut.setTextColor(accentColor);
        valueOut.setTextSize(15f);
        valueOut.setTypeface(null, Typeface.BOLD);
        LinearLayout.LayoutParams vlp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        vlp.topMargin = dp(ctx, 3);
        valueOut.setLayoutParams(vlp);
        inner.addView(valueOut);

        row.addView(inner);
        c.addView(row);

        LinearLayout wrap = new LinearLayout(ctx);
        wrap.setOrientation(LinearLayout.VERTICAL);
        wrap.addView(c);
        return wrap;
    }

    public static LinearLayout kpiGrid(Context ctx, String[] labels, TextView[] values, int[] colors) {
        LinearLayout grid = new LinearLayout(ctx);
        grid.setOrientation(LinearLayout.VERTICAL);
        for (int i = 0; i < labels.length; i += 2) {
            LinearLayout r = new LinearLayout(ctx);
            r.setOrientation(LinearLayout.HORIZONTAL);
            LinearLayout left = kpiCard(ctx, labels[i], values[i], colors[i]);
            LinearLayout.LayoutParams lp1 = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
            lp1.setMarginEnd(dp(ctx, 6));
            left.setLayoutParams(lp1);
            r.addView(left);
            if (i + 1 < labels.length) {
                LinearLayout right = kpiCard(ctx, labels[i + 1], values[i + 1], colors[i + 1]);
                right.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
                r.addView(right);
            }
            grid.addView(r);
        }
        return grid;
    }

    public static TextView sectionTitle(Context ctx, String text) {
        TextView tv = new TextView(ctx);
        tv.setText(text);
        tv.setTextColor(C_TEXT);
        tv.setTextSize(14f);
        tv.setTypeface(null, Typeface.BOLD);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.bottomMargin = dp(ctx, 8);
        tv.setLayoutParams(lp);
        return tv;
    }

    public static TextView label(Context ctx, String text) {
        TextView tv = new TextView(ctx);
        tv.setText(text);
        tv.setTextColor(C_MUTED);
        tv.setTextSize(12f);
        tv.setTypeface(null, Typeface.BOLD);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = dp(ctx, 6);
        lp.bottomMargin = dp(ctx, 4);
        tv.setLayoutParams(lp);
        return tv;
    }

    public static EditText input(Context ctx, String hint) {
        return input(ctx, hint, InputType.TYPE_CLASS_TEXT);
    }

    public static EditText input(Context ctx, String hint, int inputType) {
        EditText et = new EditText(ctx);
        et.setHint(hint);
        et.setHintTextColor(C_MUTED);
        et.setTextColor(C_TEXT);
        et.setTextSize(13f);
        et.setInputType(inputType);
        et.setGravity(Gravity.RIGHT | Gravity.CENTER_VERTICAL);
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(Color.parseColor("#F1F5F9"));
        bg.setCornerRadius(dp(ctx, 12));
        bg.setStroke(dp(ctx, 1), C_BORDER);
        et.setBackground(bg);
        int ph = dp(ctx, 12);
        int pv = dp(ctx, 10);
        et.setPadding(ph, pv, ph, pv);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.bottomMargin = dp(ctx, 8);
        et.setLayoutParams(lp);
        return et;
    }

    public static EditText darkInput(Context ctx, String hint, int inputType) {
        EditText et = input(ctx, hint, inputType);
        et.setTextColor(Color.WHITE);
        et.setHintTextColor(Color.parseColor("#94A3B8"));
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(C_DARK_BG);
        bg.setCornerRadius(dp(ctx, 12));
        bg.setStroke(dp(ctx, 1), Color.parseColor("#334155"));
        et.setBackground(bg);
        return et;
    }

    public static Spinner spinner(Context ctx, List<String> items) {
        Spinner sp = new Spinner(ctx, Spinner.MODE_DIALOG);
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(Color.parseColor("#F1F5F9"));
        bg.setCornerRadius(dp(ctx, 12));
        bg.setStroke(dp(ctx, 1), C_BORDER);
        sp.setBackground(bg);
        int p = dp(ctx, 10);
        sp.setPadding(p, p, p, p);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.bottomMargin = dp(ctx, 8);
        sp.setLayoutParams(lp);
        setSpinnerItems(ctx, sp, items);
        return sp;
    }

    public static void setSpinnerItems(Context ctx, Spinner sp, List<String> items) {
        List<String> safe = (items == null || items.isEmpty()) ? new ArrayList<>() : items;
        ArrayAdapter<String> ad = new ArrayAdapter<>(ctx, android.R.layout.simple_spinner_item, safe);
        ad.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        sp.setAdapter(ad);
    }

    public static Button button(Context ctx, String text, int bgColor) {
        Button btn = new Button(ctx);
        btn.setText(text);
        btn.setAllCaps(false);
        btn.setTextColor(Color.WHITE);
        btn.setTextSize(13f);
        btn.setTypeface(null, Typeface.BOLD);
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(bgColor);
        bg.setCornerRadius(dp(ctx, 12));
        btn.setBackground(bg);
        int ph = dp(ctx, 14);
        int pv = dp(ctx, 10);
        btn.setPadding(ph, pv, ph, pv);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.bottomMargin = dp(ctx, 8);
        btn.setLayoutParams(lp);
        return btn;
    }

    public static Button smallButton(Context ctx, String text, int bgColor, int textColor) {
        Button btn = new Button(ctx);
        btn.setText(text);
        btn.setAllCaps(false);
        btn.setTextColor(textColor);
        btn.setTextSize(11f);
        btn.setTypeface(null, Typeface.BOLD);
        btn.setMinHeight(0);
        btn.setMinimumHeight(0);
        btn.setMinWidth(0);
        btn.setMinimumWidth(0);
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(bgColor);
        bg.setCornerRadius(dp(ctx, 10));
        btn.setBackground(bg);
        btn.setPadding(dp(ctx, 10), dp(ctx, 6), dp(ctx, 10), dp(ctx, 6));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.setMarginEnd(dp(ctx, 6));
        btn.setLayoutParams(lp);
        return btn;
    }

    public static TextView badge(Context ctx, String text, int bgColor, int textColor) {
        TextView tv = new TextView(ctx);
        tv.setText(text);
        tv.setTextColor(textColor);
        tv.setTextSize(10f);
        tv.setTypeface(null, Typeface.BOLD);
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(bgColor);
        bg.setCornerRadius(dp(ctx, 8));
        tv.setBackground(bg);
        tv.setPadding(dp(ctx, 8), dp(ctx, 3), dp(ctx, 8), dp(ctx, 3));
        return tv;
    }

    public static LinearLayout row(Context ctx) {
        LinearLayout r = new LinearLayout(ctx);
        r.setOrientation(LinearLayout.HORIZONTAL);
        r.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.bottomMargin = dp(ctx, 6);
        r.setLayoutParams(lp);
        return r;
    }

    public static View divider(Context ctx) {
        View v = new View(ctx);
        v.setBackgroundColor(C_BORDER);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(ctx, 1));
        lp.topMargin = dp(ctx, 5);
        lp.bottomMargin = dp(ctx, 5);
        v.setLayoutParams(lp);
        return v;
    }

    public static class SimpleChartView extends View {
        private final List<Double> values = new ArrayList<>();
        private final List<String> labels = new ArrayList<>();
        private final Paint linePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint fillPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint dotPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint gridPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint textPaint = new Paint(Paint.ANTI_ALIAS_FLAG);

        public SimpleChartView(Context ctx) {
            super(ctx);
            linePaint.setColor(C_PRIMARY);
            linePaint.setStrokeWidth(dp(ctx, 3));
            linePaint.setStyle(Paint.Style.STROKE);

            fillPaint.setColor(Color.argb(35, 79, 70, 229));
            fillPaint.setStyle(Paint.Style.FILL);

            dotPaint.setColor(C_EMERALD);
            dotPaint.setStyle(Paint.Style.FILL);

            gridPaint.setColor(C_BORDER);
            gridPaint.setStrokeWidth(1f);

            textPaint.setColor(C_MUTED);
            textPaint.setTextSize(dp(ctx, 9));
            textPaint.setTextAlign(Paint.Align.CENTER);
        }

        public void setData(List<String> lbls, List<Double> vals) {
            labels.clear();
            values.clear();
            if (lbls != null) labels.addAll(lbls);
            if (vals != null) values.addAll(vals);
            invalidate();
        }

        @Override
        protected void onDraw(Canvas canvas) {
            super.onDraw(canvas);
            int w = getWidth();
            int h = getHeight();
            int padL = 24, padR = 24, padT = 20, padB = 34;
            int cw = w - padL - padR;
            int ch = h - padT - padB;
            if (cw <= 0 || ch <= 0) return;

            for (int i = 0; i <= 3; i++) {
                float gy = padT + (ch * i / 3f);
                canvas.drawLine(padL, gy, w - padR, gy, gridPaint);
            }
            if (values.isEmpty()) {
                canvas.drawText("لا توجد بيانات مبيعات للرسم بعد", w / 2f, h / 2f, textPaint);
                return;
            }
            double max = 1;
            for (double v : values) if (v > max) max = v;

            Path line = new Path();
            Path fill = new Path();
            int n = values.size();
            float step = n > 1 ? (float) cw / (n - 1) : 0;

            for (int i = 0; i < n; i++) {
                float x = n > 1 ? padL + i * step : padL + cw / 2f;
                double safeVal = Math.max(0, values.get(i));
                float y = padT + ch - (float) ((safeVal / max) * ch);
                if (i == 0) {
                    line.moveTo(x, y);
                    fill.moveTo(x, padT + ch);
                    fill.lineTo(x, y);
                } else {
                    line.lineTo(x, y);
                    fill.lineTo(x, y);
                }
                if (i == n - 1) {
                    fill.lineTo(x, padT + ch);
                    fill.close();
                }
            }
            if (n > 1) {
                canvas.drawPath(fill, fillPaint);
                canvas.drawPath(line, linePaint);
            }
            for (int i = 0; i < n; i++) {
                float x = n > 1 ? padL + i * step : padL + cw / 2f;
                double safeVal = Math.max(0, values.get(i));
                float y = padT + ch - (float) ((safeVal / max) * ch);
                canvas.drawCircle(x, y, 7f, dotPaint);
                if (i < labels.size()) {
                    String l = labels.get(i);
                    if (l != null) {
                        if (l.length() > 8) l = l.substring(l.length() - 6);
                        canvas.drawText(l, x, h - 8, textPaint);
                    }
                }
            }
        }
    }
}
