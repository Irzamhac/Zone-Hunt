package com.zonehunt;

import android.annotation.SuppressLint;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.location.Location;
import android.location.LocationListener;
import android.location.LocationManager;
import android.os.Bundle;
import android.os.Vibrator;
import android.os.VibrationEffect;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.WindowInsets;
import android.view.WindowInsetsController;
import android.view.View;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.ComponentActivity;
import androidx.camera.core.CameraSelector;
import androidx.camera.core.Preview;
import androidx.camera.lifecycle.ProcessCameraProvider;
import androidx.camera.view.PreviewView;
import androidx.core.content.ContextCompat;

import com.google.common.util.concurrent.ListenableFuture;

import java.util.Locale;
import org.json.JSONArray;
import org.json.JSONException;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.app.Dialog;
import android.view.ViewOutlineProvider;
import android.graphics.Outline;
import android.view.MotionEvent;

public class MatchActivity extends ComponentActivity implements LocationListener, MatchEngine.Listener {
    static final int LIME = 0xFF39FF14, YELLOW = 0xFFFFF01F, PURPLE = 0xFFB026FF;
    private static final int MATCH = -1, WRAP = -2;

    private final Handler ui = new Handler(Looper.getMainLooper());
    private MatchEngine engine;
    private LocationManager locationManager;
    private double centerLat = Double.NaN, centerLon = Double.NaN;
    private boolean gpsReady = false, tickerStarted = false;
    private double lastLocationLat=Double.NaN, lastLocationLon=Double.NaN;
    private boolean resultShown=false; private int lastZoneNotice=-1;
    private TextView clockText, statusText, logText, ammoText, lootText;
    private MapRadarView radar;
    private int ammo=0, reserve=0, lootCollected=0, shots=0; private boolean weaponPicked=false; private Button interactButton; private TextView aimStatus; private int aimedLoot=-1; private final Button[] lootButtons=new Button[3]; private final boolean[] lootTaken=new boolean[3]; private final Handler aimHandler=new Handler(Looper.getMainLooper()); private Runnable aimRunnable;

    private final Runnable ticker = new Runnable() {
        @Override public void run() {
            engine.tick();
            refresh();
            if (!engine.getHuman().alive || engine.getPhase() == MatchEngine.Phase.ENDED) {
                if(!resultShown) ui.postDelayed(MatchActivity.this::finishWithResult, 250);
            } else {
                ui.postDelayed(this, 1000);
            }
        }
    };

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        hideSystemBars();
        int sizeA = getIntent().getIntExtra("sizeA", 1);
        int sizeB = getIntent().getIntExtra("sizeB", 1);
        int matchSeconds = getIntent().getIntExtra("duration", MatchEngine.DEFAULT_MATCH_SEC);
        engine = new MatchEngine(sizeA, sizeB, matchSeconds, this);
        engine.setZoneRadius(getIntent().getIntExtra("zone", (int) MatchEngine.BASE_RADIUS_M));
        centerLat=getIntent().getDoubleExtra("zoneLat",Double.NaN);
        centerLon=getIntent().getDoubleExtra("zoneLon",Double.NaN);
        String polygonJson=getIntent().getStringExtra("zonePolygon");
        if(polygonJson!=null && !polygonJson.isEmpty() && !Double.isNaN(centerLat)) {
            try { JSONArray a=new JSONArray(polygonJson); double[][] pts=new double[a.length()][2];
                for(int n=0;n<a.length();n++){JSONArray p=a.getJSONArray(n);pts[n][0]=(p.getDouble(1)-centerLon)*111320.0*Math.cos(Math.toRadians(centerLat));pts[n][1]=(p.getDouble(0)-centerLat)*111320.0;}
                engine.setZonePolygon(pts);
            } catch(JSONException ignored) { }
        }

        PreviewView preview = new PreviewView(this);
        clockText = label(18, LIME);
        statusText = label(18, LIME);
        logText = label(14, 0xFFF2F2F8);
        radar = new MapRadarView(this);

        TextView crosshair = label(44, LIME);
        crosshair.setText("+");

        Button leave = new Button(this);
        leave.setText("LEAVE");
        leave.setTextColor(YELLOW);
        leave.setBackgroundColor(0x00000000);
        leave.setOnClickListener(v -> finish());

