package io.github.karamegy.twa.data;

import android.os.Handler;
import android.os.Looper;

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
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class FirestoreRepo {
    public static final String ETA_API_URL = "https://nal-app-2026.vercel.app/api/submit-invoice";
    public static final List<String> BACKUP_COLLECTIONS = Arrays.asList(
            "accounts", "clients", "client_payments", "products", "invoices",
            "transactions", "accounts_tree", "documents_tree", "messages",
            "stories", "learning_logs", "migrations", "fleet_locations",
            "settings", "shipments"
    );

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

    public static void ensureSignedIn(Runnable onReady) {
        if (auth().getCurrentUser() != null) {
            onReady.run();
        } else {
            auth().signInAnonymously()
                    .addOnSuccessListener(r -> onReady.run())
                    .addOnFailureListener(e -> onReady.run());
        }
    }

    public static ListenerRegistration listenInvoices(String companyId, Callback<List<Models.Invoice>> cb) {
        return db().collection("invoices").whereEqualTo("companyId", companyId)
                .addSnapshotListener((snap, err) -> {
                    if (snap == null) return;
                    List<Models.Invoice> out = new ArrayList<>();
                    for (DocumentSnapshot d : snap.getDocuments()) {
                        out.add(Models.Invoice.from(d.getId(), d.getData()));
                    }
                    cb.onResult(out);
                });
    }

    public static ListenerRegistration listenProducts(String companyId, Callback<List<Models.Product>> cb) {
        return db().collection("products").whereEqualTo("companyId", companyId)
                .addSnapshotListener((snap, err) -> {
                    if (snap == null) return;
                    List<Models.Product> out = new ArrayList<>();
                    for (DocumentSnapshot d : snap.getDocuments()) {
                        out.add(Models.Product.from(d.getId(), d.getData()));
                    }
                    cb.onResult(out);
                });
    }

    public static ListenerRegistration listenClients(String companyId, Callback<List<Models.Client>> cb) {
        return db().collection("clients").whereEqualTo("companyId", companyId)
                .addSnapshotListener((snap, err) -> {
                    if (snap == null) return;
                    List<Models.Client> out = new ArrayList<>();
                    for (DocumentSnapshot d : snap.getDocuments()) {
                        out.add(Models.Client.from(d.getId(), d.getData()));
                    }
                    cb.onResult(out);
                });
    }

    public static ListenerRegistration listenTransactions(String companyId, Callback<List<Models.TransactionItem>> cb) {
        return db().collection("transactions").whereEqualTo("companyId", companyId)
                .addSnapshotListener((snap, err) -> {
                    if (snap == null) return;
                    List<Models.TransactionItem> out = new ArrayList<>();
                    for (DocumentSnapshot d : snap.getDocuments()) {
                        out.add(Models.TransactionItem.from(d.getId(), d.getData()));
                    }
                    cb.onResult(out);
                });
    }

    public static ListenerRegistration listenPayments(String companyId, Callback<List<Models.ClientPayment>> cb) {
        return db().collection("client_payments").whereEqualTo("companyId", companyId)
                .addSnapshotListener((snap, err) -> {
                    if (snap == null) return;
                    List<Models.ClientPayment> out = new ArrayList<>();
                    for (DocumentSnapshot d : snap.getDocuments()) {
                        out.add(Models.ClientPayment.from(d.getId(), d.getData()));
                    }
                    cb.onResult(out);
                });
    }

    public static ListenerRegistration listenAccountsTree(String companyId, Callback<List<Models.AccountTreeNode>> cb) {
        return db().collection("accounts_tree").whereEqualTo("companyId", companyId)
                .addSnapshotListener((snap, err) -> {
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

    /** إرسال الفاتورة إلى مصلحة الضرائب المصرية ETA عبر خادم Vercel */
    public static void submitInvoiceToEta(Models.Invoice inv, String companyId, ActionCallback cb) {
        EXEC.execute(() -> {
            try {
                JSONObject invObj = new JSONObject();
                invObj.put("id", inv.id);
                invObj.put("companyId", companyId);
                invObj.put("client", inv.client);
                invObj.put("total", inv.total);
                invObj.put("date", inv.date);
                invObj.put("isBatch", inv.isBatch);
                JSONObject payload = new JSONObject();
                payload.put("invoiceData", invObj);

                URL url = new URL(ETA_API_URL);
                HttpURLConnection conn = (HttpURLConnection) url.openConnection();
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
                JSONObject res = new JSONObject(sb.toString());
                boolean ok = code >= 200 && code < 300 && res.optBoolean("success", false);
                if (ok && inv.docId != null) {
                    Map<String, Object> upd = new HashMap<>();
                    upd.put("etaSubmitted", true);
                    db().collection("invoices").document(inv.docId).update(upd);
                    MAIN.post(() -> cb.onDone(true, "✅ تم اعتماد وإرسال الفاتورة للضرائب بنجاح"));
                } else {
                    String errMsg = res.optString("error", "رفضت مصلحة الضرائب الفاتورة (" + code + ")");
                    MAIN.post(() -> cb.onDone(false, "❌ " + errMsg));
                }
            } catch (Exception e) {
                MAIN.post(() -> cb.onDone(false, "❌ خطأ اتصال الضرائب: " + e.getMessage()));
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
                                    try { cb.onResult(root.toString(2)); }
                                    catch (Exception e) { cb.onResult(root.toString()); }
                                }
                            }
                        });
            }
        });
    }

    /** استعادة نسخة احتياطية JSON إلى السحابة */
    public static void importCompanyBackupJson(String companyId, String jsonStr, ActionCallback cb) {
        ensureSignedIn(() -> {
            try {
                JSONObject root = new JSONObject(jsonStr);
                JSONObject cols = root.optJSONObject("collections");
                if (cols == null) {
                    cb.onDone(false, "ملف النسخة الاحتياطية غير صالح");
                    return;
                }
                Iterator<String> keys = cols.keys();
                int count = 0;
                while (keys.hasNext()) {
                    String col = keys.next();
                    JSONArray arr = cols.optJSONArray(col);
                    if (arr == null) continue;
                    for (int i = 0; i < arr.length(); i++) {
                        JSONObject item = arr.optJSONObject(i);
                        if (item == null) continue;
                        Map<String, Object> map = jsonToMap(item);
                        String docId = Models.str(map, "docId", "");
                        map.remove("docId");
                        map.put("companyId", companyId);
                        if (!docId.isEmpty()) {
                            db().collection(col).document(docId).set(map, SetOptions.merge());
                        } else {
                            db().collection(col).add(map);
                        }
                        count++;
                    }
                }
                cb.onDone(true, "✓ تم استيراد ورفع " + count + " سجل إلى السحابة بنجاح");
            } catch (Exception e) {
                cb.onDone(false, "خطأ استيراد JSON: " + e.getMessage());
            }
        });
    }

    /** إعادة ضبط المصنع للشركة المعزولة */
    public static void factoryResetCompany(String companyId, ActionCallback cb) {
        ensureSignedIn(() -> {
            int[] remaining = {BACKUP_COLLECTIONS.size()};
            for (String col : BACKUP_COLLECTIONS) {
                db().collection(col).whereEqualTo("companyId", companyId).get()
                        .addOnCompleteListener(task -> {
                            if (task.isSuccessful() && task.getResult() != null) {
                                for (DocumentSnapshot d : task.getResult().getDocuments()) {
                                    db().collection(col).document(d.getId()).delete();
                                }
                            }
                            remaining[0]--;
                            if (remaining[0] == 0) {
                                cb.onDone(true, "✓ تم تصفير بيانات الحساب السحابية بنجاح");
                            }
                        });
            }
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
