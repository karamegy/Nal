package io.github.karamegy.twa.core;

import android.content.Context;
import android.content.SharedPreferences;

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
        return sp.getBoolean("logged_in", false) && !getCompanyId().isEmpty();
    }

    public void saveSession(String adminName, String companyId, String role, String email, String avatar) {
        sp.edit()
                .putBoolean("logged_in", true)
                .putString("admin_name", adminName == null ? FOUNDER_NAME : adminName)
                .putString("company_id", (companyId == null || companyId.isEmpty()) ? FOUNDER_COMPANY : companyId)
                .putString("role", role == null ? "مدير نظام رئيسي" : role)
                .putString("email", email == null ? "" : email)
                .putString("avatar", avatar == null ? "" : avatar)
                .apply();
    }

    public void lockSession() {
        sp.edit().putBoolean("logged_in", false).apply();
    }

    public String getCompanyId() {
        return sp.getString("company_id", FOUNDER_COMPANY);
    }

    public String getAdminName() {
        return sp.getString("admin_name", FOUNDER_NAME);
    }

    public void setAdminName(String name) {
        sp.edit().putString("admin_name", name).apply();
    }

    public String getRole() {
        return sp.getString("role", "مدير نظام رئيسي");
    }

    public String getEmail() {
        return sp.getString("email", "");
    }

    public boolean isFounder() {
        String name = getAdminName();
        String cid = getCompanyId();
        String email = getEmail();
        return FOUNDER_NAME.equals(name)
                || FOUNDER_COMPANY.equals(cid)
                || FOUNDER_EMAIL.equalsIgnoreCase(email)
                || name.contains("كرم");
    }

    public String getCompanyGmail() {
        return sp.getString("gmail_" + getCompanyId(), "");
    }

    public void setCompanyGmail(String gmail) {
        sp.edit().putString("gmail_" + getCompanyId(), gmail).apply();
    }

    public String getTvWifiIp() {
        return sp.getString("tv_wifi_ip", "");
    }

    public void setTvWifiIp(String ip) {
        sp.edit().putString("tv_wifi_ip", ip == null ? "" : ip.trim()).apply();
    }
}
