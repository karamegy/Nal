package io.github.karamegy.twa.ui.fragments;

import android.graphics.Color;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.Spinner;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;

import com.google.android.material.card.MaterialCardView;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.ListenerRegistration;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import io.github.karamegy.twa.core.SessionManager;
import io.github.karamegy.twa.core.UiKit;
import io.github.karamegy.twa.data.FirestoreRepo;
import io.github.karamegy.twa.data.Models;

public class IntelligenceFragment extends Fragment {

    private SessionManager session;
    private final List<ListenerRegistration> regs = new ArrayList<>();
    private List<Models.Invoice> invoices = new ArrayList<>();
    private List<Models.TransactionItem> transactions = new ArrayList<>();
    private List<Models.Product> products = new ArrayList<>();
    private List<Models.Client> clients = new ArrayList<>();

    private EditText etQuestion, etStudyTopic;
    private TextView tvAiAnswer, tvStudyOut;
    private Spinner spTool;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        session = new SessionManager(requireContext());
        LinearLayout root = new LinearLayout(requireContext());
        View page = UiKit.pageScroll(requireContext(), root);

        // AI Advisor Card
        MaterialCardView c1 = UiKit.card(requireContext());
        LinearLayout b1 = UiKit.cardBody(requireContext(), c1);
        b1.addView(UiKit.sectionTitle(requireContext(), "🧠 مستشار EIDCO الذكي للحلول الإستراتيجية"));

        String[] quick = {
                "زيادة المبيعات والأرباح", "خطة التوسع والتصدير",
                "خفض التكاليف والديون", "تسعير المخزون والأعلاف"
        };
        for (int i = 0; i < quick.length; i += 2) {
            LinearLayout r = UiKit.row(requireContext());
            for (int j = 0; j < 2; j++) {
                final String q = quick[i + j];
                Button btn = UiKit.smallButton(requireContext(), "✨ " + q, Color.parseColor("#EEF2FF"), UiKit.C_PRIMARY);
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
                if (j == 0) lp.setMarginEnd(UiKit.dp(requireContext(), 6));
                btn.setLayoutParams(lp);
                btn.setOnClickListener(v -> { etQuestion.setText(q); runAdvisor(); });
                r.addView(btn);
            }
            b1.addView(r);
        }

        etQuestion = UiKit.input(requireContext(), "اكتب سؤالك أو فكرتك التجارية هنا...");
        Button btnAsk = UiKit.button(requireContext(), "🚀 تحليل وتوليد الاستشارة بناءً على بيانات الحساب", UiKit.C_PRIMARY);
        btnAsk.setOnClickListener(v -> runAdvisor());

        tvAiAnswer = new TextView(requireContext());
        tvAiAnswer.setVisibility(View.GONE);
        tvAiAnswer.setBackgroundColor(UiKit.C_DARK_CARD);
        tvAiAnswer.setTextColor(Color.WHITE);
        tvAiAnswer.setTextSize(12f);
        int p = UiKit.dp(requireContext(), 12);
        tvAiAnswer.setPadding(p, p, p, p);

        Button btnExportAi = UiKit.smallButton(requireContext(), "⬇️ حفظ التوصية كملف", UiKit.C_EMERALD, Color.WHITE);
        btnExportAi.setOnClickListener(v -> {
            String ans = tvAiAnswer.getText().toString().trim();
            if (ans.isEmpty()) {
                UiKit.toast(getContext(), "⚠️ ولّد الاستشارة أولاً قبل الحفظ");
                return;
            }
            UiKit.saveTextFile(requireContext(), "EIDCO-Strategy-" + UiKit.today() + ".txt", ans);
        });

        b1.addView(etQuestion);
        b1.addView(btnAsk);
        b1.addView(tvAiAnswer);
        b1.addView(btnExportAi);
        root.addView(c1);

