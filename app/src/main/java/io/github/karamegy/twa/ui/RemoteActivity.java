package io.github.karamegy.twa.ui;

import android.app.AlertDialog;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.Typeface;
import android.os.Bundle;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.core.view.WindowInsetsControllerCompat;

import com.google.android.material.card.MaterialCardView;
import com.google.firebase.firestore.FirebaseFirestore;

import java.util.HashMap;
import java.util.Map;

import io.github.karamegy.twa.core.SessionManager;
import io.github.karamegy.twa.core.UiKit;
import io.github.karamegy.twa.data.FirestoreRepo;

public class RemoteActivity extends AppCompatActivity {

    private SessionManager session;
    private TextView tvConnBadge;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        WindowCompat.setDecorFitsSystemWindows(getWindow(), false);
        WindowInsetsControllerCompat ctl = WindowCompat.getInsetsController(getWindow(), getWindow().getDecorView());
        if (ctl != null) {
            ctl.setAppearanceLightStatusBars(false);
            ctl.setAppearanceLightNavigationBars(false);
        }

        session = new SessionManager(this);
        if (!session.isLoggedIn()) {
            finish();
            return;
        }

        ScrollView sv = new ScrollView(this);
        sv.setBackgroundColor(UiKit.C_DARK_BG);
        sv.setFillViewport(true);
        sv.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        final int p = UiKit.dp(this, 16);
        final int pb = UiKit.dp(this, 30);
        root.setPadding(p, p, p, pb);

        ViewCompat.setOnApplyWindowInsetsListener(sv, (v, insets) -> {
            Insets sys = insets.getInsets(WindowInsetsCompat.Type.systemBars() | WindowInsetsCompat.Type.displayCutout());
            Insets ime = insets.getInsets(WindowInsetsCompat.Type.ime());
            root.setPadding(p + sys.left, p + sys.top, p + sys.right, pb + Math.max(sys.bottom, ime.bottom));
            return insets;
        });

        MaterialCardView card = UiKit.card(this, UiKit.C_DARK_CARD, Color.parseColor("#1E293B"));
        LinearLayout b = UiKit.cardBody(this, card);

        LinearLayout hdr = UiKit.row(this);
        TextView title = new TextView(this);
        title.setText("🎮 EIDCO REMOTE 8CH");
        title.setTextColor(Color.WHITE);
        title.setTextSize(17f);
        title.setTypeface(null, Typeface.BOLD);
        title.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        Button btnWifi = UiKit.smallButton(this, "📶 Wi-Fi IP", Color.parseColor("#334155"), UiKit.C_AMBER);
        btnWifi.setOnClickListener(v -> openWifiIpDialog());
        Button btnOpenTv = UiKit.smallButton(this, "📺 TV", UiKit.C_PRIMARY, Color.WHITE);
        btnOpenTv.setOnClickListener(v -> startActivity(new Intent(this, TvActivity.class)));
        Button btnClose = UiKit.smallButton(this, "✕", Color.parseColor("#334155"), Color.WHITE);
        btnClose.setOnClickListener(v -> finish());

        hdr.addView(title);
        hdr.addView(btnWifi);
        hdr.addView(btnOpenTv);
        hdr.addView(btnClose);
        b.addView(hdr);

        tvConnBadge = new TextView(this);
        tvConnBadge.setTextColor(UiKit.C_EMERALD);
        tvConnBadge.setTextSize(11f);
        tvConnBadge.setPadding(0, 0, 0, UiKit.dp(this, 10));
        updateConnLabel();
        b.addView(tvConnBadge);

        // Main control row
        LinearLayout ctlRow = UiKit.row(this);
        ctlRow.addView(weightBtn("⏻ طاقة", UiKit.C_ROSE, () -> sendAction("power", null, null)));
        ctlRow.addView(weightBtn("🔇 كتم", Color.parseColor("#334155"), () -> sendAction("mute", null, null)));
        ctlRow.addView(weightBtn("🎙️ نطق", UiKit.C_PRIMARY, () -> sendAction("speech", null, null)));
        b.addView(ctlRow);

        // D-Pad
        TextView dpLbl = new TextView(this);
        dpLbl.setText("لوحة التصفح D-PAD (سحابي)");
        dpLbl.setTextColor(Color.parseColor("#94A3B8"));
        dpLbl.setTextSize(11f);
        dpLbl.setGravity(Gravity.CENTER);
        dpLbl.setPadding(0, UiKit.dp(this, 8), 0, UiKit.dp(this, 6));
        b.addView(dpLbl);

        LinearLayout dUp = UiKit.row(this);
        dUp.setGravity(Gravity.CENTER);
        dUp.addView(dpadBtn("▲", () -> sendAction("nav_up", null, null)));
        b.addView(dUp);

        LinearLayout dMid = UiKit.row(this);
        dMid.setGravity(Gravity.CENTER);
        dMid.addView(dpadBtn("▶", () -> sendAction("nav_right", null, null)));
        Button okBtn = UiKit.smallButton(this, "OK", UiKit.C_PRIMARY, Color.WHITE);
        okBtn.setOnClickListener(v -> sendAction("nav_ok", null, null));
        dMid.addView(okBtn);
        dMid.addView(dpadBtn("◀", () -> sendAction("nav_left", null, null)));
        b.addView(dMid);

