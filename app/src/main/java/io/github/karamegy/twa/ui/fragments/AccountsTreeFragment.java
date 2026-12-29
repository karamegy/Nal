package io.github.karamegy.twa.ui.fragments;

import android.app.AlertDialog;
import android.graphics.Color;
import android.graphics.Typeface;
import android.os.Bundle;
import android.text.InputType;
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
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;

import io.github.karamegy.twa.core.SessionManager;
import io.github.karamegy.twa.core.UiKit;
import io.github.karamegy.twa.data.FirestoreRepo;
import io.github.karamegy.twa.data.Models;

public class AccountsTreeFragment extends Fragment {

    private static final List<String> CATEGORIES = Arrays.asList(
            "الأصول الثابتة", "الأصول المتداولة", "حسابات العملاء والشركات",
            "المصروفات العمومية والادارية", "المصروفات البيعية", "مصروفات صناعية (تشغيلية)",
            "الارصدة الدائنة", "الارصدة المدينة", "المخازن", "مبيعات"
    );

    private static final List<String> ADDABLE_CATEGORIES = Arrays.asList(
            "الأصول الثابتة", "الأصول المتداولة",
            "المصروفات العمومية والادارية", "المصروفات البيعية", "مصروفات صناعية (تشغيلية)",
            "الارصدة الدائنة", "الارصدة المدينة", "المخازن", "مبيعات"
    );

    private SessionManager session;
    private final List<ListenerRegistration> regs = new ArrayList<>();
    private List<Models.AccountTreeNode> nodes = new ArrayList<>();
    private List<Models.Client> clients = new ArrayList<>();
    private LinearLayout foldersBox;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        session = new SessionManager(requireContext());
        LinearLayout root = new LinearLayout(requireContext());
        View page = UiKit.pageScroll(requireContext(), root);

        LinearLayout topRow = UiKit.row(requireContext());
        Button btnAdd = UiKit.button(requireContext(), "➕ إضافة حساب للشجرة", UiKit.C_PRIMARY);
        btnAdd.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        btnAdd.setOnClickListener(v -> openAddNodeDialog());

        Button btnSeed = UiKit.smallButton(requireContext(), "📥 استيراد افتراضي", Color.parseColor("#EEF2FF"), UiKit.C_PRIMARY);
        btnSeed.setOnClickListener(v -> seedDefaults());
        topRow.addView(btnAdd);
        topRow.addView(btnSeed);
        root.addView(topRow);

        foldersBox = new LinearLayout(requireContext());
        foldersBox.setOrientation(LinearLayout.VERTICAL);
        root.addView(foldersBox);

        String cid = session.getCompanyId();
        regs.add(FirestoreRepo.listenAccountsTree(cid, list -> { nodes = list; renderFolders(); }));
        regs.add(FirestoreRepo.listenClients(cid, list -> { clients = list; renderFolders(); }));

