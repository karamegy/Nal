package io.github.karamegy.twa.core;

import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Intent;
import android.os.Build;

import androidx.annotation.NonNull;
import androidx.core.app.NotificationCompat;

import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.SetOptions;
import com.google.firebase.messaging.FirebaseMessagingService;
import com.google.firebase.messaging.RemoteMessage;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

import io.github.karamegy.twa.R;
import io.github.karamegy.twa.ui.MainActivity;

public class EidcoMessagingService extends FirebaseMessagingService {
    private static final String CHANNEL_ID = "eidco_alerts_channel";

    @Override
    public void onNewToken(@NonNull String token) {
        super.onNewToken(token);
        SessionManager sm = new SessionManager(this);
        if (!sm.isLoggedIn()) return;
        String docId = sm.getAccountDocId();
        if (docId != null && !docId.isEmpty()) {
            Map<String, Object> data = new HashMap<>();
            data.put("fcmToken", token);
            data.put("lastTokenUpdate", new SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US).format(new Date()));
            FirebaseFirestore.getInstance().collection("accounts").document(docId)
                    .set(data, SetOptions.merge());
        }
    }

    @Override
    public void onMessageReceived(@NonNull RemoteMessage remoteMessage) {
        super.onMessageReceived(remoteMessage);
        String title = "تنبيه EIDCO OS";
        String body = "";
        if (remoteMessage.getNotification() != null) {
            if (remoteMessage.getNotification().getTitle() != null) {
                title = remoteMessage.getNotification().getTitle();
            }
            if (remoteMessage.getNotification().getBody() != null) {
                body = remoteMessage.getNotification().getBody();
            }
        }
        Map<String, String> data = remoteMessage.getData();
        if (data != null && !data.isEmpty()) {
            if ((title.equals("تنبيه EIDCO OS") || title.isEmpty()) && data.get("title") != null) {
                title = data.get("title");
            }
            if (body.isEmpty()) {
                String dataBody = data.get("body");
                if (dataBody == null) dataBody = data.get("message");
                if (dataBody != null) body = dataBody;
            }
        }
        NotificationManager nm = (NotificationManager) getSystemService(NOTIFICATION_SERVICE);
        if (nm == null) return;
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            NotificationChannel ch = new NotificationChannel(CHANNEL_ID, "تنبيهات EIDCO", NotificationManager.IMPORTANCE_HIGH);
            nm.createNotificationChannel(ch);
        }
        Intent openIntent = new Intent(this, MainActivity.class);
        openIntent.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP);
        int flags = PendingIntent.FLAG_UPDATE_CURRENT;
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            flags |= PendingIntent.FLAG_IMMUTABLE;
        }
        PendingIntent pi = PendingIntent.getActivity(this, 0, openIntent, flags);

        NotificationCompat.Builder nb = new NotificationCompat.Builder(this, CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_stat_eidco)
                .setContentTitle(title)
                .setContentText(body)
                .setStyle(new NotificationCompat.BigTextStyle().bigText(body))
                .setContentIntent(pi)
                .setAutoCancel(true)
                .setPriority(NotificationCompat.PRIORITY_HIGH);
        try {
            nm.notify((int) (System.currentTimeMillis() % 100000), nb.build());
        } catch (SecurityException ignored) {
        }
    }
}
