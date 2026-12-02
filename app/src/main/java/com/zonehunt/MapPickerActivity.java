package com.zonehunt;

import android.annotation.SuppressLint;
import android.app.Activity;
import android.os.Bundle;
import android.webkit.JavascriptInterface;
import android.webkit.GeolocationPermissions;
import android.content.pm.PackageManager;
import android.webkit.WebChromeClient;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.FrameLayout;
import android.widget.Toast;

/** OpenStreetMap zone picker. The user taps the map to set the match centre. */
public class MapPickerActivity extends Activity {
    private WebView web;
    private double selectedLat = Double.NaN, selectedLon = Double.NaN;
    private int radius = 250;
    private GeolocationPermissions.Callback geoCallback;
    private String geoOrigin;

    @SuppressLint({"SetJavaScriptEnabled", "JavascriptInterface"})
    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        FrameLayout root = new FrameLayout(this);
        web = new WebView(this);
        web.getSettings().setJavaScriptEnabled(true);
        web.getSettings().setDomStorageEnabled(true);
        web.getSettings().setGeolocationEnabled(true);
        web.setWebChromeClient(new WebChromeClient() {
            @Override public void onGeolocationPermissionsShowPrompt(String origin, GeolocationPermissions.Callback callback) {
                if (checkSelfPermission(android.Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
                        || checkSelfPermission(android.Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED) {
                    callback.invoke(origin, true, false);
                } else {
                    geoOrigin = origin; geoCallback = callback;
                    requestPermissions(new String[]{android.Manifest.permission.ACCESS_FINE_LOCATION, android.Manifest.permission.ACCESS_COARSE_LOCATION}, 71);
                }
            }
        });
        web.setWebViewClient(new WebViewClient());
        web.addJavascriptInterface(new Bridge(), "ZoneHunt");
        root.addView(web, new FrameLayout.LayoutParams(-1, -1));
        setContentView(root);
        web.loadDataWithBaseURL("https://unpkg.com/", page(), "text/html", "UTF-8", null);
    }

    private String page() {
        return "<!doctype html><html><head><meta name='viewport' content='width=device-width,initial-scale=1,maximum-scale=1,user-scalable=no'>"
        + "<link rel='stylesheet' href='https://unpkg.com/leaflet@1.9.4/dist/leaflet.css'/>"
        + "<script src='https://unpkg.com/leaflet@1.9.4/dist/leaflet.js'></script>"
        + "<style>html,body,#map{height:100%;margin:0;background:#101820}.panel{position:absolute;z-index:999;left:10px;right:10px;bottom:14px;background:#101a22ee;color:#eee;padding:12px;border-radius:12px;font:14px sans-serif}.row{display:flex;gap:8px;align-items:center;justify-content:space-between}.btn{border:0;border-radius:8px;padding:11px;background:#c8a66a;color:#101820;font-weight:bold}.muted{font-size:12px;color:#bbb;margin:7px 0}</style></head><body><div id='map'></div>"
        + "<div class='panel'><div class='row'><b>SELECT PLAY ZONE</b><button class='btn' onclick='locate()'>LOCATE ME</button></div>"
        + "<div class='muted'>Tap the map to place the zone centre. Move the map to choose another location.</div>"
        + "<div class='row'><label>Radius</label><select id='radius' onchange='setRadius()'><option>100</option><option selected>250</option><option>500</option><option>1000</option><option>1500</option><option>2000</option></select><button class='btn' onclick='save()'>USE THIS ZONE</button></div>"
        + "<div id='coords' class='muted'>Tap map to select a centre.</div></div>"
        + "<script>let map=L.map('map').setView([30.3753,69.3451],5);L.tileLayer('https://{s}.tile.openstreetmap.org/{z}/{x}/{y}.png',{maxZoom:19,attribution:'&copy; OpenStreetMap contributors'}).addTo(map);let marker=null,circle=null,rad=250,lat=null,lon=null;"
        + "function draw(){if(marker)map.removeLayer(marker);if(circle)map.removeLayer(circle);marker=L.marker([lat,lon]).addTo(map);circle=L.circle([lat,lon],{radius:rad,color:'#c8a66a',fillColor:'#c8a66a',fillOpacity:.15}).addTo(map);document.getElementById('coords').textContent=lat.toFixed(6)+', '+lon.toFixed(6)+' • '+rad+' m radius';}"
        + "map.on('click',e=>{lat=e.latlng.lat;lon=e.latlng.lng;draw()});function setRadius(){rad=parseInt(document.getElementById('radius').value);if(lat!==null)draw()}"
        + "function save(){if(lat===null){alert('Tap the map to select the zone centre first.');return}ZoneHunt.saveZone(lat,lon,rad)}"
        + "function locate(){if(!navigator.geolocation){alert('Location is unavailable in this browser. Pan the map to your location.');return}navigator.geolocation.getCurrentPosition(p=>{lat=p.coords.latitude;lon=p.coords.longitude;map.setView([lat,lon],17);draw()},e=>alert('Could not get location. Allow location access or pan the map manually.'),{enableHighAccuracy:true,timeout:12000})}</script></body></html>";
    }

    private class Bridge {
        @JavascriptInterface public void saveZone(double lat, double lon, int meters) {
            runOnUiThread(() -> {
                if (!Double.isFinite(lat) || !Double.isFinite(lon) || Math.abs(lat)>90 || Math.abs(lon)>180) {
                    Toast.makeText(MapPickerActivity.this, "Invalid map location.", Toast.LENGTH_SHORT).show();
                    return;
                }
                android.content.Intent data = new android.content.Intent();
                data.putExtra("zoneLat", lat);
                data.putExtra("zoneLon", lon);
                data.putExtra("zoneRadius", Math.max(50, Math.min(2000, meters)));
                setResult(RESULT_OK, data);
                finish();
            });
        }
    }

    @Override public void onRequestPermissionsResult(int requestCode, String[] permissions, int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode == 71 && geoCallback != null) {
            boolean granted = false;
            for (int result : grantResults) if (result == PackageManager.PERMISSION_GRANTED) granted = true;
            geoCallback.invoke(geoOrigin, granted, false); geoCallback = null; geoOrigin = null;
        }
    }

    @Override public void onBackPressed() {
        if (web != null && web.canGoBack()) web.goBack(); else super.onBackPressed();
    }

    @Override protected void onDestroy() {
        if (web != null) { web.removeJavascriptInterface("ZoneHunt"); web.destroy(); }
        super.onDestroy();
    }
}
