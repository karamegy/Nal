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
import com.google.firebase.firestore.FieldValue;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.ListenerRegistration;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Random;

import io.github.karamegy.twa.core.SessionManager;
import io.github.karamegy.twa.core.UiKit;
import io.github.karamegy.twa.data.FirestoreRepo;
import io.github.karamegy.twa.data.Models;

public class InvoicesFragment extends Fragment {

    private SessionManager session;
    private final List<ListenerRegistration> regs = new ArrayList<>();
    private List<Models.Invoice> allInvoices = new ArrayList<>();
    private List<Models.Client> clients = new ArrayList<>();
    private List<Models.Product> products = new ArrayList<>();

    private TextView tvCount, tvSales, tvProfit, tvEta;
    private EditText etSearch;
    private LinearLayout listBox;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        session = new SessionManager(requireContext());
        LinearLayout root = new LinearLayout(requireContext());
        View page = UiKit.pageScroll(requireContext(), root);

        Button btnNew = UiKit.button(requireContext(), "➕ إصدار فاتورة مبيعات فردية جديدة", UiKit.C_PRIMARY);
        btnNew.setOnClickListener(v -> openNewInvoiceDialog());
        root.addView(btnNew);

        tvCount = new TextView(requireContext());
        tvSales = new TextView(requireContext());
        tvProfit = new TextView(requireContext());
        tvEta = new TextView(requireContext());

        root.addView(UiKit.kpiGrid(
                requireContext(),
                new String[]{"إجمالي الفواتير", "إجمالي المبيعات", "صافي الأرباح", "الربط الضريبي ETA"},
                new TextView[]{tvCount, tvSales, tvProfit, tvEta},
                new int[]{UiKit.C_PRIMARY, UiKit.C_CYAN, UiKit.C_EMERALD, UiKit.C_AMBER}
        ));

        etSearch = UiKit.input(requireContext(), "🔍 بحث برقم الفاتورة أو العميل أو الصنف...");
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
        regs.add(FirestoreRepo.listenInvoices(cid, list -> { allInvoices = list; renderList(); }));
        regs.add(FirestoreRepo.listenClients(cid, list -> clients = list));
        regs.add(FirestoreRepo.listenProducts(cid, list -> products = list));

