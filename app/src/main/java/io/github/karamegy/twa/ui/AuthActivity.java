package io.github.karamegy.twa.ui;

import android.app.AlertDialog;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.Typeface;
import android.os.Bundle;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.biometric.BiometricManager;
import androidx.biometric.BiometricPrompt;
import androidx.core.content.ContextCompat;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.core.view.WindowInsetsControllerCompat;

import com.google.android.gms.auth.api.signin.GoogleSignIn;
import com.google.android.gms.auth.api.signin.GoogleSignInAccount;
import com.google.android.gms.auth.api.signin.GoogleSignInClient;
import com.google.android.gms.auth.api.signin.GoogleSignInOptions;
import com.google.android.gms.common.api.ApiException;
import com.google.android.gms.tasks.Task;
import com.google.android.material.card.MaterialCardView;
import com.google.firebase.FirebaseException;
import com.google.firebase.auth.AuthCredential;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.auth.GoogleAuthProvider;
import com.google.firebase.auth.PhoneAuthCredential;
import com.google.firebase.auth.PhoneAuthOptions;
import com.google.firebase.auth.PhoneAuthProvider;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.SetOptions;
import com.google.firebase.messaging.FirebaseMessaging;

import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.TimeUnit;

import io.github.karamegy.twa.R;
import io.github.karamegy.twa.core.SessionManager;
import io.github.karamegy.twa.core.UiKit;
import io.github.karamegy.twa.data.FirestoreRepo;
import io.github.karamegy.twa.data.Models;

public class AuthActivity extends AppCompatActivity {

    private SessionManager session;
    private GoogleSignInClient googleSignInClient;
    private ActivityResultLauncher<Intent> googleLauncher;

    private LinearLayout quickBox, pinBox, regBox;
    private Button tabQuick, tabPin, tabReg;
    private TextView tvStatus;
    private EditText etUser, etPin, etRegName, etRegContact, etRegPin;
    private String phoneVerificationId = "";

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        session = new SessionManager(this);

        if (session.isLoggedIn() && !getIntent().getBooleanExtra("locked", false)) {
            goToMain();
            return;
        }

        applyDarkSystemBars();

        GoogleSignInOptions gso = new GoogleSignInOptions.Builder(GoogleSignInOptions.DEFAULT_SIGN_IN)
                .requestIdToken(getString(R.string.default_web_client_id))
                .requestEmail()
                .build();
        googleSignInClient = GoogleSignIn.getClient(this, gso);

        googleLauncher = registerForActivityResult(
                new ActivityResultContracts.StartActivityForResult(),
                result -> {
                    if (isFinishing() || isDestroyed() || result.getData() == null) return;
                    Task<GoogleSignInAccount> task = GoogleSignIn.getSignedInAccountFromIntent(result.getData());
                    try {
                        GoogleSignInAccount acc = task.getResult(ApiException.class);
                        if (acc != null && acc.getIdToken() != null) {
                            showStatus("جاري توثيق حساب Google سحابياً...", false);
                            AuthCredential cred = GoogleAuthProvider.getCredential(acc.getIdToken(), null);
                            FirebaseAuth.getInstance().signInWithCredential(cred)
                                    .addOnSuccessListener(r -> {
                                        if (!isFinishing() && !isDestroyed()) handleGoogleUser(r.getUser());
                                    })
                                    .addOnFailureListener(e -> {
                                        if (!isFinishing() && !isDestroyed()) {
                                            showStatus("فشل مصادقة Firebase: " + e.getMessage(), true);
                                        }
                                    });
                        }
                    } catch (ApiException e) {
                        if (e.getStatusCode() != 12501) {
                            showStatus("فشل تسجيل الدخول بجوجل (رمز: " + e.getStatusCode() + ")", true);
                        }
                    }
                }
        );

