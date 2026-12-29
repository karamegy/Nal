package io.github.karamegy.twa.ui.fragments;

import android.app.AlertDialog;
import android.graphics.Color;
import android.graphics.Typeface;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.EditText;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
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

import io.github.karamegy.twa.R;
import io.github.karamegy.twa.core.SessionManager;
import io.github.karamegy.twa.core.UiKit;
import io.github.karamegy.twa.data.FirestoreRepo;
import io.github.karamegy.twa.data.Models;
import io.github.karamegy.twa.ui.MainActivity;

public class DashboardFragment extends Fragment {

    private SessionManager session;
    private final List<ListenerRegistration> regs = new ArrayList<>();
    private List<Models.Invoice> invoices = new ArrayList<>();
    private List<Models.TransactionItem> transactions = new ArrayList<>();
    private List<Models.Client> clients = new ArrayList<>();
    private List<Models.Product> products = new ArrayList<>();

    private TextView tvVault, tvSales, tvProfits, tvClientsProducts;
    private UiKit.SimpleChartView chartView;
    private LinearLayout batchListBox, logsListBox;
    private EditText etSearch;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        session = new SessionManager(requireContext());
        LinearLayout root = new LinearLayout(requireContext());
        View page = UiKit.pageScroll(requireContext(), root);

        // Welcome Banner
        MaterialCardView banner = UiKit.card(requireContext(), UiKit.C_PRIMARY_DARK, UiKit.C_PRIMARY);
        LinearLayout bb = UiKit.cardBody(requireContext(), banner);
        TextView t1 = new TextView(requireContext());
        t1.setText("مرحباً أ/ " + session.getAdminName());
        t1.setTextColor(Color.WHITE);
        t1.setTextSize(17f);
        t1.setTypeface(null, Typeface.BOLD);
        TextView t2 = new TextView(requireContext());
        t2.setText("بيئة العمل المعزولة: " + session.getCompanyId() + " • مزامنة Firebase لحظية");
        t2.setTextColor(Color.parseColor("#C7D2FE"));
        t2.setTextSize(11f);
        bb.addView(t1);
        bb.addView(t2);
        root.addView(banner);

        // Quick Actions Row (horizontally scrollable for narrow phones)
        HorizontalScrollView actScroll = new HorizontalScrollView(requireContext());
        actScroll.setHorizontalScrollBarEnabled(false);
        LinearLayout actRow = new LinearLayout(requireContext());
        actRow.setOrientation(LinearLayout.HORIZONTAL);
        actRow.setPadding(0, 0, 0, UiKit.dp(requireContext(), 8));

        Button btnPdf = UiKit.smallButton(requireContext(), "📄 تصدير PDF", UiKit.C_PRIMARY, Color.WHITE);
        btnPdf.setOnClickListener(v -> exportDashboardPdf());
        Button btnShare = UiKit.smallButton(requireContext(), "📤 مشاركة", UiKit.C_EMERALD, Color.WHITE);
        btnShare.setOnClickListener(v -> shareSummary());
        actRow.addView(btnPdf);
        actRow.addView(btnShare);

        if (session.isSystemAdmin()) {
            Button btnFix = UiKit.smallButton(requireContext(), "✨ مراجعة الأرقام", Color.parseColor("#FEF3C7"), Color.parseColor("#B45309"));
            btnFix.setOnClickListener(v -> fixCorruptedInvoices());
            Button btnPurge = UiKit.smallButton(requireContext(), "🧹 تطهير الخزنة", Color.parseColor("#FFE4E6"), UiKit.C_ROSE);
            btnPurge.setOnClickListener(v -> purgeInvalidTransactions());
            actRow.addView(btnFix);
            actRow.addView(btnPurge);
        }
        actScroll.addView(actRow);
        root.addView(actScroll);

        // 4 KPI Cards
        tvVault = new TextView(requireContext());
        tvSales = new TextView(requireContext());
        tvProfits = new TextView(requireContext());
        tvClientsProducts = new TextView(requireContext());

