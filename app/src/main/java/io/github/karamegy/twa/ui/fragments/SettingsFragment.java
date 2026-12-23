package io.github.karamegy.twa.ui.fragments;

import android.app.AlertDialog;
import android.content.Intent;
import android.graphics.Color;
import android.net.Uri;
import android.os.Bundle;
import android.text.InputType;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;

import com.google.android.material.card.MaterialCardView;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.SetOptions;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;

import io.github.karamegy.twa.core.SessionManager;
import io.github.karamegy.twa.core.UiKit;
import io.github.karamegy.twa.data.FirestoreRepo;
import io.github.karamegy.twa.data.Models;
import io.github.karamegy.twa.ui.MainActivity;

public class SettingsFragment extends Fragment {

    private SessionManager session;
    private EditText etEtaId, etEtaSecret, etGmail;
    private ActivityResultLauncher<String[]> jsonPicker;

    @Override
    public void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        jsonPicker = registerForActivityResult(new ActivityResultContracts.OpenDocument(), this::handleJsonUri);
    }

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        session = new SessionManager(requireContext());
        LinearLayout root = new LinearLayout(requireContext());
        View page = UiKit.pageScroll(requireContext(), root);

        // 1. ETA Settings
        MaterialCardView c1 = UiKit.card(requireContext());
        LinearLayout b1 = UiKit.cardBody(requireContext(), c1);
        b1.addView(UiKit.sectionTitle(requireContext(), "🏛️ إعدادات الربط مع مصلحة الضرائب المصرية (ETA)"));
        etEtaId = UiKit.input(requireContext(), "ETA Client ID");
        etEtaSecret = UiKit.input(requireContext(), "ETA Client Secret", InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
        Button btnSaveEta = UiKit.button(requireContext(), "💾 حفظ مفاتيح الضرائب سحابياً", UiKit.C_PRIMARY);
        btnSaveEta.setOnClickListener(v -> saveEta());
        b1.addView(etEtaId);
        b1.addView(etEtaSecret);
        b1.addView(btnSaveEta);
        root.addView(c1);

        // 2. Backup & Restore
        MaterialCardView c2 = UiKit.card(requireContext());
        LinearLayout b2 = UiKit.cardBody(requireContext(), c2);
        b2.addView(UiKit.sectionTitle(requireContext(), "☁️ النسخ الاحتياطي والاستعادة (JSON)"));
        etGmail = UiKit.input(requireContext(), "بريد الشركة (Gmail)", InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS);
        etGmail.setText(session.getCompanyGmail());
        Button btnSaveGmail = UiKit.button(requireContext(), "📧 حفظ بريد Gmail", Color.parseColor("#334155"));
        btnSaveGmail.setOnClickListener(v -> {
            session.setCompanyGmail(etGmail.getText().toString().trim());
            UiKit.toast(requireContext(), "✓ تم حفظ بريد Gmail");
        });

        Button btnExport = UiKit.button(requireContext(), "⬇️ تصدير وحفظ نسخة احتياطية كاملة (JSON)", UiKit.C_PRIMARY);
        btnExport.setOnClickListener(v -> {
            UiKit.toast(requireContext(), "⏳ جاري تجميع كافة بيانات الحساب من Firebase...");
            FirestoreRepo.exportCompanyBackupJson(session.getCompanyId(), session.getAdminName(), json -> {
                if (isAdded()) {
                    UiKit.saveJsonFile(requireContext(), "EIDCO_Backup_" + session.getCompanyId() + "_" + UiKit.today() + ".json", json);
                }
            });
        });

        Button btnImport = UiKit.button(requireContext(), "⬆️ استيراد ورفع ملف نسخة احتياطية (.json)", UiKit.C_EMERALD);
        btnImport.setOnClickListener(v -> jsonPicker.launch(new String[]{"application/json", "text/plain", "*/*"}));

        b2.addView(etGmail);
        b2.addView(btnSaveGmail);
        b2.addView(btnExport);
        b2.addView(btnImport);
        root.addView(c2);

        // 3. Danger Zone: Factory Reset
        MaterialCardView c3 = UiKit.card(requireContext(), UiKit.C_WHITE, UiKit.C_ROSE);
        LinearLayout b3 = UiKit.cardBody(requireContext(), c3);
        b3.addView(UiKit.sectionTitle(requireContext(), "⚠️ منطقة الخطر (إعادة ضبط المصنع)"));
        Button btnReset = UiKit.button(requireContext(), "🗑️ تصفير ومسح بيانات الحساب المعزول نهائياً", UiKit.C_ROSE);
        btnReset.setOnClickListener(v -> confirmReset());
        b3.addView(btnReset);
        root.addView(c3);

        loadEtaSettings();
        return page;
    }

    private void loadEtaSettings() {
        FirebaseFirestore.getInstance().collection("settings")
                .whereEqualTo("companyId", session.getCompanyId()).limit(1).get()
                .addOnSuccessListener(snap -> {
                    if (!isAdded() || snap.isEmpty()) return;
                    Map<String, Object> m = snap.getDocuments().get(0).getData();
                    etEtaId.setText(Models.str(m, "etaClientId", ""));
                    etEtaSecret.setText(Models.str(m, "etaClientSecret", ""));
                });
    }

    private void saveEta() {
        String id = etEtaId.getText().toString().trim();
        String sec = etEtaSecret.getText().toString().trim();
        if (id.isEmpty() || sec.isEmpty()) {
            UiKit.toast(requireContext(), "⚠️ أدخل Client ID و Client Secret");
            return;
        }
        Map<String, Object> m = new HashMap<>();
        m.put("companyId", session.getCompanyId());
        m.put("etaClientId", id);
        m.put("etaClientSecret", sec);
        m.put("updatedAt", UiKit.today());
        FirebaseFirestore.getInstance().collection("settings")
                .document(session.getCompanyId() + "_eta").set(m, SetOptions.merge())
                .addOnSuccessListener(v -> UiKit.toast(requireContext(), "✓ تم حفظ مفاتيح الضرائب سحابياً"));
    }

    private void handleJsonUri(@Nullable Uri uri) {
        if (uri == null) return;
        try (InputStream is = requireContext().getContentResolver().openInputStream(uri);
             BufferedReader br = new BufferedReader(new InputStreamReader(is, StandardCharsets.UTF_8))) {
            StringBuilder sb = new StringBuilder();
            String line;
            while ((line = br.readLine()) != null) sb.append(line);
            FirestoreRepo.importCompanyBackupJson(session.getCompanyId(), sb.toString(), (ok, msg) -> {
                if (isAdded()) UiKit.toast(requireContext(), msg);
            });
        } catch (Exception e) {
            UiKit.toast(requireContext(), "خطأ قراءة الملف: " + e.getMessage());
        }
    }

    private void confirmReset() {
        new AlertDialog.Builder(requireContext())
                .setTitle("تحذير شديد: إعادة ضبط المصنع")
                .setMessage("هل أنت متأكد من مسح كافة بيانات الحساب (" + session.getCompanyId() + ") من السحابة؟")
                .setPositiveButton("نعم، امسح الكل", (d, w) -> FirestoreRepo.factoryResetCompany(session.getCompanyId(), (ok, msg) -> {
                    if (isAdded()) {
                        UiKit.toast(requireContext(), msg);
                        if (getActivity() instanceof MainActivity) ((MainActivity) getActivity()).lockAndExit();
                    }
                }))
                .setNegativeButton("إلغاء", null)
                .show();
    }
}
