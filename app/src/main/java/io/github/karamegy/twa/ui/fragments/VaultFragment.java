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
import android.widget.AdapterView;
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

import org.json.JSONArray;
import org.json.JSONObject;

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

public class VaultFragment extends Fragment {

    private SessionManager session;
    private final List<ListenerRegistration> regs = new ArrayList<>();
    private List<Models.TransactionItem> transactions = new ArrayList<>();
    private List<Models.Client> clients = new ArrayList<>();

    private TextView tvNet, tvInc, tvExp, tvCount;
    private EditText etSearch;
    private Spinner spFilter;
    private LinearLayout listBox;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        session = new SessionManager(requireContext());
        LinearLayout root = new LinearLayout(requireContext());
        View page = UiKit.pageScroll(requireContext(), root);

        LinearLayout topBtns = UiKit.row(requireContext());
        Button btnAdd = UiKit.button(requireContext(), "➕ تسجيل حركة نقدية", UiKit.C_PRIMARY);
        btnAdd.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        btnAdd.setOnClickListener(v -> openAddTxDialog());
        Button btnJson = UiKit.smallButton(requireContext(), "⬇️ JSON", UiKit.C_EMERALD, Color.WHITE);
        btnJson.setOnClickListener(v -> exportJson());
        Button btnPdf = UiKit.smallButton(requireContext(), "📄 PDF", Color.parseColor("#EEF2FF"), UiKit.C_PRIMARY);
        btnPdf.setOnClickListener(v -> exportPdf());
        topBtns.addView(btnAdd);
        topBtns.addView(btnJson);
        topBtns.addView(btnPdf);
        root.addView(topBtns);

        tvNet = new TextView(requireContext());
        tvInc = new TextView(requireContext());
        tvExp = new TextView(requireContext());
        tvCount = new TextView(requireContext());

        root.addView(UiKit.kpiCard(requireContext(), "🏦 صافي رصيد الخزنة النقدية", tvNet, UiKit.C_PRIMARY));
        root.addView(UiKit.kpiCard(requireContext(), "🟢 إجمالي المقبوضات والإيرادات", tvInc, UiKit.C_EMERALD));
        root.addView(UiKit.kpiCard(requireContext(), "🔴 إجمالي المدفوعات والمصروفات", tvExp, UiKit.C_ROSE));
        root.addView(UiKit.kpiCard(requireContext(), "📊 عدد حركات الخزنة المسجلة", tvCount, UiKit.C_AMBER));