        View kpi1 = UiKit.kpiCard(requireContext(), "🏦 صافي رصيد الخزنة النقدية", tvVault, UiKit.C_PRIMARY);
        kpi1.setOnClickListener(v -> showKpiModal("vault"));
        View kpi2 = UiKit.kpiCard(requireContext(), "🛍️ إجمالي المبيعات (فردي + مجمع)", tvSales, UiKit.C_CYAN);
        kpi2.setOnClickListener(v -> showKpiModal("sales"));
        View kpi3 = UiKit.kpiCard(requireContext(), "📈 صافي الأرباح المحققة", tvProfits, UiKit.C_EMERALD);
        kpi3.setOnClickListener(v -> showKpiModal("profits"));
        View kpi4 = UiKit.kpiCard(requireContext(), "🏢 العملاء وأصناف المخزن", tvClientsProducts, UiKit.C_PURPLE);
        kpi4.setOnClickListener(v -> showKpiModal("clients"));

        root.addView(kpi1);
        root.addView(kpi2);
        root.addView(kpi3);
        root.addView(kpi4);

        // Quick Module Shortcuts Grid
        MaterialCardView navCard = UiKit.card(requireContext());
        LinearLayout nb = UiKit.cardBody(requireContext(), navCard);
        nb.addView(UiKit.sectionTitle(requireContext(), "🧭 الوصول السريع لأقسام المنظومة"));
        int[][] shortcuts = {
                {R.id.nav_invoices, R.id.nav_batch_invoices},
                {R.id.nav_inventory, R.id.nav_clients},
                {R.id.nav_vault, R.id.nav_map},
                {R.id.nav_accounts_tree, R.id.nav_documents},
                {R.id.nav_chat, R.id.nav_intelligence}
        };
        String[][] labels = {
                {"🧾 الفواتير الفردية", "📦 طلبات كابيتر"},
                {"🏭 المخزن والأصناف", "🏢 حسابات العملاء"},
                {"🏦 الخزنة النقدية", "🗺️ خريطة GPS"},
                {"🌳 شجرة الحسابات", "📂 شجرة المستندات"},
                {"💬 الشات والستوري", "🧠 مركز الذكاء AI"}
        };
        for (int i = 0; i < shortcuts.length; i++) {
            LinearLayout r = UiKit.row(requireContext());
            for (int j = 0; j < 2; j++) {
                final int id = shortcuts[i][j];
                Button b = UiKit.smallButton(requireContext(), labels[i][j], Color.parseColor("#EEF2FF"), UiKit.C_PRIMARY);
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
                lp.setMarginEnd(j == 0 ? UiKit.dp(requireContext(), 6) : 0);
                b.setLayoutParams(lp);
                b.setPadding(UiKit.dp(requireContext(), 8), UiKit.dp(requireContext(), 10), UiKit.dp(requireContext(), 8), UiKit.dp(requireContext(), 10));
                b.setOnClickListener(v -> {
                    if (getActivity() instanceof MainActivity) {
                        ((MainActivity) getActivity()).openSection(id);
                    }
                });
                r.addView(b);
            }
            nb.addView(r);
        }
        root.addView(navCard);

