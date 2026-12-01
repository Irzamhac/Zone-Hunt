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

public class MatchActivity extends ComponentActivity implements LocationListener, MatchEngine.Listener {
    static final int LIME = 0xFF39FF14, YELLOW = 0xFFFFF01F, PURPLE = 0xFFB026FF;
    private static final int MATCH = -1, WRAP = -2;

    private final Handler ui = new Handler(Looper.getMainLooper());
    private MatchEngine engine;
    private LocationManager locationManager;
    private double centerLat = Double.NaN, centerLon = Double.NaN;
    private TextView clockText, statusText, logText, ammoText, lootText;
    private RadarView radar;
    private int ammo=30, reserve=90, lootCollected=0, shots=0;

    private final Runnable ticker = new Runnable() {
        @Override public void run() {
            engine.tick();
            refresh();
            if (engine.getPhase() == MatchEngine.Phase.ENDED) {
                ui.postDelayed(MatchActivity.this::finishWithResult, 2500);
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

        PreviewView preview = new PreviewView(this);
        clockText = label(18, LIME);
        statusText = label(18, LIME);
        logText = label(14, 0xFFF2F2F8);
        radar = new RadarView(this);

        TextView crosshair = label(44, LIME);
        crosshair.setText("+");

        Button leave = new Button(this);
        leave.setText("LEAVE");
        leave.setTextColor(YELLOW);
        leave.setBackgroundColor(0x00000000);
        leave.setOnClickListener(v -> finish());

        ammoText=label(16,YELLOW); ammoText.setText("AMMO 30 / 90   SHOTS 0"); if(getSharedPreferences("zonehunt_settings",MODE_PRIVATE).getBoolean("compactHud",false)) ammoText.setTextSize(12);
        Button fire = new Button(this);
        fire.setText("FIRE");
        fire.setTextColor(0xFF0A0A12);
        fire.setBackgroundColor(YELLOW);
        fire.setOnClickListener(v -> {
            if(ammo<=0){ Toast.makeText(this,"Magazine empty — reload.",Toast.LENGTH_SHORT).show(); return; }
            ammo--; shots++; boolean hit=engine.fire(); updateAmmo();
            android.content.SharedPreferences prefs=getSharedPreferences("zonehunt_settings",MODE_PRIVATE);
            if(prefs.getBoolean("haptics",true)){Vibrator vib=(Vibrator)getSystemService(VIBRATOR_SERVICE); if(vib!=null&&vib.hasVibrator()) vib.vibrate(VibrationEffect.createOneShot(hit?100:45,VibrationEffect.DEFAULT_AMPLITUDE));}
            if(hit) Toast.makeText(this,"HIT!",Toast.LENGTH_SHORT).show();
        });
        Button reload=new Button(this); reload.setText("RELOAD"); reload.setOnClickListener(v->{int needed=30-ammo;int loaded=Math.min(needed,reserve);ammo+=loaded;reserve-=loaded;updateAmmo();Toast.makeText(this,loaded>0?"Reloaded":"No reserve ammo",Toast.LENGTH_SHORT).show();});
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
        root.addView(radar, lp(dp(140), dp(140), Gravity.BOTTOM | Gravity.START)); TextView radarLabel=label(10,YELLOW);radarLabel.setText("RADAR • GPS PLAYER POSITION");root.addView(radarLabel,lp(WRAP,WRAP,Gravity.BOTTOM|Gravity.START));
        root.addView(logText, lp(WRAP, WRAP, Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL));
        root.addView(fire, lp(dp(110), WRAP, Gravity.BOTTOM | Gravity.END)); root.addView(reload,lp(dp(110),WRAP,Gravity.BOTTOM|Gravity.START)); root.addView(lootText,lp(WRAP,WRAP,Gravity.TOP|Gravity.END)); addLoot(root);
        setContentView(root);

        startCamera(preview);
        startGps();
        ui.post(ticker);
    }

    private void updateAmmo(){if(ammoText!=null)ammoText.setText("AMMO "+ammo+" / "+reserve+"   SHOTS "+shots);}
    private void addLoot(FrameLayout root){
        String[] names={"MEDKIT +25 HP","AMMO +15","SHIELD +20","SUPPLY +1"};
        int[] xs={0,1,0,1}; int[] ys={0,0,1,1};
        for(int i=0;i<names.length;i++){
            final String item=names[i]; Button loot=new Button(this);loot.setText("LOOT: "+item);loot.setTextSize(11);loot.setTextColor(YELLOW);loot.setBackgroundColor(0xAA17242D);
            FrameLayout.LayoutParams p=new FrameLayout.LayoutParams(dp(140),dp(52));p.gravity=(xs[i]==0?Gravity.START:Gravity.END)|(ys[i]==0?Gravity.TOP:Gravity.BOTTOM);p.leftMargin=dp(12);p.rightMargin=dp(12);p.topMargin=dp(90+i*42);p.bottomMargin=dp(140+i*45);
            loot.setOnClickListener(v->{lootCollected++;lootText.setText("LOOT "+lootCollected);loot.setText("COLLECTED");loot.setEnabled(false);Toast.makeText(this,"Collected "+item,Toast.LENGTH_SHORT).show();});root.addView(loot,p);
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
        if (Double.isNaN(centerLat)) { // the first fix becomes the zone center
            centerLat = loc.getLatitude();
            centerLon = loc.getLongitude();
        }
        double dy = (loc.getLatitude() - centerLat) * 111320.0;
        double dx = (loc.getLongitude() - centerLon) * 111320.0 * Math.cos(Math.toRadians(centerLat));
        engine.setHumanPosition(dx, dy);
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
            statusText.setText("HIDE: " + engine.getHideLeft());
            statusText.setTextColor(LIME);
        } else if (grace >= 0) {
            statusText.setText("LEFT ZONE: RETURN IN " + grace + " s");
            statusText.setTextColor(YELLOW);
        } else {
            statusText.setText("TEAM A " + engine.aliveOnTeam(0) + " alive  |  TEAM B "
                    + engine.aliveOnTeam(1) + " alive");
            statusText.setTextColor(LIME);
        }
        radar.update(me.x, me.y, engine.getRadius());
    }

    private void finishWithResult() {
        int w = engine.getWinner();
        String text = w == MatchEngine.DRAW ? "Draw" : (w == 0 ? "Team A wins" : "Team B wins");
        Toast.makeText(this, text, Toast.LENGTH_LONG).show();
        finish();
    }

    @Override
    protected void onDestroy() {
        ui.removeCallbacks(ticker);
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

    /** Top-down radar: purple zone circle, lime dot for you. */
    static class RadarView extends View {
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private double meX, meY, zoneRadius = MatchEngine.BASE_RADIUS_M;

        RadarView(Context context) {
            super(context);
        }

        void update(double x, double y, double radius) {
            meX = x;
            meY = y;
            zoneRadius = radius;
            invalidate();
        }

        @Override
        protected void onDraw(Canvas canvas) {
            float half = getWidth() / 2f;
            float scale = half / (float) (MatchEngine.BASE_RADIUS_M * 1.1);
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(0xFF161624);
            canvas.drawCircle(half, half, half, paint);
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(4);
            paint.setColor(PURPLE);
            canvas.drawCircle(half, half, (float) zoneRadius * scale, paint);
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(LIME);
            canvas.drawCircle(half + (float) meX * scale, half - (float) meY * scale, 10, paint);
        }
    }
}
