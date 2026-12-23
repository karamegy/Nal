package io.github.karamegy.twa.ui;

import android.app.AlertDialog;
import android.content.Intent;
import android.os.Bundle;
import android.view.MenuItem;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.appcompat.app.ActionBarDrawerToggle;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.GravityCompat;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.drawerlayout.widget.DrawerLayout;
import androidx.fragment.app.Fragment;

import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.navigation.NavigationView;

import java.util.ArrayList;
import java.util.List;

import io.github.karamegy.twa.R;
import io.github.karamegy.twa.core.SessionManager;
import io.github.karamegy.twa.core.UiKit;
import io.github.karamegy.twa.data.FirestoreRepo;
import io.github.karamegy.twa.ui.fragments.AccountsTreeFragment;
import io.github.karamegy.twa.ui.fragments.AdminPanelFragment;
import io.github.karamegy.twa.ui.fragments.BatchInvoicesFragment;
import io.github.karamegy.twa.ui.fragments.ChatFragment;
import io.github.karamegy.twa.ui.fragments.ClientsFragment;
import io.github.karamegy.twa.ui.fragments.DashboardFragment;
import io.github.karamegy.twa.ui.fragments.DocumentsFragment;
import io.github.karamegy.twa.ui.fragments.IntelligenceFragment;
import io.github.karamegy.twa.ui.fragments.InventoryFragment;
import io.github.karamegy.twa.ui.fragments.InvoicesFragment;
import io.github.karamegy.twa.ui.fragments.MapFleetFragment;
import io.github.karamegy.twa.ui.fragments.ProfileFragment;
import io.github.karamegy.twa.ui.fragments.SettingsFragment;
import io.github.karamegy.twa.ui.fragments.VaultFragment;

public class MainActivity extends AppCompatActivity implements NavigationView.OnNavigationItemSelectedListener {

    private DrawerLayout drawerLayout;
    private MaterialToolbar toolbar;
    private NavigationView navView;
    private TextView tvRssTicker, tvCompanyBanner;
    private SessionManager session;
    private final List<String> rssNews = new ArrayList<>();

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        session = new SessionManager(this);
        if (!session.isLoggedIn()) {
            startActivity(new Intent(this, AuthActivity.class));
            finish();
            return;
        }

        setContentView(R.layout.activity_main);
        drawerLayout = findViewById(R.id.drawerLayout);
        toolbar = findViewById(R.id.mainToolbar);
        navView = findViewById(R.id.navigationView);
        tvRssTicker = findViewById(R.id.tvRssTicker);
        tvCompanyBanner = findViewById(R.id.tvCompanyBanner);

        // حل مشكلة تداخل شريط الساعة وأزرار التنقل في Android 15/16 (SDK 36 Edge-to-Edge)
        View rssBar = findViewById(R.id.rssBar);
        View fragBox = findViewById(R.id.fragmentContainer);
        View fabTv = findViewById(R.id.btnFloatingTv);
        int basePadH = UiKit.dp(this, 10);
        int basePadV = UiKit.dp(this, 6);
        int baseFabMargin = UiKit.dp(this, 18);

        ViewCompat.setOnApplyWindowInsetsListener(drawerLayout, (v, insets) -> {
            Insets sys = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            if (rssBar != null) {
                rssBar.setPadding(basePadH, basePadV + sys.top, basePadH, basePadV);
            }
            if (fragBox != null) {
                fragBox.setPadding(0, 0, 0, sys.bottom);
            }
            if (fabTv != null && fabTv.getLayoutParams() instanceof ViewGroup.MarginLayoutParams) {
                ViewGroup.MarginLayoutParams lp = (ViewGroup.MarginLayoutParams) fabTv.getLayoutParams();
                lp.bottomMargin = baseFabMargin + sys.bottom;
                fabTv.setLayoutParams(lp);
            }
            if (navView != null) {
                navView.setPadding(0, sys.top, 0, sys.bottom);
            }
            return insets;
        });

        setSupportActionBar(toolbar);
        ActionBarDrawerToggle toggle = new ActionBarDrawerToggle(
                this, drawerLayout, toolbar, android.R.string.ok, android.R.string.cancel);
        drawerLayout.addDrawerListener(toggle);
        toggle.syncState();

        navView.setNavigationItemSelectedListener(this);
        navView.getMenu().setGroupVisible(R.id.group_founder, session.isFounder());

        View header = navView.getHeaderView(0);
        if (header != null) {
            ((TextView) header.findViewById(R.id.navHeaderAdmin)).setText(session.getAdminName());
            ((TextView) header.findViewById(R.id.navHeaderCompany)).setText(session.getCompanyId());
        }

        tvCompanyBanner.setText("معرف الشركة: " + session.getCompanyId() + " • " + session.getAdminName());
        findViewById(R.id.btnQuickLock).setOnClickListener(v -> lockAndExit());
        fabTv.setOnClickListener(v -> {
            UiKit.haptic(this);
            startActivity(new Intent(this, TvActivity.class));
        });

