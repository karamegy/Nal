package io.github.karamegy.twa.ui;

import android.content.Intent;
import android.graphics.Color;
import android.graphics.Typeface;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.speech.tts.TextToSpeech;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;

import com.google.android.material.card.MaterialCardView;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.ListenerRegistration;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import io.github.karamegy.twa.core.SessionManager;
import io.github.karamegy.twa.core.UiKit;
import io.github.karamegy.twa.data.FirestoreRepo;
import io.github.karamegy.twa.data.Models;

public class TvActivity extends AppCompatActivity {

    private static final String[] CHANNELS = {"metrics", "invoices", "inventory", "fleet", "clients", "profile", "vault", "intelligence"};
    private static final String[] CH_LABELS = {"CH1 المؤشرات", "CH2 الفواتير", "CH3 المخزن", "CH4 الأسطول", "CH5 العملاء", "CH6 البروفايل", "CH7 الخزنة", "CH8 الذكاء"};

    private SessionManager session;
    private String currentChannel = "metrics";
    private boolean isPoweredOn = true;
    private boolean isSpeechOn = true;
    private boolean isAutoSlide = false;

    private LinearLayout tvContent;
    private TextView tvClock, tvTicker, tvStandby;
    private TextToSpeech tts;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final List<ListenerRegistration> regs = new ArrayList<>();

    private List<Models.Invoice> invoices = new ArrayList<>();
    private List<Models.TransactionItem> transactions = new ArrayList<>();
    private List<Models.Product> products = new ArrayList<>();
    private List<Models.Client> clients = new ArrayList<>();
    private List<Models.VehicleItem> fleet = new ArrayList<>();

    private final Runnable clockTask = new Runnable() {
        @Override
        public void run() {
            if (tvClock != null) {
                tvClock.setText(new SimpleDateFormat("HH:mm:ss", Locale.US).format(new Date()));
            }
            handler.postDelayed(this, 1000);
        }
    };

    private final Runnable autoSlideTask = new Runnable() {
        @Override
        public void run() {
            if (isAutoSlide && isPoweredOn) {
                int idx = indexOfChannel(currentChannel);
                switchChannel(CHANNELS[(idx + 1) % CHANNELS.length]);
                handler.postDelayed(this, 5000);
            }
        }
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        session = new SessionManager(this);

        tts = new TextToSpeech(this, status -> {
            if (status == TextToSpeech.SUCCESS) {
                tts.setLanguage(new Locale("ar"));
            }
        });

        buildUi();
        handler.post(clockTask);

        String cid = session.getCompanyId();
        FirestoreRepo.ensureSignedIn(() -> {
            regs.add(FirestoreRepo.listenInvoices(cid, list -> { invoices = list; renderChannel(); }));
            regs.add(FirestoreRepo.listenTransactions(cid, list -> { transactions = list; renderChannel(); }));
            regs.add(FirestoreRepo.listenProducts(cid, list -> { products = list; renderChannel(); }));
            regs.add(FirestoreRepo.listenClients(cid, list -> { clients = list; renderChannel(); }));
            regs.add(FirestoreRepo.listenFleet(cid, list -> { fleet = list; renderChannel(); }));
            regs.add(FirebaseFirestore.getInstance().collection("tv_remote").document(cid)
                    .addSnapshotListener((snap, err) -> {
                        if (snap != null && snap.exists() && snap.getData() != null) {
                            handleRemoteCommand(snap.getData());
                        }
                    }));
        });
    }