        // Knowledge Base Card
        MaterialCardView c2 = UiKit.card(requireContext());
        LinearLayout b2 = UiKit.cardBody(requireContext(), c2);
        b2.addView(UiKit.sectionTitle(requireContext(), "📚 موسوعة المعرفة والدليل التجاري"));
        Button k1 = UiKit.button(requireContext(), "📜 دليل البطاقة التصديرية والجمارك", Color.parseColor("#4338CA"));
        k1.setOnClickListener(v -> showKnowledge("دليل التصدير والبطاقة التصديرية",
                "1. القيد بسجل التصدير بالهيئة العامة للرقابة على الصادرات والواردات.\n2. إعداد الفاتورة المبدئية وشهادة المنشأ.\n3. تأمين السداد بالاعتماد المستندي LC أو التحويل المسبق TT."));
        Button k2 = UiKit.button(requireContext(), "🌾 معايير تجارة الأعلاف وسلاسل الإمداد", UiKit.C_EMERALD);
        k2.setOnClickListener(v -> showKnowledge("تجارة الأعلاف والمخازن",
                "1. المتابعة اليومية لبورصة الذرة والصويا.\n2. ضبط الرطوبة داخل المخزن لمنع التلف.\n3. تطبيق سياسة FIFO (ما يدخل أولاً يخرج أولاً)."));
        Button k3 = UiKit.button(requireContext(), "🧮 المعايير المحاسبية والضرائب", UiKit.C_PURPLE);
        k3.setOnClickListener(v -> showKnowledge("الدليل المحاسبي والضرائب",
                "1. الفصل بين رصيد الخزنة النقدية وصافي أرباح المبيعات.\n2. إعداد تقارير هامش الربح شهرياً.\n3. أرشفة الفواتير وربطها بمنظومة ETA."));
        b2.addView(k1);
        b2.addView(k2);
        b2.addView(k3);
        root.addView(c2);

        // Guided Tutor Card
        MaterialCardView c3 = UiKit.card(requireContext());
        LinearLayout b3 = UiKit.cardBody(requireContext(), c3);
        b3.addView(UiKit.sectionTitle(requireContext(), "🎓 التعلم الموجه وتحضير الاختبارات"));
        etStudyTopic = UiKit.input(requireContext(), "الموضوع (مثال: إدارة الأعمال، المحاسبة...)");
        spTool = UiKit.spinner(requireContext(), Arrays.asList("شرح سقراطي (خطوة بخطوة)", "اختبار تدريبي (MCQ)", "بطاقات تعليمية (Flashcards)"));
        Button btnGen = UiKit.button(requireContext(), "✨ توليد المحتوى التعليمي وحفظه سحابياً", UiKit.C_EMERALD);
        btnGen.setOnClickListener(v -> generateLearning());
        tvStudyOut = new TextView(requireContext());
        tvStudyOut.setTextColor(UiKit.C_TEXT);
        tvStudyOut.setTextSize(12f);
        b3.addView(etStudyTopic);
        b3.addView(spTool);
        b3.addView(btnGen);
        b3.addView(tvStudyOut);
        root.addView(c3);

