package io.github.karamegy.twa.ui.fragments;

import android.app.AlertDialog;
import android.graphics.Color;
import android.graphics.Typeface;
import android.os.Bundle;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.EditText;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;

import com.google.android.material.card.MaterialCardView;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.ListenerRegistration;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import io.github.karamegy.twa.core.SessionManager;
import io.github.karamegy.twa.core.UiKit;
import io.github.karamegy.twa.data.FirestoreRepo;
import io.github.karamegy.twa.data.Models;

public class ChatFragment extends Fragment {

    private SessionManager session;
    private final List<ListenerRegistration> regs = new ArrayList<>();
    private ListenerRegistration msgReg;

    private String currentMode = "global";
    private String activeTitle = "الشات العام (البث المباشر للشركة)";
    private String pendingReport = "";

    private List<Models.ChatMessage> messages = new ArrayList<>();
    private List<Models.Client> clients = new ArrayList<>();
    private List<Models.StoryItem> stories = new ArrayList<>();

    private LinearLayout storiesRow, messagesBox;
    private TextView tvChatHeader;
    private EditText etMsg;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        session = new SessionManager(requireContext());
        LinearLayout root = new LinearLayout(requireContext());
        View page = UiKit.pageScroll(requireContext(), root);

        // Stories & Clients Bar
        MaterialCardView sc = UiKit.card(requireContext());
        LinearLayout sb = UiKit.cardBody(requireContext(), sc);
        LinearLayout sh = UiKit.row(requireContext());
        TextView st = UiKit.sectionTitle(requireContext(), "⭕ الستوري وحسابات الشركة");
        st.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        Button btnStory = UiKit.smallButton(requireContext(), "+ نشر ستوري", UiKit.C_PRIMARY, Color.WHITE);
        btnStory.setOnClickListener(v -> openAddStoryDialog());
        sh.addView(st);
        sh.addView(btnStory);
        sb.addView(sh);

        HorizontalScrollView hsv = new HorizontalScrollView(requireContext());
        storiesRow = new LinearLayout(requireContext());
        storiesRow.setOrientation(LinearLayout.HORIZONTAL);
        hsv.addView(storiesRow);
        sb.addView(hsv);
        root.addView(sc);

        // Chat Box Card
        MaterialCardView chatCard = UiKit.card(requireContext());
        LinearLayout cb = UiKit.cardBody(requireContext(), chatCard);

        LinearLayout ch = UiKit.row(requireContext());
        tvChatHeader = new TextView(requireContext());
        tvChatHeader.setText(activeTitle);
        tvChatHeader.setTextColor(UiKit.C_PRIMARY);
        tvChatHeader.setTextSize(14f);
        tvChatHeader.setTypeface(null, Typeface.BOLD);
        tvChatHeader.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        Button btnSave = UiKit.smallButton(requireContext(), "⬇️ حفظ", Color.parseColor("#EEF2FF"), UiKit.C_PRIMARY);
        btnSave.setOnClickListener(v -> downloadChatLog());
        Button btnShare = UiKit.smallButton(requireContext(), "📤", UiKit.C_EMERALD, Color.WHITE);
        btnShare.setOnClickListener(v -> shareChatLog());
        ch.addView(tvChatHeader);
        ch.addView(btnSave);
        ch.addView(btnShare);
        cb.addView(ch);
        cb.addView(UiKit.divider(requireContext()));

        messagesBox = new LinearLayout(requireContext());
        messagesBox.setOrientation(LinearLayout.VERTICAL);
        cb.addView(messagesBox);

        LinearLayout sendRow = UiKit.row(requireContext());
        sendRow.setPadding(0, UiKit.dp(requireContext(), 10), 0, 0);
        etMsg = UiKit.input(requireContext(), "اكتب رسالتك المعزولة هنا...");
        etMsg.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        Button btnSend = UiKit.smallButton(requireContext(), "إرسال ✈️", UiKit.C_PRIMARY, Color.WHITE);
        btnSend.setOnClickListener(v -> sendMessage());
        sendRow.addView(etMsg);
        sendRow.addView(btnSend);
        cb.addView(sendRow);

        root.addView(chatCard);

        String cid = session.getCompanyId();
        regs.add(FirestoreRepo.listenClients(cid, list -> { clients = list; renderStoriesBar(); }));
        regs.add(FirebaseFirestore.getInstance().collection("stories").whereEqualTo("companyId", cid)
                .addSnapshotListener((snap, err) -> {
                    if (snap == null) return;
                    stories.clear();
                    long now = System.currentTimeMillis();
                    for (DocumentSnapshot d : snap.getDocuments()) {
                        Models.StoryItem s = Models.StoryItem.from(d.getId(), d.getData());
                        if (s.createdAt == 0 || (now - s.createdAt <= 86400000L)) stories.add(s);
                    }
                    renderStoriesBar();
                }));

