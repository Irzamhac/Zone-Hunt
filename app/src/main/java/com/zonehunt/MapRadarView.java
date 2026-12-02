package com.zonehunt;

import android.app.Dialog;
import android.content.Context;
import android.graphics.Outline;
import android.view.View;
import android.view.ViewOutlineProvider;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.Button;
import android.widget.FrameLayout;
import android.view.Gravity;

/** Leaflet-based live radar using English-oriented CARTO Voyager map tiles. */
public class MapRadarView extends WebView {
    private double clat=Double.NaN, clon=Double.NaN, lat=Double.NaN, lon=Double.NaN, radius=250;
    private int stage=0;

    public MapRadarView(Context context) {
        super(context);
        getSettings().setJavaScriptEnabled(true);
        setWebViewClient(new WebViewClient());
        setBackgroundColor(0xff101820);
        setClipToOutline(true);
        setOutlineProvider(new ViewOutlineProvider(){@Override public void getOutline(View v, Outline o){o.setOval(0,0,v.getWidth(),v.getHeight());}});
        setOnClickListener(v -> showExpanded(context));
        String html = "<!doctype html><html><head><meta name='viewport' content='width=device-width,initial-scale=1'><link rel='stylesheet' href='https://unpkg.com/leaflet@1.9.4/dist/leaflet.css'><script src='https://unpkg.com/leaflet@1.9.4/dist/leaflet.js'></script><style>html,body,#m{height:100%;margin:0;background:#101820}</style></head><body><div id='m'></div><script>let m=L.map('m',{zoomControl:false,attributionControl:false}).setView([32.5,71],15);L.tileLayer('https://{s}.basemaps.cartocdn.com/rastertiles/voyager/{z}/{x}/{y}{r}.png',{maxZoom:19}).addTo(m);let z=null,p=null;function draw(a,b,c,d,r,s){if(isNaN(a)||isNaN(b))return;if(z)m.removeLayer(z);z=L.circle([a,b],{radius:r,color:s>=5?'#e34b4b':'#c8a66a',fillOpacity:.13}).addTo(m);if(!isNaN(c)&&!isNaN(d)){if(p)m.removeLayer(p);p=L.circleMarker([c,d],{radius:6,color:'#39ff14',fillColor:'#39ff14',fillOpacity:1}).addTo(m);}m.setView([a,b],Math.max(13,Math.min(18,Math.round(18-Math.log(Math.max(1,r)/100)/Math.LN2))));}</script></body></html>";
        loadDataWithBaseURL("https://unpkg.com/",html,"text/html","UTF-8",null);
    }

    public void updateZone(double a,double b,double c,double d,double r,int s) {
        clat=a;clon=b;lat=c;lon=d;radius=r;stage=s;
        String js="javascript:draw("+a+","+b+","+c+","+d+","+r+","+s+")";
        post(() -> evaluateJavascript(js,null));
    }

    private void showExpanded(Context context) {
        Dialog dialog=new Dialog(context,android.R.style.Theme_Black_NoTitleBar_Fullscreen);
        FrameLayout frame=new FrameLayout(context);
        WebView map=new WebView(context);map.getSettings().setJavaScriptEnabled(true);map.setWebViewClient(new WebViewClient());
        String html="<!doctype html><html><head><meta name='viewport' content='width=device-width,initial-scale=1'><link rel='stylesheet' href='https://unpkg.com/leaflet@1.9.4/dist/leaflet.css'><script src='https://unpkg.com/leaflet@1.9.4/dist/leaflet.js'></script><style>html,body,#m{height:100%;margin:0}</style></head><body><div id='m'></div><script>let m=L.map('m').setView(["+clat+","+clon+"],16);L.tileLayer('https://{s}.basemaps.cartocdn.com/rastertiles/voyager/{z}/{x}/{y}{r}.png',{maxZoom:19,attribution:'© OpenStreetMap contributors'}).addTo(m);L.circle(["+clat+","+clon+"],{radius:"+radius+",color:'"+(stage>=5?"#e34b4b":"#c8a66a")+"',fillOpacity:.13}).addTo(m);"+(Double.isNaN(lat)||Double.isNaN(lon)?"":"L.circleMarker(["+lat+","+lon+"],{radius:7,color:'#39ff14',fillColor:'#39ff14',fillOpacity:1}).addTo(m);")+" </script></body></html>";
        map.loadDataWithBaseURL("https://unpkg.com/",html,"text/html","UTF-8",null);
        frame.addView(map,new FrameLayout.LayoutParams(-1,-1));
        Button close=new Button(context);close.setText("CLOSE MAP");FrameLayout.LayoutParams cp=new FrameLayout.LayoutParams(-2,-2,Gravity.TOP|Gravity.END);cp.topMargin=24;cp.rightMargin=16;frame.addView(close,cp);close.setOnClickListener(v->dialog.dismiss());
        dialog.setContentView(frame);dialog.show();
    }
}