        etSearch = UiKit.input(requireContext(), "🔍 بحث في المعاملات أو البيان أو العملاء...");
        etSearch.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) { renderList(); }
            @Override public void afterTextChanged(Editable s) {}
        });
        root.addView(etSearch);

        spFilter = UiKit.spinner(requireContext(), Arrays.asList("الكل", "إيراد", "مصروف", "آجل"));
        spFilter.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override public void onItemSelected(AdapterView<?> parent, View view, int pos, long id) { renderList(); }
            @Override public void onNothingSelected(AdapterView<?> parent) {}
        });
        root.addView(spFilter);

        listBox = new LinearLayout(requireContext());
        listBox.setOrientation(LinearLayout.VERTICAL);
        root.addView(listBox);

        String cid = session.getCompanyId();
        regs.add(FirestoreRepo.listenTransactions(cid, list -> { transactions = list; renderList(); }));
        regs.add(FirestoreRepo.listenClients(cid, list -> clients = list));
        return page;
    }

    private void renderList() {
        if (!isAdded() || getContext() == null) return;
        double inc = 0, exp = 0;
        for (Models.TransactionItem t : transactions) {
            if (Models.isIncomeType(t.type)) inc += t.amount;
            else if (Models.isExpenseType(t.type)) exp += t.amount;
        }
        tvNet.setText(UiKit.fmtMoney(inc - exp));
        tvInc.setText(UiKit.fmtMoney(inc));
        tvExp.setText(UiKit.fmtMoney(exp));
        tvCount.setText(transactions.size() + " حركة");

        String filter = spFilter.getSelectedItem() != null ? spFilter.getSelectedItem().toString() : "الكل";
        String q = etSearch.getText().toString().trim().toLowerCase(Locale.ROOT);

        listBox.removeAllViews();
        int shown = 0;
        for (int i = transactions.size() - 1; i >= 0; i--) {
            Models.TransactionItem t = transactions.get(i);
            if ("إيراد".equals(filter) && !Models.isIncomeType(t.type)) continue;
            if ("مصروف".equals(filter) && !Models.isExpenseType(t.type)) continue;
            if ("آجل".equals(filter) && !Models.isCreditType(t.type)) continue;
            if (!q.isEmpty() && !t.desc.toLowerCase(Locale.ROOT).contains(q)
                    && !t.id.toLowerCase(Locale.ROOT).contains(q)
                    && !t.clientName.toLowerCase(Locale.ROOT).contains(q)) {
                continue;
            }
            shown++;

            boolean isInc = Models.isIncomeType(t.type);
            boolean isCredit = Models.isCreditType(t.type);
            String badgeTxt = isInc ? ("+" + UiKit.fmtMoney(t.amount))
                    : (isCredit ? ("آجل " + UiKit.fmtMoney(t.amount)) : ("-" + UiKit.fmtMoney(t.amount)));
            int badgeBg = isInc ? Color.parseColor("#D1FAE5")
                    : (isCredit ? Color.parseColor("#FEF3C7") : Color.parseColor("#FFE4E6"));
            int badgeFg = isInc ? UiKit.C_EMERALD
                    : (isCredit ? Color.parseColor("#B45309") : UiKit.C_ROSE);

            MaterialCardView card = UiKit.card(requireContext());
            LinearLayout b = UiKit.cardBody(requireContext(), card);

            LinearLayout top = UiKit.row(requireContext());
            TextView tvId = new TextView(requireContext());
            tvId.setText(t.id + " • " + t.category + " (" + t.method + ")");
            tvId.setTextColor(UiKit.C_TEXT);
            tvId.setTextSize(13f);
            tvId.setTypeface(null, Typeface.BOLD);
            tvId.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            top.addView(tvId);
            top.addView(UiKit.badge(requireContext(), badgeTxt, badgeBg, badgeFg));
            b.addView(top);

            TextView desc = new TextView(requireContext());
            desc.setText(t.desc + (t.clientName.isEmpty() ? "" : "\nالعميل: " + t.clientName) + " • " + t.date);
            desc.setTextColor(UiKit.C_MUTED);
            desc.setTextSize(12f);
            b.addView(desc);

            LinearLayout acts = UiKit.row(requireContext());
            acts.setPadding(0, UiKit.dp(requireContext(), 6), 0, 0);
            Button btnEdit = UiKit.smallButton(requireContext(), "✏️ تعديل المبلغ", Color.parseColor("#EEF2FF"), UiKit.C_PRIMARY);
            btnEdit.setOnClickListener(v -> editTxAmount(t));
            Button btnDel = UiKit.smallButton(requireContext(), "🗑️ حذف", Color.parseColor("#FFE4E6"), UiKit.C_ROSE);
            btnDel.setOnClickListener(v -> deleteTx(t));
            acts.addView(btnEdit);
            acts.addView(btnDel);
            b.addView(acts);

            listBox.addView(card);
        }
        if (shown == 0) {
            listBox.addView(UiKit.label(requireContext(), "لا توجد حركات مالية مطابقة حالياً."));
        }
    }

    private void openAddTxDialog() {
        final List<Models.Client> snapClients = new ArrayList<>(clients);
        LinearLayout box = new LinearLayout(requireContext());
        box.setOrientation(LinearLayout.VERTICAL);
        int p = UiKit.dp(requireContext(), 16);
        box.setPadding(p, p, p, p);

        Spinner spType = UiKit.spinner(requireContext(), Arrays.asList("إيراد", "مصروف"));
        EditText etAmt = UiKit.input(requireContext(), "المبلغ (ج.م)", InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL);
        Spinner spMethod = UiKit.spinner(requireContext(), Arrays.asList("كاش", "تحويل بنكي", "انستا باي", "محفظة إلكترونية", "شيك بنكي"));
        Spinner spCat = UiKit.spinner(requireContext(), Arrays.asList("مبيعات وتوريدات", "تحصيل مديونية عميل", "مصروفات تشغيلية ووقود", "مشتريات بضائع", "إيجارات ومرافق", "أجور ومكافآت", "نثريات"));

        List<String> cNames = new ArrayList<>();
        cNames.add("-- عام (بدون عميل) --");
        for (Models.Client c : snapClients) cNames.add(c.name);
        Spinner spClient = UiKit.spinner(requireContext(), cNames);

        EditText etDesc = UiKit.input(requireContext(), "البيان والتفاصيل...");
        box.addView(spType);
        box.addView(etAmt);
        box.addView(spMethod);
        box.addView(spCat);
        box.addView(spClient);
        box.addView(etDesc);

        ScrollView sv = new ScrollView(requireContext());
        sv.addView(box);

        new AlertDialog.Builder(requireContext())
                .setTitle("تسجيل حركة نقدية بالخزنة")
                .setView(sv)
                .setPositiveButton("حفظ سحابياً", (d, w) -> {
                    double amt;
                    try { amt = Double.parseDouble(etAmt.getText().toString().trim()); } catch (Exception e) { amt = 0; }
                    if (amt <= 0) {
                        UiKit.toast(getContext(), "⚠️ أدخل مبلغاً صحيحاً");
                        return;
                    }
                    String type = spType.getSelectedItem().toString();
                    String method = spMethod.getSelectedItem().toString();
                    String cat = spCat.getSelectedItem().toString();
                    int cIdx = spClient.getSelectedItemPosition();
                    String cName = (cIdx > 0 && cIdx - 1 < snapClients.size()) ? snapClients.get(cIdx - 1).name : "";
                    String cId = (cIdx > 0 && cIdx - 1 < snapClients.size()) ? snapClients.get(cIdx - 1).docId : "";
                    String desc = etDesc.getText().toString().trim();
                    if (desc.isEmpty()) desc = "حركة خزنة مباشرة";
                    String today = UiKit.today();
                    long nowTs = System.currentTimeMillis();
                    String payId = ("إيراد".equals(type) && !cName.isEmpty()) ? ("PAY-" + (1000 + new Random().nextInt(9000))) : "";

                    FirebaseFirestore db = FirebaseFirestore.getInstance();
                    Map<String, Object> m = new HashMap<>();
                    m.put("companyId", session.getCompanyId());
                    m.put("id", "TX-" + (10000 + new Random().nextInt(90000)));
                    if (!payId.isEmpty()) m.put("paymentId", payId);
                    m.put("type", type);
                    m.put("amount", amt);
                    m.put("method", method);
                    m.put("category", cat);
                    m.put("clientId", cId == null ? "" : cId);
                    m.put("clientName", cName);
                    m.put("desc", desc);
                    m.put("date", today);
                    m.put("createdAt", nowTs);
                    m.put("admin", session.getAdminName());
                    db.collection("transactions").add(m);

                    if (!payId.isEmpty()) {
                        Map<String, Object> pm = new HashMap<>();
                        pm.put("companyId", session.getCompanyId());
                        pm.put("id", payId);
                        pm.put("clientId", cId == null ? "" : cId);
                        pm.put("clientName", cName);
                        pm.put("amount", amt);
                        pm.put("method", method);
                        pm.put("date", today);
                        pm.put("createdAt", nowTs);
                        db.collection("client_payments").add(pm);
                    }
                    UiKit.toast(getContext(), "✓ تم حفظ الحركة النقدية وتحديث الرصيد");
                })
                .setNegativeButton("إلغاء", null)
                .show();
    }

    private void editTxAmount(Models.TransactionItem t) {
        EditText et = UiKit.input(requireContext(), "المبلغ الجديد", InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL);
        et.setText(String.valueOf(t.amount));
        new AlertDialog.Builder(requireContext())
                .setTitle("تعديل مبلغ الحركة " + t.id)
                .setView(et)
                .setPositiveButton("تحديث", (d, w) -> {
                    double amt;
                    try { amt = Double.parseDouble(et.getText().toString().trim()); } catch (Exception e) { amt = 0; }
                    if (amt <= 0) {
                        UiKit.toast(getContext(), "⚠️ أدخل مبلغاً صحيحاً أكبر من صفر");
                        return;
                    }
                    if (t.docId != null) {
                        Map<String, Object> upd = new HashMap<>();
                        upd.put("amount", amt);
                        FirebaseFirestore.getInstance().collection("transactions").document(t.docId).update(upd);
                        if (!t.paymentId.isEmpty()) {
                            FirestoreRepo.syncOrDeleteLinkedPayment(session.getCompanyId(), t.paymentId, amt);
                        }
                        UiKit.toast(getContext(), "✓ تم تعديل المبلغ");
                    }
                })
                .setNegativeButton("إلغاء", null)
                .show();
    }

    private void deleteTx(Models.TransactionItem t) {
        new AlertDialog.Builder(requireContext())
                .setTitle("حذف الحركة")
                .setMessage("هل أنت متأكد من حذف (" + t.desc + ")؟")
                .setPositiveButton("حذف", (d, w) -> {
                    if (t.docId != null) FirebaseFirestore.getInstance().collection("transactions").document(t.docId).delete();
                    if (!t.paymentId.isEmpty()) {
                        FirestoreRepo.syncOrDeleteLinkedPayment(session.getCompanyId(), t.paymentId, null);
                    }
                    UiKit.toast(getContext(), "✓ تم الحذف");
                })
                .setNegativeButton("إلغاء", null)
                .show();
    }

    private void exportJson() {
        try {
            JSONArray arr = new JSONArray();
            for (Models.TransactionItem t : transactions) {
                JSONObject o = new JSONObject();
                o.put("id", t.id);
                o.put("type", t.type);
                o.put("amount", t.amount);
                o.put("method", t.method);
                o.put("category", t.category);
                o.put("desc", t.desc);
                o.put("date", t.date);
                arr.put(o);
            }
            UiKit.saveJsonFile(requireContext(), "EIDCO_Vault_" + UiKit.today() + ".json", arr.toString(2));
        } catch (Exception e) {
            UiKit.toast(requireContext(), "خطأ التصدير: " + e.getMessage());
        }
    }

    private void exportPdf() {
        List<String> lines = new ArrayList<>();
        lines.add("صافي الخزنة: " + tvNet.getText() + " | المقبوضات: " + tvInc.getText() + " | المصروفات: " + tvExp.getText());
        lines.add("-----------------------------------------");
        for (Models.TransactionItem t : transactions) {
            lines.add(t.id + " | " + t.type + " | " + UiKit.fmtMoney(t.amount) + " | " + t.desc + " (" + t.date + ")");
        }
        UiKit.exportLinesAsPdf(requireContext(), "EIDCO-Vault-" + UiKit.today() + ".pdf", "كشف حركة الخزنة النقدية - EIDCO", lines);
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        for (ListenerRegistration r : regs) r.remove();
        regs.clear();
    }
}