        // Analytics Chart Card
        MaterialCardView chartCard = UiKit.card(requireContext());
        LinearLayout cb = UiKit.cardBody(requireContext(), chartCard);
        cb.addView(UiKit.sectionTitle(requireContext(), "📉 تحليلات الأداء المالي والمبيعات"));
        chartView = new UiKit.SimpleChartView(requireContext());
        chartView.setLayoutParams(new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, UiKit.dp(requireContext(), 190)));
        cb.addView(chartView);
        root.addView(chartCard);

        // Search & Batch Invoices Card
        etSearch = UiKit.input(requireContext(), "🔍 بحث سريع في الفواتير المجمعة بالرقم أو العميل...");
        etSearch.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) { renderUi(); }
            @Override public void afterTextChanged(Editable s) {}
        });
        root.addView(etSearch);

        MaterialCardView batchCard = UiKit.card(requireContext());
        LinearLayout bcb = UiKit.cardBody(requireContext(), batchCard);
        bcb.addView(UiKit.sectionTitle(requireContext(), "📦 أحدث الفواتير المجمعة والطلبات النشطة"));
        batchListBox = new LinearLayout(requireContext());
        batchListBox.setOrientation(LinearLayout.VERTICAL);
        bcb.addView(batchListBox);
        root.addView(batchCard);

        // Latest Vault Operations
        MaterialCardView logCard = UiKit.card(requireContext());
        LinearLayout lcb = UiKit.cardBody(requireContext(), logCard);
        lcb.addView(UiKit.sectionTitle(requireContext(), "🕒 أحدث الحركات المالية بالخزنة"));
        logsListBox = new LinearLayout(requireContext());
        logsListBox.setOrientation(LinearLayout.VERTICAL);
        lcb.addView(logsListBox);
        root.addView(logCard);

        String cid = session.getCompanyId();
        regs.add(FirestoreRepo.listenInvoices(cid, list -> { invoices = list; renderUi(); }));
        regs.add(FirestoreRepo.listenTransactions(cid, list -> { transactions = list; renderUi(); }));
        regs.add(FirestoreRepo.listenClients(cid, list -> { clients = list; renderUi(); }));
        regs.add(FirestoreRepo.listenProducts(cid, list -> { products = list; renderUi(); }));

        return page;
    }

    private void renderUi() {
        if (!isAdded() || getContext() == null) return;
        double inc = 0, exp = 0, sales = 0, profit = 0;
        for (Models.TransactionItem t : transactions) {
            if (Models.isIncomeType(t.type)) inc += t.amount;
            else if (Models.isExpenseType(t.type)) exp += t.amount;
        }
        List<Models.Invoice> activeInvoices = new ArrayList<>();
        for (Models.Invoice i : invoices) {
            if (Models.isCancelledInvoice(i)) continue;
            activeInvoices.add(i);
            sales += i.total;
            profit += i.profit;
        }
        double vault = inc - exp;

        tvVault.setText(UiKit.fmtMoney(vault));
        tvSales.setText(UiKit.fmtMoney(sales));
        tvProfits.setText(UiKit.fmtMoney(profit));
        tvClientsProducts.setText(clients.size() + " عميل • " + products.size() + " صنف");

        // Chart data (last 8 active invoices chronologically)
        List<String> lbls = new ArrayList<>();
        List<Double> vals = new ArrayList<>();
        int start = Math.max(0, activeInvoices.size() - 8);
        for (int i = start; i < activeInvoices.size(); i++) {
            lbls.add(activeInvoices.get(i).id);
            vals.add(activeInvoices.get(i).total);
        }
        chartView.setData(lbls, vals);

        // Batch invoices list
        batchListBox.removeAllViews();
        String q = etSearch.getText().toString().trim().toLowerCase(Locale.ROOT);
        int shown = 0;
        for (int i = invoices.size() - 1; i >= 0; i--) {
            Models.Invoice inv = invoices.get(i);
            if (!inv.isBatch) continue;
            if (!q.isEmpty() && !inv.id.toLowerCase(Locale.ROOT).contains(q)
                    && !inv.client.toLowerCase(Locale.ROOT).contains(q)) {
                continue;
            }
            TextView tv = new TextView(requireContext());
            tv.setText("• " + inv.id + " | " + inv.client + " | " + UiKit.fmtMoney(inv.total) + " (" + inv.date + ")");
            tv.setTextColor(UiKit.C_TEXT);
            tv.setTextSize(12f);
            tv.setPadding(0, UiKit.dp(requireContext(), 4), 0, UiKit.dp(requireContext(), 4));
            tv.setOnClickListener(v -> UiKit.showInvoicePreviewDialog(requireContext(), inv, session.getCompanyId()));
            batchListBox.addView(tv);
            batchListBox.addView(UiKit.divider(requireContext()));
            if (++shown >= 8) break;
        }
        if (shown == 0) {
            TextView empty = new TextView(requireContext());
            empty.setText("لا توجد فواتير مجمعة مطابقة حالياً.");
            empty.setTextColor(UiKit.C_MUTED);
            batchListBox.addView(empty);
        }

        // Latest transactions
        logsListBox.removeAllViews();
        int tStart = Math.max(0, transactions.size() - 6);
        for (int i = transactions.size() - 1; i >= tStart; i--) {
            Models.TransactionItem t = transactions.get(i);
            TextView tv = new TextView(requireContext());
            boolean isInc = Models.isIncomeType(t.type);
            boolean isCredit = Models.isCreditType(t.type);
            String prefix = isInc ? "🟢 +" : (isCredit ? "🟠 آجل " : "🔴 -");
            int color = isInc ? UiKit.C_EMERALD : (isCredit ? Color.parseColor("#B45309") : UiKit.C_ROSE);
            tv.setText(prefix + UiKit.fmtMoney(t.amount) + " | " + t.desc + " (" + t.date + ")");
            tv.setTextColor(color);
            tv.setTextSize(12f);
            tv.setPadding(0, UiKit.dp(requireContext(), 3), 0, UiKit.dp(requireContext(), 3));
            logsListBox.addView(tv);
        }
        if (transactions.isEmpty()) {
            logsListBox.addView(UiKit.label(requireContext(), "لا توجد حركات مالية مسجلة بعد."));
        }
    }

    private void showKpiModal(String type) {
        StringBuilder sb = new StringBuilder();
        if ("vault".equals(type)) {
            double inc = 0, exp = 0;
            for (Models.TransactionItem t : transactions) {
                if (Models.isIncomeType(t.type)) inc += t.amount;
                else if (Models.isExpenseType(t.type)) exp += t.amount;
            }
            sb.append("الإيرادات: ").append(UiKit.fmtMoney(inc)).append("\n");
            sb.append("المصروفات: ").append(UiKit.fmtMoney(exp)).append("\n");
            sb.append("الصافي: ").append(UiKit.fmtMoney(inc - exp)).append("\n");
            sb.append("عدد الحركات: ").append(transactions.size());
        } else if ("sales".equals(type)) {
            sb.append("إجمالي الفواتير المسجلة: ").append(invoices.size()).append("\n");
            for (int i = Math.max(0, invoices.size() - 5); i < invoices.size(); i++) {
                Models.Invoice inv = invoices.get(i);
                sb.append("• ").append(inv.id).append(" (").append(inv.client).append("): ").append(UiKit.fmtMoney(inv.total)).append("\n");
            }
        } else if ("profits".equals(type)) {
            sb.append("إجمالي صافي الأرباح: ").append(tvProfits.getText()).append("\nتُحسب الأرباح تلقائياً من فرق سعر البيع وتكلفة الشراء بعد الخصم.");
        } else {
            sb.append("عدد العملاء: ").append(clients.size()).append("\nعدد أصناف المخزن: ").append(products.size()).append("\n\n");
            for (int i = 0; i < Math.min(8, clients.size()); i++) {
                sb.append("• ").append(clients.get(i).name).append(" - ").append(clients.get(i).phone).append("\n");
            }
        }
        new AlertDialog.Builder(requireContext())
                .setTitle("تفاصيل المؤشر السحابي")
                .setMessage(sb.toString())
                .setPositiveButton("إغلاق", null)
                .show();
    }

    private void purgeInvalidTransactions() {
        List<Models.TransactionItem> suspicious = new ArrayList<>();
        for (Models.TransactionItem t : transactions) {
            if ((t.amount <= 0 || Double.isNaN(t.amount) || t.amount > 10000000) && t.docId != null) {
                suspicious.add(t);
            }
        }
        if (suspicious.isEmpty()) {
            UiKit.toast(getContext(), "✓ الخزنة نظيفة ولا توجد حركات غير صالحة");
            return;
        }
        new AlertDialog.Builder(requireContext())
                .setTitle("تطهير الخزنة")
                .setMessage("تم رصد " + suspicious.size() + " حركة بمبالغ غير صالحة (≤ 0 أو أكبر من 10 مليون). هل تريد حذفها؟")
                .setPositiveButton("تطهير", (d, w) -> {
                    for (Models.TransactionItem t : suspicious) {
                        FirebaseFirestore.getInstance().collection("transactions").document(t.docId).delete();
                    }
                    UiKit.toast(getContext(), "✓ تم إزالة " + suspicious.size() + " حركة غير صالحة");
                })
                .setNegativeButton("إلغاء", null)
                .show();
    }

    private void fixCorruptedInvoices() {
        new AlertDialog.Builder(requireContext())
                .setTitle("مراجعة وضبط إجماليات الفواتير")
                .setMessage("سيتم إعادة حساب إجمالي أي فاتورة لا يتطابق مجموعها مع أصنافها الفعلية.")
                .setPositiveButton("مراجعة وإصلاح", (d, w) -> {
                    int fixed = 0;
                    for (Models.Invoice inv : invoices) {
                        if (inv.docId == null) continue;
                        double computed = 0;
                        if (inv.items != null && !inv.items.isEmpty()) {
                            for (Models.InvoiceItem it : inv.items) {
                                computed += it.qty * it.unitPrice;
                            }
                            computed = Math.max(0, computed - inv.discount);
                        } else if (inv.qty > 0 && inv.unitPrice > 0) {
                            computed = Math.max(0, inv.qty * inv.unitPrice - inv.discount);
                        } else {
                            continue;
                        }
                        if (Math.abs(computed - inv.total) > 0.01) {
                            Map<String, Object> upd = new HashMap<>();
                            upd.put("total", computed);
                            FirebaseFirestore.getInstance().collection("invoices").document(inv.docId).update(upd);
                            fixed++;
                        }
                    }
                    UiKit.toast(getContext(), fixed > 0
                            ? "✓ تم مراجعة وتصحيح " + fixed + " فاتورة بدقة"
                            : "✓ جميع الفواتير مطابقة وسليمة 100%");
                })
                .setNegativeButton("إلغاء", null)
                .show();
    }

    private void exportDashboardPdf() {
        List<String> lines = Arrays.asList(
                "معرف الشركة: " + session.getCompanyId(),
                "المسؤول: " + session.getAdminName(),
                "التاريخ: " + UiKit.today(),
                "-----------------------------------------",
                "صافي رصيد الخزنة: " + tvVault.getText(),
                "إجمالي المبيعات: " + tvSales.getText(),
                "صافي الأرباح: " + tvProfits.getText(),
                "العملاء والأصناف: " + tvClientsProducts.getText()
        );
        UiKit.exportLinesAsPdf(requireContext(), "EIDCO-Dashboard-" + UiKit.today() + ".pdf", "تقرير مؤشرات EIDCO Business OS", lines);
    }

    private void shareSummary() {
        String txt = "📊 *EIDCO // تقرير لوحة المؤشرات*\n"
                + "🏢 الشركة: " + session.getCompanyId() + "\n"
                + "🏦 الخزنة: " + tvVault.getText() + "\n"
                + "🛍️ المبيعات: " + tvSales.getText() + "\n"
                + "📈 الأرباح: " + tvProfits.getText() + "\n"
                + "👥 " + tvClientsProducts.getText();
        UiKit.shareText(requireContext(), "تقرير EIDCO", txt);
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        for (ListenerRegistration r : regs) r.remove();
        regs.clear();
    }
}
