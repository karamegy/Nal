package io.github.karamegy.twa.core;

import android.content.Context;
import android.content.SharedPreferences;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;

public class SessionManager {
    public static final String FOUNDER_NAME = "كرم حمدي عبدالعظيم";
    public static final String FOUNDER_EMAIL = "haretg@gmail.com";
    public static final String FOUNDER_COMPANY = "company_founder_karm";

    private static final String PREF = "eidco_native_prefs";
    private final SharedPreferences sp;

    public SessionManager(Context ctx) {
        this.sp = ctx.getApplicationContext().getSharedPreferences(PREF, Context.MODE_PRIVATE);
    }

    public boolean isLoggedIn() {
        return sp.getBoolean("logged_in", false)
                && hasSavedSession()
                && !getCompanyId().isEmpty();
    }

    public boolean hasSavedSession() {
        return sp.getBoolean("has_saved_session", false)
                && !sp.getString("company_id", "").trim().isEmpty()
                && !sp.getString("admin_name", "").trim().isEmpty();
    }

    public void saveSession(String adminName, String companyId, String role, String email, String avatar) {
        saveSession(adminName, companyId, role, email, avatar, null, null);
    }

    public void saveSession(String adminName, String companyId, String role, String email, String avatar,
                            String accountDocId, String verifiedPin) {
        String safeCompany = (companyId == null) ? "" : companyId.trim();
        String safeName = (adminName == null) ? "" : adminName.trim();
        String safeRole = (role == null || role.trim().isEmpty()) ? "محاسب أول" : role.trim();
        String safeDocId = (accountDocId == null || accountDocId.trim().isEmpty()) ? safeCompany : accountDocId.trim();

        SharedPreferences.Editor ed = sp.edit()
                .putBoolean("logged_in", true)
                .putBoolean("has_saved_session", !safeCompany.isEmpty() && !safeName.isEmpty())
                .putString("admin_name", safeName)
                .putString("company_id", safeCompany)
                .putString("account_doc_id", safeDocId)
                .putString("role", safeRole)
                .putString("email", email == null ? "" : email.trim())
                .putString("avatar", avatar == null ? "" : avatar.trim());
        if (verifiedPin != null && !verifiedPin.trim().isEmpty()) {
            ed.putString("pin_hash", sha256(safeCompany + ":" + verifiedPin.trim()));
        }
        ed.apply();
    }

    public void unlockSavedSession() {
        if (hasSavedSession()) {
            sp.edit().putBoolean("logged_in", true).apply();
        }
    }

    public boolean verifyOfflinePin(String username, String pin) {
        if (!hasSavedSession() || username == null || pin == null) return false;
        if (!username.trim().equals(getAdminName())) return false;
        String stored = sp.getString("pin_hash", "");
        if (stored.isEmpty()) return false;
        return stored.equals(sha256(getCompanyId() + ":" + pin.trim()));
    }

    public void lockSession() {
        sp.edit().putBoolean("logged_in", false).apply();
    }

    public void clearSession() {
        sp.edit()
                .remove("logged_in")
                .remove("has_saved_session")
                .remove("admin_name")
                .remove("company_id")
                .remove("account_doc_id")
                .remove("role")
                .remove("email")
                .remove("avatar")
                .remove("pin_hash")
                .apply();
    }

    public String getCompanyId() {
        return sp.getString("company_id", "");
    }

    public String getAccountDocId() {
        String docId = sp.getString("account_doc_id", "");
        return docId.isEmpty() ? getCompanyId() : docId;
    }

    public String getAdminName() {
        return sp.getString("admin_name", "");
    }

    public void setAdminName(String name) {
        if (name != null && !name.trim().isEmpty()) {
            sp.edit().putString("admin_name", name.trim()).apply();
        }
    }

    public String getRole() {
        return sp.getString("role", "محاسب أول");
    }

    public String getEmail() {
        return sp.getString("email", "");
    }

    public String getAvatar() {
        return sp.getString("avatar", "");
    }

    public boolean isFounder() {
        if (!hasSavedSession()) return false;
        String cid = getCompanyId();
        String email = getEmail();
        String name = getAdminName();
        return FOUNDER_COMPANY.equals(cid)
                || FOUNDER_EMAIL.equalsIgnoreCase(email)
                || FOUNDER_NAME.equals(name);
    }

    public boolean isSystemAdmin() {
        return isFounder() || "مدير نظام رئيسي".equals(getRole());
    }

    public String getCompanyGmail() {
        return sp.getString("gmail_" + getCompanyId(), "");
    }

    public void setCompanyGmail(String gmail) {
        sp.edit().putString("gmail_" + getCompanyId(), gmail == null ? "" : gmail.trim()).apply();
    }

    public String getTvWifiIp() {
        return sp.getString("tv_wifi_ip", "");
    }

    public void setTvWifiIp(String ip) {
        sp.edit().putString("tv_wifi_ip", ip == null ? "" : ip.trim()).apply();
    }

    private static String sha256(String input) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            byte[] hash = md.digest(input.getBytes(StandardCharsets.UTF_8));
            StringBuilder sb = new StringBuilder(hash.length * 2);
            for (byte b : hash) {
                sb.append(String.format("%02x", b));
            }
            return sb.toString();
        } catch (Exception e) {
            return "";
        }
    }
}
