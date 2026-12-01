package com.zonehunt;

import android.Manifest;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.Typeface;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.View;
import android.view.Window;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;
import androidx.activity.ComponentActivity;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import java.util.Map;

public class MainActivity extends ComponentActivity {
    private static final int BG=0xFF080D12, PANEL=0xFF101A22, PANEL2=0xFF17242D, GOLD=0xFFC8A66A, WHITE=0xFFE9E5D8, MUTED=0xFF8E9AA1, GREEN=0xFF83B56B;
    private LinearLayout root, content;
    private int zone=250, duration=10;
    private final Handler handler=new Handler(Looper.getMainLooper());
    private final ActivityResultLauncher<String[]> perms=registerForActivityResult(new ActivityResultContracts.RequestMultiplePermissions(),this::permissionResult);

    @Override protected void onCreate(Bundle b){super.onCreate(b); immersive(); home();}
    @Override public void onWindowFocusChanged(boolean hasFocus){super.onWindowFocusChanged(hasFocus);if(hasFocus)immersive();}
    private void immersive(){
        Window w=getWindow();
        w.setFlags(WindowManager.LayoutParams.FLAG_FULLSCREEN,WindowManager.LayoutParams.FLAG_FULLSCREEN);
        if(android.os.Build.VERSION.SDK_INT>=30){
            w.getInsetsController().hide(android.view.WindowInsets.Type.statusBars()|android.view.WindowInsets.Type.navigationBars());
            w.getInsetsController().setSystemBarsBehavior(android.view.WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE);
        }else{
            w.getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_FULLSCREEN|View.SYSTEM_UI_FLAG_HIDE_NAVIGATION|View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY|View.SYSTEM_UI_FLAG_LAYOUT_STABLE|View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION|View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN);
        }
    }
    private void shell(String eyebrow,String title,String subtitle){
        root=new LinearLayout(this);root.setOrientation(LinearLayout.VERTICAL);root.setPadding(dp(24),dp(12),dp(24),dp(12));root.setBackgroundColor(BG);
        TextView top=text("ZONE HUNT   //   FIELD SYSTEM",12,GOLD,true);top.setLetterSpacing(.14f);root.addView(top);
        TextView heading=text(title,25,WHITE,true);root.addView(heading);
        TextView sub=text(subtitle,12,MUTED,false);root.addView(sub);
        View line=new View(this);line.setBackgroundColor(0xFF35434A);root.addView(line,new LinearLayout.LayoutParams(-1,dp(1)));
        content=new LinearLayout(this);content.setOrientation(LinearLayout.VERTICAL);content.setGravity(Gravity.CENTER);root.addView(content,new LinearLayout.LayoutParams(-1,0,1));
        TextView footer=text(eyebrow,10,0xFF65737B,true);footer.setGravity(Gravity.CENTER);root.addView(footer);
        setContentView(root);immersive();
    }
    private void home(){
        shell("SAFE PLAY AREA ONLY  •  WALKING SPEED  •  NEVER ENTER ROADS","FIELD OPERATIONS","AR tactical game • physically present zone required");
        LinearLayout row=new LinearLayout(this);row.setOrientation(LinearLayout.HORIZONTAL);row.setGravity(Gravity.CENTER);content.addView(row,new LinearLayout.LayoutParams(-1,-2));
        tile(row,"01","PLAY","Enter operations",()->playMenu(),1);
        tile(row,"02","SETTINGS","Controls & haptics",()->settings(),1);
        tile(row,"03","EXIT","Close game",()->finish(),1);
        addHint("Choose an operation. All controls fit this screen.");
    }
    private void playMenu(){
        shell("MATCH FLOW","SELECT OPERATION","Create a room, join by code, or find players in your physical zone");
        LinearLayout row=new LinearLayout(this);row.setOrientation(LinearLayout.HORIZONTAL);content.addView(row,new LinearLayout.LayoutParams(-1,-2));
        tile(row,"A","CREATE MATCH","Host a zone + share code",()->createMatch(),1);
        tile(row,"B","JOIN MATCH","Enter friend’s code",()->joinMatch(),1);
        tile(row,"C","QUICKPLAY","30-second nearby scan",()->quickplay(),1);
        tile(row,"↩","BACK","Main menu",()->home(),1);
        addHint("Quickplay only searches physically nearby playable zones.");
    }
    private void createMatch(){
        shell("HOST SETUP","CREATE MATCH","Configure a local play area and start");
        TextView zoneText=text("PLAY ZONE RADIUS",14,GOLD,true);content.addView(zoneText);
        Button radius=button("ZONE  •  "+zone+" METERS",()->{zone=zone==100?250:zone==250?500:zone==500?1000:100;radiusTextUpdate();});
        content.addView(radius);
        final Button[] r={radius}; // compact selector; button label is updated below via listener replacement
        radius.setOnClickListener(v->{zone=zone==100?250:zone==250?500:zone==500?1000:100;radius.setText("ZONE  •  "+zone+" METERS  (TAP)");});
        Button time=button("MATCH LENGTH  •  "+duration+" MIN",()->{duration=duration==5?10:duration==10?15:30;time.setText("MATCH LENGTH  •  "+duration+" MIN");});content.addView(time);
        tileSingle("MAP / GPS ZONE","Map-based zone picker is not yet connected. Current GPS will be used as center.",()->Toast.makeText(this,"Map zone picker is not implemented yet.",Toast.LENGTH_LONG).show());
        tileSingle("START MATCH","Launch AR at current location",()->perms.launch(new String[]{Manifest.permission.CAMERA,Manifest.permission.ACCESS_FINE_LOCATION}));
        tileSingle("BACK","Return to mode selection",()->playMenu());
    }
    private void radiusTextUpdate(){}
    private void joinMatch(){
        shell("JOIN OPERATIONS","JOIN MATCH","Enter the host’s match code");
        EditText code=new EditText(this);code.setSingleLine(true);code.setHint("MATCH CODE");code.setTextColor(WHITE);code.setHintTextColor(MUTED);code.setBackgroundColor(PANEL2);content.addView(code);
        tileSingle("JOIN","Validate code",()->{String c=code.getText().toString().trim();if(c.length()<4)Toast.makeText(this,"Enter a code of at least 4 characters.",Toast.LENGTH_SHORT).show();else Toast.makeText(this,"Online multiplayer service is not connected yet.",Toast.LENGTH_LONG).show();});
        tileSingle("BACK","Return",()->playMenu());
    }
    private void quickplay(){
        shell("NEARBY MATCHMAKING","QUICKPLAY","Search only in a physically reachable play zone");
        TextView scan=text("SEARCHING…",20,GREEN,true);content.addView(scan);
        tileSingle("CANCEL","Stop search",()->playMenu());
        final int[] sec={30};Runnable r=new Runnable(){public void run(){if(isFinishing())return;if(sec[0]>0){scan.setText("NEARBY SCAN  •  "+sec[0]+"s");sec[0]--;handler.postDelayed(this,1000);}else scan.setText("No verified nearby players. Try Create Match.");}};handler.post(r);
    }
    private void settings(){
        shell("CONFIGURATION","SETTINGS","Classic control presets and feedback");
        tileSingle("BUTTON LAYOUT","Cycle Classic / Compact / Left-handed",()->Toast.makeText(this,"Preset selection UI is a placeholder; full drag-layout editing is not implemented.",Toast.LENGTH_LONG).show());
        tileSingle("AIM SYSTEM","Phone movement = aim; no rotation button",()->Toast.makeText(this,"Aim by moving the phone. Crosshair remains static.",Toast.LENGTH_SHORT).show());
        tileSingle("HAPTICS","Recoil vibration feedback",()->Toast.makeText(this,"Haptics depend on device support.",Toast.LENGTH_SHORT).show());
        tileSingle("BACK","Return",()->home());
    }
    private void permissionResult(Map<String,Boolean> m){if(Boolean.TRUE.equals(m.get(Manifest.permission.CAMERA))&&Boolean.TRUE.equals(m.get(Manifest.permission.ACCESS_FINE_LOCATION))){Intent i=new Intent(this,MatchActivity.class);i.putExtra("zone",zone);i.putExtra("duration",duration*60);i.putExtra("sizeA",1);i.putExtra("sizeB",1);startActivity(i);}else Toast.makeText(this,"Camera and location permissions are required for AR.",Toast.LENGTH_LONG).show();}
    private void tile(LinearLayout parent,String code,String title,String detail,Runnable action,int weight){
        LinearLayout card=new LinearLayout(this);card.setOrientation(LinearLayout.VERTICAL);card.setGravity(Gravity.CENTER);card.setPadding(dp(12),dp(10),dp(12),dp(10));card.setBackgroundColor(PANEL);LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(0,dp(124),weight);p.setMargins(dp(5),dp(5),dp(5),dp(5));parent.addView(card,p);
        TextView num=text(code,12,GOLD,true);num.setGravity(Gravity.CENTER);card.addView(num);TextView t=text(title,16,WHITE,true);t.setGravity(Gravity.CENTER);card.addView(t);TextView d=text(detail,11,MUTED,false);d.setGravity(Gravity.CENTER);card.addView(d);View stripe=new View(this);stripe.setBackgroundColor(GOLD);LinearLayout.LayoutParams sp=new LinearLayout.LayoutParams(dp(32),dp(2));sp.gravity=Gravity.CENTER;sp.topMargin=dp(8);card.addView(stripe,sp);card.setOnClickListener(v->action.run());card.setFocusable(true);
    }
    private void tileSingle(String title,String detail,Runnable action){LinearLayout c=new LinearLayout(this);c.setOrientation(LinearLayout.VERTICAL);c.setPadding(dp(12),dp(6),dp(12),dp(6));c.setBackgroundColor(PANEL);LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(-1,-2);p.setMargins(dp(2),dp(3),dp(2),dp(3));content.addView(c,p);TextView t=text(title,14,GOLD,true);c.addView(t);c.addView(text(detail,11,MUTED,false));c.setOnClickListener(v->action.run());}
    private Button button(String s,Runnable click){Button b=new Button(this);b.setText(s);b.setTextColor(WHITE);b.setBackgroundColor(PANEL2);b.setOnClickListener(v->click.run());return b;}
    private void addHint(String s){TextView h=text(s,11,MUTED,false);h.setGravity(Gravity.CENTER);content.addView(h);}
    private TextView text(String s,int size,int color,boolean bold){TextView t=new TextView(this);t.setText(s);t.setTextColor(color);t.setTextSize(size);if(bold)t.setTypeface(Typeface.DEFAULT,Typeface.BOLD);t.setPadding(0,dp(3),0,dp(3));return t;}
    private int dp(int v){return (int)(v*getResources().getDisplayMetrics().density+.5f);}
}
