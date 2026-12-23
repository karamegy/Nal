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

public class DocumentsFragment extends Fragment {

    private static final List<String> CATS = Arrays.asList(
            "المستندات الإدارية", "العقود والاتفاقيات", "المستندات المالية",
            "اللوجستيات والأسطول", "المدفوعات والتحويلات البنكية"
    );

    private SessionManager session;
    private final List<ListenerRegistration> regs = new ArrayList<>();
    private List<Models.DocumentNode> docs = new ArrayList<>();
    private List<Models.ClientPayment> payments = new ArrayList<>();
    private List<Models.Client> clients = new ArrayList<>();

    private EditText etSearch;
    private LinearLayout treeBox;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        session = new SessionManager(requireContext());
        LinearLayout root = new LinearLayout(requireContext());
        View page = UiKit.pageScroll(requireContext(), root);

        Button btnAdd = UiKit.button(requireContext(), "➕ إضافة مستند أو تسجيل تحويل مالي", UiKit.C_PRIMARY);
        btnAdd.setOnClickListener(v -> openAddDocDialog());
        root.addView(btnAdd);

        etSearch = UiKit.input(requireContext(), "🔍 بحث في المستندات أو العملاء أو إنستا باي أو المراجع...");
        etSearch.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) { renderTree(); }
            @Override public void afterTextChanged(Editable s) {}
        });
        root.addView(etSearch);

        treeBox = new LinearLayout(requireContext());
        treeBox.setOrientation(LinearLayout.VERTICAL);
        root.addView(treeBox);

        String cid = session.getCompanyId();
        regs.add(FirestoreRepo.listenDocuments(cid, list -> { docs = list; renderTree(); }));
        regs.add(FirestoreRepo.listenPayments(cid, list -> { payments = list; renderTree(); }));
        regs.add(FirestoreRepo.listenClients(cid, list -> clients = list));
        return page;
    }

    private void renderTree() {
        if (!isAdded()) return;
        treeBox.removeAllViews();
        String q = etSearch.getText().toString().trim().toLowerCase();
        String today = UiKit.today();

        for (String cat : CATS) {
            boolean isPay = "المدفوعات والتحويلات البنكية".equals(cat);
            MaterialCardView c = UiKit.card(requireContext());
            LinearLayout b = UiKit.cardBody(requireContext(), c);
            b.addView(UiKit.sectionTitle(requireContext(), (isPay ? "💰 " : "📁 ") + cat));

            int count = 0;
            if (isPay) {
                for (Models.ClientPayment p : payments) {
                    if (!q.isEmpty() && !p.clientName.toLowerCase().contains(q) && !p.method.toLowerCase().contains(q) && !p.ref.toLowerCase().contains(q))
                        continue;
                    count++;
                    LinearLayout row = UiKit.row(requireContext());
                    TextView tv = new TextView(requireContext());
                    tv.setText("💵 " + p.clientName + " • +" + UiKit.fmtMoney(p.amount)
                            + "\n" + p.method + " | مرجع: " + p.ref + " | " + p.date);
                    tv.setTextColor(UiKit.C_TEXT);
                    tv.setTextSize(12f);
                    tv.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

                    Button sh = UiKit.smallButton(requireContext(), "📤", Color.parseColor("#EEF2FF"), UiKit.C_PRIMARY);
                    sh.setOnClickListener(v -> UiKit.shareText(requireContext(), "إيصال سداد EIDCO",
                            "💰 دفعة سداد: " + p.clientName + "\nالمبلغ: " + UiKit.fmtMoney(p.amount) + "\nالطريقة: " + p.method + "\nالمرجع: " + p.ref));
                    Button del = UiKit.smallButton(requireContext(), "🗑️", Color.parseColor("#FFE4E6"), UiKit.C_ROSE);
                    del.setOnClickListener(v -> FirebaseFirestore.getInstance().collection("client_payments").document(p.docId).delete());

                    row.addView(tv);
                    row.addView(sh);
                    row.addView(del);
                    b.addView(row);
                    b.addView(UiKit.divider(requireContext()));
                }
            } else {
                for (Models.DocumentNode d : docs) {
                    if (!cat.equals(d.category)) continue;
                    if (!q.isEmpty() && !d.title.toLowerCase().contains(q) && !d.clientName.toLowerCase().contains(q) && !d.tag.toLowerCase().contains(q))
                        continue;
                    count++;
                    boolean expired = !d.expiryDate.isEmpty() && !"غير محدد".equals(d.expiryDate) && d.expiryDate.compareTo(today) < 0;
                    LinearLayout row = UiKit.row(requireContext());
                    TextView tv = new TextView(requireContext());
                    tv.setText("📄 " + d.title + (d.clientName.isEmpty() ? "" : " (" + d.clientName + ")")
                            + "\n[" + d.tag + "] استحقاق: " + d.expiryDate + (expired ? " ⚠️ منتهي!" : ""));
                    tv.setTextColor(expired ? UiKit.C_ROSE : UiKit.C_TEXT);
                    tv.setTextSize(12f);
                    tv.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

                    Button del = UiKit.smallButton(requireContext(), "🗑️", Color.parseColor("#FFE4E6"), UiKit.C_ROSE);
                    del.setOnClickListener(v -> FirebaseFirestore.getInstance().collection("documents_tree").document(d.docId).delete());
                    row.addView(tv);
                    row.addView(del);
                    b.addView(row);
                    b.addView(UiKit.divider(requireContext()));
                }
            }
            if (count == 0) {
                TextView emp = new TextView(requireContext());
                emp.setText("لا توجد سجلات داخل هذا القسم.");
                emp.setTextColor(UiKit.C_MUTED);
                emp.setTextSize(11f);
                b.addView(emp);
            }
            treeBox.addView(c);
        }
    }

    private void openAddDocDialog() {
        LinearLayout box = new LinearLayout(requireContext());
        box.setOrientation(LinearLayout.VERTICAL);
        int p = UiKit.dp(requireContext(), 16);
        box.setPadding(p, p, p, p);

        Spinner spCat = UiKit.spinner(requireContext(), CATS);
        List<String> cNames = new ArrayList<>();
        cNames.add("-- عام (بدون عميل) --");
        for (Models.Client c : clients) cNames.add(c.name);
        Spinner spClient = UiKit.spinner(requireContext(), cNames);

        EditText etTitle = UiKit.input(requireContext(), "عنوان المستند / البيان");
        EditText etExp = UiKit.input(requireContext(), "تاريخ الاستحقاق (YYYY-MM-DD)");
        Spinner spTag = UiKit.spinner(requireContext(), Arrays.asList("عادي", "مهم", "سري للغاية"));

        LinearLayout payBox = new LinearLayout(requireContext());
        payBox.setOrientation(LinearLayout.VERTICAL);
        payBox.setVisibility(View.GONE);
        EditText etAmt = UiKit.input(requireContext(), "المبلغ المدفوع (ج.م)", InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL);
        Spinner spMethod = UiKit.spinner(requireContext(), Arrays.asList("كاش", "تحويل بنكي", "انستا باي", "محفظة إلكترونية", "شيك بنكي"));
        EditText etRef = UiKit.input(requireContext(), "رقم المرجع / IPN / الإيصال");
        payBox.addView(etAmt);
        payBox.addView(spMethod);
        payBox.addView(etRef);

        spCat.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override public void onItemSelected(AdapterView<?> parent, View view, int pos, long id) {
                payBox.setVisibility("المدفوعات والتحويلات البنكية".equals(CATS.get(pos)) ? View.VISIBLE : View.GONE);
            }
            @Override public void onNothingSelected(AdapterView<?> parent) {}
        });

        box.addView(spCat);
        box.addView(spClient);
        box.addView(etTitle);
        box.addView(etExp);
        box.addView(spTag);
        box.addView(payBox);

        android.widget.ScrollView sv = new android.widget.ScrollView(requireContext());
        sv.addView(box);

        new AlertDialog.Builder(requireContext())
                .setTitle("إضافة مستند أو تحويل مالي")
                .setView(sv)
                .setPositiveButton("حفظ سحابياً", (d, w) -> {
                    String cat = spCat.getSelectedItem().toString();
                    int cIdx = spClient.getSelectedItemPosition();
                    String cName = cIdx > 0 ? clients.get(cIdx - 1).name : "";
                    String cId = cIdx > 0 ? clients.get(cIdx - 1).docId : "";
                    String today = UiKit.today();
                    FirebaseFirestore db = FirebaseFirestore.getInstance();

                    if ("المدفوعات والتحويلات البنكية".equals(cat)) {
                        double amt;
                        try { amt = Double.parseDouble(etAmt.getText().toString().trim()); } catch (Exception e) { amt = 0; }
                        if (amt <= 0 || cName.isEmpty()) {
                            UiKit.toast(requireContext(), "⚠️ اختر العميل وأدخل مبلغاً صحيحاً");
                            return;
                        }
                        String payId = "PAY-" + (1000 + new Random().nextInt(9000));
                        String method = spMethod.getSelectedItem().toString();
                        Map<String, Object> pm = new HashMap<>();
                        pm.put("companyId", session.getCompanyId());
                        pm.put("id", payId);
                        pm.put("clientId", cId);
                        pm.put("clientName", cName);
                        pm.put("amount", amt);
                        pm.put("method", method);
                        pm.put("ref", etRef.getText().toString().trim());
                        pm.put("date", today);
                        db.collection("client_payments").add(pm);

                        Map<String, Object> tx = new HashMap<>();
                        tx.put("companyId", session.getCompanyId());
                        tx.put("paymentId", payId);
                        tx.put("type", "إيراد");
                        tx.put("amount", amt);
                        tx.put("desc", "تحصيل دفعة (" + method + ") من العميل " + cName);
                        tx.put("date", today);
                        db.collection("transactions").add(tx);
                        UiKit.toast(requireContext(), "✓ تم تسجيل الدفعة وإضافتها للخزنة");
                    } else {
                        String title = etTitle.getText().toString().trim();
                        if (title.isEmpty()) title = cat + (cName.isEmpty() ? "" : " - " + cName);
                        Map<String, Object> m = new HashMap<>();
                        m.put("companyId", session.getCompanyId());
                        m.put("category", cat);
                        m.put("title", title);
                        m.put("clientId", cId);
                        m.put("clientName", cName);
                        String exp = etExp.getText().toString().trim();
                        m.put("expiryDate", exp.isEmpty() ? "غير محدد" : exp);
                        m.put("tag", spTag.getSelectedItem().toString());
                        m.put("date", today);
                        m.put("admin", session.getAdminName());
                        db.collection("documents_tree").add(m);
                        UiKit.toast(requireContext(), "✓ تم حفظ المستند في الأرشيف");
                    }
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