        LinearLayout dDn = UiKit.row(this);
        dDn.setGravity(Gravity.CENTER);
        dDn.addView(dpadBtn("▼", () -> sendAction("nav_down", null, null)));
        b.addView(dDn);

        // 8 Channels
        String[][] chs = {
                {"metrics", "01 📊 المؤشرات"}, {"invoices", "02 🧾 الفواتير"},
                {"inventory", "03 📦 المخزن"}, {"fleet", "04 🚛 الأسطول"},
                {"clients", "05 👥 العملاء"}, {"profile", "06 👤 البروفايل"},
                {"vault", "07 🏦 الخزنة"}, {"intelligence", "08 🧠 الذكاء"}
        };
        for (int i = 0; i < chs.length; i += 2) {
            LinearLayout r = UiKit.row(this);
            final String c1 = chs[i][0], c2 = chs[i + 1][0];
            r.addView(weightBtn(chs[i][1], Color.parseColor("#1E293B"), () -> sendAction("change_channel", c1, null)));
            r.addView(weightBtn(chs[i + 1][1], Color.parseColor("#1E293B"), () -> sendAction("change_channel", c2, null)));
            b.addView(r);
        }

        // Urgent ticker broadcast
        EditText etTicker = UiKit.darkInput(this, "اكتب خبراً عاجلاً ليظهر على شاشة TV...", InputType.TYPE_CLASS_TEXT);
        Button btnSendTicker = UiKit.button(this, "📢 بث الخبر العاجل للشاشة", UiKit.C_AMBER);
        btnSendTicker.setOnClickListener(v -> {
            String msg = etTicker.getText().toString().trim();
            if (msg.isEmpty()) {
                UiKit.toast(this, "أدخل نص الخبر العاجل أولاً");
                return;
            }
            sendAction("broadcast_ticker", null, msg);
            etTicker.setText("");
        });
        b.addView(etTicker);
        b.addView(btnSendTicker);

        root.addView(card);
        sv.addView(root);
        setContentView(sv);
        ViewCompat.requestApplyInsets(sv);
    }

    private Button weightBtn(String text, int color, Runnable act) {
        Button b = UiKit.smallButton(this, text, color, Color.WHITE);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        lp.setMarginEnd(UiKit.dp(this, 6));
        b.setLayoutParams(lp);
        b.setPadding(UiKit.dp(this, 8), UiKit.dp(this, 10), UiKit.dp(this, 8), UiKit.dp(this, 10));
        b.setOnClickListener(v -> act.run());
        return b;
    }

    private Button dpadBtn(String text, Runnable act) {
        Button b = UiKit.smallButton(this, text, Color.parseColor("#1E293B"), Color.WHITE);
        b.setPadding(UiKit.dp(this, 18), UiKit.dp(this, 10), UiKit.dp(this, 18), UiKit.dp(this, 10));
        b.setOnClickListener(v -> act.run());
        return b;
    }

    private void updateConnLabel() {
        String ip = session.getTvWifiIp();
        tvConnBadge.setText("الشركة: " + session.getCompanyId() + (ip.isEmpty() ? " • متصل سحابياً ☁️" : " • واي فاي محلي ⚡ " + ip));
    }

    private void openWifiIpDialog() {
        EditText et = UiKit.input(this, "مثال: 192.168.1.15:8080");
        et.setText(session.getTvWifiIp());
        new AlertDialog.Builder(this)
                .setTitle("إعداد IP شاشة الواي فاي المحلي")
                .setView(et)
                .setPositiveButton("حفظ", (d, w) -> {
                    session.setTvWifiIp(et.getText().toString().trim());
                    updateConnLabel();
                    UiKit.toast(this, "✓ تم حفظ إعداد الواي فاي");
                })
                .setNegativeButton("مسح", (d, w) -> {
                    session.setTvWifiIp("");
                    updateConnLabel();
                })
                .show();
    }

    private void sendAction(String action, String channel, String message) {
        UiKit.haptic(this);
        Map<String, Object> payload = new HashMap<>();
        payload.put("companyId", session.getCompanyId());
        payload.put("action", action);
        if (channel != null) payload.put("channel", channel);
        if (message != null) payload.put("message", message);
        payload.put("updatedAt", System.currentTimeMillis());

        FirestoreRepo.ensureSignedIn(() -> FirebaseFirestore.getInstance()
                .collection("tv_remote").document(session.getCompanyId())
                .set(payload)
                .addOnSuccessListener(v -> {
                    if (!isFinishing() && !isDestroyed()) UiKit.toast(this, "✓ تم إرسال الأمر للشاشة");
                })
                .addOnFailureListener(e -> {
                    if (!isFinishing() && !isDestroyed()) UiKit.toast(this, "تعذر إرسال الأمر: " + e.getMessage());
                }));
    }
}
