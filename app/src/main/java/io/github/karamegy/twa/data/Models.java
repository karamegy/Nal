package io.github.karamegy.twa.data;

import com.google.firebase.Timestamp;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

public class Models {

    public static String str(Map<String, Object> m, String key, String def) {
        if (m == null) return def;
        Object v = m.get(key);
        if (v == null) return def;
        String s = String.valueOf(v).trim();
        return s.isEmpty() ? def : s;
    }

    public static double num(Map<String, Object> m, String key) {
        if (m == null) return 0;
        Object v = m.get(key);
        if (v instanceof Number) {
            double d = ((Number) v).doubleValue();
            return Double.isNaN(d) || Double.isInfinite(d) ? 0 : d;
        }
        if (v != null) {
            try {
                double d = Double.parseDouble(String.valueOf(v).trim());
                return Double.isNaN(d) || Double.isInfinite(d) ? 0 : d;
            } catch (Exception ignored) {}
        }
        return 0;
    }

    public static boolean bool(Map<String, Object> m, String key) {
        if (m == null) return false;
        Object v = m.get(key);
        if (v instanceof Boolean) return (Boolean) v;
        return "true".equalsIgnoreCase(String.valueOf(v));
    }

    public static long lng(Map<String, Object> m, String key) {
        if (m == null) return 0;
        Object v = m.get(key);
        if (v instanceof Timestamp) return ((Timestamp) v).toDate().getTime();
        if (v instanceof Number) return ((Number) v).longValue();
        if (v != null) {
            try { return Long.parseLong(String.valueOf(v).trim()); } catch (Exception ignored) {}
        }
        return 0;
    }

    public static boolean isIncomeType(String type) {
        return "إيراد".equals(type) || "income".equalsIgnoreCase(type);
    }

    public static boolean isExpenseType(String type) {
        return "مصروف".equals(type) || "expense".equalsIgnoreCase(type);
    }

    public static boolean isCreditType(String type) {
        return "آجل".equals(type) || "credit".equalsIgnoreCase(type);
    }

    public static boolean isCancelledInvoice(Invoice inv) {
        return inv != null && "ملغي".equals(inv.orderStatus);
    }

    public static class Account {
        public String docId, name, pin, role, companyId, email, phone, contact, avatar, date;
        public boolean isBanned;

        public static Account from(String docId, Map<String, Object> m) {
            Account a = new Account();
            a.docId = docId;
            a.name = str(m, "name", "مسؤول");
            a.pin = str(m, "pin", "1234");
            a.role = str(m, "role", "محاسب أول");
            a.companyId = str(m, "companyId", "");
            a.contact = str(m, "contact", "");
            a.email = str(m, "email", a.contact.contains("@") ? a.contact : "");
            a.phone = str(m, "phone", !a.contact.contains("@") ? a.contact : "");
            a.avatar = str(m, "avatar", "");
            a.date = str(m, "date", "---");
            a.isBanned = bool(m, "isBanned");
            return a;
        }
    }

    public static class Client {
        public String docId, name, phone, address, date;
        public double lat, lng, balance;

        public static Client from(String docId, Map<String, Object> m) {
            Client c = new Client();
            c.docId = docId;
            c.name = str(m, "name", str(m, "clientName", str(m, "companyName", "عميل")));
            c.phone = str(m, "phone", str(m, "mobile", ""));
            c.address = str(m, "address", "");
            c.date = str(m, "date", "---");
            c.lat = num(m, "lat");
            c.lng = num(m, "lng");
            c.balance = num(m, "balance");
            return c;
        }
    }

    public static class Product {
        public String docId, code, barcode, name;
        public double buyPrice, sellPrice, qty, minQty;

        public static Product from(String docId, Map<String, Object> m) {
            Product p = new Product();
            p.docId = docId;
            p.code = str(m, "code", "PRD");
            p.barcode = str(m, "barcode", "");
            p.name = str(m, "name", str(m, "productName", "صنف"));
            p.buyPrice = num(m, "buyPrice");
            if (m != null && m.containsKey("sellPrice")) {
                p.sellPrice = num(m, "sellPrice");
            } else {
                p.sellPrice = num(m, "price");
            }
            if (m != null && m.containsKey("qty")) {
                p.qty = num(m, "qty");
            } else if (m != null && m.containsKey("quantity")) {
                p.qty = num(m, "quantity");
            } else {
                p.qty = num(m, "stock");
            }
            if (m != null && m.containsKey("minQty")) {
                p.minQty = num(m, "minQty");
            } else {
                p.minQty = 3;
            }
            return p;
        }
    }

    public static class InvoiceItem {
        public String code, prodName, productDocId;
        public double qty, unitPrice, buyPrice, subtotal;
    }