        ammoText=label(16,YELLOW); ammoText.setText("NO WEAPON   •   AMMO 0 / 0   SHOTS 0"); if(getSharedPreferences("zonehunt_settings",MODE_PRIVATE).getBoolean("compactHud",false)) ammoText.setTextSize(12);
        Button fire = new Button(this);
        fire.setText("FIRE");
        fire.setTextColor(0xFF0A0A12);
        fire.setBackgroundColor(YELLOW);
        fire.setOnClickListener(v -> {
            if(!weaponPicked){ Toast.makeText(this,"Pick up a weapon first.",Toast.LENGTH_SHORT).show(); return; } if(ammo<=0){ Toast.makeText(this,"Magazine empty — reload.",Toast.LENGTH_SHORT).show(); return; }
            ammo--; shots++; boolean hit=engine.fire(); updateAmmo();
            android.content.SharedPreferences prefs=getSharedPreferences("zonehunt_settings",MODE_PRIVATE);
            if(prefs.getBoolean("haptics",true)){Vibrator vib=(Vibrator)getSystemService(VIBRATOR_SERVICE); if(vib!=null&&vib.hasVibrator()) vib.vibrate(VibrationEffect.createOneShot(hit?100:45,VibrationEffect.DEFAULT_AMPLITUDE));}
            if(hit) Toast.makeText(this,"HIT!",Toast.LENGTH_SHORT).show();
        });
        Button reload=new Button(this); reload.setText("RELOAD"); reload.setOnClickListener(v->{if(!weaponPicked){Toast.makeText(this,"No weapon equipped.",Toast.LENGTH_SHORT).show();return;}int needed=30-ammo;int loaded=Math.min(needed,reserve);ammo+=loaded;reserve-=loaded;updateAmmo();Toast.makeText(this,loaded>0?"Reloaded":"No reserve ammo",Toast.LENGTH_SHORT).show();});
        lootText=label(16,YELLOW);lootText.setText("LOOT 0");


        LinearLayout hudTop = new LinearLayout(this);
        hudTop.setOrientation(LinearLayout.VERTICAL);
        hudTop.addView(leave);
        hudTop.addView(clockText); hudTop.addView(ammoText);

        FrameLayout root = new FrameLayout(this);
        root.setBackgroundColor(0xFF000000);
        root.addView(preview, lp(MATCH, MATCH, Gravity.CENTER));
        root.addView(crosshair, lp(WRAP, WRAP, Gravity.CENTER));
        root.addView(hudTop, lp(WRAP, WRAP, Gravity.TOP | Gravity.START));
        root.addView(statusText, lp(WRAP, WRAP, Gravity.TOP | Gravity.CENTER_HORIZONTAL));
        FrameLayout.LayoutParams radarParams=lp(dp(140),dp(140),Gravity.TOP|Gravity.START); radarParams.topMargin=dp(112); root.addView(radar,radarParams); TextView radarLabel=label(10,YELLOW);radarLabel.setText("RADAR • GPS"); FrameLayout.LayoutParams radarLabelParams=lp(WRAP,WRAP,Gravity.TOP|Gravity.START); radarLabelParams.topMargin=dp(94); root.addView(radarLabel,radarLabelParams);
        root.addView(logText, lp(WRAP, WRAP, Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL));
        root.addView(fire, lp(dp(110), WRAP, Gravity.BOTTOM | Gravity.END)); root.addView(reload,lp(dp(110),WRAP,Gravity.BOTTOM|Gravity.START)); root.addView(lootText,lp(WRAP,WRAP,Gravity.TOP|Gravity.END));
        setContentView(root);