    private void buildUi() {
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(UiKit.C_DARK_BG);
        root.setPadding(UiKit.dp(this, 10), UiKit.dp(this, 10), UiKit.dp(this, 10), UiKit.dp(this, 10));

        // Top Bar
        LinearLayout top = UiKit.row(this);
        TextView live = UiKit.badge(this, "● LIVE 4K", UiKit.C_ROSE, Color.WHITE);
        TextView title = new TextView(this);
        title.setText("  EIDCO OLED TV • " + session.getCompanyId());
        title.setTextColor(Color.WHITE);
        title.setTextSize(13f);
        title.setTypeface(null, Typeface.BOLD);
        title.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        Button btnSpeak = UiKit.smallButton(this, "🎙️ نطق", UiKit.C_PRIMARY, Color.WHITE);
        btnSpeak.setOnClickListener(v -> speakCurrentChannel());
        Button btnAuto = UiKit.smallButton(this, "🔁 5s", UiKit.C_AMBER, Color.WHITE);
        btnAuto.setOnClickListener(v -> toggleAutoSlide(btnAuto));
        Button btnRemote = UiKit.smallButton(this, "🎮", Color.parseColor("#1E293B"), Color.WHITE);
        btnRemote.setOnClickListener(v -> startActivity(new Intent(this, RemoteActivity.class)));
        Button btnPower = UiKit.smallButton(this, "⏻", UiKit.C_ROSE, Color.WHITE);
        btnPower.setOnClickListener(v -> togglePower());
        Button btnBack = UiKit.smallButton(this, "✕", Color.parseColor("#334155"), Color.WHITE);
        btnBack.setOnClickListener(v -> finish());

        top.addView(live);
        top.addView(title);
        top.addView(btnSpeak);
        top.addView(btnAuto);
        top.addView(btnRemote);
        top.addView(btnPower);
        top.addView(btnBack);
        root.addView(top);

        // Standby overlay
        tvStandby = new TextView(this);
        tvStandby.setText("⏻\nEIDCO OLED 4K • STANDBY MODE\nاضغط على زر الطاقة لإعادة البث");
        tvStandby.setTextColor(Color.parseColor("#94A3B8"));
        tvStandby.setGravity(Gravity.CENTER);
        tvStandby.setTextSize(15f);
        tvStandby.setVisibility(View.GONE);
        tvStandby.setLayoutParams(new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        root.addView(tvStandby);

        // Main broadcast area
        ScrollView sv = new ScrollView(this);
        sv.setLayoutParams(new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        tvContent = new LinearLayout(this);
        tvContent.setOrientation(LinearLayout.VERTICAL);
        tvContent.setPadding(UiKit.dp(this, 4), UiKit.dp(this, 8), UiKit.dp(this, 4), UiKit.dp(this, 8));
        sv.addView(tvContent);
        root.addView(sv);

        // Ticker
        LinearLayout tickRow = UiKit.row(this);
        tickRow.setBackgroundColor(UiKit.C_DARK_CARD);
        tickRow.setPadding(UiKit.dp(this, 8), UiKit.dp(this, 6), UiKit.dp(this, 8), UiKit.dp(this, 6));
        tvTicker = new TextView(this);
        tvTicker.setText("📊 دفق البيانات السحابية المعزولة متصل 100% ✦ الخزنة والمبيعات والمخزن متزامنة لحظياً");
        tvTicker.setTextColor(Color.parseColor("#E2E8F0"));
        tvTicker.setTextSize(11f);
        tvTicker.setSingleLine(true);
        tvTicker.setEllipsize(android.text.TextUtils.TruncateAt.MARQUEE);
        tvTicker.setSelected(true);
        tvTicker.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        tvClock = new TextView(this);
        tvClock.setTextColor(Color.parseColor("#818CF8"));
        tvClock.setTextSize(11f);
        tvClock.setTypeface(Typeface.MONOSPACE, Typeface.BOLD);
        tickRow.addView(tvTicker);
        tickRow.addView(tvClock);
        root.addView(tickRow);

        // 8 Channels Bar
        HorizontalScrollView hsv = new HorizontalScrollView(this);
        LinearLayout chBar = new LinearLayout(this);
        chBar.setOrientation(LinearLayout.HORIZONTAL);
        chBar.setPadding(0, UiKit.dp(this, 6), 0, 0);
        for (int i = 0; i < CHANNELS.length; i++) {
            final String ch = CHANNELS[i];
            Button b = UiKit.smallButton(this, CH_LABELS[i], Color.parseColor("#1E293B"), Color.WHITE);
            b.setOnClickListener(v -> switchChannel(ch));
            chBar.addView(b);
        }
        hsv.addView(chBar);
        root.addView(hsv);

        setContentView(root);
        renderChannel();
    }

    private void switchChannel(String ch) {
        UiKit.haptic(this);
        currentChannel = ch;
        renderChannel();
    }

    private void renderChannel() {
        if (!isPoweredOn || tvContent == null) return;
        tvContent.removeAllViews();

        double inc = 0, exp = 0, sales = 0, profit = 0;
        for (Models.TransactionItem t : transactions) {
            if ("إيراد".equals(t.type)) inc += t.amount;
            else if ("مصروف".equals(t.type)) exp += t.amount;
        }
        for (Models.Invoice i : invoices) {
            sales += i.total;
            profit += i.profit;
        }
        double vault = inc - exp;

        if ("metrics".equals(currentChannel)) {
            addDarkTitle("📊 القناة 01 — المؤشرات المباشرة الشاملة");
            addDarkCard("🏦 صافي الخزنة النقدية", UiKit.fmtMoney(vault), UiKit.C_PRIMARY);
            addDarkCard("🛍️ إجمالي المبيعات السحابية", UiKit.fmtMoney(sales), UiKit.C_CYAN);
            addDarkCard("📈 صافي الأرباح المحققة", UiKit.fmtMoney(profit), UiKit.C_EMERALD);
            addDarkCard("🏢 العملاء والأصناف", clients.size() + " عميل  •  " + products.size() + " صنف", UiKit.C_PURPLE);
        } else if ("invoices".equals(currentChannel)) {
            addDarkTitle("🧾 القناة 02 — أحدث الفواتير المباشرة (" + invoices.size() + ")");
            int start = Math.max(0, invoices.size() - 6);
            for (int i = invoices.size() - 1; i >= start; i--) {
                Models.Invoice inv = invoices.get(i);
                addDarkCard("#" + inv.id + " • " + inv.client, UiKit.fmtMoney(inv.total) + "  (" + inv.date + ")", UiKit.C_AMBER);
            }
        } else if ("inventory".equals(currentChannel)) {
            addDarkTitle("📦 القناة 03 — المخزن والأصناف (" + products.size() + ")");
            for (int i = 0; i < Math.min(8, products.size()); i++) {
                Models.Product p = products.get(i);
                addDarkCard(p.name + " [" + p.code + "]", "السعر: " + UiKit.fmtMoney(p.sellPrice) + " • الكمية: " + p.qty, UiKit.C_CYAN);
            }
        } else if ("fleet".equals(currentChannel)) {
            addDarkTitle("🚛 القناة 04 — أسطول المركبات GPS (" + fleet.size() + ")");
            for (Models.VehicleItem v : fleet) {
                addDarkCard(v.name + " (" + v.plate + ")", "إحداثيات: " + v.lat + ", " + v.lng + " • السرعة: " + v.speed + " كم/س", UiKit.C_PURPLE);
            }
        } else if ("clients".equals(currentChannel)) {
            addDarkTitle("👥 القناة 05 — حسابات العملاء (" + clients.size() + ")");
            for (int i = 0; i < Math.min(8, clients.size()); i++) {
                Models.Client c = clients.get(i);
                addDarkCard(c.name, "هاتف: " + c.phone + " • " + c.address, UiKit.C_AMBER);
            }
        } else if ("profile".equals(currentChannel)) {
            addDarkTitle("👤 القناة 06 — الملف الشخصي والحساب");
            addDarkCard(session.getAdminName(), "الدور: " + session.getRole() + "\nمعرف الشركة: " + session.getCompanyId(), UiKit.C_PRIMARY);
        } else if ("vault".equals(currentChannel)) {
            addDarkTitle("🏦 القناة 07 — أحدث حركات الخزنة (" + transactions.size() + ")");
            int start = Math.max(0, transactions.size() - 6);
            for (int i = transactions.size() - 1; i >= start; i--) {
                Models.TransactionItem t = transactions.get(i);
                addDarkCard(t.type + " • " + t.desc, UiKit.fmtMoney(t.amount) + " (" + t.date + ")", "إيراد".equals(t.type) ? UiKit.C_EMERALD : UiKit.C_ROSE);
            }
        } else {
            double margin = sales > 0 ? (profit / sales) * 100.0 : 0;
            addDarkTitle("🧠 القناة 08 — تحليل الذكاء التجاري AI PRO");
            addDarkCard("هامش الربحية الصافي", String.format(Locale.US, "%.1f%%", margin), UiKit.C_EMERALD);
            addDarkCard("حجم السجلات السحابية المعالجة", (invoices.size() + products.size() + clients.size() + transactions.size()) + " سجل متزامن لحظياً", UiKit.C_CYAN);
        }
    }

    private void addDarkTitle(String txt) {
        TextView tv = new TextView(this);
        tv.setText(txt);
        tv.setTextColor(Color.parseColor("#A5B4FC"));
        tv.setTextSize(15f);
        tv.setTypeface(null, Typeface.BOLD);
        tv.setPadding(0, 0, 0, UiKit.dp(this, 8));
        tvContent.addView(tv);
    }

    private void addDarkCard(String header, String value, int accent) {
        MaterialCardView c = UiKit.card(this, UiKit.C_DARK_CARD, accent);
        LinearLayout b = UiKit.cardBody(this, c);
        TextView h = new TextView(this);
        h.setText(header);
        h.setTextColor(Color.parseColor("#CBD5E1"));
        h.setTextSize(12f);
        h.setTypeface(null, Typeface.BOLD);
        TextView v = new TextView(this);
        v.setText(value);
        v.setTextColor(Color.WHITE);
        v.setTextSize(16f);
        v.setTypeface(null, Typeface.BOLD);
        v.setPadding(0, UiKit.dp(this, 4), 0, 0);
        b.addView(h);
        b.addView(v);
        tvContent.addView(c);
    }

    private void speakCurrentChannel() {
        if (!isSpeechOn || tts == null || !isPoweredOn) return;
        int idx = indexOfChannel(currentChannel);
        String msg = "تعرض الآن شاشة عيدكو " + CH_LABELS[idx] + ". إجمالي الفواتير " + invoices.size() + " وإجمالي الأصناف " + products.size();
        tts.speak(msg, TextToSpeech.QUEUE_FLUSH, null, "eidco_tv");
    }

    private void togglePower() {
        UiKit.haptic(this);
        isPoweredOn = !isPoweredOn;
        tvStandby.setVisibility(isPoweredOn ? View.GONE : View.VISIBLE);
        tvContent.setVisibility(isPoweredOn ? View.VISIBLE : View.GONE);
        if (isPoweredOn) renderChannel();
    }

    private void toggleAutoSlide(Button btn) {
        UiKit.haptic(this);
        isAutoSlide = !isAutoSlide;
        btn.setText(isAutoSlide ? "⏸ إيقاف" : "🔁 5s");
        handler.removeCallbacks(autoSlideTask);
        if (isAutoSlide) handler.postDelayed(autoSlideTask, 5000);
    }

    private void handleRemoteCommand(Map<String, Object> cmd) {
        String action = Models.str(cmd, "action", "");
        if ("change_channel".equals(action)) {
            switchChannel(Models.str(cmd, "channel", "metrics"));
        } else if ("power".equals(action)) {
            togglePower();
        } else if ("speech".equals(action)) {
            speakCurrentChannel();
        } else if ("mute".equals(action)) {
            isSpeechOn = !isSpeechOn;
            UiKit.toast(this, isSpeechOn ? "🔊 الصوت مفعل" : "🔇 تم كتم الصوت");
        } else if ("nav_right".equals(action) || "nav_down".equals(action)) {
            int idx = indexOfChannel(currentChannel);
            switchChannel(CHANNELS[(idx + 1) % CHANNELS.length]);
        } else if ("nav_left".equals(action) || "nav_up".equals(action)) {
            int idx = indexOfChannel(currentChannel);
            switchChannel(CHANNELS[(idx - 1 + CHANNELS.length) % CHANNELS.length]);
        } else if ("broadcast_ticker".equals(action)) {
            String msg = Models.str(cmd, "message", "");
            if (!msg.isEmpty() && tvTicker != null) {
                tvTicker.setText("🚨 خبر عاجل: " + msg + "   ✦   " + tvTicker.getText());
            }
        }
    }

    private int indexOfChannel(String ch) {
        for (int i = 0; i < CHANNELS.length; i++) if (CHANNELS[i].equals(ch)) return i;
        return 0;
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        handler.removeCallbacksAndMessages(null);
        for (ListenerRegistration r : regs) r.remove();
        if (tts != null) {
            tts.stop();
            tts.shutdown();
        }
    }
}
