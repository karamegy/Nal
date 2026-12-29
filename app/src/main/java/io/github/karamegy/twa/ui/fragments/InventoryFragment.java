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
import android.widget.ScrollView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;

import com.google.android.material.card.MaterialCardView;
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

public class InventoryFragment extends Fragment {

    private SessionManager session;
    private ListenerRegistration reg;
    private List<Models.Product> products = new ArrayList<>();

    private TextView tvLowAlert, tvSummary;
    private EditText etSearch;
    private LinearLayout listBox;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        session = new SessionManager(requireContext());
        LinearLayout root = new LinearLayout(requireContext());
        View page = UiKit.pageScroll(requireContext(), root);

        LinearLayout topRow = UiKit.row(requireContext());
        Button btnAdd = UiKit.button(requireContext(), "➕ إضافة صنف جديد", UiKit.C_PRIMARY);
        btnAdd.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        btnAdd.setOnClickListener(v -> openProductDialog(null));
        Button btnPdf = UiKit.smallButton(requireContext(), "📄 PDF", UiKit.C_EMERALD, Color.WHITE);
        btnPdf.setOnClickListener(v -> exportInventoryPdf());
        Button btnShare = UiKit.smallButton(requireContext(), "📤 مشاركة", Color.parseColor("#EEF2FF"), UiKit.C_PRIMARY);
        btnShare.setOnClickListener(v -> shareInventory());
        topRow.addView(btnAdd);
        topRow.addView(btnPdf);
        topRow.addView(btnShare);
        root.addView(topRow);

        tvLowAlert = new TextView(requireContext());
        tvLowAlert.setVisibility(View.GONE);
        tvLowAlert.setBackgroundColor(Color.parseColor("#FFE4E6"));
        tvLowAlert.setTextColor(UiKit.C_ROSE);
        tvLowAlert.setTextSize(12f);
        tvLowAlert.setTypeface(null, Typeface.BOLD);
        int p = UiKit.dp(requireContext(), 10);
        tvLowAlert.setPadding(p, p, p, p);
        root.addView(tvLowAlert);

        tvSummary = new TextView(requireContext());
        root.addView(UiKit.kpiCard(requireContext(), "📦 إجمالي كميات وقيمة المخزون", tvSummary, UiKit.C_EMERALD));

