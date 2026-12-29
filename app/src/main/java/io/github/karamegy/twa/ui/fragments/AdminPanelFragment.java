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
import com.google.firebase.firestore.SetOptions;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import io.github.karamegy.twa.core.SessionManager;
import io.github.karamegy.twa.core.UiKit;
import io.github.karamegy.twa.data.FirestoreRepo;
import io.github.karamegy.twa.data.Models;

public class AdminPanelFragment extends Fragment {

    private static final List<String> ROLES = Arrays.asList(
            "مدير نظام رئيسي", "محاسب أول", "مسؤول مخزن", "مشرف أسطول"
    );

    private final List<ListenerRegistration> regs = new ArrayList<>();
    private List<Models.Account> accounts = new ArrayList<>();
    private List<Models.ComplaintItem> complaints = new ArrayList<>();

    private TextView tvAccCount, tvCompCount;
    private LinearLayout accListBox, compListBox;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        SessionManager session = new SessionManager(requireContext());
        LinearLayout root = new LinearLayout(requireContext());
        View page = UiKit.pageScroll(requireContext(), root);

        if (!session.isFounder()) {
            MaterialCardView deny = UiKit.card(requireContext(), UiKit.C_WHITE, UiKit.C_ROSE);
            LinearLayout db = UiKit.cardBody(requireContext(), deny);
            db.addView(UiKit.sectionTitle(requireContext(), "🔒 صلاحية مقتصرة على المدير المؤسس فقط"));
            root.addView(deny);
            return page;
        }

        LinearLayout topBtns = UiKit.row(requireContext());
        Button btnAdd = UiKit.button(requireContext(), "➕ إضافة حساب / شركة جديدة", UiKit.C_PRIMARY);
        btnAdd.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        btnAdd.setOnClickListener(v -> openAccountDialog(null));
        Button btnExport = UiKit.smallButton(requireContext(), "⬇️ JSON", UiKit.C_EMERALD, Color.WHITE);
        btnExport.setOnClickListener(v -> exportAccountsJson());
        topBtns.addView(btnAdd);
        topBtns.addView(btnExport);
        root.addView(topBtns);

        tvAccCount = new TextView(requireContext());
        tvCompCount = new TextView(requireContext());
        root.addView(UiKit.kpiCard(requireContext(), "👥 إجمالي الحسابات والشركات المسجلة", tvAccCount, UiKit.C_PRIMARY));
        root.addView(UiKit.kpiCard(requireContext(), "⚠️ البلاغات والشكاوى الواردة", tvCompCount, UiKit.C_AMBER));

        MaterialCardView c1 = UiKit.card(requireContext());
        LinearLayout b1 = UiKit.cardBody(requireContext(), c1);
        b1.addView(UiKit.sectionTitle(requireContext(), "🛡️ إدارة كافة الحسابات والصلاحيات (المدير المؤسس)"));
        accListBox = new LinearLayout(requireContext());
        accListBox.setOrientation(LinearLayout.VERTICAL);
        b1.addView(accListBox);
        root.addView(c1);

        MaterialCardView c2 = UiKit.card(requireContext());
        LinearLayout b2 = UiKit.cardBody(requireContext(), c2);
        b2.addView(UiKit.sectionTitle(requireContext(), "🚨 الشكاوى والبلاغات (messages)"));
        compListBox = new LinearLayout(requireContext());
        compListBox.setOrientation(LinearLayout.VERTICAL);
        b2.addView(compListBox);
        root.addView(c2);