        return page;
    }

    private void renderFolders() {
        if (!isAdded() || getContext() == null) return;
        foldersBox.removeAllViews();
        for (String cat : CATEGORIES) {
            boolean isClients = "حسابات العملاء والشركات".equals(cat);
            int count = 0;
            if (isClients) count = clients.size();
            else {
                for (Models.AccountTreeNode n : nodes) if (cat.equals(n.category)) count++;
            }

            MaterialCardView c = UiKit.card(requireContext());
            LinearLayout b = UiKit.cardBody(requireContext(), c);
            LinearLayout r = UiKit.row(requireContext());
            TextView tv = new TextView(requireContext());
            tv.setText((isClients ? "👥 " : "📁 ") + cat);
            tv.setTextColor(UiKit.C_TEXT);
            tv.setTextSize(14f);
            tv.setTypeface(null, Typeface.BOLD);
            tv.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            r.addView(tv);
            r.addView(UiKit.badge(requireContext(), count + " عنصر", Color.parseColor("#EEF2FF"), UiKit.C_PRIMARY));
            b.addView(r);
            c.setOnClickListener(v -> openFolderDialog(cat));
            foldersBox.addView(c);
        }
    }

    private void openFolderDialog(String cat) {
        LinearLayout box = new LinearLayout(requireContext());
        box.setOrientation(LinearLayout.VERTICAL);
        int p = UiKit.dp(requireContext(), 14);
        box.setPadding(p, p, p, p);

        if ("حسابات العملاء والشركات".equals(cat)) {
            for (Models.Client cl : clients) {
                TextView tv = new TextView(requireContext());
                tv.setText("• " + cl.name + " | 📞 " + (cl.phone.isEmpty() ? "---" : cl.phone) + " | " + cl.address);
                tv.setTextColor(UiKit.C_TEXT);
                tv.setPadding(0, UiKit.dp(requireContext(), 6), 0, UiKit.dp(requireContext(), 6));
                box.addView(tv);
                box.addView(UiKit.divider(requireContext()));
            }
            if (clients.isEmpty()) box.addView(UiKit.label(requireContext(), "لا يوجد عملاء مسجلون."));
        } else {
            int c = 0;
            for (Models.AccountTreeNode n : nodes) {
                if (!cat.equals(n.category)) continue;
                c++;
                LinearLayout row = UiKit.row(requireContext());
                View div = UiKit.divider(requireContext());
                TextView tv = new TextView(requireContext());
                tv.setText("[" + n.code + "] " + n.title + "\nالمبلغ: " + UiKit.fmtMoney(n.amount)
                        + (n.clientName.isEmpty() ? "" : " | العميل: " + n.clientName)
                        + (n.notes.isEmpty() ? "" : "\n" + n.notes));
                tv.setTextColor(UiKit.C_TEXT);
                tv.setTextSize(12f);
                tv.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
                Button del = UiKit.smallButton(requireContext(), "🗑️", Color.parseColor("#FFE4E6"), UiKit.C_ROSE);
                del.setOnClickListener(v -> {
                    if (n.docId == null) return;
                    new AlertDialog.Builder(requireContext())
                            .setTitle("حذف الحساب")
                            .setMessage("هل تريد حذف الحساب (" + n.title + ")؟")
                            .setPositiveButton("حذف", (dd, ww) -> {
                                FirebaseFirestore.getInstance().collection("accounts_tree").document(n.docId).delete();
                                box.removeView(row);
                                box.removeView(div);
                                UiKit.toast(getContext(), "✓ تم حذف الحساب");
                            })
                            .setNegativeButton("إلغاء", null)
                            .show();
                });
                row.addView(tv);
                row.addView(del);
                box.addView(row);
                box.addView(div);
            }
            if (c == 0) box.addView(UiKit.label(requireContext(), "لا توجد حسابات داخل هذا المجلد حالياً."));
        }

        ScrollView sv = new ScrollView(requireContext());
        sv.addView(box);
        new AlertDialog.Builder(requireContext())
                .setTitle("مجلد: " + cat)
                .setView(sv)
                .setPositiveButton("إغلاق", null)
                .show();
    }

    private void openAddNodeDialog() {
        LinearLayout box = new LinearLayout(requireContext());
        box.setOrientation(LinearLayout.VERTICAL);
        int p = UiKit.dp(requireContext(), 16);
        box.setPadding(p, p, p, p);

        Spinner spCat = UiKit.spinner(requireContext(), ADDABLE_CATEGORIES);
        EditText etTitle = UiKit.input(requireContext(), "اسم الحساب أو البيان");
        EditText etCode = UiKit.input(requireContext(), "الكود المحاسبي (مثال 100101)");
        EditText etAmt = UiKit.input(requireContext(), "المبلغ (ج.م)", InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL);
        EditText etNotes = UiKit.input(requireContext(), "ملاحظات / تفاصيل إضافية");

        box.addView(spCat);
        box.addView(etTitle);
        box.addView(etCode);
        box.addView(etAmt);
        box.addView(etNotes);

        ScrollView sv = new ScrollView(requireContext());
        sv.addView(box);

        new AlertDialog.Builder(requireContext())
                .setTitle("إضافة حساب جديد للشجرة")
                .setView(sv)
                .setPositiveButton("حفظ سحابياً", (d, w) -> {
                    String title = etTitle.getText().toString().trim();
                    if (title.isEmpty()) {
                        UiKit.toast(getContext(), "⚠️ أدخل اسم الحساب أو البيان");
                        return;
                    }
                    double amt;
                    try { amt = Double.parseDouble(etAmt.getText().toString().trim()); } catch (Exception e) { amt = 0; }
                    String code = etCode.getText().toString().trim();
                    if (code.isEmpty()) code = "ACC-" + (1000 + new Random().nextInt(9000));

                    Map<String, Object> m = new HashMap<>();
                    m.put("companyId", session.getCompanyId());
                    m.put("category", spCat.getSelectedItem().toString());
                    m.put("title", title);
                    m.put("code", code);
                    m.put("amount", amt);
                    m.put("notes", etNotes.getText().toString().trim());
                    m.put("date", UiKit.today());
                    m.put("admin", session.getAdminName());
                    FirebaseFirestore.getInstance().collection("accounts_tree").add(m);
                    UiKit.toast(getContext(), "✓ تم حفظ الحساب في الشجرة");
                })
                .setNegativeButton("إلغاء", null)
                .show();
    }

    private void seedDefaults() {
        String[][] defs = {
                {"الأصول الثابتة", "الأصول الثابتة الرئيسية", "1001"},
                {"الأصول الثابتة", "اراضي ومباني", "100101"},
                {"الأصول المتداولة", "النقدية بالخزينة والبنوك", "10021"},
                {"المصروفات العمومية والادارية", "اجور ومرتبات", "20001"},
                {"المصروفات العمومية والادارية", "كهرباء ومياه", "20014"},
                {"المصروفات البيعية", "عمولات ونولون شحن", "30009"},
                {"مصروفات صناعية (تشغيلية)", "ايجار مصنع ومعدات", "40011"},
                {"المخازن", "مخزن خامات وبضاعة", "6001"},
                {"مبيعات", "مبيعات عامة وإيرادات", "7001"}
        };
        Set<String> existingCodes = new HashSet<>();
        for (Models.AccountTreeNode n : nodes) {
            if (n.code != null) existingCodes.add(n.code.trim());
        }
        FirebaseFirestore db = FirebaseFirestore.getInstance();
        int added = 0;
        for (String[] row : defs) {
            if (existingCodes.contains(row[2])) continue;
            Map<String, Object> m = new HashMap<>();
            m.put("companyId", session.getCompanyId());
            m.put("category", row[0]);
            m.put("title", row[1]);
            m.put("code", row[2]);
            m.put("amount", 0);
            m.put("date", UiKit.today());
            m.put("admin", session.getAdminName());
            db.collection("accounts_tree").add(m);
            added++;
        }
        UiKit.toast(getContext(), added > 0
                ? "✓ تم استيراد " + added + " حساب افتراضي بنجاح"
                : "✓ شجرة الحسابات الافتراضية موجودة بالفعل");
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        for (ListenerRegistration r : regs) r.remove();
        regs.clear();
    }
}
