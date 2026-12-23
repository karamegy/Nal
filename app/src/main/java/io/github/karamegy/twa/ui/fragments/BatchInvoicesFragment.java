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

public class BatchInvoicesFragment extends Fragment {

    private SessionManager session;
    private final List<ListenerRegistration> regs = new ArrayList<>();
    private List<Models.Invoice> allInvoices = new ArrayList<>();
    private List<Models.Client> clients = new ArrayList<>();
    private List<Models.Product> products = new ArrayList<>();

    private TextView tvTotal, tvPending, tvShipping, tvDelivered;
    private LinearLayout listBox;
    private static final List<String> STATUS_LIST = Arrays.asList("قيد التجهيز", "مع السائق", "تم التسليم", "ملغي");

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        session = new SessionManager(requireContext());
        LinearLayout root = new LinearLayout(requireContext());
        View page = UiKit.pageScroll(requireContext(), root);

        LinearLayout topBtns = UiKit.row(requireContext());
        Button btnNew = UiKit.button(requireContext(), "➕ إنشاء طلب جملة كابيتر جديد", UiKit.C_PRIMARY);
        btnNew.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        btnNew.setOnClickListener(v -> openNewBatchDialog());

        Button btnWaybill = UiKit.smallButton(requireContext(), "🚚 بيان السائق PDF", UiKit.C_EMERALD, Color.WHITE);
        btnWaybill.setOnClickListener(v -> exportDriverWaybillPdf());
        topBtns.addView(btnNew);
        topBtns.addView(btnWaybill);
        root.addView(topBtns);

        tvTotal = new TextView(requireContext());
        tvPending = new TextView(requireContext());
        tvShipping = new TextView(requireContext());
        tvDelivered = new TextView(requireContext());

        root.addView(UiKit.kpiCard(requireContext(), "إجمالي طلبات الجملة", tvTotal, UiKit.C_PRIMARY));
        root.addView(UiKit.kpiCard(requireContext(), "قيد التجهيز والتجميع", tvPending, UiKit.C_AMBER));
        root.addView(UiKit.kpiCard(requireContext(), "مع السائق (قيد التوصيل)", tvShipping, UiKit.C_CYAN));
        root.addView(UiKit.kpiCard(requireContext(), "تم التسليم والتحصيل", tvDelivered, UiKit.C_EMERALD));

        listBox = new LinearLayout(requireContext());
        listBox.setOrientation(LinearLayout.VERTICAL);
        root.addView(listBox);

        String cid = session.getCompanyId();
        regs.add(FirestoreRepo.listenInvoices(cid, list -> { allInvoices = list; renderList(); }));
        regs.add(FirestoreRepo.listenClients(cid, list -> clients = list));
        regs.add(FirestoreRepo.listenProducts(cid, list -> products = list));