        statusText.setText("WAITING FOR ACCURATE GPS FIX…");
        startCamera(preview);
        startGps();
    }

    /** Refresh ammunition HUD after pickup, firing, or reloading. */
    private void updateAmmo() {
        if (ammoText == null) return;
        ammoText.setText((weaponPicked ? "WEAPON EQUIPPED" : "NO WEAPON")
                + "   •   AMMO " + ammo + " / " + reserve + "   SHOTS " + shots);
    }

    /** Prototype loot controls: pickups are tap-to-collect HUD items, not AR-anchored objects yet. */
    private void addLoot(FrameLayout root) {
        LinearLayout panel = new LinearLayout(this);
        panel.setOrientation(LinearLayout.VERTICAL);
        panel.setPadding(dp(6), dp(4), dp(6), dp(4));
        panel.setBackgroundColor(0x990A0A12);
        FrameLayout.LayoutParams panelParams = new FrameLayout.LayoutParams(
                dp(140), WRAP, Gravity.CENTER_HORIZONTAL | Gravity.BOTTOM);
        panelParams.bottomMargin = dp(150);
        root.addView(panel, panelParams);

        String[] names = {"PICK UP WEAPON", "AMMO CACHE", "SUPPLY CACHE"};
        for (int i = 0; i < lootButtons.length; i++) {
            final int index = i;
            Button pickup = new Button(this);
            lootButtons[i] = pickup;
            pickup.setText(names[i]);
            pickup.setTextSize(11);
            pickup.setOnClickListener(v -> {
                if (lootTaken[index]) return;
                lootTaken[index] = true;
                lootCollected++;
                if (index == 0) {
                    weaponPicked = true;
                    ammo = 30;
                    reserve = 60;
                } else if (index == 1) {
                    reserve += 30;
                } else {
                    lootCollected += 0; // generic supply cache; counted as a pickup
                }
                pickup.setText("COLLECTED");
                pickup.setEnabled(false);
                lootText.setText("LOOT " + lootCollected);
                updateAmmo();
                Toast.makeText(this, index == 0 ? "Weapon equipped: 30 / 60" :
                        index == 1 ? "Ammo +30 reserve" : "Supply cache collected",
                        Toast.LENGTH_SHORT).show();
            });
            panel.addView(pickup, new LinearLayout.LayoutParams(-1, WRAP));
        }
    }

    private void hideSystemBars() {
        try {
            final View decor=getWindow().getDecorView();
            decor.post(() -> {
                if (android.os.Build.VERSION.SDK_INT >= 30) {
                    android.view.WindowInsetsController controller=decor.getWindowInsetsController();
                    if(controller!=null){
                        controller.hide(WindowInsets.Type.statusBars() | WindowInsets.Type.navigationBars());
                        controller.setSystemBarsBehavior(WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE);
                    }
                } else {
                    decor.setSystemUiVisibility(View.SYSTEM_UI_FLAG_FULLSCREEN | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION | View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY | View.SYSTEM_UI_FLAG_LAYOUT_STABLE | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN);
                }
            });
        } catch (RuntimeException ignored) { }
    }

    @Override public void onWindowFocusChanged(boolean hasFocus) {
        super.onWindowFocusChanged(hasFocus);
        if (hasFocus) hideSystemBars();
    }

    private void startCamera(PreviewView preview) {
        ListenableFuture<ProcessCameraProvider> future = ProcessCameraProvider.getInstance(this);
        future.addListener(() -> {
            try {
                ProcessCameraProvider provider = future.get();
                Preview useCase = new Preview.Builder().build();
                useCase.setSurfaceProvider(preview.getSurfaceProvider());
                provider.unbindAll();
                provider.bindToLifecycle(this, CameraSelector.DEFAULT_BACK_CAMERA, useCase);
            } catch (Exception e) {
                Toast.makeText(this, "Camera unavailable", Toast.LENGTH_LONG).show();
            }
        }, ContextCompat.getMainExecutor(this));
    }

    @SuppressLint("MissingPermission") // MainActivity requests location before opening this screen
    private void startGps() {
        locationManager = (LocationManager) getSystemService(Context.LOCATION_SERVICE);
        if (!locationManager.isProviderEnabled(LocationManager.GPS_PROVIDER)) {
            Toast.makeText(this, "Turn on GPS location.", Toast.LENGTH_LONG).show();
            return;
        }
        locationManager.requestLocationUpdates(LocationManager.GPS_PROVIDER, 1000L, 1f, this);
    }

    @Override
    public void onLocationChanged(Location loc) {
        // Reject poor GPS fixes before starting the match clock or establishing the zone center.
        if (!gpsReady && loc.hasAccuracy() && loc.getAccuracy() > 50f) {
            statusText.setText("GPS ACCURACY " + Math.round(loc.getAccuracy()) + " m — WAITING (≤50 m)");
            return;
        }
        if (Double.isNaN(centerLat)) { // first acceptable fix defines this local prototype zone
            centerLat = loc.getLatitude();
            centerLon = loc.getLongitude();
        }
        lastLocationLat=loc.getLatitude(); lastLocationLon=loc.getLongitude();
        double dy = (loc.getLatitude() - centerLat) * 111320.0;
        double dx = (loc.getLongitude() - centerLon) * 111320.0 * Math.cos(Math.toRadians(centerLat));
        engine.setHumanPosition(dx, dy);
        if (!gpsReady) {
            gpsReady = true;
            statusText.setText("GPS LOCKED — MATCH STARTING");
            if (!tickerStarted) { tickerStarted = true; ui.post(ticker); }
        }
    }

    // Needed on older Android versions, where these LocationListener methods are abstract.
    @Override public void onStatusChanged(String provider, int status, android.os.Bundle extras) { }
    @Override public void onProviderEnabled(String provider) { }
    @Override public void onProviderDisabled(String provider) { }

    @Override
    public void onEvent(String text) {
        logText.setText(text);
    }

    private void refresh() {
        MatchEngine.Player me = engine.getHuman();
        int left = Math.max(0, engine.getMatchSec() - engine.getElapsed());
        clockText.setText(String.format(Locale.US, "%02d:%02d  ZONE %d m  HP %d",
                left / 60, left % 60, (int) engine.getRadius(), me.health));

        int grace = engine.getGraceLeft();
        if (engine.getPhase() == MatchEngine.Phase.HIDING) {
            statusText.setText("HIDE: " + engine.getHideLeft() + " s  •  SKIP UNAVAILABLE");
            statusText.setTextColor(LIME);
        } else if (grace >= 0) {
            statusText.setText("RETURN TO COMBAT ZONE — " + grace + " SECONDS LEFT");
            statusText.setTextColor(YELLOW);
        } else {
            statusText.setText("TEAM A " + engine.aliveOnTeam(0) + " alive  |  TEAM B "
                    + engine.aliveOnTeam(1) + " alive");
            statusText.setTextColor(LIME);
        }
        radar.updateZone(centerLat, centerLon, lastLocationLat, lastLocationLon, engine.getRadius(), engine.getShrinkStage());
        int next=engine.getSecondsToNextShrink();
        if(engine.getPhase()==MatchEngine.Phase.LIVE && engine.getElapsed()>0 && engine.getElapsed()%30==0 && lastZoneNotice!=engine.getElapsed()) {
            lastZoneNotice=engine.getElapsed();
            if(next>0) Toast.makeText(this,"ZONE "+(engine.getShrinkStage()+1)+"/5 closes in "+next+" seconds.",Toast.LENGTH_LONG).show();
        }
    }

    private void finishWithResult() {
        if(resultShown)return; resultShown=true; ui.removeCallbacks(ticker);
        TextView title=label(28,YELLOW);
        title.setText(engine.getHuman().alive ? "MATCH COMPLETE" : "GAME OVER");
        title.setGravity(Gravity.CENTER);
        TextView detail=label(16,0xFFF2F2F8);
        detail.setText(engine.getHuman().alive ? "The match has ended." : "You stayed outside the combat zone for 30 seconds.");
        detail.setGravity(Gravity.CENTER);
        Button home=new Button(this); home.setText("BACK TO HOME"); home.setOnClickListener(v -> finish());
        LinearLayout screen=new LinearLayout(this); screen.setOrientation(LinearLayout.VERTICAL); screen.setGravity(Gravity.CENTER);
        screen.setPadding(dp(24),dp(24),dp(24),dp(24)); screen.setBackgroundColor(0xFF080D12);
        screen.addView(title); screen.addView(detail); screen.addView(home); setContentView(screen);
    }

    @Override
    protected void onDestroy() {
        ui.removeCallbacks(ticker);if(aimRunnable!=null)aimHandler.removeCallbacks(aimRunnable);
        if (locationManager != null) locationManager.removeUpdates(this);
        super.onDestroy();
    }

    private FrameLayout.LayoutParams lp(int w, int h, int gravity) {
        return new FrameLayout.LayoutParams(w, h, gravity);
    }

    private TextView label(int sp, int color) {
        TextView t = new TextView(this);
        t.setTextSize(sp);
        t.setTextColor(color);
        t.setShadowLayer(6, 0, 0, color); // neon glow
        t.setTypeface(null, android.graphics.Typeface.BOLD);
        return t;
    }

    private int dp(int v) {
        return Math.round(v * getResources().getDisplayMetrics().density);
    }



    /** Live OSM mini-map; tap to open the full interactive map. */
    class MapRadarView extends WebView {
        private boolean ready=false;
        private double cLat=30.3753,cLon=69.3451,pLat=Double.NaN,pLon=Double.NaN,radius=125;
        private int stage=0;
        private String polygonJson;
        MapRadarView(Context context) {
            super(context);
            polygonJson=getIntent().getStringExtra("zonePolygon");
            getSettings().setJavaScriptEnabled(true);
            setBackgroundColor(0xFF101820);
            setClipToOutline(true);
            setOutlineProvider(new ViewOutlineProvider(){@Override public void getOutline(View v,Outline o){o.setOval(0,0,v.getWidth(),v.getHeight());}});
            setWebViewClient(new WebViewClient(){@Override public void onPageFinished(WebView view,String url){ready=true;evaluateJavascript(stateJs(),null);}});
            loadDataWithBaseURL("https://unpkg.com/", html(false), "text/html", "UTF-8", null);
            setOnTouchListener((v,event)->{if(event.getAction()==MotionEvent.ACTION_UP)postDelayed(this::openExpanded,150);return true;});
        }
        void updateZone(double clat,double clon,double plat,double plon,double r,int st) {
            if(Double.isFinite(clat)&&Double.isFinite(clon)){cLat=clat;cLon=clon;}
            if(Double.isFinite(plat)&&Double.isFinite(plon)){pLat=plat;pLon=plon;}
            radius=Math.max(0,r);stage=st;
            if(ready) evaluateJavascript(stateJs(),null);
        }
        private String stateJs(){return "window.setState("+cLat+","+cLon+","+pLat+","+pLon+","+radius+","+stage+");"+(polygonJson==null?"":"window.setPolygon("+org.json.JSONObject.quote(polygonJson)+");");}
        private String html(boolean zoom) {
            return "<!doctype html><html><head><meta name='viewport' content='width=device-width,initial-scale=1,user-scalable=no'><link rel='stylesheet' href='https://unpkg.com/leaflet@1.9.4/dist/leaflet.css'><script src='https://unpkg.com/leaflet@1.9.4/dist/leaflet.js'></script><style>html,body,#map{height:100%;margin:0;background:#101820}.tag{position:absolute;z-index:900;top:6px;left:6px;background:#101a22dd;color:white;padding:5px 7px;border-radius:7px;font:11px sans-serif}</style></head><body><div id='map'></div><div class='tag' id='tag'>PLAY ZONE MAP</div><script>let map=L.map('map',{zoomControl:"+ (zoom?"true":"false") +"}).setView([30.3753,71],15);L.tileLayer('https://{s}.basemaps.cartocdn.com/rastertiles/voyager/{z}/{x}/{y}{r}.png',{maxZoom:19,attribution:'OpenStreetMap contributors / CARTO'}).addTo(map);let z=null,p=null,boundary=null,basePolygon=null,fitOnce=false,clat=30.3753,clon=71,stageNow=0,radiusNow=125;function redraw(){if(z){map.removeLayer(z);z=null}if(boundary){map.removeLayer(boundary);boundary=null}if(basePolygon&&basePolygon.length>=3){let factor=Math.max(0,(5-stageNow)/5);let pts=basePolygon.map(v=>[clat+(v[0]-clat)*factor,clon+(v[1]-clon)*factor]);boundary=L.polygon(pts,{color:'#b026ff',weight:3,fillColor:'#b026ff',fillOpacity:.10}).addTo(map);if(!fitOnce){map.fitBounds(boundary.getBounds(),{padding:[12,12]});fitOnce=true}}else{z=L.circle([clat,clon],{radius:radiusNow,color:'#b026ff',weight:3,fillColor:'#b026ff',fillOpacity:.10}).addTo(map);if(!fitOnce){map.fitBounds(z.getBounds(),{padding:[12,12]});fitOnce=true}}document.getElementById('tag').textContent='ZONE '+stageNow+'/5 • '+Math.round(radiusNow)+' m';}window.setPolygon=(j)=>{try{basePolygon=JSON.parse(j);redraw()}catch(e){basePolygon=null}};window.setState=(a,b,c,d,r,s)=>{clat=a;clon=b;radiusNow=Math.max(0,r);stageNow=s;if(p){map.removeLayer(p);p=null}if(Number.isFinite(c)&&Number.isFinite(d)){p=L.circleMarker([c,d],{radius:7,color:'#39ff14',fillColor:'#39ff14',fillOpacity:1}).addTo(map)}redraw()};</script></body></html>";
        }
        private void openExpanded(){
            Dialog d=new Dialog(MatchActivity.this);
            WebView full=new WebView(MatchActivity.this);full.getSettings().setJavaScriptEnabled(true);
            full.loadDataWithBaseURL("https://unpkg.com/",html(true),"text/html","UTF-8",null);
            d.setContentView(full);d.show();if(d.getWindow()!=null)d.getWindow().setLayout(-1,-1);
            full.postDelayed(()->full.evaluateJavascript(stateJs(),null),1000);
        }
    }

}