    public static class Invoice {
        public String docId, id, client, clientId, productCode, productDocId, productName, date, paymentType, orderStatus, deliveryAddress;
        public double qty, unitPrice, subtotal, discount, total, profit;
        public long createdAt;
        public boolean isBatch, etaSubmitted;
        public List<InvoiceItem> items = new ArrayList<>();

        @SuppressWarnings("unchecked")
        public static Invoice from(String docId, Map<String, Object> m) {
            Invoice i = new Invoice();
            i.docId = docId;
            i.id = str(m, "id", str(m, "invoiceNumber", str(m, "batchNumber", docId)));
            i.client = str(m, "client", str(m, "clientName", "عميل عام"));
            i.clientId = str(m, "clientId", "");
            i.productCode = str(m, "productCode", "");
            i.productDocId = str(m, "productDocId", "");
            i.productName = str(m, "productName", "");
            i.qty = num(m, "qty");
            if (i.qty == 0) i.qty = num(m, "quantity");
            i.unitPrice = num(m, "unitPrice");
            i.subtotal = num(m, "subtotal");
            i.discount = num(m, "discount");
            i.total = num(m, "total");
            if (i.total == 0) i.total = num(m, "totalAmount");
            if (i.total == 0) i.total = num(m, "amount");
            i.profit = num(m, "profit");
            if (i.profit == 0) i.profit = num(m, "totalProfit");
            i.date = str(m, "date", "---");
            i.createdAt = lng(m, "createdAt");
            i.paymentType = str(m, "paymentType", "نقدي عند التسليم");
            i.orderStatus = str(m, "orderStatus", "قيد التجهيز");
            i.deliveryAddress = str(m, "deliveryAddress", "");
            i.isBatch = bool(m, "isBatch");
            i.etaSubmitted = bool(m, "etaSubmitted");
            Object rawItems = m != null ? m.get("items") : null;
            if (rawItems instanceof List) {
                for (Object o : (List<?>) rawItems) {
                    if (o instanceof Map) {
                        Map<String, Object> im = (Map<String, Object>) o;
                        InvoiceItem it = new InvoiceItem();
                        it.code = str(im, "code", "");
                        it.productDocId = str(im, "productDocId", "");
                        it.prodName = str(im, "prodName", str(im, "name", "صنف"));
                        it.qty = num(im, "qty");
                        if (it.qty == 0) it.qty = num(im, "quantity");
                        it.unitPrice = num(im, "unitPrice");
                        if (it.unitPrice == 0) it.unitPrice = num(im, "price");
                        it.buyPrice = num(im, "buyPrice");
                        it.subtotal = num(im, "subtotal");
                        if (it.subtotal == 0) it.subtotal = it.qty * it.unitPrice;
                        i.items.add(it);
                    }
                }
            }
            return i;
        }
    }

    public static class TransactionItem {
        public String docId, id, paymentId, invoiceId, type, method, category, clientId, clientName, desc, date, admin;
        public double amount;
        public long createdAt;

        public static TransactionItem from(String docId, Map<String, Object> m) {
            TransactionItem t = new TransactionItem();
            t.docId = docId;
            t.id = str(m, "id", "TX");
            t.paymentId = str(m, "paymentId", "");
            t.invoiceId = str(m, "invoiceId", "");
            t.type = str(m, "type", "إيراد");
            t.amount = num(m, "amount");
            t.method = str(m, "method", "كاش");
            t.category = str(m, "category", "عام");
            t.clientId = str(m, "clientId", "");
            t.clientName = str(m, "clientName", "");
            t.desc = str(m, "desc", str(m, "notes", str(m, "description", "---")));
            t.date = str(m, "date", "---");
            t.admin = str(m, "admin", "");
            t.createdAt = lng(m, "createdAt");
            return t;
        }
    }

    public static class ClientPayment {
        public String docId, id, clientId, clientName, method, ref, date;
        public double amount;
        public long createdAt;

        public static ClientPayment from(String docId, Map<String, Object> m) {
            ClientPayment p = new ClientPayment();
            p.docId = docId;
            p.id = str(m, "id", "PAY");
            p.clientId = str(m, "clientId", "");
            p.clientName = str(m, "clientName", "");
            p.amount = num(m, "amount");
            p.method = str(m, "method", "كاش");
            p.ref = str(m, "ref", "---");
            p.date = str(m, "date", "---");
            p.createdAt = lng(m, "createdAt");
            return p;
        }
    }

    public static class AccountTreeNode {
        public String docId, category, title, code, extraField, clientId, clientName, notes, date, admin;
        public double amount;