        return page;
    }

    private void renderList() {
        if (!isAdded()) return;
        List<Models.Invoice> batches = new ArrayList<>();
        int pending = 0, shipping = 0, delivered = 0;
        for (Models.Invoice i : allInvoices) {
            if (i.isBatch) {
                batches.add(i);
                if ("مع السائق".equals(i.orderStatus)) shipping++;
                else if ("تم التسليم".equals(i.orderStatus)) delivered++;
                else if (!"ملغي".equals(i.orderStatus)) pending++;
            }
        }
        tvTotal.setText(batches.size() + " طلب");
        tvPending.setText(pending + " طلب");
        tvShipping.setText(shipping + " طلب");
        tvDelivered.setText(delivered + " طلب");

        listBox.removeAllViews();
        for (int idx = batches.size() - 1; idx >= 0; idx--) {
            Models.Invoice inv = batches.get(idx);
            MaterialCardView c = UiKit.card(requireContext());
            LinearLayout b = UiKit.cardBody(requireContext(), c);

            LinearLayout top = UiKit.row(requireContext());
            TextView tvId = new TextView(requireContext());
            tvId.setText(inv.id + " • " + inv.client);
            tvId.setTextColor(UiKit.C_PRIMARY);
            tvId.setTextSize(14f);
            tvId.setTypeface(null, Typeface.BOLD);
            tvId.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            top.addView(tvId);
            top.addView(UiKit.badge(requireContext(), inv.orderStatus, Color.parseColor("#EEF2FF"), UiKit.C_PRIMARY));
            b.addView(top);

            TextView info = new TextView(requireContext());
            info.setText("الدفع: " + inv.paymentType + " | الأصناف: " + inv.items.size()
                    + "\nالعنوان: " + (inv.deliveryAddress.isEmpty() ? "عنوان المحل" : inv.deliveryAddress)
                    + "\nالإجمالي: " + UiKit.fmtMoney(inv.total) + " | الربح: +" + UiKit.fmtMoney(inv.profit) + " | " + inv.date);
            info.setTextColor(UiKit.C_TEXT);
            info.setTextSize(12f);
            b.addView(info);

            LinearLayout acts = UiKit.row(requireContext());
            acts.setPadding(0, UiKit.dp(requireContext(), 8), 0, 0);

            Button btnStatus = UiKit.smallButton(requireContext(), "🚚 تغيير الحالة", Color.parseColor("#FEF3C7"), Color.parseColor("#B45309"));
            btnStatus.setOnClickListener(v -> changeStatusDialog(inv));

            Button btnEta = UiKit.smallButton(requireContext(), inv.etaSubmitted ? "ETA ✓" : "🏛️ ETA", Color.parseColor("#EEF2FF"), UiKit.C_PRIMARY);
            btnEta.setOnClickListener(v -> {
                if (!inv.etaSubmitted) {
                    FirestoreRepo.submitInvoiceToEta(inv, session.getCompanyId(), (ok, msg) -> {
                        if (isAdded()) UiKit.toast(requireContext(), msg);
                    });
                }
            });

            Button btnPdf = UiKit.smallButton(requireContext(), "📄 PDF", UiKit.C_PRIMARY, Color.WHITE);
            btnPdf.setOnClickListener(v -> exportBatchPdf(inv));

            Button btnShare = UiKit.smallButton(requireContext(), "💬 واتساب", UiKit.C_EMERALD, Color.WHITE);
            btnShare.setOnClickListener(v -> shareBatch(inv));

            Button btnDel = UiKit.smallButton(requireContext(), "🗑️", Color.parseColor("#FFE4E6"), UiKit.C_ROSE);
            btnDel.setOnClickListener(v -> deleteBatch(inv));

            acts.addView(btnStatus);
            acts.addView(btnEta);
            acts.addView(btnPdf);
            acts.addView(btnShare);
            acts.addView(btnDel);
            b.addView(acts);

            listBox.addView(c);
        }
    }

    private void openNewBatchDialog() {
        if (clients.isEmpty() || products.isEmpty()) {
            UiKit.toast(requireContext(), "⚠️ يرجى إضافة عملاء وأصناف أولاً");
            return;
        }
        List<Models.InvoiceItem> cart = new ArrayList<>();

        LinearLayout box = new LinearLayout(requireContext());
        box.setOrientation(LinearLayout.VERTICAL);
        int p = UiKit.dp(requireContext(), 14);
        box.setPadding(p, p, p, p);

        List<String> clientNames = new ArrayList<>();
        for (Models.Client c : clients) clientNames.add(c.name);
        List<String> prodLabels = new ArrayList<>();
        for (Models.Product pr : products) prodLabels.add(pr.name + " (" + pr.sellPrice + " ج.م | متاح: " + pr.qty + ")");

        box.addView(UiKit.label(requireContext(), "المحل / العميل"));
        Spinner spClient = UiKit.spinner(requireContext(), clientNames);
        box.addView(spClient);

        box.addView(UiKit.label(requireContext(), "طريقة السداد والتسهيل"));
        Spinner spPay = UiKit.spinner(requireContext(), Arrays.asList("نقدي عند التسليم", "آجل 14 يوم", "آجل 30 يوم", "محفظة كابيتر"));
        box.addView(spPay);

        box.addView(UiKit.label(requireContext(), "عنوان التسليم"));
        EditText etAddr = UiKit.input(requireContext(), "مثال: الهرم - محل التقوى");
        box.addView(etAddr);

        box.addView(UiKit.label(requireContext(), "إضافة صنف للسلة"));
        Spinner spProd = UiKit.spinner(requireContext(), prodLabels);
        box.addView(spProd);
        EditText etQty = UiKit.input(requireContext(), "الكمية (كرتونة/وحدة)", InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL);
        etQty.setText("1");
        box.addView(etQty);

        TextView tvCart = new TextView(requireContext());
        tvCart.setText("السلة فارغة — اضغط إضافة صنف");
        tvCart.setTextColor(UiKit.C_PRIMARY);
        tvCart.setTextSize(12f);

        Button btnAddCart = UiKit.button(requireContext(), "➕ إضافة الصنف للطلب", UiKit.C_EMERALD);
        btnAddCart.setOnClickListener(v -> {
            int idx = spProd.getSelectedItemPosition();
            Models.Product pr = products.get(idx);
            double q;
            try { q = Double.parseDouble(etQty.getText().toString().trim()); } catch (Exception e) { q = 1; }
            if (q <= 0 || q > pr.qty) {
                UiKit.toast(requireContext(), "⚠️ الكمية أكبر من المتاح");
                return;
            }
            Models.InvoiceItem it = new Models.InvoiceItem();
            it.code = pr.code;
            it.prodName = pr.name;
            it.qty = q;
            it.unitPrice = pr.sellPrice;
            it.buyPrice = pr.buyPrice;
            it.subtotal = q * pr.sellPrice;
            cart.add(it);
            StringBuilder sb = new StringBuilder();
            double sum = 0;
            for (Models.InvoiceItem ci : cart) {
                sum += ci.subtotal;
                sb.append("• ").append(ci.prodName).append(" × ").append(ci.qty).append(" = ").append(UiKit.fmtMoney(ci.subtotal)).append("\n");
            }
            sb.append("الإجمالي: ").append(UiKit.fmtMoney(sum));
            tvCart.setText(sb.toString());
        });
        box.addView(btnAddCart);
        box.addView(tvCart);

        EditText etDisc = UiKit.input(requireContext(), "خصم كابيتر تشجيعي (ج.م)", InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL);
        etDisc.setText("0");
        box.addView(etDisc);

        android.widget.ScrollView sv = new android.widget.ScrollView(requireContext());
        sv.addView(box);

        new AlertDialog.Builder(requireContext())
                .setTitle("إنشاء طلب جملة كابيتر جديد")
                .setView(sv)
                .setPositiveButton("اعتماد وحفظ الطلب", (d, w) -> {
                    if (cart.isEmpty()) {
                        UiKit.toast(requireContext(), "⚠️ أضف صنفاً واحداً على الأقل");
                        return;
                    }
                    double disc;
                    try { disc = Double.parseDouble(etDisc.getText().toString().trim()); } catch (Exception e) { disc = 0; }
                    double subtotal = 0, profit = 0;
                    List<Map<String, Object>> itemsMaps = new ArrayList<>();
                    FirebaseFirestore db = FirebaseFirestore.getInstance();

                    for (Models.InvoiceItem ci : cart) {
                        subtotal += ci.subtotal;
                        profit += (ci.unitPrice - ci.buyPrice) * ci.qty;
                        Map<String, Object> im = new HashMap<>();
                        im.put("code", ci.code);
                        im.put("prodName", ci.prodName);
                        im.put("qty", ci.qty);
                        im.put("unitPrice", ci.unitPrice);
                        im.put("subtotal", ci.subtotal);
                        itemsMaps.add(im);

                        for (Models.Product pr : products) {
                            if (pr.code.equals(ci.code) && pr.docId != null) {
                                Map<String, Object> pu = new HashMap<>();
                                pu.put("qty", Math.max(0, pr.qty - ci.qty));
                                db.collection("products").document(pr.docId).update(pu);
                                break;
                            }
                        }
                    }

                    double grand = Math.max(0, subtotal - disc);
                    String batchId = "CPT-" + (10000 + new Random().nextInt(90000));
                    String clientName = clientNames.get(spClient.getSelectedItemPosition());
                    String payType = spPay.getSelectedItem().toString();
                    String today = UiKit.today();

                    Map<String, Object> inv = new HashMap<>();
                    inv.put("id", batchId);
                    inv.put("companyId", session.getCompanyId());
                    inv.put("client", clientName);
                    inv.put("isBatch", true);
                    inv.put("isCapiter", true);
                    inv.put("paymentType", payType);
                    inv.put("orderStatus", "قيد التجهيز");
                    inv.put("deliveryAddress", etAddr.getText().toString().trim());
                    inv.put("items", itemsMaps);
                    inv.put("subtotal", subtotal);
                    inv.put("discount", disc);
                    inv.put("total", grand);
                    inv.put("profit", profit);
                    inv.put("date", today);
                    inv.put("etaSubmitted", false);
                    db.collection("invoices").add(inv);

                    Map<String, Object> tx = new HashMap<>();
                    tx.put("companyId", session.getCompanyId());
                    tx.put("id", "TX-" + (1000 + new Random().nextInt(9000)));
                    tx.put("type", payType.contains("نقدي") ? "إيراد" : "آجل");
                    tx.put("amount", grand);
                    tx.put("desc", "طلب شحنة كابيتر " + batchId + " (" + clientName + ")");
                    tx.put("date", today);
                    db.collection("transactions").add(tx);

                    UiKit.toast(requireContext(), "✓ تم حفظ طلب كابيتر " + batchId);
                })
                .setNegativeButton("إلغاء", null)
                .show();
    }

    private void changeStatusDialog(Models.Invoice inv) {
        String[] arr = STATUS_LIST.toArray(new String[0]);
        new AlertDialog.Builder(requireContext())
                .setTitle("تحديث حالة الشحنة " + inv.id)
                .setItems(arr, (d, which) -> {
                    Map<String, Object> upd = new HashMap<>();
                    upd.put("orderStatus", arr[which]);
                    FirebaseFirestore.getInstance().collection("invoices").document(inv.docId).update(upd);
                    UiKit.toast(requireContext(), "✓ تم تغيير الحالة إلى: " + arr[which]);
                })
                .show();
    }

    private void exportBatchPdf(Models.Invoice inv) {
        List<String> lines = new ArrayList<>();
        lines.add("رقم الشحنة: " + inv.id);
        lines.add("المحل / العميل: " + inv.client);
        lines.add("العنوان: " + inv.deliveryAddress);
        lines.add("طريقة السداد: " + inv.paymentType + " | الحالة: " + inv.orderStatus);
        lines.add("-----------------------------------------");
        for (Models.InvoiceItem it : inv.items) {
            lines.add("• " + it.prodName + " | كمية: " + it.qty + " | إجمالي: " + UiKit.fmtMoney(it.subtotal));
        }
        lines.add("-----------------------------------------");
        lines.add("الخصم: " + UiKit.fmtMoney(inv.discount));
        lines.add("المبلغ المطلوب تحصيله: " + UiKit.fmtMoney(inv.total));
        UiKit.exportLinesAsPdf(requireContext(), "EIDCO-Order-" + inv.id + ".pdf", "إذن تسليم وشحنة جملة - EIDCO B2B", lines);
    }

    private void exportDriverWaybillPdf() {
        List<String> lines = new ArrayList<>();
        lines.add("معرف الشركة: " + session.getCompanyId() + " | التاريخ: " + UiKit.today());
        lines.add("-----------------------------------------");
        int n = 1;
        for (Models.Invoice inv : allInvoices) {
            if (inv.isBatch && !"ملغي".equals(inv.orderStatus)) {
                lines.add((n++) + ". " + inv.id + " | " + inv.client + " | " + UiKit.fmtMoney(inv.total) + " | " + inv.orderStatus);
            }
        }
        UiKit.exportLinesAsPdf(requireContext(), "EIDCO-Waybill-" + UiKit.today() + ".pdf", "بيان خط سير السائق والشحنات", lines);
    }

    private void shareBatch(Models.Invoice inv) {
        StringBuilder sb = new StringBuilder();
        sb.append("📦 *EIDCO B2B // طلب شحنة كابيتر*\n");
        sb.append("🆔 رقم: ").append(inv.id).append("\n");
        sb.append("🏪 العميل: ").append(inv.client).append("\n");
        sb.append("📍 العنوان: ").append(inv.deliveryAddress).append("\n");
        sb.append("💳 السداد: ").append(inv.paymentType).append(" | الحالة: ").append(inv.orderStatus).append("\n");
        for (Models.InvoiceItem it : inv.items) {
            sb.append("• ").append(it.prodName).append(" × ").append(it.qty).append(" = ").append(UiKit.fmtMoney(it.subtotal)).append("\n");
        }
        sb.append("💰 *الإجمالي المطلوب: ").append(UiKit.fmtMoney(inv.total)).append("*");
        UiKit.shareText(requireContext(), "طلب كابيتر " + inv.id, sb.toString());
    }

    private void deleteBatch(Models.Invoice inv) {
        new AlertDialog.Builder(requireContext())
                .setTitle("حذف طلب الجملة " + inv.id)
                .setMessage("سيتم استرجاع كميات الأصناف للمخزن وحذف الشحنة.")
                .setPositiveButton("حذف", (d, w) -> {
                    FirebaseFirestore db = FirebaseFirestore.getInstance();
                    for (Models.InvoiceItem it : inv.items) {
                        for (Models.Product pr : products) {
                            if (pr.code.equals(it.code) && pr.docId != null) {
                                Map<String, Object> pu = new HashMap<>();
                                pu.put("qty", pr.qty + it.qty);
                                db.collection("products").document(pr.docId).update(pu);
                                break;
                            }
                        }
                    }
                    if (inv.docId != null) db.collection("invoices").document(inv.docId).delete();
                    UiKit.toast(requireContext(), "✓ تم حذف الشحنة واسترجاع المخزون");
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