        etSearch = UiKit.input(requireContext(), "🔍 بحث باسم الصنف أو الكود أو الباركود...");
        etSearch.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) { renderList(); }
            @Override public void afterTextChanged(Editable s) {}
        });
        root.addView(etSearch);

        listBox = new LinearLayout(requireContext());
        listBox.setOrientation(LinearLayout.VERTICAL);
        root.addView(listBox);

        reg = FirestoreRepo.listenProducts(session.getCompanyId(), list -> { products = list; renderList(); });
        return page;
    }

    private void renderList() {
        if (!isAdded() || getContext() == null) return;
        int lowCount = 0;
        double totalQty = 0, totalVal = 0;
        for (Models.Product pr : products) {
            if (pr.qty <= pr.minQty) lowCount++;
            totalQty += pr.qty;
            totalVal += pr.qty * pr.sellPrice;
        }
        if (lowCount > 0) {
            tvLowAlert.setVisibility(View.VISIBLE);
            tvLowAlert.setText("⚠️ تنبيه مخزني: يوجد " + lowCount + " أصناف وصلت للحد الأدنى أو نفدت!");
        } else {
            tvLowAlert.setVisibility(View.GONE);
        }
        tvSummary.setText(products.size() + " صنف • " + UiKit.fmtQty(totalQty) + " وحدة • " + UiKit.fmtMoney(totalVal));

        listBox.removeAllViews();
        String q = etSearch.getText().toString().trim().toLowerCase(Locale.ROOT);
        int shown = 0;
        for (Models.Product pr : products) {
            if (!q.isEmpty() && !pr.name.toLowerCase(Locale.ROOT).contains(q)
                    && !pr.code.toLowerCase(Locale.ROOT).contains(q)
                    && !pr.barcode.toLowerCase(Locale.ROOT).contains(q)) {
                continue;
            }
            shown++;
            boolean isLow = pr.qty <= pr.minQty;
            MaterialCardView c = UiKit.card(requireContext(), UiKit.C_WHITE, isLow ? UiKit.C_ROSE : UiKit.C_BORDER);
            LinearLayout b = UiKit.cardBody(requireContext(), c);

            LinearLayout top = UiKit.row(requireContext());
            TextView tvN = new TextView(requireContext());
            tvN.setText(pr.name + " [" + pr.code + "]");
            tvN.setTextColor(UiKit.C_TEXT);
            tvN.setTextSize(14f);
            tvN.setTypeface(null, Typeface.BOLD);
            tvN.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            top.addView(tvN);
            top.addView(UiKit.badge(requireContext(),
                    "المتاح: " + UiKit.fmtQty(pr.qty) + (isLow ? " ⚠️" : ""),
                    isLow ? Color.parseColor("#FFE4E6") : Color.parseColor("#D1FAE5"),
                    isLow ? UiKit.C_ROSE : UiKit.C_EMERALD));
            b.addView(top);

            TextView sub = new TextView(requireContext());
            sub.setText("شراء: " + UiKit.fmtMoney(pr.buyPrice) + " | بيع: " + UiKit.fmtMoney(pr.sellPrice)
                    + " | قيمة المخزون: " + UiKit.fmtMoney(pr.qty * pr.sellPrice)
                    + (pr.barcode.isEmpty() ? "" : "\nباركود: " + pr.barcode));
            sub.setTextColor(UiKit.C_MUTED);
            sub.setTextSize(12f);
            b.addView(sub);

            LinearLayout acts = UiKit.row(requireContext());
            acts.setPadding(0, UiKit.dp(requireContext(), 8), 0, 0);
            Button btnEdit = UiKit.smallButton(requireContext(), "✏️ تعديل", Color.parseColor("#EEF2FF"), UiKit.C_PRIMARY);
            btnEdit.setOnClickListener(v -> openProductDialog(pr));
            Button btnDel = UiKit.smallButton(requireContext(), "🗑️ حذف", Color.parseColor("#FFE4E6"), UiKit.C_ROSE);
            btnDel.setOnClickListener(v -> deleteProduct(pr));
            acts.addView(btnEdit);
            acts.addView(btnDel);
            b.addView(acts);
            listBox.addView(c);
        }
        if (shown == 0) {
            listBox.addView(UiKit.label(requireContext(), "لا توجد أصناف مطابقة في المخزن."));
        }
    }

    private void openProductDialog(@Nullable Models.Product edit) {
        LinearLayout box = new LinearLayout(requireContext());
        box.setOrientation(LinearLayout.VERTICAL);
        int p = UiKit.dp(requireContext(), 16);
        box.setPadding(p, p, p, p);

        EditText etCode = UiKit.input(requireContext(), "كود الصنف");
        etCode.setText(edit != null ? edit.code : "PRD-" + (1000 + new Random().nextInt(9000)));
        if (edit != null) etCode.setEnabled(false);

        EditText etBar = UiKit.input(requireContext(), "رقم الباركود (اختياري)");
        if (edit != null) etBar.setText(edit.barcode);
        EditText etName = UiKit.input(requireContext(), "اسم الصنف");
        if (edit != null) etName.setText(edit.name);
        EditText etBuy = UiKit.input(requireContext(), "سعر الشراء", InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL);
        etBuy.setText(edit != null ? UiKit.fmtQty(edit.buyPrice) : "0");
        EditText etSell = UiKit.input(requireContext(), "سعر البيع", InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL);
        etSell.setText(edit != null ? UiKit.fmtQty(edit.sellPrice) : "0");
        EditText etQty = UiKit.input(requireContext(), "الكمية الحالية", InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL);
        etQty.setText(edit != null ? UiKit.fmtQty(edit.qty) : "10");
        EditText etMin = UiKit.input(requireContext(), "الحد الأدنى للتنبيه", InputType.TYPE_CLASS_NUMBER);
        etMin.setText(edit != null ? String.valueOf((int) edit.minQty) : "3");

        box.addView(etCode);
        box.addView(etBar);
        box.addView(etName);
        box.addView(etBuy);
        box.addView(etSell);
        box.addView(etQty);
        box.addView(etMin);

        ScrollView sv = new ScrollView(requireContext());
        sv.addView(box);

        new AlertDialog.Builder(requireContext())
                .setTitle(edit == null ? "إضافة صنف جديد للمخزن" : "تعديل الصنف: " + edit.name)
                .setView(sv)
                .setPositiveButton("حفظ سحابياً", (d, w) -> {
                    String name = etName.getText().toString().trim();
                    if (name.isEmpty()) {
                        UiKit.toast(getContext(), "⚠️ أدخل اسم الصنف");
                        return;
                    }
                    String code = etCode.getText().toString().trim();
                    if (code.isEmpty()) code = "PRD-" + (1000 + new Random().nextInt(9000));
                    if (edit == null) {
                        for (Models.Product existing : products) {
                            if (code.equalsIgnoreCase(existing.code)) {
                                UiKit.toast(getContext(), "⚠️ كود الصنف (" + code + ") مستخدم مسبقاً");
                                return;
                            }
                        }
                    }

                    Map<String, Object> m = new HashMap<>();
                    m.put("companyId", session.getCompanyId());
                    m.put("code", code);
                    m.put("barcode", etBar.getText().toString().trim());
                    m.put("name", name);
                    m.put("buyPrice", Math.max(0, parseD(etBuy.getText().toString())));
                    m.put("sellPrice", Math.max(0, parseD(etSell.getText().toString())));
                    m.put("qty", Math.max(0, parseD(etQty.getText().toString())));
                    m.put("minQty", Math.max(0, parseD(etMin.getText().toString())));

                    FirebaseFirestore db = FirebaseFirestore.getInstance();
                    if (edit != null && edit.docId != null) {
                        db.collection("products").document(edit.docId).update(m);
                    } else {
                        db.collection("products").add(m);
                    }
                    UiKit.toast(getContext(), "✓ تم حفظ الصنف وتحديث المخزن");
                })
                .setNegativeButton("إلغاء", null)
                .show();
    }

    private void deleteProduct(Models.Product pr) {
        new AlertDialog.Builder(requireContext())
                .setTitle("حذف الصنف")
                .setMessage("هل أنت متأكد من حذف (" + pr.name + ") من المخزن؟")
                .setPositiveButton("حذف", (d, w) -> {
                    if (pr.docId != null) FirebaseFirestore.getInstance().collection("products").document(pr.docId).delete();
                    UiKit.toast(getContext(), "✓ تم حذف الصنف");
                })
                .setNegativeButton("إلغاء", null)
                .show();
    }

    private void exportInventoryPdf() {
        List<String> lines = new ArrayList<>();
        lines.add("تقرير جرد المخزون • الشركة: " + session.getCompanyId() + " • " + UiKit.today());
        lines.add("-----------------------------------------");
        for (Models.Product pr : products) {
            lines.add("[" + pr.code + "] " + pr.name + " | كمية: " + UiKit.fmtQty(pr.qty) + " | بيع: " + UiKit.fmtMoney(pr.sellPrice));
        }
        UiKit.exportLinesAsPdf(requireContext(), "EIDCO-Inventory-" + UiKit.today() + ".pdf", "تقرير جرد وقيمة المخزون - EIDCO", lines);
    }

    private void shareInventory() {
        UiKit.shareText(requireContext(), "تقرير مخزون EIDCO", "📦 *تقرير المخزون*\n" + tvSummary.getText());
    }

    private double parseD(String s) {
        try { return Double.parseDouble(s.trim()); } catch (Exception e) { return 0; }
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        if (reg != null) reg.remove();
    }
}
