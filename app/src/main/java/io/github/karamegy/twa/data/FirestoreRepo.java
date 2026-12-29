package io.github.karamegy.twa.data;

import android.os.Handler;
import android.os.Looper;
import android.util.Log;

import com.google.android.gms.tasks.Task;
import com.google.android.gms.tasks.Tasks;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.ListenerRegistration;
import com.google.firebase.firestore.SetOptions;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class FirestoreRepo {
    private static final String TAG = "FirestoreRepo";
    public static final String ETA_API_URL = "https://nal-app-2026.vercel.app/api/submit-invoice";
    public static final List<String> BACKUP_COLLECTIONS = Arrays.asList(
            "accounts", "clients", "client_payments", "products", "invoices",
            "transactions", "accounts_tree", "documents_tree", "messages",
            "stories", "learning_logs", "migrations", "fleet_locations",
            "settings", "shipments", "tv_remote"
    );

    // المجموعات المسموح باستعادتها أو تصفيرها دون المساس بسجل الحسابات الرئيسي (accounts)
    private static final Set<String> DATA_COLLECTIONS = new HashSet<>(Arrays.asList(
            "clients", "client_payments", "products", "invoices",
            "transactions", "accounts_tree", "documents_tree", "messages",
            "stories", "learning_logs", "migrations", "fleet_locations",
            "settings", "shipments", "tv_remote"
    ));

    private static final ExecutorService EXEC = Executors.newCachedThreadPool();
    private static final Handler MAIN = new Handler(Looper.getMainLooper());

    public interface Callback<T> {
        void onResult(T data);
    }

    public interface ActionCallback {
        void onDone(boolean ok, String message);
    }

    public static FirebaseFirestore db() {
        return FirebaseFirestore.getInstance();
    }

    public static FirebaseAuth auth() {
        return FirebaseAuth.getInstance();
    }

    public static void runBg(Runnable task) {
        EXEC.execute(task);
    }

    public static void runMain(Runnable task) {
        MAIN.post(task);
    }

    public static void ensureSignedIn(Runnable onReady) {
        if (auth().getCurrentUser() != null) {
            onReady.run();
        } else {
            auth().signInAnonymously()
                    .addOnSuccessListener(r -> onReady.run())
                    .addOnFailureListener(e -> {
                        Log.w(TAG, "Anonymous sign-in fallback: " + e.getMessage());
                        onReady.run();
                    });
        }
    }

    private static int cmpDateAndTs(String d1, long ts1, String id1, String d2, long ts2, String id2) {
        String s1 = d1 == null ? "" : d1;
        String s2 = d2 == null ? "" : d2;
        int c = s1.compareTo(s2);
        if (c != 0) return c;
        c = Long.compare(ts1, ts2);
        if (c != 0) return c;
        return (id1 == null ? "" : id1).compareTo(id2 == null ? "" : id2);
    }

    public static ListenerRegistration listenInvoices(String companyId, Callback<List<Models.Invoice>> cb) {
        return db().collection("invoices").whereEqualTo("companyId", companyId)
                .addSnapshotListener((snap, err) -> {
                    if (err != null) Log.w(TAG, "listenInvoices error: " + err.getMessage());
                    if (snap == null) return;
                    List<Models.Invoice> out = new ArrayList<>();
                    for (DocumentSnapshot d : snap.getDocuments()) {
                        out.add(Models.Invoice.from(d.getId(), d.getData()));
                    }
                    Collections.sort(out, (a, b) -> cmpDateAndTs(a.date, a.createdAt, a.id, b.date, b.createdAt, b.id));
                    cb.onResult(out);
                });
    }

    public static ListenerRegistration listenProducts(String companyId, Callback<List<Models.Product>> cb) {
        return db().collection("products").whereEqualTo("companyId", companyId)
                .addSnapshotListener((snap, err) -> {
                    if (err != null) Log.w(TAG, "listenProducts error: " + err.getMessage());
                    if (snap == null) return;
                    List<Models.Product> out = new ArrayList<>();
                    for (DocumentSnapshot d : snap.getDocuments()) {
                        out.add(Models.Product.from(d.getId(), d.getData()));
                    }
                    Collections.sort(out, (a, b) -> a.name.compareToIgnoreCase(b.name));
                    cb.onResult(out);
                });
    }

    public static ListenerRegistration listenClients(String companyId, Callback<List<Models.Client>> cb) {
        return db().collection("clients").whereEqualTo("companyId", companyId)
                .addSnapshotListener((snap, err) -> {
                    if (err != null) Log.w(TAG, "listenClients error: " + err.getMessage());
                    if (snap == null) return;
                    List<Models.Client> out = new ArrayList<>();
                    for (DocumentSnapshot d : snap.getDocuments()) {
                        out.add(Models.Client.from(d.getId(), d.getData()));
                    }
                    Collections.sort(out, (a, b) -> a.name.compareToIgnoreCase(b.name));
                    cb.onResult(out);
                });
    }

    public static ListenerRegistration listenTransactions(String companyId, Callback<List<Models.TransactionItem>> cb) {
        return db().collection("transactions").whereEqualTo("companyId", companyId)
                .addSnapshotListener((snap, err) -> {
                    if (err != null) Log.w(TAG, "listenTransactions error: " + err.getMessage());
                    if (snap == null) return;
                    List<Models.TransactionItem> out = new ArrayList<>();
                    for (DocumentSnapshot d : snap.getDocuments()) {
                        out.add(Models.TransactionItem.from(d.getId(), d.getData()));
                    }
                    Collections.sort(out, (a, b) -> cmpDateAndTs(a.date, a.createdAt, a.id, b.date, b.createdAt, b.id));
                    cb.onResult(out);
                });
    }

    public static ListenerRegistration listenPayments(String companyId, Callback<List<Models.ClientPayment>> cb) {
        return db().collection("client_payments").whereEqualTo("companyId", companyId)
                .addSnapshotListener((snap, err) -> {
                    if (err != null) Log.w(TAG, "listenPayments error: " + err.getMessage());
                    if (snap == null) return;
                    List<Models.ClientPayment> out = new ArrayList<>();
                    for (DocumentSnapshot d : snap.getDocuments()) {
                        out.add(Models.ClientPayment.from(d.getId(), d.getData()));
                    }
                    Collections.sort(out, (a, b) -> cmpDateAndTs(a.date, a.createdAt, a.id, b.date, b.createdAt, b.id));
                    cb.onResult(out);
                });
    }

    public static ListenerRegistration listenAccountsTree(String companyId, Callback<List<Models.AccountTreeNode>> cb) {
        return db().collection("accounts_tree").whereEqualTo("companyId", companyId)
                .addSnapshotListener((snap, err) -> {
                    if (err != null) Log.w(TAG, "listenAccountsTree error: " + err.getMessage());
                    if (snap == null) return;
                    List<Models.AccountTreeNode> out = new ArrayList<>();
                    for (DocumentSnapshot d : snap.getDocuments()) {
                        out.add(Models.AccountTreeNode.from(d.getId(), d.getData()));
                    }
                    cb.onResult(out);
                });
    }

    public static ListenerRegistration listenDocuments(String companyId, Callback<List<Models.DocumentNode>> cb) {
        return db().collection("documents_tree").whereEqualTo("companyId", companyId)
                .addSnapshotListener((snap, err) -> {
                    if (err != null) Log.w(TAG, "listenDocuments error: " + err.getMessage());
                    if (snap == null) return;
                    List<Models.DocumentNode> out = new ArrayList<>();
                    for (DocumentSnapshot d : snap.getDocuments()) {
                        Models.DocumentNode node = Models.DocumentNode.from(d.getId(), d.getData());
                        if (!"المدفوعات والتحويلات البنكية".equals(node.category)) {
                            out.add(node);
                        }
                    }
                    cb.onResult(out);
                });
    }

    public static ListenerRegistration listenFleet(String companyId, Callback<List<Models.VehicleItem>> cb) {
        return db().collection("fleet_locations").whereEqualTo("companyId", companyId)
                .addSnapshotListener((snap, err) -> {
                    if (err != null) Log.w(TAG, "listenFleet error: " + err.getMessage());
                    if (snap == null) return;
                    List<Models.VehicleItem> out = new ArrayList<>();
                    for (DocumentSnapshot d : snap.getDocuments()) {
                        out.add(Models.VehicleItem.from(d.getId(), d.getData()));
                    }
                    cb.onResult(out);
                });
    }

    public static ListenerRegistration listenShipments(String companyId, Callback<List<Models.ShipmentItem>> cb) {
        return db().collection("shipments").whereEqualTo("companyId", companyId)
                .addSnapshotListener((snap, err) -> {
                    if (err != null) Log.w(TAG, "listenShipments error: " + err.getMessage());
                    if (snap == null) return;
                    List<Models.ShipmentItem> out = new ArrayList<>();
                    for (DocumentSnapshot d : snap.getDocuments()) {
                        out.add(Models.ShipmentItem.from(d.getId(), d.getData()));
                    }
                    cb.onResult(out);
                });
    }

    public static ListenerRegistration listenAllAccounts(Callback<List<Models.Account>> cb) {
        return db().collection("accounts").addSnapshotListener((snap, err) -> {
            if (err != null) Log.w(TAG, "listenAllAccounts error: " + err.getMessage());
            if (snap == null) return;
            List<Models.Account> out = new ArrayList<>();
            for (DocumentSnapshot d : snap.getDocuments()) {
                out.add(Models.Account.from(d.getId(), d.getData()));
            }
            cb.onResult(out);
        });
    }

    public static ListenerRegistration listenComplaints(Callback<List<Models.ComplaintItem>> cb) {
        return db().collection("messages").addSnapshotListener((snap, err) -> {
            if (err != null) Log.w(TAG, "listenComplaints error: " + err.getMessage());
            if (snap == null) return;
            List<Models.ComplaintItem> out = new ArrayList<>();
            for (DocumentSnapshot d : snap.getDocuments()) {
                Map<String, Object> m = d.getData();
                if (m == null) continue;
                String type = Models.str(m, "type", "");
                if ("شكوى نظام".equals(type) || m.containsKey("message") || m.containsKey("reason")) {
                    out.add(Models.ComplaintItem.from(d.getId(), m));
                }
            }
            cb.onResult(out);
        });
    }

    /** إزالة حركات الخزنة المرتبطة بفاتورة أو دفعة سداد عند الحذف لمنع تضخم رصيد الخزنة */
    public static void deleteLinkedTransactions(String companyId, String paymentId, String invoiceId) {
        if (companyId == null || companyId.isEmpty()) return;
        db().collection("transactions").whereEqualTo("companyId", companyId).get()
                .addOnSuccessListener(snap -> {
                    for (DocumentSnapshot d : snap.getDocuments()) {
                        Map<String, Object> m = d.getData();
                        if (m == null) continue;
                        boolean match = false;
                        if (paymentId != null && !paymentId.isEmpty()) {
                            String pid = Models.str(m, "paymentId", "");
                            if (paymentId.equals(pid)) match = true;
                        }
                        if (!match && invoiceId != null && !invoiceId.isEmpty()) {
                            String invId = Models.str(m, "invoiceId", "");
                            String desc = Models.str(m, "desc", "");
                            if (invoiceId.equals(invId) || desc.contains(invoiceId)) {
                                match = true;
                            }
                        }
                        if (match) {
                            db().collection("transactions").document(d.getId()).delete();
                        }
                    }
                });
    }

    /** حذف أو تحديث دفعة عميل مرتبطة بحركة خزنة عند تعديل/حذف الحركة */
    public static void syncOrDeleteLinkedPayment(String companyId, String paymentId, Double newAmountOrNullToDelete) {
        if (companyId == null || companyId.isEmpty() || paymentId == null || paymentId.isEmpty()) return;
        db().collection("client_payments")
                .whereEqualTo("companyId", companyId)
                .whereEqualTo("id", paymentId)
                .get()
                .addOnSuccessListener(snap -> {
                    for (DocumentSnapshot d : snap.getDocuments()) {
                        if (newAmountOrNullToDelete == null) {
                            db().collection("client_payments").document(d.getId()).delete();
                        } else {
                            Map<String, Object> upd = new HashMap<>();
                            upd.put("amount", newAmountOrNullToDelete);
                            db().collection("client_payments").document(d.getId()).update(upd);
                        }
                    }
                });
    }

    /** إرسال الفاتورة إلى مصلحة الضرائب المصرية ETA عبر خادم Vercel */
    public static void submitInvoiceToEta(Models.Invoice inv, String companyId, ActionCallback cb) {
        EXEC.execute(() -> {
            HttpURLConnection conn = null;
            try {
                JSONObject invObj = new JSONObject();
                invObj.put("id", inv.id);
                invObj.put("companyId", companyId);
                invObj.put("client", inv.client);
                invObj.put("clientId", inv.clientId == null ? "" : inv.clientId);
                invObj.put("productCode", inv.productCode == null ? "" : inv.productCode);
                invObj.put("productName", inv.productName == null ? "" : inv.productName);
                invObj.put("qty", inv.qty);
                invObj.put("unitPrice", inv.unitPrice);
                invObj.put("subtotal", inv.subtotal > 0 ? inv.subtotal : inv.total);
                invObj.put("discount", inv.discount);
                invObj.put("total", inv.total);
                invObj.put("date", inv.date);
                invObj.put("isBatch", inv.isBatch);
                invObj.put("paymentType", inv.paymentType == null ? "" : inv.paymentType);
                invObj.put("deliveryAddress", inv.deliveryAddress == null ? "" : inv.deliveryAddress);
                if (inv.items != null && !inv.items.isEmpty()) {
                    JSONArray itemsArr = new JSONArray();
                    for (Models.InvoiceItem it : inv.items) {
                        JSONObject io = new JSONObject();
                        io.put("code", it.code);
                        io.put("prodName", it.prodName);
                        io.put("qty", it.qty);
                        io.put("unitPrice", it.unitPrice);
                        io.put("subtotal", it.subtotal);
                        itemsArr.put(io);
                    }
                    invObj.put("items", itemsArr);
                }

                JSONObject payload = new JSONObject();
                payload.put("invoiceData", invObj);

                URL url = new URL(ETA_API_URL);
                conn = (HttpURLConnection) url.openConnection();
                conn.setRequestMethod("POST");
                conn.setRequestProperty("Content-Type", "application/json");
                conn.setRequestProperty("Accept", "application/json");
                conn.setConnectTimeout(15000);
                conn.setReadTimeout(20000);
                conn.setDoOutput(true);
                try (OutputStream os = conn.getOutputStream()) {
                    os.write(payload.toString().getBytes(StandardCharsets.UTF_8));
                }

                int code = conn.getResponseCode();
                InputStream is = (code >= 200 && code < 300) ? conn.getInputStream() : conn.getErrorStream();
                StringBuilder sb = new StringBuilder();
                if (is != null) {
                    try (BufferedReader br = new BufferedReader(new InputStreamReader(is, StandardCharsets.UTF_8))) {
                        String line;
                        while ((line = br.readLine()) != null) sb.append(line);
                    }
                }
                String body = sb.toString().trim();
                JSONObject res;
                try {
                    res = body.isEmpty() ? new JSONObject() : new JSONObject(body);
                } catch (Exception parseEx) {
                    String preview = body.length() > 140 ? body.substring(0, 140) : body;
                    MAIN.post(() -> cb.onDone(false, "❌ رد غير صالح من خادم الضرائب (HTTP " + code + "): " + preview));
                    return;
                }

                boolean ok = code >= 200 && code < 300 && res.optBoolean("success", false);
                if (ok && inv.docId != null) {
                    Map<String, Object> upd = new HashMap<>();
                    upd.put("etaSubmitted", true);
                    Object etaResp = res.opt("response");
                    if (etaResp instanceof JSONObject) {
                        upd.put("etaResponse", jsonToMap((JSONObject) etaResp));
                    } else if (etaResp != null && etaResp != JSONObject.NULL) {
                        upd.put("etaResponse", String.valueOf(etaResp));
                    }
                    db().collection("invoices").document(inv.docId).update(upd)
                            .addOnSuccessListener(v -> MAIN.post(() -> cb.onDone(true, "✅ تم اعتماد وإرسال الفاتورة للضرائب بنجاح")))
                            .addOnFailureListener(e -> MAIN.post(() -> cb.onDone(true, "✅ أُرسلت للضرائب (تعذر تحديث العلامة محلياً: " + e.getMessage() + ")")));
                } else {
                    String errMsg = res.optString("error", "رفضت مصلحة الضرائب الفاتورة (" + code + ")");
                    MAIN.post(() -> cb.onDone(false, "❌ " + errMsg));
                }
            } catch (Exception e) {
                MAIN.post(() -> cb.onDone(false, "❌ خطأ اتصال الضرائب: " + e.getMessage()));
            } finally {
                if (conn != null) conn.disconnect();
            }
        });
    }

    /** تصدير نسخة احتياطية JSON لكل مجموعات الشركة */
    public static void exportCompanyBackupJson(String companyId, String adminName, Callback<String> cb) {
        ensureSignedIn(() -> {
            JSONObject root = new JSONObject();
            JSONObject cols = new JSONObject();
            try {
                root.put("companyId", companyId);
                root.put("adminName", adminName);
                root.put("exportDate", new java.util.Date().toString());
                root.put("collections", cols);
            } catch (Exception ignored) {}

            int[] remaining = {BACKUP_COLLECTIONS.size()};
            for (String col : BACKUP_COLLECTIONS) {
                db().collection(col).whereEqualTo("companyId", companyId).get()
                        .addOnCompleteListener(task -> {
                            JSONArray arr = new JSONArray();
                            if (task.isSuccessful() && task.getResult() != null) {
                                for (DocumentSnapshot d : task.getResult().getDocuments()) {
                                    Map<String, Object> data = d.getData();
                                    if (data != null) {
                                        JSONObject obj = mapToJson(data);
                                        try { obj.put("docId", d.getId()); } catch (Exception ignored) {}
                                        arr.put(obj);
                                    }
                                }
                            }
                            synchronized (cols) {
                                try { cols.put(col, arr); } catch (Exception ignored) {}
                                remaining[0]--;
                                if (remaining[0] == 0) {
                                    String result;
                                    try { result = root.toString(2); }
                                    catch (Exception e) { result = root.toString(); }
                                    final String finalJson = result;
                                    MAIN.post(() -> cb.onResult(finalJson));
                                }
                            }
                        });
            }
        });
    }

    /** استعادة نسخة احتياطية JSON إلى السحابة بأمان (عزل كامل ومنع الكتابة فوق accounts أو مجموعات غير مصرحة) */
    public static void importCompanyBackupJson(String companyId, String jsonStr, ActionCallback cb) {
        if (companyId == null || companyId.trim().isEmpty()) {
            MAIN.post(() -> cb.onDone(false, "معرف الشركة غير صالح"));
            return;
        }
        EXEC.execute(() -> {
            try {
                JSONObject root = new JSONObject(jsonStr);
                JSONObject cols = root.optJSONObject("collections");
                if (cols == null) {
                    MAIN.post(() -> cb.onDone(false, "ملف النسخة الاحتياطية غير صالح"));
                    return;
                }
                List<Task<?>> writeTasks = new ArrayList<>();
                Iterator<String> keys = cols.keys();
                while (keys.hasNext()) {
                    String col = keys.next();
                    // حماية صارمة: السماح فقط بمجموعات بيانات العمل المعزولة ومنع استبدال accounts
                    if (!DATA_COLLECTIONS.contains(col)) continue;
                    JSONArray arr = cols.optJSONArray(col);
                    if (arr == null) continue;
                    for (int i = 0; i < arr.length(); i++) {
                        JSONObject item = arr.optJSONObject(i);
                        if (item == null) continue;
                        Map<String, Object> map = jsonToMap(item);
                        String rawDocId = Models.str(map, "docId", "");
                        map.remove("docId");
                        map.put("companyId", companyId);
                        if (!rawDocId.isEmpty() && rawDocId.startsWith(companyId)) {
                            writeTasks.add(db().collection(col).document(rawDocId).set(map, SetOptions.merge()));
                        } else {
                            writeTasks.add(db().collection(col).add(map));
                        }
                    }
                }
                if (writeTasks.isEmpty()) {
                    MAIN.post(() -> cb.onDone(false, "لا توجد سجلات صالحة للاستيراد داخل الملف"));
                    return;
                }
                int totalCount = writeTasks.size();
                Tasks.whenAllComplete(writeTasks).addOnCompleteListener(all -> {
                    int okCount = 0;
                    for (Task<?> t : writeTasks) {
                        if (t.isSuccessful()) okCount++;
                    }
                    final int finalOk = okCount;
                    if (finalOk > 0) {
                        MAIN.post(() -> cb.onDone(true, "✓ تم استيراد ورفع " + finalOk + " من " + totalCount + " سجل إلى السحابة بنجاح"));
                    } else {
                        MAIN.post(() -> cb.onDone(false, "❌ تعذر رفع السجلات للسحابة، تحقق من الاتصال والصلاحيات"));
                    }
                });
            } catch (Exception e) {
                MAIN.post(() -> cb.onDone(false, "خطأ استيراد JSON: " + e.getMessage()));
            }
        });
    }

    /** إعادة ضبط المصنع لبيانات العمل المعزولة مع الحفاظ على سجل الدخول الأساسي */
    public static void factoryResetCompany(String companyId, ActionCallback cb) {
        if (companyId == null || companyId.trim().isEmpty()) {
            MAIN.post(() -> cb.onDone(false, "معرف الشركة غير صالح"));
            return;
        }
        ensureSignedIn(() -> {
            List<Task<com.google.firebase.firestore.QuerySnapshot>> queries = new ArrayList<>();
            List<String> colNames = new ArrayList<>(DATA_COLLECTIONS);
            for (String col : colNames) {
                queries.add(db().collection(col).whereEqualTo("companyId", companyId).get());
            }
            Tasks.whenAllComplete(queries).addOnCompleteListener(qAll -> {
                List<Task<Void>> deletes = new ArrayList<>();
                for (int i = 0; i < colNames.size(); i++) {
                    Task<com.google.firebase.firestore.QuerySnapshot> qt = queries.get(i);
                    if (qt.isSuccessful() && qt.getResult() != null) {
                        String col = colNames.get(i);
                        for (DocumentSnapshot d : qt.getResult().getDocuments()) {
                            deletes.add(db().collection(col).document(d.getId()).delete());
                        }
                    }
                }
                if (deletes.isEmpty()) {
                    MAIN.post(() -> cb.onDone(true, "✓ لا توجد بيانات مسجلة — الحساب نظيف تماماً"));
                    return;
                }
                Tasks.whenAllComplete(deletes).addOnCompleteListener(dAll -> {
                    int deleted = 0;
                    for (Task<Void> dt : deletes) {
                        if (dt.isSuccessful()) deleted++;
                    }
                    final int finalDel = deleted;
                    MAIN.post(() -> cb.onDone(true, "✓ تم تصفير ومسح " + finalDel + " سجل من بيانات الحساب السحابية"));
                });
            });
        });
    }

    private static JSONObject mapToJson(Map<String, Object> map) {
        JSONObject obj = new JSONObject();
        for (Map.Entry<String, Object> e : map.entrySet()) {
            try {
                Object val = e.getValue();
                if (val instanceof Map) {
                    @SuppressWarnings("unchecked")
                    Map<String, Object> sub = (Map<String, Object>) val;
                    obj.put(e.getKey(), mapToJson(sub));
                } else if (val instanceof List) {
                    JSONArray a = new JSONArray();
                    for (Object o : (List<?>) val) {
                        if (o instanceof Map) {
                            @SuppressWarnings("unchecked")
                            Map<String, Object> sub = (Map<String, Object>) o;
                            a.put(mapToJson(sub));
                        } else {
                            a.put(o);
                        }
                    }
                    obj.put(e.getKey(), a);
                } else if (val instanceof com.google.firebase.Timestamp) {
                    obj.put(e.getKey(), ((com.google.firebase.Timestamp) val).toDate().getTime());
                } else {
                    obj.put(e.getKey(), val);
                }
            } catch (Exception ignored) {}
        }
        return obj;
    }

    private static Map<String, Object> jsonToMap(JSONObject obj) {
        Map<String, Object> map = new HashMap<>();
        Iterator<String> it = obj.keys();
        while (it.hasNext()) {
            String k = it.next();
            Object v = obj.opt(k);
            if (v instanceof JSONObject) {
                map.put(k, jsonToMap((JSONObject) v));
            } else if (v instanceof JSONArray) {
                List<Object> list = new ArrayList<>();
                JSONArray a = (JSONArray) v;
                for (int i = 0; i < a.length(); i++) {
                    Object o = a.opt(i);
                    if (o instanceof JSONObject) list.add(jsonToMap((JSONObject) o));
                    else list.add(o);
                }
                map.put(k, list);
            } else if (v != JSONObject.NULL) {
                map.put(k, v);
            }
        }
        return map;
    }
}
