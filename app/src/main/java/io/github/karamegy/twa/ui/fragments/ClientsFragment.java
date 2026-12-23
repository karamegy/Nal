package io.github.karamegy.twa.ui.fragments;

import android.app.AlertDialog;
import android.graphics.Color;
import android.graphics.Typeface;
import android.os.Bundle;
import android.text.Editable;
import android.text.InputType;
import android.text.TextWatcher;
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
import java.util.Random;

import io.github.karamegy.twa.core.SessionManager;
import io.github.karamegy.twa.core.UiKit;
import io.github.karamegy.twa.data.FirestoreRepo;
import io.github.karamegy.twa.data.Models;

public class ClientsFragment extends Fragment {

    private SessionManager session;
    private final List<ListenerRegistration> regs = new ArrayList<>();
    private List<Models.Client> clients = new ArrayList<>();
    private List<Models.Invoice> invoices = new ArrayList<>();
    private List<Models.ClientPayment> payments = new ArrayList<>();

    private EditText etSearch;
    private LinearLayout listBox;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        session = new SessionManager(requireContext());
        LinearLayout root = new LinearLayout(requireContext());
        View page = UiKit.pageScroll(requireContext(), root);

        Button btnAdd = UiKit.button(requireContext(), "➕ إضافة عميل / شركة جديدة", UiKit.C_PRIMARY);
        btnAdd.setOnClickListener(v -> openAddClientDialog());
        root.addView(btnAdd);