        buildUi();
        FirestoreRepo.ensureSignedIn(this::seedFounderIfEmpty);
    }

    private void applyDarkSystemBars() {
        WindowCompat.setDecorFitsSystemWindows(getWindow(), false);
        WindowInsetsControllerCompat controller =
                WindowCompat.getInsetsController(getWindow(), getWindow().getDecorView());
        if (controller != null) {
            controller.setAppearanceLightStatusBars(false);
            controller.setAppearanceLightNavigationBars(false);
        }
    }

    private void buildUi() {
        ScrollView sv = new ScrollView(this);
        sv.setBackgroundColor(UiKit.C_DARK_BG);
        sv.setFillViewport(true);
        sv.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);

        LinearLayout outer = new LinearLayout(this);
        outer.setOrientation(LinearLayout.VERTICAL);
        outer.setGravity(Gravity.CENTER);
        final int padH = UiKit.dp(this, 18);
        final int padV = UiKit.dp(this, 24);
        outer.setPadding(padH, padV, padH, padV);

        ViewCompat.setOnApplyWindowInsetsListener(sv, (v, insets) -> {
            Insets sys = insets.getInsets(WindowInsetsCompat.Type.systemBars() | WindowInsetsCompat.Type.displayCutout());
            Insets ime = insets.getInsets(WindowInsetsCompat.Type.ime());
            outer.setPadding(padH + sys.left, padV + sys.top, padH + sys.right, padV + Math.max(sys.bottom, ime.bottom));
            return insets;
        });

        MaterialCardView card = UiKit.card(this, UiKit.C_DARK_CARD, Color.parseColor("#1E293B"));
        LinearLayout body = UiKit.cardBody(this, card);

        TextView tvBrand = new TextView(this);
        tvBrand.setText("🧊 EIDCO v14 // Enterprise OS");
        tvBrand.setTextColor(Color.WHITE);
        tvBrand.setTextSize(20f);
        tvBrand.setTypeface(null, Typeface.BOLD);
        body.addView(tvBrand);

        TextView tvSub = new TextView(this);
        tvSub.setText("بوابة الدخول المعزولة والمصادقة الذكية (Pure Native Android)");
        tvSub.setTextColor(Color.parseColor("#94A3B8"));
        tvSub.setTextSize(11f);
        tvSub.setPadding(0, UiKit.dp(this, 4), 0, UiKit.dp(this, 12));
        body.addView(tvSub);

        tvStatus = new TextView(this);
        tvStatus.setVisibility(View.GONE);
        tvStatus.setTextSize(12f);
        tvStatus.setTypeface(null, Typeface.BOLD);
        tvStatus.setGravity(Gravity.CENTER);
        tvStatus.setPadding(UiKit.dp(this, 10), UiKit.dp(this, 8), UiKit.dp(this, 10), UiKit.dp(this, 8));
        body.addView(tvStatus);

        // Tabs row (separate LayoutParams per button)
        LinearLayout tabs = UiKit.row(this);
        tabQuick = UiKit.smallButton(this, "⚡ دخول سريع", UiKit.C_PRIMARY, Color.WHITE);
        tabPin = UiKit.smallButton(this, "🔑 اسم و PIN", Color.parseColor("#1E293B"), Color.parseColor("#CBD5E1"));
        tabReg = UiKit.smallButton(this, "➕ حساب جديد", Color.parseColor("#1E293B"), UiKit.C_EMERALD);

        LinearLayout.LayoutParams tlp1 = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        tlp1.setMarginEnd(UiKit.dp(this, 6));
        tabQuick.setLayoutParams(tlp1);

        LinearLayout.LayoutParams tlp2 = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        tlp2.setMarginEnd(UiKit.dp(this, 6));
        tabPin.setLayoutParams(tlp2);

        tabReg.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        tabs.addView(tabQuick);
        tabs.addView(tabPin);
        tabs.addView(tabReg);
        body.addView(tabs);

        // 1. Quick Auth Box
        quickBox = new LinearLayout(this);
        quickBox.setOrientation(LinearLayout.VERTICAL);
        quickBox.setPadding(0, UiKit.dp(this, 10), 0, 0);

        Button btnGoogle = UiKit.button(this, "🔵 تسجيل الدخول عبر حساب Google", Color.parseColor("#3B82F6"));
        btnGoogle.setOnClickListener(v -> {
            UiKit.haptic(this);
            googleSignInClient.signOut().addOnCompleteListener(t -> {
                if (!isFinishing() && !isDestroyed()) {
                    googleLauncher.launch(googleSignInClient.getSignInIntent());
                }
            });
        });
        quickBox.addView(btnGoogle);

        Button btnPhone = UiKit.button(this, "📱 تسجيل الدخول برقم الهاتف (OTP)", Color.parseColor("#0F766E"));
        btnPhone.setOnClickListener(v -> openPhoneAuthDialog());
        quickBox.addView(btnPhone);

        Button btnBioQuick = UiKit.button(this, "👆 فتح الجلسة بالبصمة الحيوية", UiKit.C_PRIMARY);
        btnBioQuick.setOnClickListener(v -> triggerBiometricLogin());
        quickBox.addView(btnBioQuick);
        body.addView(quickBox);

        // 2. PIN Auth Box
        pinBox = new LinearLayout(this);
        pinBox.setOrientation(LinearLayout.VERTICAL);
        pinBox.setVisibility(View.GONE);
        pinBox.setPadding(0, UiKit.dp(this, 10), 0, 0);

        etUser = UiKit.darkInput(this, "اسم المستخدم / الشركة", InputType.TYPE_CLASS_TEXT);
        if (session.hasSavedSession()) {
            etUser.setText(session.getAdminName());
        }
        etPin = UiKit.darkInput(this, "الرقم السري (PIN)", InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_VARIATION_PASSWORD);
        Button btnPinLogin = UiKit.button(this, "🔐 تحقق ودخول المنظومة", UiKit.C_PRIMARY);
        btnPinLogin.setOnClickListener(v -> loginWithPin());

        pinBox.addView(etUser);
        pinBox.addView(etPin);
        pinBox.addView(btnPinLogin);
        body.addView(pinBox);

        // 3. Register Box
        regBox = new LinearLayout(this);
        regBox.setOrientation(LinearLayout.VERTICAL);
        regBox.setVisibility(View.GONE);
        regBox.setPadding(0, UiKit.dp(this, 10), 0, 0);

        etRegName = UiKit.darkInput(this, "اسم الحساب / الشركة الجديدة", InputType.TYPE_CLASS_TEXT);
        etRegContact = UiKit.darkInput(this, "البريد الإلكتروني أو الهاتف (اختياري)", InputType.TYPE_CLASS_TEXT);
        etRegPin = UiKit.darkInput(this, "تحديد الرقم السري (4 أرقام على الأقل)", InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_VARIATION_PASSWORD);
        Button btnCreate = UiKit.button(this, "✅ تسجيل وتفعيل الحساب فوراً", UiKit.C_EMERALD);
        btnCreate.setOnClickListener(v -> registerNewAccount());

        regBox.addView(etRegName);
        regBox.addView(etRegContact);
        regBox.addView(etRegPin);
        regBox.addView(btnCreate);
        body.addView(regBox);

        // Footer Actions: Complaints & Privacy/Terms
        View sep = UiKit.divider(this);
        sep.setBackgroundColor(Color.parseColor("#1E293B"));
        body.addView(sep);

        Button btnComplaint = UiKit.button(this, "⚠️ إرسال بلاغ أو شكوى للإدارة العليا", Color.parseColor("#B45309"));
        btnComplaint.setOnClickListener(v -> openComplaintDialog());
        body.addView(btnComplaint);

        Button btnPrivacy = UiKit.button(this, "🛡️ سياسة الخصوصية وشروط الخدمة والأذونات", Color.parseColor("#1E293B"));
        btnPrivacy.setOnClickListener(v -> openPrivacyDialog());
        body.addView(btnPrivacy);

        TextView tvFoot = new TextView(this);
        tvFoot.setText("EIDCO Business OS © 2026 • Pure Native Java");
        tvFoot.setTextColor(Color.parseColor("#64748B"));
        tvFoot.setTextSize(10f);
        tvFoot.setGravity(Gravity.CENTER);
        tvFoot.setPadding(0, UiKit.dp(this, 6), 0, 0);
        body.addView(tvFoot);

        tabQuick.setOnClickListener(v -> switchTab(0));
        tabPin.setOnClickListener(v -> switchTab(1));
        tabReg.setOnClickListener(v -> switchTab(2));

        outer.addView(card);
        sv.addView(outer);
        setContentView(sv);
        ViewCompat.requestApplyInsets(sv);
    }

    private void switchTab(int idx) {
        UiKit.haptic(this);
        quickBox.setVisibility(idx == 0 ? View.VISIBLE : View.GONE);
        pinBox.setVisibility(idx == 1 ? View.VISIBLE : View.GONE);
        regBox.setVisibility(idx == 2 ? View.VISIBLE : View.GONE);
        tabQuick.setAlpha(idx == 0 ? 1f : 0.6f);
        tabPin.setAlpha(idx == 1 ? 1f : 0.6f);
        tabReg.setAlpha(idx == 2 ? 1f : 0.6f);
    }

    private void showStatus(String msg, boolean isError) {
        if (tvStatus == null) return;
        tvStatus.setVisibility(View.VISIBLE);
        tvStatus.setText(msg);
        tvStatus.setTextColor(isError ? Color.parseColor("#FDA4AF") : Color.parseColor("#6EE7B7"));
    }

    private void seedFounderIfEmpty() {
        FirebaseFirestore.getInstance().collection("accounts").limit(1).get()
                .addOnSuccessListener(snap -> {
                    if (snap.isEmpty()) {
                        Map<String, Object> m = new HashMap<>();
                        m.put("name", SessionManager.FOUNDER_NAME);
                        m.put("pin", "1234");
                        m.put("role", "مدير نظام رئيسي");
                        m.put("companyId", SessionManager.FOUNDER_COMPANY);
                        m.put("email", SessionManager.FOUNDER_EMAIL);
                        m.put("biometricVerified", true);
                        m.put("isBanned", false);
                        m.put("date", UiKit.today());
                        FirebaseFirestore.getInstance().collection("accounts")
                                .document(SessionManager.FOUNDER_COMPANY)
                                .set(m, SetOptions.merge());
                    }
                });
    }

    private void handleGoogleUser(FirebaseUser user) {
        if (user == null || isFinishing() || isDestroyed()) return;
        String email = user.getEmail() == null ? "" : user.getEmail().trim().toLowerCase(Locale.US);
        String name = (user.getDisplayName() != null && !user.getDisplayName().trim().isEmpty())
                ? user.getDisplayName().trim()
                : (email.contains("@") ? email.split("@")[0] : "مستخدم Google");
        String avatar = user.getPhotoUrl() != null ? user.getPhotoUrl().toString() : "";
        String role = "محاسب أول";
        String clean = email.replaceAll("[^a-zA-Z0-9]", "_");
        String uidPrefix = user.getUid().substring(0, Math.min(8, user.getUid().length()));
        String cid = "company_google_" + (clean.isEmpty() ? uidPrefix : clean);

        if (SessionManager.FOUNDER_EMAIL.equalsIgnoreCase(email)) {
            cid = SessionManager.FOUNDER_COMPANY;
            name = SessionManager.FOUNDER_NAME;
            role = "مدير نظام رئيسي";
        }

        final String finalCid = cid;
        final String finalName = name;
        final String finalRole = role;

        FirebaseFirestore db = FirebaseFirestore.getInstance();
        db.collection("accounts").document(finalCid).get().addOnCompleteListener(task -> {
            if (isFinishing() || isDestroyed()) return;
            String resolvedName = finalName;
            String resolvedRole = finalRole;
            String resolvedPin = "1234";
            boolean exists = task.isSuccessful() && task.getResult() != null && task.getResult().exists();
            if (exists) {
                Models.Account acc = Models.Account.from(task.getResult().getId(), task.getResult().getData());
                if (acc.isBanned) {
                    showStatus("⚠️ هذا الحساب محظور من قبل الإدارة.", true);
                    return;
                }
                if (!acc.name.isEmpty()) resolvedName = acc.name;
                if (!acc.role.isEmpty()) resolvedRole = acc.role;
                if (!acc.pin.isEmpty()) resolvedPin = acc.pin;
            }
            Map<String, Object> m = new HashMap<>();
            m.put("name", resolvedName);
            m.put("role", resolvedRole);
            m.put("companyId", finalCid);
            m.put("email", email);
            m.put("avatar", avatar);
            m.put("biometricVerified", true);
            if (!exists) {
                m.put("pin", "1234");
                m.put("isBanned", false);
                m.put("date", UiKit.today());
            }
            db.collection("accounts").document(finalCid).set(m, SetOptions.merge());

            session.saveSession(resolvedName, finalCid, resolvedRole, email, avatar, finalCid, resolvedPin);
            syncFcmToken(finalCid);
            goToMain();
        });
    }

    private void loginWithPin() {
        UiKit.haptic(this);
        String username = etUser.getText().toString().trim();
        String pin = etPin.getText().toString().trim();
        if (username.isEmpty() || pin.isEmpty()) {
            showStatus("يرجى إدخال اسم المستخدم والرقم السري", true);
            return;
        }
        showStatus("جاري التحقق من السحابة...", false);
        FirestoreRepo.ensureSignedIn(() -> FirebaseFirestore.getInstance().collection("accounts")
                .whereEqualTo("name", username).get()
                .addOnSuccessListener(snap -> {
                    if (isFinishing() || isDestroyed()) return;
                    if (snap.isEmpty()) {
                        showStatus("❌ هذا الحساب غير مسجل، يمكنك إنشاء حساب جديد", true);
                        return;
                    }
                    DocumentSnapshot doc = snap.getDocuments().get(0);
                    Models.Account acc = Models.Account.from(doc.getId(), doc.getData());
                    if (acc.isBanned) {
                        showStatus("⚠️ هذا الحساب محظور نهائياً من قبل الإدارة", true);
                        return;
                    }
                    if (!pin.equals(acc.pin)) {
                        showStatus("❌ الرقم السري (PIN) غير صحيح", true);
                        return;
                    }
                    String resolvedCid = acc.companyId.isEmpty() ? acc.docId : acc.companyId;
                    session.saveSession(acc.name, resolvedCid, acc.role, acc.email, acc.avatar, acc.docId, pin);
                    syncFcmToken(acc.docId);
                    goToMain();
                })
                .addOnFailureListener(e -> {
                    if (isFinishing() || isDestroyed()) return;
                    // دعم وضع أوفلاين الآمن فقط لحساب سبق توثيقه والتحقق من رقم PIN الخاص به
                    if (session.verifyOfflinePin(username, pin)) {
                        session.unlockSavedSession();
                        UiKit.toast(this, "مرحباً بك (وضع عدم الاتصال)");
                        goToMain();
                    } else {
                        showStatus("تعذر الاتصال بالسحابة: " + e.getMessage(), true);
                    }
                }));
    }

    private void triggerBiometricLogin() {
        if (!session.hasSavedSession()) {
            switchTab(1);
            showStatus("سجّل دخولك أولاً بحساب Google أو الهاتف أو PIN لتفعيل البصمة", true);
            return;
        }
        BiometricManager bm = BiometricManager.from(this);
        int can = bm.canAuthenticate(BiometricManager.Authenticators.BIOMETRIC_WEAK | BiometricManager.Authenticators.DEVICE_CREDENTIAL);
        if (can != BiometricManager.BIOMETRIC_SUCCESS) {
            switchTab(1);
            showStatus("البصمة غير مفعلة على الجهاز — استخدم الاسم و PIN أو Google", true);
            return;
        }
        BiometricPrompt prompt = new BiometricPrompt(this, ContextCompat.getMainExecutor(this),
                new BiometricPrompt.AuthenticationCallback() {
                    @Override
                    public void onAuthenticationSucceeded(@NonNull BiometricPrompt.AuthenticationResult result) {
                        session.unlockSavedSession();
                        UiKit.toast(AuthActivity.this, "✓ تمت المصادقة الحيوية بنجاح");
                        goToMain();
                    }
                });
        BiometricPrompt.PromptInfo info = new BiometricPrompt.PromptInfo.Builder()
                .setTitle("المصادقة البيومترية - EIDCO OS")
                .setSubtitle("أكد هويتك للدخول إلى: " + session.getAdminName())
                .setAllowedAuthenticators(BiometricManager.Authenticators.BIOMETRIC_WEAK | BiometricManager.Authenticators.DEVICE_CREDENTIAL)
                .build();
        prompt.authenticate(info);
    }

    private void registerNewAccount() {
        UiKit.haptic(this);
        String name = etRegName.getText().toString().trim();
        String contact = etRegContact.getText().toString().trim();
        String pin = etRegPin.getText().toString().trim();
        if (name.isEmpty() || pin.length() < 4) {
            showStatus("أدخل اسم الشركة ورقماً سرياً من 4 أرقام على الأقل", true);
            return;
        }
        showStatus("جاري إنشاء الحساب المعزول سحابياً...", false);
        FirestoreRepo.ensureSignedIn(() -> FirebaseFirestore.getInstance().collection("accounts")
                .whereEqualTo("name", name).get()
                .addOnSuccessListener(snap -> {
                    if (isFinishing() || isDestroyed()) return;
                    if (!snap.isEmpty()) {
                        showStatus("⚠️ هذا الاسم مسجل مسبقاً، اختر اسماً آخر", true);
                        return;
                    }
                    String clean = name.replaceAll("[^a-zA-Z0-9\u0600-\u06FF]", "_");
                    if (clean.length() > 32) clean = clean.substring(0, 32);
                    String ts = String.valueOf(System.currentTimeMillis());
                    String suffix = ts.length() > 4 ? ts.substring(ts.length() - 4) : ts;
                    String cid = "company_" + clean + "_" + suffix;
                    Map<String, Object> m = new HashMap<>();
                    m.put("name", name);
                    m.put("pin", pin);
                    m.put("contact", contact);
                    if (contact.contains("@")) {
                        m.put("email", contact.toLowerCase(Locale.US));
                    } else if (!contact.isEmpty()) {
                        m.put("phone", contact);
                    }
                    m.put("role", "مدير نظام رئيسي");
                    m.put("companyId", cid);
                    m.put("biometricVerified", true);
                    m.put("isBanned", false);
                    m.put("date", UiKit.today());
                    FirebaseFirestore.getInstance().collection("accounts").document(cid).set(m, SetOptions.merge())
                            .addOnSuccessListener(v -> {
                                if (isFinishing() || isDestroyed()) return;
                                session.saveSession(name, cid, "مدير نظام رئيسي",
                                        contact.contains("@") ? contact.toLowerCase(Locale.US) : "", "", cid, pin);
                                syncFcmToken(cid);
                                UiKit.toast(this, "✓ تم تفعيل حسابك بنجاح");
                                goToMain();
                            })
                            .addOnFailureListener(e -> {
                                if (!isFinishing() && !isDestroyed()) {
                                    showStatus("❌ تعذر حفظ الحساب سحابياً: " + e.getMessage(), true);
                                }
                            });
                })
                .addOnFailureListener(e -> {
                    if (!isFinishing() && !isDestroyed()) {
                        showStatus("❌ تعذر الاتصال بالسحابة: " + e.getMessage(), true);
                    }
                }));
    }

    private void openPhoneAuthDialog() {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        int p = UiKit.dp(this, 16);
        box.setPadding(p, p, p, p);
        EditText etPhone = UiKit.input(this, "+2010xxxxxxxx", InputType.TYPE_CLASS_PHONE);
        EditText etOtp = UiKit.input(this, "رمز التحقق (OTP)", InputType.TYPE_CLASS_NUMBER);
        etOtp.setVisibility(View.GONE);
        box.addView(etPhone);
        box.addView(etOtp);

        AlertDialog dlg = new AlertDialog.Builder(this)
                .setTitle("تسجيل الدخول برقم الهاتف")
                .setView(box)
                .setPositiveButton("إرسال الرمز / تأكيد", null)
                .setNegativeButton("إلغاء", null)
                .create();
        dlg.show();

        dlg.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            if (etOtp.getVisibility() == View.GONE) {
                String phone = etPhone.getText().toString().trim();
                if (!phone.startsWith("+") || phone.length() < 8) {
                    UiKit.toast(this, "أدخل الرقم بصيغة دولية مثل +2011...");
                    return;
                }
                PhoneAuthOptions opts = PhoneAuthOptions.newBuilder(FirebaseAuth.getInstance())
                        .setPhoneNumber(phone)
                        .setTimeout(60L, TimeUnit.SECONDS)
                        .setActivity(this)
                        .setCallbacks(new PhoneAuthProvider.OnVerificationStateChangedCallbacks() {
                            @Override
                            public void onVerificationCompleted(@NonNull PhoneAuthCredential cred) {
                                signInPhoneCred(cred, phone, dlg);
                            }

                            @Override
                            public void onVerificationFailed(@NonNull FirebaseException e) {
                                if (!isFinishing() && !isDestroyed()) {
                                    UiKit.toast(AuthActivity.this, "فشل الإرسال: " + e.getMessage());
                                }
                            }

                            @Override
                            public void onCodeSent(@NonNull String verId, @NonNull PhoneAuthProvider.ForceResendingToken token) {
                                phoneVerificationId = verId;
                                if (!isFinishing() && !isDestroyed()) {
                                    etOtp.setVisibility(View.VISIBLE);
                                    UiKit.toast(AuthActivity.this, "تم إرسال رمز OTP لهاتفك");
                                }
                            }
                        }).build();
                PhoneAuthProvider.verifyPhoneNumber(opts);
            } else {
                String code = etOtp.getText().toString().trim();
                if (code.length() < 6 || phoneVerificationId.isEmpty()) {
                    UiKit.toast(this, "أدخل رمز التحقق المكون من 6 أرقام");
                    return;
                }
                signInPhoneCred(PhoneAuthProvider.getCredential(phoneVerificationId, code), etPhone.getText().toString().trim(), dlg);
            }
        });
    }

    private void signInPhoneCred(PhoneAuthCredential cred, String phone, AlertDialog dlg) {
        FirebaseAuth.getInstance().signInWithCredential(cred)
                .addOnSuccessListener(r -> {
                    if (isFinishing() || isDestroyed()) return;
                    if (dlg != null && dlg.isShowing()) {
                        try { dlg.dismiss(); } catch (Exception ignored) {}
                    }
                    FirebaseFirestore db = FirebaseFirestore.getInstance();
                    String uid = r.getUser() != null ? r.getUser().getUid() : String.valueOf(System.currentTimeMillis());
                    String defaultCid = "company_phone_" + uid.substring(0, Math.min(8, uid.length()));

                    // فحص الحساب المسجل بنفس رقم الهاتف أولاً لمنع فك الحظر أو مسح بيانات الحساب القائم
                    db.collection("accounts").whereEqualTo("phone", phone).limit(1).get()
                            .addOnCompleteListener(task -> {
                                if (isFinishing() || isDestroyed()) return;
                                if (task.isSuccessful() && task.getResult() != null && !task.getResult().isEmpty()) {
                                    DocumentSnapshot doc = task.getResult().getDocuments().get(0);
                                    Models.Account acc = Models.Account.from(doc.getId(), doc.getData());
                                    if (acc.isBanned) {
                                        showStatus("⚠️ هذا الحساب محظور من قبل الإدارة.", true);
                                        return;
                                    }
                                    String cid = acc.companyId.isEmpty() ? acc.docId : acc.companyId;
                                    session.saveSession(acc.name, cid, acc.role, acc.email, acc.avatar, acc.docId, acc.pin);
                                    syncFcmToken(acc.docId);
                                    goToMain();
                                    return;
                                }
                                String name = "مستخدم الهاتف (" + (phone.length() > 4 ? phone.substring(phone.length() - 4) : phone) + ")";
                                Map<String, Object> m = new HashMap<>();
                                m.put("name", name);
                                m.put("pin", "1234");
                                m.put("role", "مشرف أسطول");
                                m.put("companyId", defaultCid);
                                m.put("phone", phone);
                                m.put("isBanned", false);
                                m.put("date", UiKit.today());
                                db.collection("accounts").document(defaultCid).set(m, SetOptions.merge());
                                session.saveSession(name, defaultCid, "مشرف أسطول", "", "", defaultCid, "1234");
                                syncFcmToken(defaultCid);
                                goToMain();
                            });
                })
                .addOnFailureListener(e -> {
                    if (!isFinishing() && !isDestroyed()) {
                        UiKit.toast(this, "رمز التحقق غير صحيح: " + e.getMessage());
                    }
                });
    }

    private void openComplaintDialog() {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        int p = UiKit.dp(this, 16);
        box.setPadding(p, p, p, p);
        EditText etSender = UiKit.input(this, "اسم الحساب / الشركة");
        EditText etContact = UiKit.input(this, "رقم الهاتف أو البريد");
        EditText etMsg = UiKit.input(this, "تفاصيل الشكوى أو البلاغ...");
        etMsg.setMinLines(3);
        box.addView(etSender);
        box.addView(etContact);
        box.addView(etMsg);

        ScrollView sv = new ScrollView(this);
        sv.addView(box);

        new AlertDialog.Builder(this)
                .setTitle("نظام الشكاوى والدعم الفني")
                .setView(sv)
                .setPositiveButton("إرسال للإدارة", (d, w) -> {
                    String s = etSender.getText().toString().trim();
                    String msg = etMsg.getText().toString().trim();
                    if (s.isEmpty() || msg.isEmpty()) {
                        UiKit.toast(this, "أكمل الاسم وتفاصيل الشكوى");
                        return;
                    }
                    Map<String, Object> m = new HashMap<>();
                    m.put("senderName", s);
                    m.put("contactInfo", etContact.getText().toString().trim());
                    m.put("message", msg);
                    m.put("type", "شكوى نظام");
                    m.put("status", "قيد المراجعة");
                    m.put("date", UiKit.today());
                    FirestoreRepo.ensureSignedIn(() -> FirebaseFirestore.getInstance().collection("messages").add(m)
                            .addOnSuccessListener(r -> {
                                if (!isFinishing() && !isDestroyed()) {
                                    UiKit.toast(this, "✓ تم إرسال الشكوى للإدارة العليا");
                                }
                            })
                            .addOnFailureListener(e -> {
                                if (!isFinishing() && !isDestroyed()) {
                                    UiKit.toast(this, "تعذر إرسال الشكوى: " + e.getMessage());
                                }
                            }));
                })
                .setNegativeButton("إلغاء", null)
                .show();
    }

    private void openPrivacyDialog() {
        String text = "🔒 سياسة الخصوصية وشروط الخدمة - EIDCO Business OS (2026)\n\n"
                + "1. حماية وعزل البيانات: كل شركة معزولة بالكامل بمعرف خاص (Company ID) على سحابة Firebase.\n"
                + "2. الأذونات: الموقع GPS لتتبع الأسطول والشحنات، الإشعارات للتنبيهات الفورية، والتخزين لحفظ فواتير PDF وتقارير JSON.\n"
                + "3. المصادقة البيومترية: تتم محلياً عبر مستشعر الهاتف الآمن.\n"
                + "4. التواصل والدعم الفني: eelkady188@gmail.com | هاتف/واتساب: +201114099799";
        new AlertDialog.Builder(this)
                .setTitle("الخصوصية وشروط الخدمة")
                .setMessage(text)
                .setPositiveButton("موافق", null)
                .show();
    }

    private void syncFcmToken(String accountDocId) {
        if (accountDocId == null || accountDocId.isEmpty()) return;
        try {
            FirebaseMessaging.getInstance().getToken().addOnSuccessListener(token -> {
                if (token != null && !token.isEmpty()) {
                    Map<String, Object> upd = new HashMap<>();
                    upd.put("fcmToken", token);
                    FirebaseFirestore.getInstance().collection("accounts").document(accountDocId).set(upd, SetOptions.merge());
                }
            });
        } catch (Exception ignored) {}
    }

    private void goToMain() {
        startActivity(new Intent(this, MainActivity.class));
        finish();
    }
}
