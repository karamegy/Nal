package io.github.karamegy.twa.ui.fragments;

import android.app.AlertDialog;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.text.Editable;
import android.text.InputType;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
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
import java.util.Locale;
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

    private boolean invoiceBelongsToClient(Models.Invoice inv, Models.Client c) {
        if (Models.isCancelledInvoice(inv)) return false;
        if (inv.clientId != null && !inv.clientId.isEmpty() && inv.clientId.equals(c.docId)) return true;
        return inv.client != null && inv.client.trim().equalsIgnoreCase(c.name.trim());
    }

    private double calcPurchases(Models.Client c) {
        double sum = 0;
        for (Models.Invoice inv : invoices) {
            if (invoiceBelongsToClient(inv, c)) sum += inv.total;
        }
        return sum;
    }

    private double calcPaid(Models.Client c) {
        double sum = 0;
        for (Models.ClientPayment p : payments) {
            if ((p.clientName != null && p.clientName.trim().equalsIgnoreCase(c.name.trim()))
                    || (p.clientId != null && !p.clientId.isEmpty() && p.clientId.equals(c.docId))) {
                sum += p.amount;
            }
        }
        return sum;
    }

    private void renderList() {
        if (!isAdded() || getContext() == null) return;
        listBox.removeAllViews();
        String q = etSearch.getText().toString().trim().toLowerCase(Locale.ROOT);

        int shown = 0;
        for (Models.Client c : clients) {
            if (!q.isEmpty() && !c.name.toLowerCase(Locale.ROOT).contains(q)
                    && !c.phone.toLowerCase(Locale.ROOT).contains(q)
                    && !c.address.toLowerCase(Locale.ROOT).contains(q)) {
                continue;
            }
            shown++;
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
                    + "\nالمشتريات: " + UiKit.fmtMoney(purch) + "  •  المسدد: " + UiKit.fmtMoney(paid));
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
        if (shown == 0) {
            listBox.addView(UiKit.label(requireContext(), "لا يوجد عملاء مطابقون حالياً."));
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

        ScrollView sv = new ScrollView(requireContext());
        sv.addView(box);

        new AlertDialog.Builder(requireContext())
                .setTitle("إضافة عميل جديد")
                .setView(sv)
                .setPositiveButton("حفظ بالسحابة", (d, w) -> {
                    String n = etName.getText().toString().trim();
                    if (n.isEmpty()) {
                        UiKit.toast(getContext(), "⚠️ أدخل اسم العميل أو الشركة");
                        return;
                    }
                    Map<String, Object> m = new HashMap<>();
                    m.put("companyId", session.getCompanyId());
                    m.put("name", n);
                    m.put("phone", etPhone.getText().toString().trim());
                    m.put("address", etAddr.getText().toString().trim());
                    m.put("date", UiKit.today());
                    FirebaseFirestore.getInstance().collection("clients").add(m);
                    UiKit.toast(getContext(), "✓ تم إضافة العميل بنجاح");
                })
                .setNegativeButton("إلغاء", null)
                .show();
    }

    private LinearLayout statMiniBox(String title, String val, int bgColor, int textColor) {
        LinearLayout box = new LinearLayout(requireContext());
        box.setOrientation(LinearLayout.VERTICAL);
        box.setGravity(Gravity.CENTER);
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(bgColor);
        bg.setCornerRadius(UiKit.dp(requireContext(), 12));
        box.setBackground(bg);
        int p = UiKit.dp(requireContext(), 8);
        box.setPadding(p, p, p, p);

        TextView t1 = new TextView(requireContext());
        t1.setText(title);
        t1.setTextColor(UiKit.C_MUTED);
        t1.setTextSize(10f);
        t1.setGravity(Gravity.CENTER);
        t1.setTypeface(null, Typeface.BOLD);

        TextView t2 = new TextView(requireContext());
        t2.setText(val);
        t2.setTextColor(textColor);
        t2.setTextSize(12.5f);
        t2.setGravity(Gravity.CENTER);
        t2.setTypeface(null, Typeface.BOLD);

        box.addView(t1);
        box.addView(t2);
        return box;
    }

    private void openStatementDialog(Models.Client c) {
        UiKit.haptic(requireContext());
        double purch = calcPurchases(c);
        double paid = calcPaid(c);
        double due = purch - paid;

        LinearLayout outer = new LinearLayout(requireContext());
        outer.setOrientation(LinearLayout.VERTICAL);
        outer.setBackgroundColor(UiKit.C_BG);
        outer.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        int op = UiKit.dp(requireContext(), 12);
        outer.setPadding(op, op, op, op);

        // Printable Statement Container
        LinearLayout printArea = new LinearLayout(requireContext());
        printArea.setOrientation(LinearLayout.VERTICAL);
        printArea.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        GradientDrawable pBg = new GradientDrawable();
        pBg.setColor(Color.WHITE);
        pBg.setCornerRadius(UiKit.dp(requireContext(), 16));
        pBg.setStroke(UiKit.dp(requireContext(), 1), UiKit.C_BORDER);
        printArea.setBackground(pBg);
        int pp = UiKit.dp(requireContext(), 14);
        printArea.setPadding(pp, pp, pp, pp);

        TextView tvTitle = new TextView(requireContext());
        tvTitle.setText("📑 كشف حساب العميل: " + c.name);
        tvTitle.setTextColor(UiKit.C_TEXT);
        tvTitle.setTextSize(16f);
        tvTitle.setTypeface(null, Typeface.BOLD);
        printArea.addView(tvTitle);

        TextView tvSub = new TextView(requireContext());
        tvSub.setText("EIDCO Business OS • " + session.getCompanyId() + " • " + UiKit.today()
                + (c.phone.isEmpty() ? "" : "\n📞 " + c.phone)
                + (c.address.isEmpty() ? "" : "  |  📍 " + c.address));
        tvSub.setTextColor(UiKit.C_MUTED);
        tvSub.setTextSize(11f);
        tvSub.setPadding(0, UiKit.dp(requireContext(), 3), 0, UiKit.dp(requireContext(), 10));
        printArea.addView(tvSub);

        // 3 Colored Summary Boxes Row (separate LayoutParams per child)
        LinearLayout sumRow = new LinearLayout(requireContext());
        sumRow.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout b1 = statMiniBox("المشتريات", UiKit.fmtMoney(purch), Color.parseColor("#EEF2FF"), UiKit.C_PRIMARY);
        LinearLayout b2 = statMiniBox("المدفوعات", UiKit.fmtMoney(paid), Color.parseColor("#D1FAE5"), UiKit.C_EMERALD);
        LinearLayout b3 = statMiniBox("المتبقي", UiKit.fmtMoney(due), Color.parseColor("#FFE4E6"), UiKit.C_ROSE);
        LinearLayout.LayoutParams slp1 = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        slp1.setMarginEnd(UiKit.dp(requireContext(), 6));
        b1.setLayoutParams(slp1);
        LinearLayout.LayoutParams slp2 = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        slp2.setMarginEnd(UiKit.dp(requireContext(), 6));
        b2.setLayoutParams(slp2);
        b3.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        sumRow.addView(b1);
        sumRow.addView(b2);
        sumRow.addView(b3);
        printArea.addView(sumRow);

        printArea.addView(UiKit.divider(requireContext()));

        // Invoices Section
        TextView invHdr = UiKit.sectionTitle(requireContext(), "🧾 سجل الفواتير (انقر على أي فاتورة لمعاينتها)");
        invHdr.setTextColor(UiKit.C_PRIMARY);
        printArea.addView(invHdr);

        StringBuilder shareSb = new StringBuilder();
        shareSb.append("📊 *EIDCO // كشف حساب العميل*\n");
        shareSb.append("👤 العميل: *").append(c.name).append("*\n");
        shareSb.append("💰 إجمالي المشتريات: ").append(UiKit.fmtMoney(purch)).append("\n");
        shareSb.append("✅ إجمالي المدفوعات: ").append(UiKit.fmtMoney(paid)).append("\n");
        shareSb.append("📌 *المتبقي (المديونية): ").append(UiKit.fmtMoney(due)).append("*\n\n--- الفواتير ---\n");

        int invCount = 0;
        for (int i = invoices.size() - 1; i >= 0; i--) {
            Models.Invoice inv = invoices.get(i);
            if (!invoiceBelongsToClient(inv, c)) continue;
            invCount++;
            shareSb.append("• ").append(inv.id).append(" | +").append(UiKit.fmtMoney(inv.total)).append(" (").append(inv.date).append(")\n");

            LinearLayout row = new LinearLayout(requireContext());
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER_VERTICAL);
            GradientDrawable rBg = new GradientDrawable();
            rBg.setColor(inv.isBatch ? Color.parseColor("#EEF2FF") : Color.parseColor("#F8FAFC"));
            rBg.setCornerRadius(UiKit.dp(requireContext(), 10));
            rBg.setStroke(UiKit.dp(requireContext(), 1), UiKit.C_BORDER);
            row.setBackground(rBg);
            int rp = UiKit.dp(requireContext(), 10);
            row.setPadding(rp, UiKit.dp(requireContext(), 8), rp, UiKit.dp(requireContext(), 8));
            LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            rlp.bottomMargin = UiKit.dp(requireContext(), 6);
            row.setLayoutParams(rlp);

            LinearLayout rightCol = new LinearLayout(requireContext());
            rightCol.setOrientation(LinearLayout.VERTICAL);
            rightCol.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

            TextView tvId = new TextView(requireContext());
            tvId.setText(inv.id + (inv.isBatch ? "  •  مجمعة (" + inv.items.size() + " أصناف)" : "  •  فردية"));
            tvId.setTextColor(UiKit.C_PRIMARY_DARK);
            tvId.setTextSize(12f);
            tvId.setTypeface(null, Typeface.BOLD);

            TextView tvDt = new TextView(requireContext());
            tvDt.setText("📅 " + inv.date + (inv.productName.isEmpty() ? "" : "  |  " + inv.productName));
            tvDt.setTextColor(UiKit.C_MUTED);
            tvDt.setTextSize(10.5f);

            rightCol.addView(tvId);
            rightCol.addView(tvDt);

            TextView tvAmt = new TextView(requireContext());
            tvAmt.setText("+" + UiKit.fmtMoney(inv.total));
            tvAmt.setTextColor(UiKit.C_PRIMARY);
            tvAmt.setTextSize(12.5f);
            tvAmt.setTypeface(null, Typeface.BOLD);

            row.addView(rightCol);
            row.addView(tvAmt);
            row.setOnClickListener(v -> UiKit.showInvoicePreviewDialog(requireContext(), inv, session.getCompanyId()));
            printArea.addView(row);
        }
        if (invCount == 0) {
            printArea.addView(UiKit.label(requireContext(), "لا توجد فواتير مسجلة لهذا العميل."));
        }

        printArea.addView(UiKit.divider(requireContext()));

        // Payments Section
        TextView payHdr = UiKit.sectionTitle(requireContext(), "💵 سجل الدفعات المسددة");
        payHdr.setTextColor(UiKit.C_EMERALD);
        printArea.addView(payHdr);

        shareSb.append("\n--- الدفعات المسددة ---\n");
        final AlertDialog[] dlgRef = new AlertDialog[1];
        final List<View> nonPrintControls = new ArrayList<>();
        int payCount = 0;
        for (int i = payments.size() - 1; i >= 0; i--) {
            Models.ClientPayment pay = payments.get(i);
            boolean match = (pay.clientName != null && pay.clientName.trim().equalsIgnoreCase(c.name.trim()))
                    || (pay.clientId != null && !pay.clientId.isEmpty() && pay.clientId.equals(c.docId));
            if (!match) continue;
            payCount++;
            shareSb.append("• ").append(pay.id).append(" (").append(pay.method).append(") | -").append(UiKit.fmtMoney(pay.amount)).append(" (").append(pay.date).append(")\n");

            LinearLayout row = new LinearLayout(requireContext());
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER_VERTICAL);
            GradientDrawable rBg = new GradientDrawable();
            rBg.setColor(Color.parseColor("#ECFDF5"));
            rBg.setCornerRadius(UiKit.dp(requireContext(), 10));
            rBg.setStroke(UiKit.dp(requireContext(), 1), Color.parseColor("#A7F3D0"));
            row.setBackground(rBg);
            int rp = UiKit.dp(requireContext(), 10);
            row.setPadding(rp, UiKit.dp(requireContext(), 8), rp, UiKit.dp(requireContext(), 8));
            LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            rlp.bottomMargin = UiKit.dp(requireContext(), 6);
            row.setLayoutParams(rlp);

            LinearLayout rightCol = new LinearLayout(requireContext());
            rightCol.setOrientation(LinearLayout.VERTICAL);
            rightCol.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

            TextView tvPid = new TextView(requireContext());
            tvPid.setText(pay.id + "  •  " + pay.method);
            tvPid.setTextColor(Color.parseColor("#065F46"));
            tvPid.setTextSize(12f);
            tvPid.setTypeface(null, Typeface.BOLD);

            TextView tvDt = new TextView(requireContext());
            tvDt.setText("📅 " + pay.date);
            tvDt.setTextColor(UiKit.C_MUTED);
            tvDt.setTextSize(10.5f);

            rightCol.addView(tvPid);
            rightCol.addView(tvDt);

            TextView tvAmt = new TextView(requireContext());
            tvAmt.setText("-" + UiKit.fmtMoney(pay.amount));
            tvAmt.setTextColor(UiKit.C_EMERALD);
            tvAmt.setTextSize(12.5f);
            tvAmt.setTypeface(null, Typeface.BOLD);
            tvAmt.setPadding(UiKit.dp(requireContext(), 6), 0, UiKit.dp(requireContext(), 6), 0);

            Button bDel = UiKit.smallButton(requireContext(), "🗑️", Color.parseColor("#FFE4E6"), UiKit.C_ROSE);
            bDel.setOnClickListener(v -> {
                if (pay.docId == null) return;
                new AlertDialog.Builder(requireContext())
                        .setTitle("حذف الدفعة " + pay.id)
                        .setMessage("سيتم حذف الدفعة وإزالة حركتها المرتبطة من الخزنة.")
                        .setPositiveButton("حذف", (dd, ww) -> {
                            FirebaseFirestore.getInstance().collection("client_payments").document(pay.docId).delete();
                            FirestoreRepo.deleteLinkedTransactions(session.getCompanyId(), pay.id, null);
                            UiKit.toast(getContext(), "✓ تم حذف الدفعة وتحديث الخزنة");
                            if (dlgRef[0] != null) dlgRef[0].dismiss();
                        })
                        .setNegativeButton("إلغاء", null)
                        .show();
            });
            nonPrintControls.add(bDel);

            row.addView(rightCol);
            row.addView(tvAmt);
            row.addView(bDel);
            printArea.addView(row);
        }
        if (payCount == 0) {
            printArea.addView(UiKit.label(requireContext(), "لا توجد دفعات مسجلة بعد."));
        }

        outer.addView(printArea);

        // Quick Action Buttons Footer
        LinearLayout btns = new LinearLayout(requireContext());
        btns.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        blp.topMargin = UiKit.dp(requireContext(), 10);
        btns.setLayoutParams(blp);

        Button btnPdf = UiKit.smallButton(requireContext(), "📄 PDF", UiKit.C_PRIMARY, Color.WHITE);
        btnPdf.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        btnPdf.setOnClickListener(v -> exportCleanStatement(nonPrintControls,
                () -> UiKit.exportViewAsPdf(requireContext(), printArea, "Statement-" + c.name + ".pdf")));

        Button btnPng = UiKit.smallButton(requireContext(), "🖼️ صورة", UiKit.C_EMERALD, Color.WHITE);
        LinearLayout.LayoutParams mlp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        mlp.setMarginStart(UiKit.dp(requireContext(), 5));
        mlp.setMarginEnd(UiKit.dp(requireContext(), 5));
        btnPng.setLayoutParams(mlp);
        btnPng.setOnClickListener(v -> exportCleanStatement(nonPrintControls,
                () -> UiKit.exportViewAsPng(requireContext(), printArea, "Statement-" + c.name + ".png")));

        Button btnWa = UiKit.smallButton(requireContext(), "💬 واتساب", Color.parseColor("#059669"), Color.WHITE);
        btnWa.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        btnWa.setOnClickListener(v -> UiKit.shareText(requireContext(), "كشف حساب " + c.name, shareSb.toString()));

        btns.addView(btnPdf);
        btns.addView(btnPng);
        btns.addView(btnWa);
        outer.addView(btns);

        Button btnPayNow = UiKit.button(requireContext(), "💵 تسجيل دفعة سداد جديدة لهذا العميل", UiKit.C_PRIMARY);
        LinearLayout.LayoutParams plp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        plp.topMargin = UiKit.dp(requireContext(), 8);
        btnPayNow.setLayoutParams(plp);
        btnPayNow.setOnClickListener(v -> {
            if (dlgRef[0] != null) dlgRef[0].dismiss();
            openPaymentDialog(c);
        });
        outer.addView(btnPayNow);

        ScrollView sv = new ScrollView(requireContext());
        sv.addView(outer);

        dlgRef[0] = new AlertDialog.Builder(requireContext())
                .setView(sv)
                .setNegativeButton("إغلاق", null)
                .create();
        dlgRef[0].show();
    }

    private void exportCleanStatement(List<View> hideDuringExport, Runnable exportAction) {
        for (View v : hideDuringExport) v.setVisibility(View.GONE);
        try {
            exportAction.run();
        } finally {
            for (View v : hideDuringExport) v.setVisibility(View.VISIBLE);
        }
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

        ScrollView sv = new ScrollView(requireContext());
        sv.addView(box);

        new AlertDialog.Builder(requireContext())
                .setTitle("تسجيل دفعة من: " + c.name)
                .setView(sv)
                .setPositiveButton("تسجيل وإضافة للخزنة", (d, w) -> {
                    double amt;
                    try { amt = Double.parseDouble(etAmt.getText().toString().trim()); } catch (Exception e) { amt = 0; }
                    if (amt <= 0) {
                        UiKit.toast(getContext(), "⚠️ أدخل مبلغ سداد صحيحاً أكبر من صفر");
                        return;
                    }
                    String method = spMethod.getSelectedItem().toString();
                    String payId = "PAY-" + (1000 + new Random().nextInt(9000));
                    String today = UiKit.today();
                    long nowTs = System.currentTimeMillis();
                    FirebaseFirestore db = FirebaseFirestore.getInstance();

                    Map<String, Object> pm = new HashMap<>();
                    pm.put("companyId", session.getCompanyId());
                    pm.put("id", payId);
                    pm.put("clientId", c.docId == null ? "" : c.docId);
                    pm.put("clientName", c.name);
                    pm.put("amount", amt);
                    pm.put("method", method);
                    pm.put("date", today);
                    pm.put("createdAt", nowTs);
                    db.collection("client_payments").add(pm);

                    Map<String, Object> tx = new HashMap<>();
                    tx.put("companyId", session.getCompanyId());
                    tx.put("id", "TX-" + (10000 + new Random().nextInt(90000)));
                    tx.put("paymentId", payId);
                    tx.put("type", "إيراد");
                    tx.put("amount", amt);
                    tx.put("method", method);
                    tx.put("category", "تحصيل مديونية عميل");
                    tx.put("clientId", c.docId == null ? "" : c.docId);
                    tx.put("clientName", c.name);
                    tx.put("desc", "تحصيل دفعة (" + method + ") من العميل " + c.name);
                    tx.put("date", today);
                    tx.put("createdAt", nowTs);
                    db.collection("transactions").add(tx);

                    UiKit.toast(getContext(), "✓ تم تسجيل الدفعة وتحديث الخزنة");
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
                    UiKit.toast(getContext(), "✓ تم حذف العميل");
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