        switchMode("global", "الشات العام (البث المباشر للشركة)");
        return page;
    }

    private void renderStoriesBar() {
        if (!isAdded() || getContext() == null) return;
        storiesRow.removeAllViews();

        Button bGlobal = UiKit.smallButton(requireContext(), "🌐 الشات العام", UiKit.C_PRIMARY, Color.WHITE);
        bGlobal.setOnClickListener(v -> switchMode("global", "الشات العام (البث المباشر للشركة)"));
        storiesRow.addView(bGlobal);

        for (Models.StoryItem s : stories) {
            Button bs = UiKit.smallButton(requireContext(), "⭐ ستوري: " + s.author, UiKit.C_AMBER, Color.WHITE);
            bs.setOnClickListener(v -> new AlertDialog.Builder(requireContext())
                    .setTitle("حالة 24 ساعة - " + s.author)
                    .setMessage(s.text)
                    .setPositiveButton("إغلاق", null)
                    .show());
            storiesRow.addView(bs);
        }

        for (Models.Client c : clients) {
            Button bc = UiKit.smallButton(requireContext(), "👤 " + c.name, Color.parseColor("#334155"), Color.WHITE);
            bc.setOnClickListener(v -> openClientChatWithReport(c));
            storiesRow.addView(bc);
        }
    }

    private void openClientChatWithReport(Models.Client c) {
        if (c.docId == null) return;
        final String targetMode = c.docId;
        switchMode(targetMode, "فواتير ومراسلة العميل: " + c.name);
        FirebaseFirestore.getInstance().collection("invoices")
                .whereEqualTo("companyId", session.getCompanyId()).get()
                .addOnSuccessListener(snap -> {
                    if (!isAdded() || getContext() == null || !targetMode.equals(currentMode)) return;
                    StringBuilder sb = new StringBuilder("📄 تقرير فواتير العميل: " + c.name + "\n");
                    int count = 0;
                    for (DocumentSnapshot d : snap.getDocuments()) {
                        Models.Invoice inv = Models.Invoice.from(d.getId(), d.getData());
                        if (Models.isCancelledInvoice(inv)) continue;
                        boolean match = (inv.clientId != null && inv.clientId.equals(c.docId))
                                || (inv.client != null && inv.client.trim().equalsIgnoreCase(c.name.trim()));
                        if (match) {
                            sb.append("• ").append(inv.id).append(" — ").append(UiKit.fmtMoney(inv.total)).append(" (").append(inv.date).append(")\n");
                            count++;
                        }
                    }
                    if (count == 0) sb.append("لا توجد فواتير مسجلة لهذا العميل بعد.");
                    pendingReport = sb.toString();
                    renderMessages();
                });
    }

    private void switchMode(String mode, String title) {
        currentMode = mode;
        activeTitle = title;
        pendingReport = "";
        tvChatHeader.setText(title);
        if (msgReg != null) msgReg.remove();
        msgReg = FirebaseFirestore.getInstance().collection("messages")
                .whereEqualTo("companyId", session.getCompanyId())
                .whereEqualTo("chatType", mode)
                .addSnapshotListener((snap, err) -> {
                    if (snap == null) return;
                    messages.clear();
                    for (DocumentSnapshot d : snap.getDocuments()) {
                        messages.add(Models.ChatMessage.from(d.getId(), d.getData()));
                    }
                    Collections.sort(messages, (a, b) -> Long.compare(a.createdAt, b.createdAt));
                    renderMessages();
                });
    }

    private void renderMessages() {
        if (!isAdded() || getContext() == null) return;
        messagesBox.removeAllViews();

        if (!pendingReport.isEmpty()) {
            MaterialCardView rc = UiKit.card(requireContext(), Color.parseColor("#EEF2FF"), UiKit.C_PRIMARY);
            LinearLayout rb = UiKit.cardBody(requireContext(), rc);
            TextView tv = new TextView(requireContext());
            tv.setText(pendingReport);
            tv.setTextColor(UiKit.C_TEXT);
            tv.setTextSize(12f);
            rb.addView(tv);
            messagesBox.addView(rc);
        }

        if (messages.isEmpty() && pendingReport.isEmpty()) {
            TextView emp = new TextView(requireContext());
            emp.setText("لا توجد رسائل في هذه المحادثة بعد. ابدأ المراسلة!");
            emp.setTextColor(UiKit.C_MUTED);
            emp.setGravity(Gravity.CENTER);
            emp.setPadding(0, UiKit.dp(requireContext(), 20), 0, UiKit.dp(requireContext(), 20));
            messagesBox.addView(emp);
            return;
        }

        String myName = session.getAdminName();
        for (Models.ChatMessage m : messages) {
            boolean isSys = "system".equals(m.sender);
            boolean isMe = !isSys && (m.senderName.isEmpty() ? "me".equals(m.sender) : myName.equals(m.senderName));
            int bg = isSys ? UiKit.C_PRIMARY_DARK : (isMe ? UiKit.C_PRIMARY : Color.parseColor("#F1F5F9"));
            int fg = (isMe || isSys) ? Color.WHITE : UiKit.C_TEXT;
            MaterialCardView mc = UiKit.card(requireContext(), bg, bg);
            LinearLayout mb = UiKit.cardBody(requireContext(), mc);
            if (!m.senderName.isEmpty()) {
                TextView sn = new TextView(requireContext());
                sn.setText(m.senderName);
                sn.setTextColor(isMe || isSys ? Color.parseColor("#E0E7FF") : UiKit.C_PRIMARY);
                sn.setTextSize(10f);
                sn.setTypeface(null, Typeface.BOLD);
                mb.addView(sn);
            }
            TextView tv = new TextView(requireContext());
            tv.setText(m.text);
            tv.setTextColor(fg);
            tv.setTextSize(12f);
            TextView tm = new TextView(requireContext());
            tm.setText(m.time);
            tm.setTextColor(isMe || isSys ? Color.parseColor("#C7D2FE") : UiKit.C_MUTED);
            tm.setTextSize(9f);
            mb.addView(tv);
            mb.addView(tm);
            messagesBox.addView(mc);
        }
    }

    private void sendMessage() {
        String txt = etMsg.getText().toString().trim();
        if (txt.isEmpty()) return;
        Map<String, Object> m = new HashMap<>();
        m.put("companyId", session.getCompanyId());
        m.put("chatType", currentMode);
        m.put("sender", "me");
        m.put("senderName", session.getAdminName());
        m.put("text", txt);
        m.put("time", UiKit.nowTime());
        m.put("createdAt", System.currentTimeMillis());
        FirebaseFirestore.getInstance().collection("messages").add(m);
        etMsg.setText("");
        UiKit.haptic(getContext());
    }

    private void openAddStoryDialog() {
        EditText et = UiKit.input(requireContext(), "اكتب محتوى الستوري (صالح لمدة 24 ساعة)...");
        et.setMinLines(3);
        new AlertDialog.Builder(requireContext())
                .setTitle("نشر ستوري جديد")
                .setView(et)
                .setPositiveButton("نشر الآن", (d, w) -> {
                    String txt = et.getText().toString().trim();
                    if (txt.isEmpty()) {
                        UiKit.toast(getContext(), "⚠️ اكتب نص الستوري أولاً");
                        return;
                    }
                    Map<String, Object> m = new HashMap<>();
                    m.put("companyId", session.getCompanyId());
                    m.put("author", session.getAdminName());
                    m.put("media", txt);
                    m.put("createdAt", System.currentTimeMillis());
                    FirebaseFirestore.getInstance().collection("stories").add(m);
                    UiKit.toast(getContext(), "✓ تم نشر الستوري بنجاح");
                })
                .setNegativeButton("إلغاء", null)
                .show();
    }

    private String buildChatLogText() {
        StringBuilder sb = new StringBuilder("💬 سجل محادثة EIDCO: " + activeTitle + "\nالشركة: " + session.getCompanyId() + "\n\n");
        if (!pendingReport.isEmpty()) sb.append(pendingReport).append("\n\n");
        for (Models.ChatMessage m : messages) {
            sb.append("[").append(m.time).append("] ");
            if (!m.senderName.isEmpty()) sb.append(m.senderName).append(": ");
            sb.append(m.text).append("\n");
        }
        return sb.toString();
    }

    private void downloadChatLog() {
        UiKit.saveTextFile(requireContext(), "EIDCO-Chat-" + UiKit.today() + ".txt", buildChatLogText());
    }

    private void shareChatLog() {
        UiKit.shareText(requireContext(), activeTitle, buildChatLogText());
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        if (msgReg != null) msgReg.remove();
        for (ListenerRegistration r : regs) r.remove();
        regs.clear();
    }
}
