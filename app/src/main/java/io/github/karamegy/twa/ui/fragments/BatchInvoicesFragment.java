package io.github.karamegy.twa.ui.fragments;

import android.app.AlertDialog;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.text.InputType;
import android.view.Gravity;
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
import com.google.firebase.firestore.FieldValue;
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
        Button btnNew = UiKit.button(requireContext(), "➕ طلب جملة كابيتر جديد", UiKit.C_PRIMARY);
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

        root.addView(UiKit.kpiGrid(
                requireContext(),
                new String[]{"إجمالي الجملة", "قيد التجهيز", "مع السائق", "تم التسليم"},
                new TextView[]{tvTotal, tvPending, tvShipping, tvDelivered},
                new int[]{UiKit.C_PRIMARY, UiKit.C_AMBER, UiKit.C_CYAN, UiKit.C_EMERALD}
        ));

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
        if (!isAdded() || getContext() == null) return;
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
        if (batches.isEmpty()) {
            listBox.addView(UiKit.label(requireContext(), "لا توجد طلبات جملة مسجلة حالياً."));
            return;
        }
        for (int idx = batches.size() - 1; idx >= 0; idx--) {
            Models.Invoice inv = batches.get(idx);
            MaterialCardView c = UiKit.card(requireContext());
            LinearLayout b = UiKit.cardBody(requireContext(), c);

            LinearLayout top = UiKit.row(requireContext());
            TextView tvId = new TextView(requireContext());
            tvId.setText(inv.id + "  •  " + inv.client);
            tvId.setTextColor(UiKit.C_PRIMARY_DARK);
            tvId.setTextSize(14f);
            tvId.setTypeface(null, Typeface.BOLD);
            tvId.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            top.addView(tvId);
            boolean isCancelled = Models.isCancelledInvoice(inv);
            top.addView(UiKit.badge(requireContext(), inv.orderStatus,
                    isCancelled ? Color.parseColor("#FFE4E6") : Color.parseColor("#EEF2FF"),
                    isCancelled ? UiKit.C_ROSE : UiKit.C_PRIMARY));
            b.addView(top);

            TextView info = new TextView(requireContext());
            info.setText("💳 " + inv.paymentType + "  |  📦 " + inv.items.size() + " أصناف  |  📅 " + inv.date
                    + (inv.deliveryAddress.isEmpty() ? "" : "\n📍 " + inv.deliveryAddress));
            info.setTextColor(UiKit.C_MUTED);
            info.setTextSize(11.5f);
            b.addView(info);

            LinearLayout fin = new LinearLayout(requireContext());
            fin.setOrientation(LinearLayout.HORIZONTAL);
            fin.setGravity(Gravity.CENTER_VERTICAL);
            GradientDrawable fBg = new GradientDrawable();
            fBg.setColor(Color.parseColor("#F8FAFC"));
            fBg.setCornerRadius(UiKit.dp(requireContext(), 10));
            fin.setBackground(fBg);
            fin.setPadding(UiKit.dp(requireContext(), 10), UiKit.dp(requireContext(), 7), UiKit.dp(requireContext(), 10), UiKit.dp(requireContext(), 7));
            LinearLayout.LayoutParams flp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            flp.topMargin = UiKit.dp(requireContext(), 6);
            fin.setLayoutParams(flp);

            TextView tvTot = new TextView(requireContext());
            tvTot.setText("الإجمالي: " + UiKit.fmtMoney(inv.total));
            tvTot.setTextColor(UiKit.C_PRIMARY);
            tvTot.setTextSize(13.5f);
            tvTot.setTypeface(null, Typeface.BOLD);
            tvTot.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

            TextView tvProf = UiKit.badge(requireContext(), "الربح: " + UiKit.fmtMoney(inv.profit), Color.parseColor("#D1FAE5"), UiKit.C_EMERALD);
            fin.addView(tvTot);
            fin.addView(tvProf);
            b.addView(fin);

            LinearLayout acts = UiKit.row(requireContext());
            acts.setPadding(0, UiKit.dp(requireContext(), 8), 0, 0);

            Button btnView = UiKit.smallButton(requireContext(), "👁️ معاينة / PDF", UiKit.C_PRIMARY, Color.WHITE);
            btnView.setOnClickListener(v -> UiKit.showInvoicePreviewDialog(requireContext(), inv, session.getCompanyId()));

            Button btnStatus = UiKit.smallButton(requireContext(), "🚚 الحالة", Color.parseColor("#FEF3C7"), Color.parseColor("#B45309"));
            btnStatus.setOnClickListener(v -> changeStatusDialog(inv));

            Button btnEta = UiKit.smallButton(requireContext(), inv.etaSubmitted ? "ETA ✓" : "🏛️ ETA", Color.parseColor("#EEF2FF"), UiKit.C_PRIMARY);
            btnEta.setOnClickListener(v -> {
                if (!inv.etaSubmitted) {
                    btnEta.setEnabled(false);
                    btnEta.setText("⏳ ...");
                    FirestoreRepo.submitInvoiceToEta(inv, session.getCompanyId(), (ok, msg) -> {
                        if (isAdded() && getContext() != null) {
                            if (!ok) {
                                btnEta.setEnabled(true);
                                btnEta.setText("🏛️ ETA");
                            }
                            UiKit.toast(getContext(), msg);
                        }
                    });
                }
            });

            Button btnDel = UiKit.smallButton(requireContext(), "🗑️", Color.parseColor("#FFE4E6"), UiKit.C_ROSE);
            btnDel.setOnClickListener(v -> deleteBatch(inv));

            acts.addView(btnView);
            acts.addView(btnStatus);
            acts.addView(btnEta);
            acts.addView(btnDel);
            b.addView(acts);

            c.setOnClickListener(v -> UiKit.showInvoicePreviewDialog(requireContext(), inv, session.getCompanyId()));
            listBox.addView(c);
        }
    }

    private void openNewBatchDialog() {
        final List<Models.Client> snapClients = new ArrayList<>(clients);
        final List<Models.Product> snapProducts = new ArrayList<>(products);
        if (snapClients.isEmpty() || snapProducts.isEmpty()) {
            UiKit.toast(requireContext(), "⚠️ يرجى إضافة عملاء وأصناف أولاً");
            return;
        }
        List<Models.InvoiceItem> cart = new ArrayList<>();

        LinearLayout box = new LinearLayout(requireContext());
        box.setOrientation(LinearLayout.VERTICAL);
        int p = UiKit.dp(requireContext(), 14);
        box.setPadding(p, p, p, p);

        List<String> clientNames = new ArrayList<>();
        for (Models.Client c : snapClients) clientNames.add(c.name);
        List<String> prodLabels = new ArrayList<>();
        for (Models.Product pr : snapProducts) {
            prodLabels.add(pr.name + " (" + UiKit.fmtMoney(pr.sellPrice) + " | متاح: " + UiKit.fmtQty(pr.qty) + ")");
        }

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
            if (idx < 0 || idx >= snapProducts.size()) return;
            Models.Product pr = snapProducts.get(idx);
            double q;
            try { q = Double.parseDouble(etQty.getText().toString().trim()); } catch (Exception e) { q = 0; }
            double alreadyInCart = 0;
            for (Models.InvoiceItem existing : cart) {
                if ((pr.docId != null && pr.docId.equals(existing.productDocId)) || pr.code.equals(existing.code)) {
                    alreadyInCart += existing.qty;
                }
            }
            if (q <= 0 || (alreadyInCart + q) > pr.qty) {
                UiKit.toast(getContext(), "⚠️ الكمية غير صالحة أو تتجاوز المتاح بالمخزن (" + UiKit.fmtQty(Math.max(0, pr.qty - alreadyInCart)) + ")");
                return;
            }
            Models.InvoiceItem merged = null;
            for (Models.InvoiceItem existing : cart) {
                if ((pr.docId != null && pr.docId.equals(existing.productDocId)) || pr.code.equals(existing.code)) {
                    merged = existing;
                    break;
                }
            }
            if (merged != null) {
                merged.qty += q;
                merged.subtotal = merged.qty * merged.unitPrice;
            } else {
                Models.InvoiceItem it = new Models.InvoiceItem();
                it.code = pr.code;
                it.productDocId = pr.docId == null ? "" : pr.docId;
                it.prodName = pr.name;
                it.qty = q;
                it.unitPrice = pr.sellPrice;
                it.buyPrice = pr.buyPrice;
                it.subtotal = q * pr.sellPrice;
                cart.add(it);
            }
            StringBuilder sb = new StringBuilder();
            double sum = 0;
            for (Models.InvoiceItem ci : cart) {
                sum += ci.subtotal;
                sb.append("• ").append(ci.prodName).append(" × ").append(UiKit.fmtQty(ci.qty)).append(" = ").append(UiKit.fmtMoney(ci.subtotal)).append("\n");
            }
            sb.append("الإجمالي: ").append(UiKit.fmtMoney(sum));
            tvCart.setText(sb.toString());
        });
        box.addView(btnAddCart);
        box.addView(tvCart);

        EditText etDisc = UiKit.input(requireContext(), "خصم كابيتر تشجيعي (ج.م)", InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL);
        etDisc.setText("0");
        box.addView(etDisc);

        ScrollView sv = new ScrollView(requireContext());
        sv.addView(box);

        new AlertDialog.Builder(requireContext())
                .setTitle("إنشاء طلب جملة كابيتر جديد")
                .setView(sv)
                .setPositiveButton("اعتماد وحفظ الطلب", (d, w) -> {
                    if (cart.isEmpty()) {
                        UiKit.toast(getContext(), "⚠️ أضف صنفاً واحداً على الأقل");
                        return;
                    }
                    int cIdx = spClient.getSelectedItemPosition();
                    if (cIdx < 0 || cIdx >= snapClients.size()) return;
                    Models.Client client = snapClients.get(cIdx);

                    double rawDisc;
                    try { rawDisc = Double.parseDouble(etDisc.getText().toString().trim()); } catch (Exception e) { rawDisc = 0; }
                    double subtotal = 0, rawProfit = 0;
                    List<Map<String, Object>> itemsMaps = new ArrayList<>();
                    FirebaseFirestore db = FirebaseFirestore.getInstance();

                    for (Models.InvoiceItem ci : cart) {
                        subtotal += ci.subtotal;
                        rawProfit += (ci.unitPrice - ci.buyPrice) * ci.qty;
                        Map<String, Object> im = new HashMap<>();
                        im.put("code", ci.code);
                        im.put("productDocId", ci.productDocId == null ? "" : ci.productDocId);
                        im.put("prodName", ci.prodName);
                        im.put("qty", ci.qty);
                        im.put("unitPrice", ci.unitPrice);
                        im.put("buyPrice", ci.buyPrice);
                        im.put("subtotal", ci.subtotal);
                        itemsMaps.add(im);

                        String targetDocId = ci.productDocId;
                        if (targetDocId == null || targetDocId.isEmpty()) {
                            for (Models.Product pr : snapProducts) {
                                if (pr.code.equals(ci.code) && pr.docId != null) {
                                    targetDocId = pr.docId;
                                    break;
                                }
                            }
                        }
                        if (targetDocId != null && !targetDocId.isEmpty()) {
                            Map<String, Object> pu = new HashMap<>();
                            pu.put("qty", FieldValue.increment(-ci.qty));
                            db.collection("products").document(targetDocId).update(pu);
                        }
                    }

                    double disc = Math.max(0, Math.min(rawDisc, subtotal));
                    double grand = Math.max(0, subtotal - disc);
                    double netProfit = rawProfit - disc;
                    String batchId = "CPT-" + (10000 + new Random().nextInt(90000));
                    String payType = spPay.getSelectedItem().toString();
                    String today = UiKit.today();
                    long nowTs = System.currentTimeMillis();

                    Map<String, Object> inv = new HashMap<>();
                    inv.put("id", batchId);
                    inv.put("companyId", session.getCompanyId());
                    inv.put("client", client.name);
                    inv.put("clientId", client.docId == null ? "" : client.docId);
                    inv.put("isBatch", true);
                    inv.put("isCapiter", true);
                    inv.put("paymentType", payType);
                    inv.put("orderStatus", "قيد التجهيز");
                    inv.put("deliveryAddress", etAddr.getText().toString().trim());
                    inv.put("items", itemsMaps);
                    inv.put("subtotal", subtotal);
                    inv.put("discount", disc);
                    inv.put("total", grand);
                    inv.put("profit", netProfit);
                    inv.put("date", today);
                    inv.put("createdAt", nowTs);
                    inv.put("etaSubmitted", false);
                    db.collection("invoices").add(inv);

                    Map<String, Object> tx = new HashMap<>();
                    tx.put("companyId", session.getCompanyId());
                    tx.put("id", "TX-" + (1000 + new Random().nextInt(9000)));
                    tx.put("invoiceId", batchId);
                    tx.put("type", payType.contains("نقدي") ? "إيراد" : "آجل");
                    tx.put("amount", grand);
                    tx.put("clientId", client.docId == null ? "" : client.docId);
                    tx.put("clientName", client.name);
                    tx.put("desc", "طلب شحنة كابيتر " + batchId + " (" + client.name + ")");
                    tx.put("date", today);
                    tx.put("createdAt", nowTs);
                    db.collection("transactions").add(tx);

                    UiKit.toast(getContext(), "✓ تم حفظ طلب كابيتر " + batchId);
                })
                .setNegativeButton("إلغاء", null)
                .show();
    }

    private void changeStatusDialog(Models.Invoice inv) {
        if (inv.docId == null) return;
        String[] arr = STATUS_LIST.toArray(new String[0]);
        new AlertDialog.Builder(requireContext())
                .setTitle("تحديث حالة الشحنة " + inv.id)
                .setItems(arr, (d, which) -> {
                    String newStatus = arr[which];
                    boolean wasCancelled = "ملغي".equals(inv.orderStatus);
                    boolean nowCancelled = "ملغي".equals(newStatus);
                    FirebaseFirestore db = FirebaseFirestore.getInstance();
                    Map<String, Object> upd = new HashMap<>();
                    upd.put("orderStatus", newStatus);
                    db.collection("invoices").document(inv.docId).update(upd);

                    if (!wasCancelled && nowCancelled) {
                        adjustBatchStock(db, inv, +1);
                        FirestoreRepo.deleteLinkedTransactions(session.getCompanyId(), null, inv.id);
                    } else if (wasCancelled && !nowCancelled) {
                        adjustBatchStock(db, inv, -1);
                    }
                    UiKit.toast(getContext(), "✓ تم تغيير الحالة إلى: " + newStatus);
                })
                .show();
    }

    private void adjustBatchStock(FirebaseFirestore db, Models.Invoice inv, int sign) {
        for (Models.InvoiceItem it : inv.items) {
            if (it.qty <= 0) continue;
            String targetDocId = it.productDocId;
            if (targetDocId == null || targetDocId.isEmpty()) {
                for (Models.Product pr : products) {
                    if (pr.code.equals(it.code) && pr.docId != null) {
                        targetDocId = pr.docId;
                        break;
                    }
                }
            }
            if (targetDocId != null && !targetDocId.isEmpty()) {
                Map<String, Object> pu = new HashMap<>();
                pu.put("qty", FieldValue.increment(sign * it.qty));
                db.collection("products").document(targetDocId).update(pu);
            }
        }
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

    private void deleteBatch(Models.Invoice inv) {
        new AlertDialog.Builder(requireContext())
                .setTitle("حذف طلب الجملة " + inv.id)
                .setMessage("سيتم استرجاع كميات الأصناف للمخزن وحذف الشحنة وحركتها من الخزنة.")
                .setPositiveButton("حذف", (d, w) -> {
                    FirebaseFirestore db = FirebaseFirestore.getInstance();
                    if (!"ملغي".equals(inv.orderStatus)) {
                        adjustBatchStock(db, inv, +1);
                    }
                    if (inv.docId != null) db.collection("invoices").document(inv.docId).delete();
                    FirestoreRepo.deleteLinkedTransactions(session.getCompanyId(), null, inv.id);
                    UiKit.toast(getContext(), "✓ تم حذف الشحنة واسترجاع المخزون");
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
