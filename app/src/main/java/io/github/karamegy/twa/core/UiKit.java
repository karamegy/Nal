package io.github.karamegy.twa.core;

import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.ContentValues;
import android.content.Context;
import android.content.Intent;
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

    public static String today() {
        return new SimpleDateFormat("yyyy-MM-dd", Locale.US).format(new Date());
    }

    public static String nowTime() {
        return new SimpleDateFormat("HH:mm", Locale.US).format(new Date());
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
        ClipboardManager cm = (ClipboardManager) ctx.getSystemService(Context.CLIPBOARD_SERVICE);
        if (cm != null) {
            cm.setPrimaryClip(ClipData.newPlainText("EIDCO", text));
            toast(ctx, "✓ تم النسخ إلى الحافظة");
        }
    }

    public static void shareText(Context ctx, String title, String body) {
        haptic(ctx);
        Intent send = new Intent(Intent.ACTION_SEND);
        send.setType("text/plain");
        send.putExtra(Intent.EXTRA_SUBJECT, title);
        send.putExtra(Intent.EXTRA_TEXT, body);
        ctx.startActivity(Intent.createChooser(send, title));
    }

    public static void saveToDownloads(Context ctx, String fileName, String mimeType, byte[] bytes) {
        haptic(ctx);
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                ContentValues cv = new ContentValues();
                cv.put(MediaStore.MediaColumns.DISPLAY_NAME, fileName);
                cv.put(MediaStore.MediaColumns.MIME_TYPE, mimeType);
                cv.put(MediaStore.MediaColumns.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS);
                Uri uri = ctx.getContentResolver().insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, cv);
                if (uri != null) {
                    try (OutputStream os = ctx.getContentResolver().openOutputStream(uri)) {
                        if (os != null) {
                            os.write(bytes);
                            os.flush();
                        }
                    }
                }
            } else {
                File dir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS);
                File f = new File(dir, fileName);
                try (FileOutputStream fos = new FileOutputStream(f)) {
                    fos.write(bytes);
                    fos.flush();
                }
            }
            toast(ctx, "✓ تم الحفظ في التنزيلات: " + fileName);
        } catch (Exception e) {
            toast(ctx, "خطأ حفظ الملف: " + e.getMessage());
        }
    }

    public static void saveTextFile(Context ctx, String fileName, String content) {
        saveToDownloads(ctx, fileName, "text/plain", content.getBytes(StandardCharsets.UTF_8));
    }

    public static void saveJsonFile(Context ctx, String fileName, String json) {
        saveToDownloads(ctx, fileName, "application/json", json.getBytes(StandardCharsets.UTF_8));
    }

    public static void exportLinesAsPdf(Context ctx, String fileName, String title, List<String> lines) {
        haptic(ctx);
        PdfDocument doc = new PdfDocument();
        Paint titlePaint = new Paint();
        titlePaint.setColor(C_PRIMARY);
        titlePaint.setTextSize(16f);
        titlePaint.setFakeBoldText(true);
        titlePaint.setTextAlign(Paint.Align.RIGHT);

        Paint bodyPaint = new Paint();
        bodyPaint.setColor(C_TEXT);
        bodyPaint.setTextSize(11f);
        bodyPaint.setTextAlign(Paint.Align.RIGHT);

        Paint linePaint = new Paint();
        linePaint.setColor(C_BORDER);
        linePaint.setStrokeWidth(1f);

        int pageWidth = 595;
        int pageHeight = 842;
        int y = 55;
        int pageNum = 1;

        PdfDocument.Page page = doc.startPage(new PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNum).create());
        Canvas canvas = page.getCanvas();
        canvas.drawText(title, pageWidth - 35, y, titlePaint);
        y += 14;
        canvas.drawLine(35, y, pageWidth - 35, y, linePaint);
        y += 24;

        for (String line : lines) {
            if (y > pageHeight - 50) {
                doc.finishPage(page);
                pageNum++;
                page = doc.startPage(new PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNum).create());
                canvas = page.getCanvas();
                y = 50;
            }
            canvas.drawText(line == null ? "" : line, pageWidth - 35, y, bodyPaint);
            y += 18;
        }
        doc.finishPage(page);

        try {
            java.io.ByteArrayOutputStream baos = new java.io.ByteArrayOutputStream();
            doc.writeTo(baos);
            doc.close();
            saveToDownloads(ctx, fileName, "application/pdf", baos.toByteArray());
        } catch (Exception e) {
            doc.close();
            toast(ctx, "خطأ إنشاء PDF: " + e.getMessage());
        }
    }

    public static ScrollView pageScroll(Context ctx, LinearLayout rootOut) {
        ScrollView sv = new ScrollView(ctx);
        sv.setBackgroundColor(C_BG);
        sv.setFillViewport(true);
        rootOut.setOrientation(LinearLayout.VERTICAL);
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
        card.setRadius(dp(ctx, 18));
        card.setCardElevation(dp(ctx, 2));
        card.setCardBackgroundColor(bgColor);
        card.setStrokeColor(strokeColor);
        card.setStrokeWidth(dp(ctx, 1));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.bottomMargin = dp(ctx, 12);
        card.setLayoutParams(lp);
        return card;
    }

    public static LinearLayout cardBody(Context ctx, MaterialCardView card) {
        LinearLayout ll = new LinearLayout(ctx);
        ll.setOrientation(LinearLayout.VERTICAL);
        int p = dp(ctx, 14);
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
        bar.setLayoutParams(new LinearLayout.LayoutParams(dp(ctx, 5), ViewGroup.LayoutParams.MATCH_PARENT));
        row.addView(bar);

        LinearLayout inner = new LinearLayout(ctx);
        inner.setOrientation(LinearLayout.VERTICAL);
        int p = dp(ctx, 12);
        inner.setPadding(p, p, p, p);
        inner.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        TextView tvL = new TextView(ctx);
        tvL.setText(label);
        tvL.setTextColor(C_MUTED);
        tvL.setTextSize(11f);
        tvL.setTypeface(null, Typeface.BOLD);
        inner.addView(tvL);

        valueOut.setTextColor(accentColor);
        valueOut.setTextSize(17f);
        valueOut.setTypeface(null, Typeface.BOLD);
        LinearLayout.LayoutParams vlp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        vlp.topMargin = dp(ctx, 4);
        valueOut.setLayoutParams(vlp);
        inner.addView(valueOut);

        row.addView(inner);
        c.addView(row);

        LinearLayout wrap = new LinearLayout(ctx);
        wrap.setOrientation(LinearLayout.VERTICAL);
        wrap.addView(c);
        return wrap;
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
        lp.topMargin = dp(ctx, 6);
        lp.bottomMargin = dp(ctx, 6);
        v.setLayoutParams(lp);
        return v;
    }

    /** رسم بياني نيتف خفيف للمبيعات والأرباح بدون مكتبات خارجية */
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
                float y = padT + ch - (float) ((values.get(i) / max) * ch);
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
                float y = padT + ch - (float) ((values.get(i) / max) * ch);
                canvas.drawCircle(x, y, 7f, dotPaint);
                if (i < labels.size()) {
                    String l = labels.get(i);
                    if (l.length() > 8) l = l.substring(l.length() - 6);
                    canvas.drawText(l, x, h - 8, textPaint);
                }
            }
        }
    }
}
