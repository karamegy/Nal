package io.github.karamegy.twa.ui.fragments;

import android.Manifest;
import android.annotation.SuppressLint;
import android.app.AlertDialog;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.graphics.Typeface;
import android.os.Bundle;
import android.text.InputType;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.Spinner;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.app.ActivityCompat;
import androidx.fragment.app.Fragment;

import com.google.android.gms.location.FusedLocationProviderClient;
import com.google.android.gms.location.LocationServices;
import com.google.android.material.card.MaterialCardView;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.ListenerRegistration;

import org.json.JSONArray;
import org.json.JSONObject;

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

public class MapFleetFragment extends Fragment {

    private SessionManager session;
    private final List<ListenerRegistration> regs = new ArrayList<>();
    private List<Models.VehicleItem> fleet = new ArrayList<>();
    private List<Models.ShipmentItem> shipments = new ArrayList<>();
    private List<Models.Client> clients = new ArrayList<>();

    private WebView mapWebView;
    private TextView tvFleetCount, tvShipCount;
    private LinearLayout fleetBox, shipBox;
    private double lastLat = 29.9369, lastLng = 31.1869; // الجيزة / شبرامنت افتراضي حتى يلتقط GPS

    @SuppressLint("SetJavaScriptEnabled")
    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        session = new SessionManager(requireContext());
        LinearLayout root = new LinearLayout(requireContext());
        View page = UiKit.pageScroll(requireContext(), root);

        tvFleetCount = new TextView(requireContext());
        tvShipCount = new TextView(requireContext());
        root.addView(UiKit.kpiCard(requireContext(), "🚛 إجمالي مركبات الأسطول GPS", tvFleetCount, UiKit.C_PRIMARY));
        root.addView(UiKit.kpiCard(requireContext(), "📦 إجمالي الشحنات المسجلة", tvShipCount, UiKit.C_EMERALD));

        // Layer & GPS controls
        LinearLayout ctl = UiKit.row(requireContext());
        Button bSt = UiKit.smallButton(requireContext(), "🗺️ قياسية", Color.parseColor("#EEF2FF"), UiKit.C_PRIMARY);
        bSt.setOnClickListener(v -> evalJs("switchLayer('street')"));
        Button bSat = UiKit.smallButton(requireContext(), "🛰️ قمر صناعي", Color.parseColor("#F3E8FF"), UiKit.C_PURPLE);
        bSat.setOnClickListener(v -> evalJs("switchLayer('satellite')"));
        Button bGps = UiKit.smallButton(requireContext(), "📍 موقعي GPS", UiKit.C_EMERALD, Color.WHITE);
        bGps.setOnClickListener(v -> locateMe());
        ctl.addView(bSt);
        ctl.addView(bSat);
        ctl.addView(bGps);
        root.addView(ctl);