        public static AccountTreeNode from(String docId, Map<String, Object> m) {
            AccountTreeNode n = new AccountTreeNode();
            n.docId = docId;
            n.category = str(m, "category", "الأصول الثابتة");
            n.title = str(m, "title", "حساب");
            n.code = str(m, "code", "ACC");
            n.amount = num(m, "amount");
            n.extraField = str(m, "extraField", "");
            n.clientId = str(m, "clientId", "");
            n.clientName = str(m, "clientName", "");
            n.notes = str(m, "notes", "");
            n.date = str(m, "date", "---");
            n.admin = str(m, "admin", "");
            return n;
        }
    }

    public static class DocumentNode {
        public String docId, category, title, clientId, clientName, expiryDate, tag, date, admin;

        public static DocumentNode from(String docId, Map<String, Object> m) {
            DocumentNode d = new DocumentNode();
            d.docId = docId;
            d.category = str(m, "category", "المستندات الإدارية");
            d.title = str(m, "title", "مستند");
            d.clientId = str(m, "clientId", "");
            d.clientName = str(m, "clientName", "");
            d.expiryDate = str(m, "expiryDate", "غير محدد");
            d.tag = str(m, "tag", "عادي");
            d.date = str(m, "date", "---");
            d.admin = str(m, "admin", "");
            return d;
        }
    }

    public static class ChatMessage {
        public String docId, chatType, sender, senderName, text, time;
        public long createdAt;

        public static ChatMessage from(String docId, Map<String, Object> m) {
            ChatMessage c = new ChatMessage();
            c.docId = docId;
            c.chatType = str(m, "chatType", "global");
            c.sender = str(m, "sender", "me");
            c.senderName = str(m, "senderName", "");
            c.text = str(m, "text", "");
            c.time = str(m, "time", "");
            c.createdAt = lng(m, "createdAt");
            return c;
        }
    }

    public static class StoryItem {
        public String docId, author, text, mediaType;
        public long createdAt;

        @SuppressWarnings("unchecked")
        public static StoryItem from(String docId, Map<String, Object> m) {
            StoryItem s = new StoryItem();
            s.docId = docId;
            s.author = str(m, "author", "مسؤول");
            s.mediaType = "text";
            Object media = m != null ? m.get("media") : null;
            if (media instanceof String && !((String) media).trim().isEmpty()) {
                s.text = ((String) media).trim();
            } else if (media instanceof Map) {
                Map<String, Object> mm = (Map<String, Object>) media;
                s.mediaType = str(mm, "type", "media");
                String caption = str(m, "text", "");
                if (!caption.isEmpty()) {
                    s.text = caption;
                } else if ("video".equalsIgnoreCase(s.mediaType)) {
                    s.text = "🎬 ستوري فيديو مرفق عبر بوابة الويب";
                } else if ("image".equalsIgnoreCase(s.mediaType)) {
                    s.text = "📷 ستوري صورة مرفقة عبر بوابة الويب";
                } else {
                    s.text = "📎 ستوري وسائط مرفقة";
                }
            } else {
                s.text = str(m, "text", "ستوري وسائط");
            }
            s.createdAt = lng(m, "createdAt");
            return s;
        }
    }

    public static class VehicleItem {
        public String docId, name, plate, updatedAt;
        public double lat, lng, speed;

        public static VehicleItem from(String docId, Map<String, Object> m) {
            VehicleItem v = new VehicleItem();
            v.docId = docId;
            v.name = str(m, "name", str(m, "driverName", str(m, "vehicleName", "مركبة")));
            v.plate = str(m, "plate", "---");
            v.lat = num(m, "lat");
            v.lng = num(m, "lng");
            v.speed = num(m, "speed");
            v.updatedAt = str(m, "updatedAt", "الآن");
            return v;
        }
    }

    public static class ShipmentItem {
        public String docId, code, receiver, status, createdAt;
        public double lat, lng;

        public static ShipmentItem from(String docId, Map<String, Object> m) {
            ShipmentItem s = new ShipmentItem();
            s.docId = docId;
            s.code = str(m, "code", "SHP");
            s.receiver = str(m, "receiver", "مستلم");
            s.status = str(m, "status", "قيد التوصيل");
            s.lat = num(m, "lat");
            s.lng = num(m, "lng");
            s.createdAt = str(m, "createdAt", "");
            return s;
        }
    }

    public static class ComplaintItem {
        public String docId, senderName, contactInfo, message, date, status;

        public static ComplaintItem from(String docId, Map<String, Object> m) {
            ComplaintItem c = new ComplaintItem();
            c.docId = docId;
            c.senderName = str(m, "senderName", str(m, "complainant", "مستخدم"));
            c.contactInfo = str(m, "contactInfo", "---");
            c.message = str(m, "message", str(m, "reason", ""));
            c.date = str(m, "date", "---");
            c.status = str(m, "status", "قيد المراجعة");
            return c;
        }
    }
}