        String cid = session.getCompanyId();
        regs.add(FirestoreRepo.listenInvoices(cid, list -> invoices = list));
        regs.add(FirestoreRepo.listenTransactions(cid, list -> transactions = list));
        regs.add(FirestoreRepo.listenProducts(cid, list -> products = list));
        regs.add(FirestoreRepo.listenClients(cid, list -> clients = list));
        return page;
    }

    private void runAdvisor() {
        String q = etQuestion.getText().toString().trim();
        if (q.isEmpty()) {
            UiKit.toast(getContext(), "⚠️ اكتب سؤالك التجاري أو اختر مقترحاً سريعاً");
            return;
        }
        double sales = 0, profits = 0, inc = 0, exp = 0;
        for (Models.Invoice i : invoices) {
            if (Models.isCancelledInvoice(i)) continue;
            sales += i.total;
            profits += i.profit;
        }
        for (Models.TransactionItem t : transactions) {
            if (Models.isIncomeType(t.type)) inc += t.amount;
            else if (Models.isExpenseType(t.type)) exp += t.amount;
        }
        StringBuilder sb = new StringBuilder();
        sb.append("مرحباً أ/ ").append(session.getAdminName()).append(" — تحليل بيانات (").append(session.getCompanyId()).append("):\n");
        sb.append("• المبيعات: ").append(UiKit.fmtMoney(sales)).append(" | الأرباح: ").append(UiKit.fmtMoney(profits)).append("\n");
        sb.append("• صافي الخزنة: ").append(UiKit.fmtMoney(inc - exp)).append(" | الأصناف: ").append(products.size()).append(" | العملاء: ").append(clients.size()).append("\n\n");

        if (q.contains("تصدير") || q.contains("توسع")) {
            sb.append("🌍 خطة التوسع والتصدير:\n1. التركيز على الأصناف الأعلى هامش ربح من بين ").append(products.size()).append(" صنف.\n2. استكمال شهادات التعبئة والبطاقة التصديرية.\n3. تأمين السداد بالاعتماد المستندي LC أو دفعة مقدمة.");
        } else if (q.contains("المبيعات") || q.contains("الأرباح")) {
            sb.append("📈 خطة مضاعفة المبيعات:\n1. تقديم عروض فواتير جملة مجمعة (كابيتر) لتسريع دوران المخزون.\n2. تنشيط تحصيل مديونيات ").append(clients.size()).append(" عميل بخصم السداد المبكر.");
        } else if (q.contains("تكاليف") || q.contains("ديون")) {
            sb.append("🛡️ ضبط التكاليف:\nإجمالي مصروفاتك المسجلة ").append(UiKit.fmtMoney(exp)).append("؛ يُنصح بمراجعة المصروفات غير التشغيلية وتخفيضها 15% وربط المشتريات بالطلب.");
        } else {
            sb.append("💡 توصية مخصصة لـ (").append(q).append("):\nاستغل الربط اللحظي بين المخزن والخزنة وكشف حساب العملاء لتفادي تجميد السيولة وزيادة معدل التحصيل.");
        }
        tvAiAnswer.setVisibility(View.VISIBLE);
        tvAiAnswer.setText(sb.toString());
        UiKit.haptic(getContext());
    }

    private void showKnowledge(String title, String content) {
        new android.app.AlertDialog.Builder(requireContext())
                .setTitle(title)
                .setMessage(content)
                .setPositiveButton("⬇️ حفظ الدليل", (d, w) -> UiKit.saveTextFile(requireContext(), "EIDCO-Guide-" + UiKit.today() + ".txt", title + "\n\n" + content))
                .setNegativeButton("إغلاق", null)
                .show();
    }

    private void generateLearning() {
        String topic = etStudyTopic.getText().toString().trim();
        if (topic.isEmpty()) {
            UiKit.toast(getContext(), "⚠️ أدخل موضوع التعلم أولاً");
            return;
        }
        String tool = spTool.getSelectedItem().toString();
        String toolKey;
        String out;
        if (tool.contains("سقراطي")) {
            toolKey = "socratic";
            out = "📚 تحليل سقراطي لـ (" + topic + "):\n1. ما الفكرة الجوهرية في " + topic + " عملياً؟\n2. كيف تؤثر مباشرة على كفاءة التشغيل والربحية؟\n3. اربط المفهوم بمثال من واقع شركتك.";
        } else if (tool.contains("اختبار")) {
            toolKey = "quiz";
            out = "📝 سؤال تدريبي (" + topic + "):\nما الركيزة الأساسية لاستقرار المشاريع؟\nأ) الإدارة العشوائية\nب) التخطيط المالي والمخزني الدقيق (✓ الإجابة الصحيحة)\nج) تجاهل المديونيات";
        } else {
            toolKey = "flashcards";
            out = "📇 بطاقات Flashcards (" + topic + "):\n• بطاقة 1: Business OS -> نظام يربط المخزن والفواتير والخزنة لحظياً.\n• بطاقة 2: كشف الحساب -> متابعة المديونيات لمنع تعثر السيولة.";
        }
        tvStudyOut.setText(out);
        Map<String, Object> log = new HashMap<>();
        log.put("companyId", session.getCompanyId());
        log.put("topic", topic);
        log.put("toolType", toolKey);
        log.put("timestamp", UiKit.nowIso());
        FirebaseFirestore.getInstance().collection("learning_logs").add(log);
        UiKit.toast(getContext(), "✓ تم توليد المحتوى وحفظه بالسحابة");
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        for (ListenerRegistration r : regs) r.remove();
        regs.clear();
    }
}
