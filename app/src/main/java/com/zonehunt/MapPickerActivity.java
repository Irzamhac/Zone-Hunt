package com.zonehunt;

import android.annotation.SuppressLint;
import android.app.Activity;
import android.os.Bundle;
import android.webkit.JavascriptInterface;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.webkit.WebChromeClient;
import android.webkit.GeolocationPermissions;
import android.content.pm.PackageManager;
import android.widget.FrameLayout;
import android.widget.Toast;

/** English zone editor: choose a circle or draw a custom polygon on the map. */
public class MapPickerActivity extends Activity {
    private WebView web;

    @SuppressLint({"SetJavaScriptEnabled", "JavascriptInterface"})
    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        web = new WebView(this);
        web.getSettings().setJavaScriptEnabled(true);
        web.getSettings().setDomStorageEnabled(true);
        web.getSettings().setGeolocationEnabled(true);
        web.setWebChromeClient(new WebChromeClient() {
            @Override public void onGeolocationPermissionsShowPrompt(String origin, GeolocationPermissions.Callback callback) {
                boolean granted = checkSelfPermission(android.Manifest.permission.ACCESS_FINE_LOCATION)==PackageManager.PERMISSION_GRANTED || checkSelfPermission(android.Manifest.permission.ACCESS_COARSE_LOCATION)==PackageManager.PERMISSION_GRANTED;
                callback.invoke(origin, granted, false);
            }
        });
        web.setWebViewClient(new WebViewClient());
        web.addJavascriptInterface(new Bridge(), "ZoneHunt");
        setContentView(web);
        web.loadDataWithBaseURL("https://unpkg.com/", page(), "text/html", "UTF-8", null);
    }

    private String page() {
        return "<!doctype html><html><head><meta name='viewport' content='width=device-width,initial-scale=1,maximum-scale=1,user-scalable=no'>"
        + "<link rel='stylesheet' href='https://unpkg.com/leaflet@1.9.4/dist/leaflet.css'/>"
        + "<script src='https://unpkg.com/leaflet@1.9.4/dist/leaflet.js'></script>"
        + "<style>html,body,#map{height:100%;margin:0;background:#101820}.panel{position:absolute;z-index:999;left:9px;right:9px;bottom:10px;background:#101a22ee;color:#fff;padding:11px;border-radius:12px;font:14px sans-serif}.row{display:flex;gap:7px;align-items:center;justify-content:space-between;margin:5px 0}.btn{border:0;border-radius:7px;padding:10px;background:#c8a66a;color:#101820;font-weight:bold}.muted{font-size:12px;color:#ddd;margin:6px 0}select{padding:8px}</style></head><body><div id='map'></div>"
        + "<div class='panel'><div class='row'><b>PLAY ZONE EDITOR</b><button class='btn' onclick='locate()'>MY LOCATION</button></div>"
        + "<div class='row'><label>Zone shape</label><select id='shape' onchange='shapeChanged()'><option value='circle'>Circle</option><option value='polygon'>Custom polygon</option></select>"
        + "<select id='radius' onchange='drawCircle()'><option value='125'>250 m diameter</option><option value='250' selected>500 m diameter</option><option value='500'>1,000 m diameter</option><option value='750'>1,500 m diameter</option><option value='1000'>2,000 m diameter</option></select></div>"
        + "<div class='muted' id='hint'>Tap the map to set the centre. Use the circle radius menu to resize.</div>"
        + "<div class='row'><button class='btn' onclick='undoPoint()'>UNDO POINT</button><button class='btn' onclick='finishPolygon()'>FINISH DRAWING</button><button class='btn' onclick='save()'>USE THIS ZONE</button></div></div>"
        + "<script>let map=L.map('map',{attributionControl:false}).setView([32.5,71.0],6);L.control.attribution({position:'topright'}).addTo(map);L.tileLayer('https://tile.openstreetmap.org/{z}/{x}/{y}.png',{maxZoom:19,attribution:'&copy; <a href="https://www.openstreetmap.org/copyright">OpenStreetMap contributors</a>', crossOrigin:true}).addTo(map);"
        + "let centre=null,circle=null,poly=null,points=[],mode='circle',finished=false;"
        + "function shapeChanged(){mode=document.getElementById('shape').value;points=[];finished=false;if(poly){map.removeLayer(poly);poly=null}if(circle){map.removeLayer(circle);circle=null}document.getElementById('radius').style.display=mode==='circle'?'block':'none';document.getElementById('hint').textContent=mode==='polygon'?'Tap at least three points around the playable boundary, then press FINISH DRAWING.':'Tap the map to set the centre. Choose the total zone diameter.';}"
        + "map.on('click',e=>{if(mode==='polygon'){if(finished)return;points.push([e.latlng.lat,e.latlng.lng]);if(poly)map.removeLayer(poly);poly=L.polygon(points,{color:'#c8a66a',fillOpacity:.18}).addTo(map);document.getElementById('hint').textContent='Boundary points: '+points.length+'. Add points around the playable area.';}else{centre=e.latlng;drawCircle();}});"
        + "function drawCircle(){if(!centre)return;if(circle)map.removeLayer(circle);circle=L.circle(centre,{radius:parseInt(document.getElementById('radius').value),color:'#c8a66a',fillColor:'#c8a66a',fillOpacity:.18}).addTo(map);}"
        + "function undoPoint(){if(points.length){points.pop();if(poly)map.removeLayer(poly);poly=points.length?L.polygon(points,{color:'#c8a66a',fillOpacity:.18}).addTo(map):null;finished=false;}}"
        + "function finishPolygon(){if(mode!=='polygon'||points.length<3){alert('Add at least three boundary points first.');return;}finished=true;document.getElementById('hint').textContent='Custom boundary ready: '+points.length+' points.';}"
        + "function locate(){if(!navigator.geolocation){alert('Location is unavailable. Pan the map manually.');return;}navigator.geolocation.getCurrentPosition(p=>{centre=L.latLng(p.coords.latitude,p.coords.longitude);map.setView(centre,17);if(mode==='circle')drawCircle();},()=>alert('Location permission or GPS unavailable. Pan the map manually.'),{enableHighAccuracy:true,timeout:12000});}"
        + "function save(){if(mode==='circle'){if(!centre){alert('Tap the map to choose the zone centre.');return;}ZoneHunt.saveCircle(centre.lat,centre.lng,parseInt(document.getElementById('radius').value));}else{if(!finished||points.length<3){alert('Finish a boundary with at least three points first.');return;}let crossSum=0,cx=0,cy=0;for(let i=0;i<points.length;i++){let a=points[i],b=points[(i+1)%points.length],cross=a[1]*b[0]-b[1]*a[0];crossSum+=cross;cx+=(a[1]+b[1])*cross;cy+=(a[0]+b[0])*cross;}let lat,lon;if(Math.abs(crossSum)>1e-10){lon=cx/(3*crossSum);lat=cy/(3*crossSum);}else{lat=0;lon=0;points.forEach(p=>{lat+=p[0];lon+=p[1]});lat/=points.length;lon/=points.length;}ZoneHunt.savePolygon(lat,lon,JSON.stringify(points));}}</script></body></html>";
    }

    private class Bridge {
        @JavascriptInterface public void saveCircle(double lat,double lon,int meters) {
            runOnUiThread(() -> {
                android.content.Intent data=new android.content.Intent();
                data.putExtra("zoneLat",lat); data.putExtra("zoneLon",lon);
                data.putExtra("zoneRadius",Math.max(50,Math.min(2000,meters)));
                data.putExtra("zoneShape","circle");
                setResult(RESULT_OK,data); finish();
            });
        }
        @JavascriptInterface public void savePolygon(double centerLat,double centerLon,String points) {
            runOnUiThread(() -> {
                if(points==null||points.length()<10){Toast.makeText(MapPickerActivity.this,"Invalid boundary.",Toast.LENGTH_SHORT).show();return;}
                android.content.Intent data=new android.content.Intent();
                data.putExtra("zoneShape","polygon"); data.putExtra("zonePolygon",points); data.putExtra("zoneLat",centerLat); data.putExtra("zoneLon",centerLon);
                setResult(RESULT_OK,data); finish();
            });
        }
    }

    @Override public void onBackPressed(){super.onBackPressed();}
    @Override protected void onDestroy(){if(web!=null){web.removeJavascriptInterface("ZoneHunt");web.destroy();}super.onDestroy();}
}