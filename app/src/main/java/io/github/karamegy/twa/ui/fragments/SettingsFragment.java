package io.github.karamegy.twa.ui.fragments;

import android.app.AlertDialog;
import android.content.ActivityNotFoundException;
import android.net.Uri;
import android.os.Bundle;
import android.text.InputType;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.graphics.Color;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;

import com.google.android.material.card.MaterialCardView;
import com.google.firebase.firestore.DocumentSnapshot;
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
        boolean isAdmin = session.isSystemAdmin();

        // 1. ETA Settings
        MaterialCardView c1 = UiKit.card(requireContext());
        LinearLayout b1 = UiKit.cardBody(requireContext(), c1);
        b1.addView(UiKit.sectionTitle(requireContext(), "🏛️ إعدادات الربط مع مصلحة الضرائب المصرية (ETA)"));
        if (isAdmin) {
            etEtaId = UiKit.input(requireContext(), "ETA Client ID");
            etEtaSecret = UiKit.input(requireContext(), "ETA Client Secret", InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
            Button btnSaveEta = UiKit.button(requireContext(), "💾 حفظ مفاتيح الضرائب سحابياً", UiKit.C_PRIMARY);
            btnSaveEta.setOnClickListener(v -> saveEta());
            b1.addView(etEtaId);
            b1.addView(etEtaSecret);
            b1.addView(btnSaveEta);
            loadEtaSettings();
        } else {
            TextView tvLocked = UiKit.label(requireContext(), "🔒 إعدادات الضرائب مقتصرة على مدير النظام الرئيسي فقط.");
            b1.addView(tvLocked);
        }
        root.addView(c1);

        // 2. Backup & Restore
        MaterialCardView c2 = UiKit.card(requireContext());
        LinearLayout b2 = UiKit.cardBody(requireContext(), c2);
        b2.addView(UiKit.sectionTitle(requireContext(), "☁️ النسخ الاحتياطي والاستعادة (JSON)"));
        etGmail = UiKit.input(requireContext(), "بريد الشركة (Gmail)",
                InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS);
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
                if (isAdded() && getContext() != null) {
                    UiKit.saveJsonFile(getContext(), "EIDCO_Backup_" + session.getCompanyId() + "_" + UiKit.today() + ".json", json);
                }
            });
        });

        b2.addView(etGmail);
        b2.addView(btnSaveGmail);
        b2.addView(btnExport);

        if (isAdmin) {
            Button btnImport = UiKit.button(requireContext(), "⬆️ استيراد ورفع ملف نسخة احتياطية (.json)", UiKit.C_EMERALD);
            btnImport.setOnClickListener(v -> {
                try {
                    jsonPicker.launch(new String[]{"application/json", "text/plain", "*/*"});
                } catch (ActivityNotFoundException e) {
                    UiKit.toast(getContext(), "لا يوجد مدير ملفات متاح على هذا الجهاز");
                }
            });
            b2.addView(btnImport);
        }
        root.addView(c2);

        // 3. Danger Zone: Factory Reset (Admin / Founder only)
        if (isAdmin) {
            MaterialCardView c3 = UiKit.card(requireContext(), UiKit.C_WHITE, UiKit.C_ROSE);
            LinearLayout b3 = UiKit.cardBody(requireContext(), c3);
            b3.addView(UiKit.sectionTitle(requireContext(), "⚠️ منطقة الخطر (إعادة ضبط المصنع)"));
            Button btnReset = UiKit.button(requireContext(), "🗑️ تصفير ومسح بيانات الحساب المعزول نهائياً", UiKit.C_ROSE);
            btnReset.setOnClickListener(v -> confirmReset());
            b3.addView(btnReset);
            root.addView(c3);
        }

        return page;
    }

    private void loadEtaSettings() {
        String cid = session.getCompanyId();
        FirebaseFirestore db = FirebaseFirestore.getInstance();
        // أولوية قراءة المستند الموحد <companyId>_eta ثم الفحص الاحتياطي لجميع مستندات settings الخاصة بالشركة
        db.collection("settings").document(cid + "_eta").get()
                .addOnSuccessListener(doc -> {
                    if (!isAdded() || getContext() == null) return;
                    if (doc != null && doc.exists() && doc.getData() != null) {
                        String id = Models.str(doc.getData(), "etaClientId", "");
                        String sec = Models.str(doc.getData(), "etaClientSecret", "");
                        if (!id.isEmpty() || !sec.isEmpty()) {
                            etEtaId.setText(id);
                            etEtaSecret.setText(sec);
                            return;
                        }
                    }
                    db.collection("settings").whereEqualTo("companyId", cid).get()
                            .addOnSuccessListener(snap -> {
                                if (!isAdded() || getContext() == null || snap == null) return;
                                for (DocumentSnapshot d : snap.getDocuments()) {
                                    Map<String, Object> m = d.getData();
                                    String id = Models.str(m, "etaClientId", "");
                                    String sec = Models.str(m, "etaClientSecret", "");
                                    if (!id.isEmpty() && !sec.isEmpty()) {
                                        etEtaId.setText(id);
                                        etEtaSecret.setText(sec);
                                        return;
                                    }
                                }
                            });
                });
    }

    private void saveEta() {
        String id = etEtaId.getText().toString().trim();
        String sec = etEtaSecret.getText().toString().trim();
        if (id.isEmpty() || sec.isEmpty()) {
            UiKit.toast(getContext(), "⚠️ أدخل Client ID و Client Secret");
            return;
        }
        Map<String, Object> m = new HashMap<>();
        m.put("companyId", session.getCompanyId());
        m.put("etaClientId", id);
        m.put("etaClientSecret", sec);
        m.put("updatedAt", UiKit.today());
        FirebaseFirestore.getInstance().collection("settings")
                .document(session.getCompanyId() + "_eta").set(m, SetOptions.merge())
                .addOnSuccessListener(v -> {
                    if (isAdded() && getContext() != null) {
                        UiKit.toast(getContext(), "✓ تم حفظ مفاتيح الضرائب سحابياً");
                    }
                })
                .addOnFailureListener(e -> {
                    if (isAdded() && getContext() != null) {
                        UiKit.toast(getContext(), "❌ تعذر حفظ المفاتيح: " + e.getMessage());
                    }
                });
    }

    private void handleJsonUri(@Nullable Uri uri) {
        if (uri == null || !isAdded() || getContext() == null) return;
        final android.content.Context appCtx = requireContext().getApplicationContext();
        final String cid = session.getCompanyId();
        UiKit.toast(getContext(), "⏳ جاري قراءة ورفع النسخة الاحتياطية...");
        FirestoreRepo.runBg(() -> {
            try (InputStream is = appCtx.getContentResolver().openInputStream(uri)) {
                if (is == null) {
                    FirestoreRepo.runMain(() -> {
                        if (isAdded() && getContext() != null) {
                            UiKit.toast(getContext(), "❌ تعذر فتح الملف المختار");
                        }
                    });
                    return;
                }
                StringBuilder sb = new StringBuilder();
                try (BufferedReader br = new BufferedReader(new InputStreamReader(is, StandardCharsets.UTF_8))) {
                    String line;
                    while ((line = br.readLine()) != null) sb.append(line);
                }
                FirestoreRepo.importCompanyBackupJson(cid, sb.toString(), (ok, msg) -> {
                    if (isAdded() && getContext() != null) UiKit.toast(getContext(), msg);
                });
            } catch (Exception e) {
                FirestoreRepo.runMain(() -> {
                    if (isAdded() && getContext() != null) {
                        UiKit.toast(getContext(), "خطأ قراءة الملف: " + e.getMessage());
                    }
                });
            }
        });
    }

    private void confirmReset() {
        new AlertDialog.Builder(requireContext())
                .setTitle("تحذير شديد: إعادة ضبط المصنع")
                .setMessage("هل أنت متأكد من مسح كافة بيانات العمل للحساب (" + session.getCompanyId() + ") من السحابة؟ سيبقى حساب تسجيل الدخول فقط.")
                .setPositiveButton("نعم، امسح البيانات", (d, w) -> FirestoreRepo.factoryResetCompany(session.getCompanyId(), (ok, msg) -> {
                    if (isAdded() && getContext() != null) {
                        UiKit.toast(getContext(), msg);
                        if (ok && getActivity() instanceof MainActivity) {
                            ((MainActivity) getActivity()).lockAndExit();
                        }
                    }
                }))
                .setNegativeButton("إلغاء", null)
                .show();
    }
}