        etSearch = UiKit.input(requireContext(), "🔍 بحث باسم العميل أو الهاتف أو العنوان...");
        etSearch.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) { renderList(); }
            @Override public void afterTextChanged(Editable s) {}
        });
        root.addView(etSearch);

        listBox = new LinearLayout(requireContext());
        listBox.setOrientation(LinearLayout.VERTICAL);
        root.addView(listBox);

        String cid = session.getCompanyId();
        regs.add(FirestoreRepo.listenClients(cid, list -> { clients = list; renderList(); }));
        regs.add(FirestoreRepo.listenInvoices(cid, list -> { invoices = list; renderList(); }));
        regs.add(FirestoreRepo.listenPayments(cid, list -> { payments = list; renderList(); }));

        return page;
    }

    private double calcPurchases(Models.Client c) {
        double sum = 0;
        for (Models.Invoice inv : invoices) {
            if (inv.client != null && inv.client.trim().equalsIgnoreCase(c.name.trim())) sum += inv.total;
        }
        return sum;
    }

    private double calcPaid(Models.Client c) {
        double sum = 0;
        for (Models.ClientPayment p : payments) {
            if ((p.clientName != null && p.clientName.trim().equalsIgnoreCase(c.name.trim()))
                    || (p.clientId != null && p.clientId.equals(c.docId))) {
                sum += p.amount;
            }
        }
        return sum;
    }

    private void renderList() {
        if (!isAdded()) return;
        listBox.removeAllViews();
        String q = etSearch.getText().toString().trim().toLowerCase();

        for (Models.Client c : clients) {
            if (!q.isEmpty() && !c.name.toLowerCase().contains(q) && !c.phone.toLowerCase().contains(q) && !c.address.toLowerCase().contains(q))
                continue;
            double purch = calcPurchases(c);
            double paid = calcPaid(c);
            double due = purch - paid;

            MaterialCardView card = UiKit.card(requireContext());
            LinearLayout b = UiKit.cardBody(requireContext(), card);

            LinearLayout top = UiKit.row(requireContext());
            TextView tvN = new TextView(requireContext());
            tvN.setText(c.name);
            tvN.setTextColor(UiKit.C_TEXT);
            tvN.setTextSize(15f);
            tvN.setTypeface(null, Typeface.BOLD);
            tvN.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            top.addView(tvN);
            top.addView(UiKit.badge(requireContext(),
                    "مديونية: " + UiKit.fmtMoney(due),
                    due > 0 ? Color.parseColor("#FFE4E6") : Color.parseColor("#D1FAE5"),
                    due > 0 ? UiKit.C_ROSE : UiKit.C_EMERALD));
            b.addView(top);

            TextView info = new TextView(requireContext());
            info.setText("📞 " + (c.phone.isEmpty() ? "---" : c.phone) + " | 📍 " + (c.address.isEmpty() ? "---" : c.address)
                    + "\nإجمالي المشتريات: " + UiKit.fmtMoney(purch) + " | المسدد: " + UiKit.fmtMoney(paid));
            info.setTextColor(UiKit.C_MUTED);
            info.setTextSize(12f);
            b.addView(info);

            LinearLayout acts = UiKit.row(requireContext());
            acts.setPadding(0, UiKit.dp(requireContext(), 8), 0, 0);
            Button btnStmt = UiKit.smallButton(requireContext(), "📑 كشف الحساب", UiKit.C_PRIMARY, Color.WHITE);
            btnStmt.setOnClickListener(v -> openStatementDialog(c));
            Button btnPay = UiKit.smallButton(requireContext(), "💵 تسجيل دفعة", UiKit.C_EMERALD, Color.WHITE);
            btnPay.setOnClickListener(v -> openPaymentDialog(c));
            Button btnDel = UiKit.smallButton(requireContext(), "🗑️ حذف", Color.parseColor("#FFE4E6"), UiKit.C_ROSE);
            btnDel.setOnClickListener(v -> deleteClient(c));
            acts.addView(btnStmt);
            acts.addView(btnPay);
            acts.addView(btnDel);
            b.addView(acts);

            listBox.addView(card);
        }
    }

    private void openAddClientDialog() {
        LinearLayout box = new LinearLayout(requireContext());
        box.setOrientation(LinearLayout.VERTICAL);
        int p = UiKit.dp(requireContext(), 16);
        box.setPadding(p, p, p, p);

        EditText etName = UiKit.input(requireContext(), "اسم العميل / الشركة");
        EditText etPhone = UiKit.input(requireContext(), "رقم الهاتف (واتساب)", InputType.TYPE_CLASS_PHONE);
        EditText etAddr = UiKit.input(requireContext(), "العنوان");
        box.addView(etName);
        box.addView(etPhone);
        box.addView(etAddr);

        new AlertDialog.Builder(requireContext())
                .setTitle("إضافة عميل جديد")
                .setView(box)
                .setPositiveButton("حفظ بالسحابة", (d, w) -> {
                    String n = etName.getText().toString().trim();
                    if (n.isEmpty()) return;
                    Map<String, Object> m = new HashMap<>();
                    m.put("companyId", session.getCompanyId());
                    m.put("name", n);
                    m.put("phone", etPhone.getText().toString().trim());
                    m.put("address", etAddr.getText().toString().trim());
                    m.put("date", UiKit.today());
                    FirebaseFirestore.getInstance().collection("clients").add(m);
                    UiKit.toast(requireContext(), "✓ تم إضافة العميل بنجاح");
                })
                .setNegativeButton("إلغاء", null)
                .show();
    }

    private void openStatementDialog(Models.Client c) {
        double purch = calcPurchases(c);
        double paid = calcPaid(c);
        double due = purch - paid;

        StringBuilder sb = new StringBuilder();
        sb.append("العميل: ").append(c.name).append("\n");
        sb.append("إجمالي المشتريات: ").append(UiKit.fmtMoney(purch)).append("\n");
        sb.append("إجمالي المدفوعات: ").append(UiKit.fmtMoney(paid)).append("\n");
        sb.append("المتبقي (المديونية): ").append(UiKit.fmtMoney(due)).append("\n\n");
        sb.append("--- الفواتير ---\n");
        for (Models.Invoice inv : invoices) {
            if (inv.client != null && inv.client.trim().equalsIgnoreCase(c.name.trim())) {
                sb.append("• ").append(inv.id).append(" | +").append(UiKit.fmtMoney(inv.total)).append(" (").append(inv.date).append(")\n");
            }
        }
        sb.append("\n--- الدفعات المسددة ---\n");
        for (Models.ClientPayment p : payments) {
            if (p.clientName != null && p.clientName.trim().equalsIgnoreCase(c.name.trim())) {
                sb.append("• ").append(p.id).append(" (").append(p.method).append(") | -").append(UiKit.fmtMoney(p.amount)).append(" (").append(p.date).append(")\n");
            }
        }

        new AlertDialog.Builder(requireContext())
                .setTitle("كشف حساب: " + c.name)
                .setMessage(sb.toString())
                .setPositiveButton("📄 تصدير PDF", (d, w) -> {
                    List<String> lines = Arrays.asList(sb.toString().split("\n"));
                    UiKit.exportLinesAsPdf(requireContext(), "Statement-" + c.name + ".pdf", "كشف حساب العميل - EIDCO", lines);
                })
                .setNeutralButton("💬 مشاركة واتساب", (d, w) -> UiKit.shareText(requireContext(), "كشف حساب " + c.name, sb.toString()))
                .setNegativeButton("إغلاق", null)
                .show();
    }

    private void openPaymentDialog(Models.Client c) {
        LinearLayout box = new LinearLayout(requireContext());
        box.setOrientation(LinearLayout.VERTICAL);
        int p = UiKit.dp(requireContext(), 16);
        box.setPadding(p, p, p, p);

        EditText etAmt = UiKit.input(requireContext(), "مبلغ السداد (ج.م)", InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL);
        Spinner spMethod = UiKit.spinner(requireContext(), Arrays.asList("كاش", "انستا باي", "تحويل بنكي", "محفظة إلكترونية"));
        box.addView(etAmt);
        box.addView(spMethod);

        new AlertDialog.Builder(requireContext())
                .setTitle("تسجيل دفعة من: " + c.name)
                .setView(box)
                .setPositiveButton("تسجيل وإضافة للخزنة", (d, w) -> {
                    double amt;
                    try { amt = Double.parseDouble(etAmt.getText().toString().trim()); } catch (Exception e) { amt = 0; }
                    if (amt <= 0) return;
                    String method = spMethod.getSelectedItem().toString();
                    String payId = "PAY-" + (1000 + new Random().nextInt(9000));
                    String today = UiKit.today();
                    FirebaseFirestore db = FirebaseFirestore.getInstance();

                    Map<String, Object> pm = new HashMap<>();
                    pm.put("companyId", session.getCompanyId());
                    pm.put("id", payId);
                    pm.put("clientId", c.docId);
                    pm.put("clientName", c.name);
                    pm.put("amount", amt);
                    pm.put("method", method);
                    pm.put("date", today);
                    db.collection("client_payments").add(pm);

                    Map<String, Object> tx = new HashMap<>();
                    tx.put("companyId", session.getCompanyId());
                    tx.put("paymentId", payId);
                    tx.put("type", "إيراد");
                    tx.put("amount", amt);
                    tx.put("method", method);
                    tx.put("clientName", c.name);
                    tx.put("desc", "تحصيل دفعة (" + method + ") من العميل " + c.name);
                    tx.put("date", today);
                    db.collection("transactions").add(tx);

                    UiKit.toast(requireContext(), "✓ تم تسجيل الدفعة وتحديث الخزنة");
                })
                .setNegativeButton("إلغاء", null)
                .show();
    }

    private void deleteClient(Models.Client c) {
        new AlertDialog.Builder(requireContext())
                .setTitle("حذف العميل")
                .setMessage("هل أنت متأكد من حذف (" + c.name + ")؟")
                .setPositiveButton("حذف", (d, w) -> {
                    if (c.docId != null) FirebaseFirestore.getInstance().collection("clients").document(c.docId).delete();
                    UiKit.toast(requireContext(), "✓ تم حذف العميل");
                })
                .setNegativeButton("إلغاء", null)
                .show();
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        for (ListenerRegistration r : regs) r.remove();
        regs.clear();
    }
}