        regs.add(FirestoreRepo.listenAllAccounts(list -> { accounts = list; renderAccounts(); }));
        regs.add(FirestoreRepo.listenComplaints(list -> { complaints = list; renderComplaints(); }));
        return page;
    }

    private boolean isProtectedFounder(Models.Account acc) {
        return SessionManager.FOUNDER_COMPANY.equals(acc.docId)
                || SessionManager.FOUNDER_COMPANY.equals(acc.companyId)
                || SessionManager.FOUNDER_EMAIL.equalsIgnoreCase(acc.email);
    }

    private void renderAccounts() {
        if (!isAdded() || getContext() == null) return;
        int active = 0;
        for (Models.Account a : accounts) if (!a.isBanned) active++;
        tvAccCount.setText(accounts.size() + " حساب (" + active + " نشط)");

        accListBox.removeAllViews();
        for (Models.Account acc : accounts) {
            boolean isFounderAcc = isProtectedFounder(acc);
            LinearLayout top = UiKit.row(requireContext());
            TextView tv = new TextView(requireContext());
            tv.setText(acc.name + " • " + acc.role + "\nID: " + acc.companyId + " | PIN: ••••");
            tv.setTextColor(UiKit.C_TEXT);
            tv.setTextSize(12f);
            tv.setTypeface(null, Typeface.BOLD);
            tv.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            top.addView(tv);
            top.addView(UiKit.badge(requireContext(),
                    acc.isBanned ? "محظور ⛔" : "نشط ✓",
                    acc.isBanned ? Color.parseColor("#FFE4E6") : Color.parseColor("#D1FAE5"),
                    acc.isBanned ? UiKit.C_ROSE : UiKit.C_EMERALD));
            accListBox.addView(top);

            LinearLayout acts = UiKit.row(requireContext());
            if (!isFounderAcc) {
                Button bBan = UiKit.smallButton(requireContext(), acc.isBanned ? "🔓 فك الحظر" : "🚫 حظر",
                        acc.isBanned ? Color.parseColor("#D1FAE5") : Color.parseColor("#FEF3C7"),
                        acc.isBanned ? UiKit.C_EMERALD : Color.parseColor("#B45309"));
                bBan.setOnClickListener(v -> confirmToggleBan(acc));
                acts.addView(bBan);
            }
            Button bEdit = UiKit.smallButton(requireContext(), "✏️ تعديل", Color.parseColor("#EEF2FF"), UiKit.C_PRIMARY);
            bEdit.setOnClickListener(v -> openAccountDialog(acc));
            acts.addView(bEdit);

            if (!isFounderAcc) {
                Button bDel = UiKit.smallButton(requireContext(), "🗑️ حذف", Color.parseColor("#FFE4E6"), UiKit.C_ROSE);
                bDel.setOnClickListener(v -> confirmDeleteAccount(acc));
                acts.addView(bDel);
            }
            accListBox.addView(acts);
            accListBox.addView(UiKit.divider(requireContext()));
        }
    }

    private void confirmToggleBan(Models.Account acc) {
        if (acc.docId == null) return;
        String action = acc.isBanned ? "فك الحظر عن" : "حظر";
        new AlertDialog.Builder(requireContext())
                .setTitle("تأكيد " + action + " الحساب")
                .setMessage("هل تريد " + action + " الحساب (" + acc.name + ")؟")
                .setPositiveButton("تأكيد", (d, w) -> {
                    Map<String, Object> u = new HashMap<>();
                    u.put("isBanned", !acc.isBanned);
                    FirebaseFirestore.getInstance().collection("accounts").document(acc.docId).update(u);
                    UiKit.toast(getContext(), acc.isBanned ? "✓ تم فك الحظر" : "✓ تم حظر الحساب");
                })
                .setNegativeButton("إلغاء", null)
                .show();
    }

    private void confirmDeleteAccount(Models.Account acc) {
        if (acc.docId == null) return;
        new AlertDialog.Builder(requireContext())
                .setTitle("تأكيد حذف الحساب")
                .setMessage("هل أنت متأكد من حذف الحساب (" + acc.name + ") نهائياً؟")
                .setPositiveButton("حذف نهائي", (d, w) -> {
                    FirebaseFirestore.getInstance().collection("accounts").document(acc.docId).delete();
                    UiKit.toast(getContext(), "✓ تم حذف الحساب");
                })
                .setNegativeButton("إلغاء", null)
                .show();
    }

    private void renderComplaints() {
        if (!isAdded() || getContext() == null) return;
        tvCompCount.setText(complaints.size() + " بلاغ نشط");
        compListBox.removeAllViews();
        if (complaints.isEmpty()) {
            compListBox.addView(UiKit.label(requireContext(), "لا توجد شكاوى أو بلاغات مسجلة حالياً."));
            return;
        }
        for (Models.ComplaintItem cp : complaints) {
            TextView tv = new TextView(requireContext());
            tv.setText("👤 " + cp.senderName + " (" + cp.contactInfo + ")\n" + cp.message + "\n📅 " + cp.date);
            tv.setTextColor(UiKit.C_TEXT);
            tv.setTextSize(12f);
            compListBox.addView(tv);

            LinearLayout acts = UiKit.row(requireContext());
            Button bSolve = UiKit.smallButton(requireContext(), "✅ تم الحل وإغلاق", Color.parseColor("#D1FAE5"), UiKit.C_EMERALD);
            bSolve.setOnClickListener(v -> {
                if (cp.docId == null) return;
                new AlertDialog.Builder(requireContext())
                        .setTitle("إغلاق البلاغ")
                        .setMessage("هل تم حل شكوى (" + cp.senderName + ") وإغلاقها؟")
                        .setPositiveButton("نعم، إغلاق", (d, w) -> {
                            FirebaseFirestore.getInstance().collection("messages").document(cp.docId).delete();
                            UiKit.toast(getContext(), "✓ تم إغلاق البلاغ");
                        })
                        .setNegativeButton("إلغاء", null)
                        .show();
            });
            acts.addView(bSolve);
            compListBox.addView(acts);
            compListBox.addView(UiKit.divider(requireContext()));
        }
    }

    private void openAccountDialog(@Nullable Models.Account edit) {
        LinearLayout box = new LinearLayout(requireContext());
        box.setOrientation(LinearLayout.VERTICAL);
        int p = UiKit.dp(requireContext(), 16);
        box.setPadding(p, p, p, p);

        EditText etName = UiKit.input(requireContext(), "اسم المسؤول الكامل");
        EditText etCid = UiKit.input(requireContext(), "معرف الشركة (Company ID)");
        EditText etPin = UiKit.input(requireContext(), "الرقم السري PIN (4 أرقام على الأقل)", InputType.TYPE_CLASS_NUMBER);
        Spinner spRole = UiKit.spinner(requireContext(), ROLES);

        etName.setText(edit != null ? edit.name : "");
        etCid.setText(edit != null ? edit.companyId : SessionManager.FOUNDER_COMPANY);
        etPin.setText(edit != null ? edit.pin : "1234");
        if (edit != null) {
            int roleIdx = ROLES.indexOf(edit.role);
            if (roleIdx >= 0) spRole.setSelection(roleIdx);
        } else {
            spRole.setSelection(1); // محاسب أول افتراضياً للحسابات الجديدة
        }

        box.addView(etName); box.addView(etCid); box.addView(etPin); box.addView(spRole);
        ScrollView sv = new ScrollView(requireContext());
        sv.addView(box);

        new AlertDialog.Builder(requireContext())
                .setTitle(edit == null ? "إضافة حساب سحابي" : "تعديل حساب: " + edit.name)
                .setView(sv)
                .setPositiveButton("حفظ بالسحابة", (d, w) -> {
                    String n = etName.getText().toString().trim();
                    String cid = etCid.getText().toString().trim();
                    String pin = etPin.getText().toString().trim();
                    if (n.isEmpty() || cid.isEmpty() || pin.length() < 4) {
                        UiKit.toast(getContext(), "⚠️ أكمل الاسم ومعرف الشركة ورقم PIN (4 أرقام على الأقل)");
                        return;
                    }
                    String docId = edit != null ? edit.docId : cid + "_" + n.replaceAll("[^a-zA-Z0-9\u0600-\u06FF]", "_");
                    Map<String, Object> m = new HashMap<>();
                    m.put("name", n);
                    m.put("companyId", cid);
                    m.put("pin", pin);
                    m.put("role", spRole.getSelectedItem().toString());
                    m.put("isBanned", edit != null && edit.isBanned);
                    if (edit == null) m.put("date", UiKit.today());
                    FirebaseFirestore.getInstance().collection("accounts").document(docId).set(m, SetOptions.merge());
                    UiKit.toast(getContext(), "✓ تم حفظ الحساب");
                })
                .setNegativeButton("إلغاء", null)
                .show();
    }

    private void exportAccountsJson() {
        try {
            JSONArray arr = new JSONArray();
            for (Models.Account a : accounts) {
                JSONObject o = new JSONObject();
                o.put("name", a.name);
                o.put("role", a.role);
                o.put("companyId", a.companyId);
                o.put("isBanned", a.isBanned);
                arr.put(o);
            }
            UiKit.saveJsonFile(requireContext(), "EIDCO_Accounts_" + UiKit.today() + ".json", arr.toString(2));
        } catch (Exception ignored) {}
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        for (ListenerRegistration r : regs) r.remove();
        regs.clear();
    }
}