        return page;
    }

    private void renderList() {
        if (!isAdded() || getContext() == null) return;
        List<Models.Invoice> singles = new ArrayList<>();
        double totalSales = 0, totalProfit = 0;
        int etaSent = 0;
        for (Models.Invoice i : allInvoices) {
            if (!i.isBatch) {
                singles.add(i);
                if (!Models.isCancelledInvoice(i)) {
                    totalSales += i.total;
                    totalProfit += i.profit;
                }
                if (i.etaSubmitted) etaSent++;
            }
        }
        tvCount.setText(singles.size() + " فاتورة");
        tvSales.setText(UiKit.fmtMoney(totalSales));
        tvProfit.setText(UiKit.fmtMoney(totalProfit));
        tvEta.setText(etaSent + " / " + singles.size());

        listBox.removeAllViews();
        String q = etSearch.getText().toString().trim().toLowerCase(Locale.ROOT);
        int shown = 0;
        for (int idx = singles.size() - 1; idx >= 0; idx--) {
            Models.Invoice inv = singles.get(idx);
            if (!q.isEmpty() && !inv.id.toLowerCase(Locale.ROOT).contains(q)
                    && !inv.client.toLowerCase(Locale.ROOT).contains(q)
                    && !inv.productName.toLowerCase(Locale.ROOT).contains(q)) {
                continue;
            }
            shown++;
            MaterialCardView c = UiKit.card(requireContext());
            LinearLayout b = UiKit.cardBody(requireContext(), c);

            LinearLayout top = UiKit.row(requireContext());
            TextView tvId = new TextView(requireContext());
            tvId.setText(inv.id + "  •  " + inv.client);
            tvId.setTextColor(UiKit.C_PRIMARY_DARK);
            tvId.setTextSize(14f);
            tvId.setTypeface(null, Typeface.BOLD);
            tvId.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            top.addView(tvId);
            top.addView(UiKit.badge(requireContext(),
                    inv.etaSubmitted ? "ETA ✓" : "غير مرسلة",
                    inv.etaSubmitted ? Color.parseColor("#D1FAE5") : Color.parseColor("#FEF3C7"),
                    inv.etaSubmitted ? UiKit.C_EMERALD : Color.parseColor("#B45309")));
            b.addView(top);

            LinearLayout mid = UiKit.row(requireContext());
            TextView tvItem = new TextView(requireContext());
            tvItem.setText("📦 " + inv.productName + "  ×  " + UiKit.fmtQty(inv.qty));
            tvItem.setTextColor(UiKit.C_TEXT);
            tvItem.setTextSize(12.5f);
            tvItem.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            TextView tvDate = new TextView(requireContext());
            tvDate.setText("📅 " + inv.date);
            tvDate.setTextColor(UiKit.C_MUTED);
            tvDate.setTextSize(11f);
            mid.addView(tvItem);
            mid.addView(tvDate);
            b.addView(mid);

            LinearLayout fin = new LinearLayout(requireContext());
            fin.setOrientation(LinearLayout.HORIZONTAL);
            fin.setGravity(Gravity.CENTER_VERTICAL);
            GradientDrawable fBg = new GradientDrawable();
            fBg.setColor(Color.parseColor("#F8FAFC"));
            fBg.setCornerRadius(UiKit.dp(requireContext(), 10));
            fin.setBackground(fBg);
            fin.setPadding(UiKit.dp(requireContext(), 10), UiKit.dp(requireContext(), 7), UiKit.dp(requireContext(), 10), UiKit.dp(requireContext(), 7));

            TextView tvTot = new TextView(requireContext());
            tvTot.setText("الإجمالي: " + UiKit.fmtMoney(inv.total));
            tvTot.setTextColor(UiKit.C_PRIMARY);
            tvTot.setTextSize(13.5f);
            tvTot.setTypeface(null, Typeface.BOLD);
            tvTot.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

            TextView tvProf = UiKit.badge(requireContext(), "الربح: +" + UiKit.fmtMoney(inv.profit), Color.parseColor("#D1FAE5"), UiKit.C_EMERALD);
            fin.addView(tvTot);
            fin.addView(tvProf);
            b.addView(fin);

            LinearLayout acts = UiKit.row(requireContext());
            acts.setPadding(0, UiKit.dp(requireContext(), 8), 0, 0);

            Button btnView = UiKit.smallButton(requireContext(), "👁️ معاينة / PDF", UiKit.C_PRIMARY, Color.WHITE);
            btnView.setOnClickListener(v -> UiKit.showInvoicePreviewDialog(requireContext(), inv, session.getCompanyId()));
            acts.addView(btnView);

            if (!inv.etaSubmitted) {
                Button btnEta = UiKit.smallButton(requireContext(), "🏛️ ETA", Color.parseColor("#EEF2FF"), UiKit.C_PRIMARY);
                btnEta.setOnClickListener(v -> sendEta(inv, btnEta));
                acts.addView(btnEta);
            }

            Button btnShare = UiKit.smallButton(requireContext(), "💬 واتساب", UiKit.C_EMERALD, Color.WHITE);
            btnShare.setOnClickListener(v -> shareInvoice(inv));
            Button btnDel = UiKit.smallButton(requireContext(), "🗑️", Color.parseColor("#FFE4E6"), UiKit.C_ROSE);
            btnDel.setOnClickListener(v -> deleteInvoice(inv));

            acts.addView(btnShare);
            acts.addView(btnDel);
            b.addView(acts);

            c.setOnClickListener(v -> UiKit.showInvoicePreviewDialog(requireContext(), inv, session.getCompanyId()));
            listBox.addView(c);
        }
        if (shown == 0) {
            TextView tv = new TextView(requireContext());
            tv.setText("لا توجد فواتير فردية مسجلة حالياً.");
            tv.setTextColor(UiKit.C_MUTED);
            listBox.addView(tv);
        }
    }

    private void openNewInvoiceDialog() {
        final List<Models.Client> snapClients = new ArrayList<>(clients);
        final List<Models.Product> snapProducts = new ArrayList<>(products);
        if (snapClients.isEmpty() || snapProducts.isEmpty()) {
            UiKit.toast(requireContext(), "⚠️ أضف عملاء وأصناف في المخزن أولاً");
            return;
        }
        LinearLayout box = new LinearLayout(requireContext());
        box.setOrientation(LinearLayout.VERTICAL);
        int p = UiKit.dp(requireContext(), 16);
        box.setPadding(p, p, p, p);

        List<String> clientNames = new ArrayList<>();
        for (Models.Client c : snapClients) clientNames.add(c.name);
        List<String> prodLabels = new ArrayList<>();
        for (Models.Product pr : snapProducts) {
            prodLabels.add(pr.name + " (متاح: " + UiKit.fmtQty(pr.qty) + " | " + UiKit.fmtMoney(pr.sellPrice) + ")");
        }

        box.addView(UiKit.label(requireContext(), "اختر العميل"));
        Spinner spClient = UiKit.spinner(requireContext(), clientNames);
        box.addView(spClient);

        box.addView(UiKit.label(requireContext(), "اختر الصنف"));
        Spinner spProd = UiKit.spinner(requireContext(), prodLabels);
        box.addView(spProd);

        box.addView(UiKit.label(requireContext(), "الكمية المطلوبة"));
        EditText etQty = UiKit.input(requireContext(), "1", InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL);
        etQty.setText("1");
        box.addView(etQty);

        ScrollView sv = new ScrollView(requireContext());
        sv.addView(box);

        new AlertDialog.Builder(requireContext())
                .setTitle("إصدار فاتورة فردية جديدة")
                .setView(sv)
                .setPositiveButton("حفظ وخصم من المخزن", (d, w) -> {
                    int pIdx = spProd.getSelectedItemPosition();
                    int cIdx = spClient.getSelectedItemPosition();
                    if (pIdx < 0 || pIdx >= snapProducts.size() || cIdx < 0 || cIdx >= snapClients.size()) return;
                    Models.Product prod = snapProducts.get(pIdx);
                    Models.Client client = snapClients.get(cIdx);
                    double qty;
                    try { qty = Double.parseDouble(etQty.getText().toString().trim()); } catch (Exception e) { qty = 0; }
                    if (qty <= 0 || qty > prod.qty) {
                        UiKit.toast(getContext(), "⚠️ الكمية غير صالحة أو أكبر من المخزون المتاح (" + UiKit.fmtQty(prod.qty) + ")");
                        return;
                    }
                    double total = qty * prod.sellPrice;
                    double profit = (prod.sellPrice - prod.buyPrice) * qty;
                    String id = "INV-" + (1000 + new Random().nextInt(9000));
                    String today = UiKit.today();
                    long nowTs = System.currentTimeMillis();
                    FirebaseFirestore db = FirebaseFirestore.getInstance();

                    if (prod.docId != null) {
                        Map<String, Object> prodUpd = new HashMap<>();
                        prodUpd.put("qty", FieldValue.increment(-qty));
                        db.collection("products").document(prod.docId).update(prodUpd);
                    }

                    Map<String, Object> inv = new HashMap<>();
                    inv.put("companyId", session.getCompanyId());
                    inv.put("id", id);
                    inv.put("client", client.name);
                    inv.put("clientId", client.docId == null ? "" : client.docId);
                    inv.put("productCode", prod.code);
                    inv.put("productDocId", prod.docId == null ? "" : prod.docId);
                    inv.put("productName", prod.name);
                    inv.put("qty", qty);
                    inv.put("unitPrice", prod.sellPrice);
                    inv.put("total", total);
                    inv.put("profit", profit);
                    inv.put("date", today);
                    inv.put("createdAt", nowTs);
                    inv.put("isBatch", false);
                    inv.put("etaSubmitted", false);
                    db.collection("invoices").add(inv);

                    Map<String, Object> tx = new HashMap<>();
                    tx.put("companyId", session.getCompanyId());
                    tx.put("id", "TX-" + (100 + new Random().nextInt(900)));
                    tx.put("invoiceId", id);
                    tx.put("type", "إيراد");
                    tx.put("amount", total);
                    tx.put("clientId", client.docId == null ? "" : client.docId);
                    tx.put("clientName", client.name);
                    tx.put("desc", "فاتورة مبيعات " + id);
                    tx.put("date", today);
                    tx.put("createdAt", nowTs);
                    db.collection("transactions").add(tx);

                    UiKit.haptic(getContext());
                    UiKit.toast(getContext(), "✓ تم إصدار الفاتورة " + id + " وتحديث المخزن والخزنة");
                })
                .setNegativeButton("إلغاء", null)
                .show();
    }

    private void sendEta(Models.Invoice inv, Button btnEta) {
        btnEta.setEnabled(false);
        btnEta.setText("⏳ ...");
        UiKit.toast(getContext(), "⏳ جاري الإرسال لمصلحة الضرائب المصرية...");
        FirestoreRepo.submitInvoiceToEta(inv, session.getCompanyId(), (ok, msg) -> {
            if (isAdded() && getContext() != null) {
                if (!ok) {
                    btnEta.setEnabled(true);
                    btnEta.setText("🏛️ ETA");
                }
                UiKit.toast(getContext(), msg);
            }
        });
    }

    private void shareInvoice(Models.Invoice inv) {
        String txt = "📄 *EIDCO // فاتورة مبيعات فردية*\n"
                + "🆔 رقم: " + inv.id + "\n"
                + "👤 العميل: " + inv.client + "\n"
                + "📦 الصنف: " + inv.productName + " (الكمية: " + UiKit.fmtQty(inv.qty) + ")\n"
                + "💰 الإجمالي: " + UiKit.fmtMoney(inv.total) + "\n"
                + "📅 التاريخ: " + inv.date;
        UiKit.shareText(requireContext(), "فاتورة " + inv.id, txt);
    }

    private void deleteInvoice(Models.Invoice inv) {
        new AlertDialog.Builder(requireContext())
                .setTitle("حذف الفاتورة " + inv.id)
                .setMessage("سيتم إرجاع الكمية للمخزن وإزالة الفاتورة وحركتها من الخزنة.")
                .setPositiveButton("حذف", (d, w) -> {
                    FirebaseFirestore db = FirebaseFirestore.getInstance();
                    String targetDocId = inv.productDocId;
                    if (targetDocId == null || targetDocId.isEmpty()) {
                        for (Models.Product p : products) {
                            if (p.code.equals(inv.productCode) && p.docId != null) {
                                targetDocId = p.docId;
                                break;
                            }
                        }
                    }
                    if (targetDocId != null && !targetDocId.isEmpty() && inv.qty > 0) {
                        Map<String, Object> upd = new HashMap<>();
                        upd.put("qty", FieldValue.increment(inv.qty));
                        db.collection("products").document(targetDocId).update(upd);
                    }
                    if (inv.docId != null) db.collection("invoices").document(inv.docId).delete();
                    FirestoreRepo.deleteLinkedTransactions(session.getCompanyId(), null, inv.id);
                    UiKit.toast(getContext(), "✓ تم حذف الفاتورة وإعادة الكمية للمخزن وتحديث الخزنة");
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
