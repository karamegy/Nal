package io.github.karamegy.twa.ui.fragments;

import android.graphics.Color;
import android.graphics.Typeface;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;

import com.google.android.material.card.MaterialCardView;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.ListenerRegistration;
import com.google.firebase.firestore.SetOptions;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import io.github.karamegy.twa.core.SessionManager;
import io.github.karamegy.twa.core.UiKit;
import io.github.karamegy.twa.data.FirestoreRepo;
import io.github.karamegy.twa.data.Models;
import io.github.karamegy.twa.ui.MainActivity;

public class ProfileFragment extends Fragment {

    private SessionManager session;
    private final List<ListenerRegistration> regs = new ArrayList<>();
    private List<Models.Invoice> invoices = new ArrayList<>();
    private List<Models.TransactionItem> transactions = new ArrayList<>();
    private List<Models.Client> clients = new ArrayList<>();
    private List<Models.Product> products = new ArrayList<>();

    private EditText etName, etSummary;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        session = new SessionManager(requireContext());
        LinearLayout root = new LinearLayout(requireContext());
        View page = UiKit.pageScroll(requireContext(), root);

        MaterialCardView c1 = UiKit.card(requireContext());
        LinearLayout b1 = UiKit.cardBody(requireContext(), c1);
        b1.addView(UiKit.sectionTitle(requireContext(), "👤 بيانات الملف الشخصي والحساب"));

        TextView tvRole = new TextView(requireContext());
        tvRole.setText("الدور: " + session.getRole() + "\nمعرف الشركة المعزول: " + session.getCompanyId());
        tvRole.setTextColor(UiKit.C_PRIMARY);
        tvRole.setTextSize(12f);
        tvRole.setTypeface(null, Typeface.BOLD);
        b1.addView(tvRole);

        b1.addView(UiKit.label(requireContext(), "الاسم الكامل للمسؤول"));
        etName = UiKit.input(requireContext(), "اسم المسؤول");
        etName.setText(session.getAdminName());
        b1.addView(etName);

        Button btnSave = UiKit.button(requireContext(), "💾 حفظ الاسم وتحديث السحابة", UiKit.C_PRIMARY);
        btnSave.setOnClickListener(v -> {
            String n = etName.getText().toString().trim();
            if (n.isEmpty()) {
                UiKit.toast(getContext(), "⚠️ أدخل اسم المسؤول أولاً");
                return;
            }
            session.setAdminName(n);
            if (getActivity() instanceof MainActivity) {
                ((MainActivity) getActivity()).refreshSessionHeader();
            }
            Map<String, Object> m = new HashMap<>();
            m.put("companyId", session.getCompanyId());
            m.put("name", n);
            m.put("updatedAt", UiKit.today());
            FirebaseFirestore.getInstance().collection("accounts")
                    .document(session.getAccountDocId()).set(m, SetOptions.merge());
            UiKit.toast(requireContext(), "✓ تم حفظ الاسم سحابياً بنجاح");
        });
        b1.addView(btnSave);
        root.addView(c1);

        // Financial Summary Generator
        MaterialCardView c2 = UiKit.card(requireContext());
        LinearLayout b2 = UiKit.cardBody(requireContext(), c2);
        b2.addView(UiKit.sectionTitle(requireContext(), "📢 النشر الموجز للحسابات والنشاط التجاري"));

        Button btnGen = UiKit.button(requireContext(), "✨ توليد الموجز المالي تلقائياً", Color.parseColor("#4338CA"));
        btnGen.setOnClickListener(v -> generateSummary());
        b2.addView(btnGen);

        etSummary = UiKit.input(requireContext(), "سيظهر نص الموجز المالي هنا...");
        etSummary.setMinLines(5);
        b2.addView(etSummary);

        LinearLayout acts = UiKit.row(requireContext());
        Button btnCopy = UiKit.smallButton(requireContext(), "📋 نسخ الموجز", UiKit.C_PRIMARY, Color.WHITE);
        btnCopy.setOnClickListener(v -> {
            String txt = etSummary.getText().toString().trim();
            if (txt.isEmpty()) {
                UiKit.toast(getContext(), "⚠️ اضغط توليد الموجز المالي أولاً");
                return;
            }
            UiKit.copyText(requireContext(), txt);
        });
        Button btnShare = UiKit.smallButton(requireContext(), "💬 مشاركة واتساب", UiKit.C_EMERALD, Color.WHITE);
        btnShare.setOnClickListener(v -> {
            String txt = etSummary.getText().toString().trim();
            if (txt.isEmpty()) {
                UiKit.toast(getContext(), "⚠️ اضغط توليد الموجز المالي أولاً");
                return;
            }
            UiKit.shareText(requireContext(), "موجز EIDCO", txt);
        });
        acts.addView(btnCopy);
        acts.addView(btnShare);
        b2.addView(acts);
        root.addView(c2);

        String cid = session.getCompanyId();
        regs.add(FirestoreRepo.listenInvoices(cid, list -> invoices = list));
        regs.add(FirestoreRepo.listenTransactions(cid, list -> transactions = list));
        regs.add(FirestoreRepo.listenClients(cid, list -> clients = list));
        regs.add(FirestoreRepo.listenProducts(cid, list -> products = list));
        return page;
    }

    private void generateSummary() {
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
        String sum = "📊 *موجز أعمال منظومة EIDCO*\n"
                + "👤 المدير المسؤول: " + etName.getText().toString().trim() + "\n"
                + "🏢 العملاء: " + clients.size() + " جهة\n"
                + "📦 أصناف المخزن: " + products.size() + " صنف\n"
                + "💰 إجمالي المبيعات: " + UiKit.fmtMoney(sales) + "\n"
                + "📈 صافي الأرباح: " + UiKit.fmtMoney(profits) + "\n"
                + "💵 صافي الخزنة: " + UiKit.fmtMoney(inc - exp) + "\n"
                + "📅 التاريخ: " + UiKit.today();
        etSummary.setText(sum);
        UiKit.toast(requireContext(), "✨ تم توليد الموجز المالي بنجاح");
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        for (ListenerRegistration r : regs) r.remove();
        regs.clear();
    }
}