        // Embedded interactive Leaflet Map (No Paid Google Maps Key Required)
        MaterialCardView mapCard = UiKit.card(requireContext());
        mapWebView = new WebView(requireContext());
        mapWebView.setLayoutParams(new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, UiKit.dp(requireContext(), 320)));
        WebSettings ws = mapWebView.getSettings();
        ws.setJavaScriptEnabled(true);
        ws.setDomStorageEnabled(true);
        mapWebView.loadDataWithBaseURL("https://unpkg.com/", buildLeafletHtml(), "text/html", "UTF-8", null);
        mapCard.addView(mapWebView);
        root.addView(mapCard);

        // Add Buttons
        LinearLayout addRow = UiKit.row(requireContext());
        Button btnAddVeh = UiKit.button(requireContext(), "➕ إضافة مركبة", UiKit.C_PRIMARY);
        btnAddVeh.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        btnAddVeh.setOnClickListener(v -> openVehicleDialog(null));
        Button btnAddShp = UiKit.smallButton(requireContext(), "➕ إضافة شحنة", UiKit.C_EMERALD, Color.WHITE);
        btnAddShp.setOnClickListener(v -> openShipmentDialog());
        addRow.addView(btnAddVeh);
        addRow.addView(btnAddShp);
        root.addView(addRow);

        // Fleet List
        MaterialCardView fc = UiKit.card(requireContext());
        LinearLayout fb = UiKit.cardBody(requireContext(), fc);
        fb.addView(UiKit.sectionTitle(requireContext(), "🚛 إدارة مركبات الأسطول"));
        fleetBox = new LinearLayout(requireContext());
        fleetBox.setOrientation(LinearLayout.VERTICAL);
        fb.addView(fleetBox);
        root.addView(fc);

        // Shipments List
        MaterialCardView sc = UiKit.card(requireContext());
        LinearLayout sb = UiKit.cardBody(requireContext(), sc);
        sb.addView(UiKit.sectionTitle(requireContext(), "📦 إدارة ومتابعة الشحنات"));
        shipBox = new LinearLayout(requireContext());
        shipBox.setOrientation(LinearLayout.VERTICAL);
        sb.addView(shipBox);
        root.addView(sc);

        String cid = session.getCompanyId();
        regs.add(FirestoreRepo.listenFleet(cid, list -> { fleet = list; renderListsAndMap(); }));
        regs.add(FirestoreRepo.listenShipments(cid, list -> { shipments = list; renderListsAndMap(); }));
        regs.add(FirestoreRepo.listenClients(cid, list -> { clients = list; syncMarkersToMap(); }));

        return page;
    }

    private void locateMe() {
        if (ActivityCompat.checkSelfPermission(requireContext(), Manifest.permission.ACCESS_FINE_LOCATION) != PackageManager.PERMISSION_GRANTED
                && ActivityCompat.checkSelfPermission(requireContext(), Manifest.permission.ACCESS_COARSE_LOCATION) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION}, 301);
            UiKit.toast(requireContext(), "يرجى منح إذن الموقع GPS");
            return;
        }
        FusedLocationProviderClient client = LocationServices.getFusedLocationProviderClient(requireActivity());
        client.getLastLocation().addOnSuccessListener(loc -> {
            if (loc != null) {
                lastLat = loc.getLatitude();
                lastLng = loc.getLongitude();
                evalJs("focusPoint(" + lastLat + "," + lastLng + ",'موقعي الحالي GPS')");
                UiKit.toast(requireContext(), "✓ موقعك: " + String.format("%.4f, %.4f", lastLat, lastLng));
            } else {
                UiKit.toast(requireContext(), "تأكد من تفعيل GPS على الهاتف");
            }
        });
    }

    private void renderListsAndMap() {
        if (!isAdded()) return;
        tvFleetCount.setText(fleet.size() + " مركبة");
        tvShipCount.setText(shipments.size() + " شحنة");

        fleetBox.removeAllViews();
        for (Models.VehicleItem v : fleet) {
            LinearLayout r = UiKit.row(requireContext());
            TextView tv = new TextView(requireContext());
            tv.setText("🚛 " + v.name + " [" + v.plate + "]\n📍 " + v.lat + ", " + v.lng + " | " + v.speed + " كم/س");
            tv.setTextSize(12f);
            tv.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            Button bFocus = UiKit.smallButton(requireContext(), "🎯", Color.parseColor("#D1FAE5"), UiKit.C_EMERALD);
            bFocus.setOnClickListener(x -> evalJs("focusPoint(" + v.lat + "," + v.lng + ",'" + v.name.replace("'", "") + "')"));
            Button bDel = UiKit.smallButton(requireContext(), "🗑️", Color.parseColor("#FFE4E6"), UiKit.C_ROSE);
            bDel.setOnClickListener(x -> FirebaseFirestore.getInstance().collection("fleet_locations").document(v.docId).delete());
            r.addView(tv);
            r.addView(bFocus);
            r.addView(bDel);
            fleetBox.addView(r);
            fleetBox.addView(UiKit.divider(requireContext()));
        }

        shipBox.removeAllViews();
        for (Models.ShipmentItem s : shipments) {
            LinearLayout r = UiKit.row(requireContext());
            TextView tv = new TextView(requireContext());
            tv.setText("📦 " + s.code + " • " + s.receiver + "\nالحالة: " + s.status + " | " + s.lat + ", " + s.lng);
            tv.setTextSize(12f);
            tv.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            Button bTog = UiKit.smallButton(requireContext(), "🔄", Color.parseColor("#EEF2FF"), UiKit.C_PRIMARY);
            bTog.setOnClickListener(x -> {
                String next = "تم التسليم".equals(s.status) ? "قيد التوصيل" : "تم التسليم";
                Map<String, Object> upd = new HashMap<>();
                upd.put("status", next);
                FirebaseFirestore.getInstance().collection("shipments").document(s.docId).update(upd);
            });
            Button bDel = UiKit.smallButton(requireContext(), "🗑️", Color.parseColor("#FFE4E6"), UiKit.C_ROSE);
            bDel.setOnClickListener(x -> FirebaseFirestore.getInstance().collection("shipments").document(s.docId).delete());
            r.addView(tv);
            r.addView(bTog);
            r.addView(bDel);
            shipBox.addView(r);
            shipBox.addView(UiKit.divider(requireContext()));
        }
        syncMarkersToMap();
    }

    private void syncMarkersToMap() {
        try {
            JSONArray arr = new JSONArray();
            for (Models.VehicleItem v : fleet) {
                if (v.lat != 0 && v.lng != 0) {
                    JSONObject o = new JSONObject();
                    o.put("lat", v.lat); o.put("lng", v.lng);
                    o.put("title", "🚛 " + v.name + " (" + v.plate + ")");
                    o.put("color", "#4F46E5");
                    arr.put(o);
                }
            }
            for (Models.ShipmentItem s : shipments) {
                if (s.lat != 0 && s.lng != 0) {
                    JSONObject o = new JSONObject();
                    o.put("lat", s.lat); o.put("lng", s.lng);
                    o.put("title", "📦 " + s.code + " - " + s.receiver + " (" + s.status + ")");
                    o.put("color", "#10B981");
                    arr.put(o);
                }
            }
            for (Models.Client c : clients) {
                if (c.lat != 0 && c.lng != 0) {
                    JSONObject o = new JSONObject();
                    o.put("lat", c.lat); o.put("lng", c.lng);
                    o.put("title", "🏢 " + c.name);
                    o.put("color", "#F59E0B");
                    arr.put(o);
                }
            }
            evalJs("setMarkers(" + arr.toString() + ")");
        } catch (Exception ignored) {}
    }

    private void openVehicleDialog(@Nullable Models.VehicleItem edit) {
        LinearLayout box = new LinearLayout(requireContext());
        box.setOrientation(LinearLayout.VERTICAL);
        int p = UiKit.dp(requireContext(), 16);
        box.setPadding(p, p, p, p);

        EditText etName = UiKit.input(requireContext(), "اسم المركبة / السائق");
        EditText etPlate = UiKit.input(requireContext(), "رقم اللوحة");
        EditText etLat = UiKit.input(requireContext(), "خط العرض Lat", InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL | InputType.TYPE_NUMBER_FLAG_SIGNED);
        EditText etLng = UiKit.input(requireContext(), "خط الطول Lng", InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL | InputType.TYPE_NUMBER_FLAG_SIGNED);
        etLat.setText(String.valueOf(lastLat));
        etLng.setText(String.valueOf(lastLng));
        box.addView(etName); box.addView(etPlate); box.addView(etLat); box.addView(etLng);

        new AlertDialog.Builder(requireContext())
                .setTitle("إضافة مركبة للأسطول GPS")
                .setView(box)
                .setPositiveButton("حفظ سحابياً", (d, w) -> {
                    Map<String, Object> m = new HashMap<>();
                    m.put("companyId", session.getCompanyId());
                    m.put("name", etName.getText().toString().trim());
                    m.put("plate", etPlate.getText().toString().trim());
                    try { m.put("lat", Double.parseDouble(etLat.getText().toString().trim())); } catch (Exception e) { m.put("lat", lastLat); }
                    try { m.put("lng", Double.parseDouble(etLng.getText().toString().trim())); } catch (Exception e) { m.put("lng", lastLng); }
                    m.put("speed", 25);
                    m.put("updatedAt", UiKit.today());
                    FirebaseFirestore.getInstance().collection("fleet_locations").add(m);
                    UiKit.toast(requireContext(), "✓ تم حفظ المركبة");
                })
                .setNegativeButton("إلغاء", null)
                .show();
    }

    private void openShipmentDialog() {
        LinearLayout box = new LinearLayout(requireContext());
        box.setOrientation(LinearLayout.VERTICAL);
        int p = UiKit.dp(requireContext(), 16);
        box.setPadding(p, p, p, p);

        EditText etCode = UiKit.input(requireContext(), "كود الشحنة");
        etCode.setText("SHP-" + (1000 + new Random().nextInt(9000)));
        EditText etRec = UiKit.input(requireContext(), "اسم المستلم / الجهة");
        Spinner spStatus = UiKit.spinner(requireContext(), Arrays.asList("قيد التوصيل", "تم التسليم", "معلقة"));
        EditText etLat = UiKit.input(requireContext(), "Lat", InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL | InputType.TYPE_NUMBER_FLAG_SIGNED);
        EditText etLng = UiKit.input(requireContext(), "Lng", InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL | InputType.TYPE_NUMBER_FLAG_SIGNED);
        etLat.setText(String.valueOf(lastLat));
        etLng.setText(String.valueOf(lastLng));
        box.addView(etCode); box.addView(etRec); box.addView(spStatus); box.addView(etLat); box.addView(etLng);

        new AlertDialog.Builder(requireContext())
                .setTitle("إضافة شحنة جديدة")
                .setView(box)
                .setPositiveButton("حفظ الشحنة", (d, w) -> {
                    Map<String, Object> m = new HashMap<>();
                    m.put("companyId", session.getCompanyId());
                    m.put("code", etCode.getText().toString().trim());
                    m.put("receiver", etRec.getText().toString().trim());
                    m.put("status", spStatus.getSelectedItem().toString());
                    try { m.put("lat", Double.parseDouble(etLat.getText().toString().trim())); } catch (Exception e) { m.put("lat", lastLat); }
                    try { m.put("lng", Double.parseDouble(etLng.getText().toString().trim())); } catch (Exception e) { m.put("lng", lastLng); }
                    m.put("createdAt", UiKit.today());
                    FirebaseFirestore.getInstance().collection("shipments").add(m);
                    UiKit.toast(requireContext(), "✓ تم إضافة الشحنة للخريطة");
                })
                .setNegativeButton("إلغاء", null)
                .show();
    }

    private void evalJs(String js) {
        if (mapWebView != null) mapWebView.evaluateJavascript(js, null);
    }

    private String buildLeafletHtml() {
        return "<!DOCTYPE html><html><head><meta name='viewport' content='width=device-width,initial-scale=1'>"
                + "<link rel='stylesheet' href='https://unpkg.com/leaflet@1.9.4/dist/leaflet.css'/>"
                + "<script src='https://unpkg.com/leaflet@1.9.4/dist/leaflet.js'></script>"
                + "<style>html,body,#m{margin:0;padding:0;width:100%;height:100%;}</style></head><body><div id='m'></div><script>"
                + "var map=L.map('m').setView([29.9369,31.1869],10);"
                + "var st=L.tileLayer('https://{s}.tile.openstreetmap.org/{z}/{x}/{y}.png',{maxZoom:19}).addTo(map);"
                + "var sat=L.tileLayer('https://server.arcgisonline.com/ArcGIS/rest/services/World_Imagery/MapServer/tile/{z}/{y}/{x}',{maxZoom:19});"
                + "var layerGrp=L.layerGroup().addTo(map);"
                + "function switchLayer(t){map.removeLayer(st);map.removeLayer(sat);if(t==='satellite')sat.addTo(map);else st.addTo(map);}"
                + "function setMarkers(arr){layerGrp.clearLayers();var b=[];arr.forEach(function(p){"
                + "L.circleMarker([p.lat,p.lng],{radius:9,fillColor:p.color,color:'#fff',weight:2,fillOpacity:0.9}).bindPopup(p.title).addTo(layerGrp);b.push([p.lat,p.lng]);});"
                + "if(b.length)map.fitBounds(b,{padding:[30,30],maxZoom:14});}"
                + "function focusPoint(lat,lng,lbl){map.setView([lat,lng],15);L.popup().setLatLng([lat,lng]).setContent('<b>'+lbl+'</b>').openOn(map);}"
                + "</script></body></html>";
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        for (ListenerRegistration r : regs) r.remove();
        regs.clear();
    }
}