        rssNews.add("🚀 مرحباً بكم في EIDCO 3D Business OS النسخة الأندرويد النيتف الخام");
        rssNews.add("☁️ العزل التام والتزامن اللحظي مع Firebase مفعّل بالكامل");
        refreshRssTicker();
        tvRssTicker.setSelected(true);
        findViewById(R.id.btnAddRss).setOnClickListener(v -> openAddNewsDialog());

        FirestoreRepo.ensureSignedIn(() -> {
            if (savedInstanceState == null) {
                openSection(R.id.nav_dashboard);
            }
        });
    }

    public void updateRssDynamic(String headline) {
        if (headline != null && !headline.isEmpty()) {
            rssNews.add(0, headline);
            if (rssNews.size() > 8) rssNews.remove(rssNews.size() - 1);
            refreshRssTicker();
        }
    }

    private void refreshRssTicker() {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < rssNews.size(); i++) {
            sb.append(rssNews.get(i));
            if (i < rssNews.size() - 1) sb.append("   ✦   ");
        }
        tvRssTicker.setText(sb.toString());
        tvRssTicker.setSelected(true);
    }

    private void openAddNewsDialog() {
        EditText et = UiKit.input(this, "اكتب نص الخبر العاجل لشريط RSS...");
        new AlertDialog.Builder(this)
                .setTitle("إضافة خبر لشريط RSS")
                .setView(et)
                .setPositiveButton("نشر الآن", (d, w) -> {
                    String txt = et.getText().toString().trim();
                    if (!txt.isEmpty()) {
                        updateRssDynamic("📌 [عاجل] " + txt);
                        UiKit.toast(this, "✓ تم نشر الخبر في الشريط");
                    }
                })
                .setNegativeButton("إلغاء", null)
                .show();
    }

    public void openSection(int menuId) {
        Fragment f = null;
        String title = "EIDCO Business OS";

        if (menuId == R.id.nav_dashboard) { f = new DashboardFragment(); title = "لوحة المؤشرات والتحكم"; }
        else if (menuId == R.id.nav_invoices) { f = new InvoicesFragment(); title = "الفواتير الفردية"; }
        else if (menuId == R.id.nav_batch_invoices) { f = new BatchInvoicesFragment(); title = "طلبات كابيتر والجملة"; }
        else if (menuId == R.id.nav_inventory) { f = new InventoryFragment(); title = "المخزن والأصناف"; }
        else if (menuId == R.id.nav_clients) { f = new ClientsFragment(); title = "حسابات العملاء"; }
        else if (menuId == R.id.nav_accounts_tree) { f = new AccountsTreeFragment(); title = "شجرة الحسابات والدليل"; }
        else if (menuId == R.id.nav_documents) { f = new DocumentsFragment(); title = "شجرة المستندات والمدفوعات"; }
        else if (menuId == R.id.nav_vault) { f = new VaultFragment(); title = "الخزنة النقدية"; }
        else if (menuId == R.id.nav_map) { f = new MapFleetFragment(); title = "خريطة الأسطول GPS"; }
        else if (menuId == R.id.nav_chat) { f = new ChatFragment(); title = "الشات والاتصالات"; }
        else if (menuId == R.id.nav_intelligence) { f = new IntelligenceFragment(); title = "مركز الذكاء والتعلم"; }
        else if (menuId == R.id.nav_profile) { f = new ProfileFragment(); title = "الملف الشخصي"; }
        else if (menuId == R.id.nav_admin_panel) { f = new AdminPanelFragment(); title = "إدارة الحسابات والشكاوى"; }
        else if (menuId == R.id.nav_settings) { f = new SettingsFragment(); title = "الإعدادات والنسخ"; }
        else if (menuId == R.id.nav_tv) { startActivity(new Intent(this, TvActivity.class)); return; }
        else if (menuId == R.id.nav_remote) { startActivity(new Intent(this, RemoteActivity.class)); return; }
        else if (menuId == R.id.nav_lock) { lockAndExit(); return; }

        if (f != null) {
            toolbar.setTitle(title);
            navView.setCheckedItem(menuId);
            getSupportFragmentManager().beginTransaction()
                    .replace(R.id.fragmentContainer, f)
                    .commit();
        }
    }

    public void lockAndExit() {
        UiKit.haptic(this);
        session.lockSession();
        Intent i = new Intent(this, AuthActivity.class);
        i.putExtra("locked", true);
        startActivity(i);
        finish();
    }

    @Override
    public boolean onNavigationItemSelected(@NonNull MenuItem item) {
        UiKit.haptic(this);
        openSection(item.getItemId());
        drawerLayout.closeDrawer(GravityCompat.START);
        return true;
    }

    @Override
    public void onBackPressed() {
        if (drawerLayout.isDrawerOpen(GravityCompat.START)) {
            drawerLayout.closeDrawer(GravityCompat.START);
        } else {
            super.onBackPressed();
        }
    }
}
