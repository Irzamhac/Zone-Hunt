package com.zonehunt;

import android.Manifest;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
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
    private static final int BG=0xFF080D12, PANEL=0xFF101A22, PANEL2=0xFF17242D, GOLD=0xFFC8A66A, WHITE=0xFFE9E5D8, MUTED=0xFF8E9AA1, GREEN=0xFF83B56B, LIME=GOLD, PURPLE=GREEN;
    private LinearLayout root, content;
    private int zone=250, duration=10;
    private double selectedZoneLat=Double.NaN, selectedZoneLon=Double.NaN;
    private static final int MAP_PICKER_REQUEST=410;
    private final Handler handler=new Handler(Looper.getMainLooper());
    private final ActivityResultLauncher<String[]> perms=registerForActivityResult(new ActivityResultContracts.RequestMultiplePermissions(),this::permissionResult);
    private final ActivityResultLauncher<String[]> startupPerms=registerForActivityResult(new ActivityResultContracts.RequestMultiplePermissions(), result -> { /* Permissions are requested at startup; match launch remains user-controlled. */ });
    private String selectedZoneShape="circle", selectedZonePolygon="";

    @Override protected void onCreate(Bundle b){super.onCreate(b); try { home(); startupPerms.launch(new String[]{Manifest.permission.CAMERA,Manifest.permission.ACCESS_COARSE_LOCATION,Manifest.permission.ACCESS_FINE_LOCATION}); } catch (RuntimeException e) { showStartupError(e); }}
    @Override public void onWindowFocusChanged(boolean hasFocus){super.onWindowFocusChanged(hasFocus);if(hasFocus)immersive();}
    private void immersive(){
        try {
            final View decor=getWindow().getDecorView();
            decor.post(() -> {
                if(android.os.Build.VERSION.SDK_INT>=30){
                    android.view.WindowInsetsController controller=decor.getWindowInsetsController();
                    if(controller!=null){
                        controller.hide(android.view.WindowInsets.Type.statusBars()|android.view.WindowInsets.Type.navigationBars());
                        controller.setSystemBarsBehavior(android.view.WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE);
                    }
                }else{
                    decor.setSystemUiVisibility(View.SYSTEM_UI_FLAG_FULLSCREEN|View.SYSTEM_UI_FLAG_HIDE_NAVIGATION|View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY|View.SYSTEM_UI_FLAG_LAYOUT_STABLE|View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION|View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN);
                }
            });
        } catch (RuntimeException ignored) { }
    }
    private void shell(String title,String subtitle){shell("",title,subtitle);}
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
    private LinearLayout card(String title,String detail,int accent){LinearLayout c=new LinearLayout(this);c.setOrientation(LinearLayout.VERTICAL);c.setGravity(Gravity.CENTER);c.setPadding(dp(8),dp(5),dp(8),dp(5));GradientDrawable bg=new GradientDrawable(GradientDrawable.Orientation.TL_BR,new int[]{0xFF1B2533,0xFF101722});bg.setCornerRadius(dp(12));bg.setStroke(dp(1),accent==LIME?0x665C7D35:0x665E3A78);c.setBackground(bg);TextView t=text(title,15,accent,true);t.setGravity(Gravity.CENTER);c.addView(t);TextView d=text(detail,10,MUTED,false);d.setGravity(Gravity.CENTER);c.addView(d);return c;}
    private void pair(String a,String da,String b,String db,Runnable ca,Runnable cb){LinearLayout r=new LinearLayout(this);r.setOrientation(LinearLayout.HORIZONTAL);LinearLayout.LayoutParams rp=new LinearLayout.LayoutParams(-1,dp(92));rp.setMargins(0,dp(4),0,dp(4));content.addView(r,rp);LinearLayout x=card(a,da,LIME),y=card(b,db,PURPLE);LinearLayout.LayoutParams px=new LinearLayout.LayoutParams(0,-1,1);px.setMargins(dp(3),0,dp(3),0);LinearLayout.LayoutParams py=new LinearLayout.LayoutParams(0,-1,1);py.setMargins(dp(3),0,dp(3),0);r.addView(x,px);r.addView(y,py);x.setOnClickListener(v->ca.run());y.setOnClickListener(v->cb.run());}
    private void home(){shell("FIELD OPERATIONS","GPS • CAMERA • WALK-ONLY PLAY");pair("PLAY","Enter the field","SETTINGS","Controls & options",()->playMenu(),()->settings());tileSingle("EXIT","Close Zone Hunt",()->finish());content.addView(text("CLASSIC FIELD INTERFACE • BUILD IN PROGRESS",10,MUTED,false));}
    private void playMenu(){shell("GAME MODES","Choose an operation");pair("CREATE MATCH","Host a play zone","JOIN MATCH","Enter host code",()->createMatch(),()->joinMatch());pair("QUICKPLAY","Nearby-player scan","BACK","Main menu",()->quickplay(),()->home());content.addView(text("PLAYERS MUST BE PHYSICALLY INSIDE THE ZONE",10,MUTED,false));}
    private void createMatch(){
        shell("HOST SETUP","CREATE MATCH","Configure a local play area and start");
        TextView zoneText=text("PLAY ZONE RADIUS",14,GOLD,true);content.addView(zoneText);
        final Button[] radiusButton=new Button[1];
        radiusButton[0]=button("ZONE  •  "+zone+" METERS  (TAP)",()->{zone=zone==100?250:zone==250?500:zone==500?1000:100;radiusButton[0].setText("ZONE  •  "+zone+" METERS  (TAP)");});
        content.addView(radiusButton[0]);
        final Button[] timeButton=new Button[1];
        timeButton[0]=button("MATCH LENGTH  •  "+duration+" MIN  (TAP TO SET)",()->{android.widget.NumberPicker picker=new android.widget.NumberPicker(this);picker.setMinValue(1);picker.setMaxValue(180);picker.setValue(duration);new android.app.AlertDialog.Builder(this).setTitle("MATCH LENGTH (MINUTES)").setView(picker).setNegativeButton("CANCEL",null).setPositiveButton("SET",(dialog,which)->{duration=picker.getValue();timeButton[0].setText("MATCH LENGTH  •  "+duration+" MIN  (TAP TO SET)");}).show();});content.addView(timeButton[0]);
        tileSingle("OPEN MAP / SELECT ZONE","OpenStreetMap • tap to set centre • choose radius",()->{ Intent map=new Intent(this,MapPickerActivity.class); startActivityForResult(map,MAP_PICKER_REQUEST); });
        tileSingle("AR LOOT + OBJECT SCAN","Detect surfaces, place 3D loot and recognize common object categories",()->startActivity(new Intent(this,ArExperienceActivity.class)));\n        tileSingle("START LOCAL MATCH","Camera HUD + GPS prototype (not spatial AR)",()->new android.app.AlertDialog.Builder(this).setTitle("Field safety").setMessage("Zone Hunt is a walking game prototype. Do not play near roads, railways, water, crowds, restricted/private property or unsafe terrain. Stay aware of your surroundings, walk only, and stop if the area is unsafe. The game does not detect hazards or certify a zone safe.").setNegativeButton("CANCEL",null).setPositiveButton("I UNDERSTAND", (dialog,which)->perms.launch(new String[]{Manifest.permission.CAMERA,Manifest.permission.ACCESS_COARSE_LOCATION,Manifest.permission.ACCESS_FINE_LOCATION})).show());
        tileSingle("BACK","Return to mode selection",()->playMenu());
    }
    private void joinMatch(){
        shell("JOIN OPERATIONS","JOIN MATCH","Enter the host’s match code");
        EditText code=new EditText(this);code.setSingleLine(true);code.setHint("MATCH CODE");code.setTextColor(WHITE);code.setHintTextColor(MUTED);code.setBackgroundColor(PANEL2);content.addView(code);
        tileSingle("JOIN","Validate code",()->{String c=code.getText().toString().trim();if(c.length()<4)Toast.makeText(this,"Enter a code of at least 4 characters.",Toast.LENGTH_SHORT).show();else Toast.makeText(this,"Online multiplayer is not implemented in this build. This code is not connected to a server.",Toast.LENGTH_LONG).show();});
        tileSingle("BACK","Return",()->playMenu());
    }
    private void quickplay(){
        shell("MATCHMAKING","QUICKPLAY","Online matchmaking is not connected in this prototype");
        addHint("No player search is performed.");
        addHint("Quickplay will be enabled after a verified multiplayer backend is connected.");
        tileSingle("CREATE LOCAL MATCH","Play the offline prototype with simulated bots",()->createMatch());
        tileSingle("BACK","Return to mode selection",()->playMenu());
    }
    private void settings(){
        shell("CONFIGURATION","SETTINGS","Options now change saved app behavior");
        android.content.SharedPreferences p=getSharedPreferences("zonehunt_settings",MODE_PRIVATE);
        tileSingle("HAPTICS  •  "+(p.getBoolean("haptics",true)?"ON":"OFF"),"Toggle shot vibration feedback",()->{boolean next=!p.getBoolean("haptics",true);p.edit().putBoolean("haptics",next).apply();settings();});
        tileSingle("HUD MODE  •  "+(p.getBoolean("compactHud",false)?"COMPACT":"FULL"),"Toggle the gameplay HUD display density",()->{boolean next=!p.getBoolean("compactHud",false);p.edit().putBoolean("compactHud",next).apply();settings();});
        tileSingle("GAMEPLAY RULES","Read how the prototype match works",()->rules());
        tileSingle("BACK","Return to main menu",()->home());
    }
    private void rules(){shell("FIELD MANUAL","GAMEPLAY RULES","Current prototype functionality");addHint("Move physically using GPS. The virtual radar is not a joystick.");addHint("Loot cards are tap-to-collect prototype pickups.");addHint("FIRE consumes ammunition; hit/miss is reported separately.");addHint("Reload refills from reserve ammunition.");addHint("Quickplay and Join Match are not connected to online services.");addHint("Camera is a preview; no spatial AR anchors or real-person detection.");addHint("Never use this prototype in unsafe locations; it cannot identify hazards.");tileSingle("BACK","Settings",()->settings());}
    @Override protected void onActivityResult(int requestCode,int resultCode,Intent data){super.onActivityResult(requestCode,resultCode,data);if(requestCode==MAP_PICKER_REQUEST&&resultCode==RESULT_OK&&data!=null){selectedZoneLat=data.getDoubleExtra("zoneLat",Double.NaN);selectedZoneLon=data.getDoubleExtra("zoneLon",Double.NaN);zone=data.getIntExtra("zoneRadius",zone);selectedZoneShape=data.getStringExtra("zoneShape");if(selectedZoneShape==null)selectedZoneShape="circle";selectedZonePolygon=data.getStringExtra("zonePolygon");Toast.makeText(this,selectedZoneShape.equals("polygon")?"Custom boundary selected":"Circle zone selected: "+zone+" m radius",Toast.LENGTH_LONG).show();createMatch();}}
    private void permissionResult(Map<String,Boolean> m){if(Boolean.TRUE.equals(m.get(Manifest.permission.CAMERA))&&Boolean.TRUE.equals(m.get(Manifest.permission.ACCESS_FINE_LOCATION))){Intent i=new Intent(this,MatchActivity.class);i.putExtra("zone",zone);i.putExtra("duration",duration*60);i.putExtra("sizeA",1);i.putExtra("sizeB",1); if(!Double.isNaN(selectedZoneLat)){i.putExtra("zoneLat",selectedZoneLat);i.putExtra("zoneLon",selectedZoneLon);}i.putExtra("zoneShape",selectedZoneShape);if(selectedZonePolygon!=null&&!selectedZonePolygon.isEmpty())i.putExtra("zonePolygon",selectedZonePolygon); startActivity(i);}else Toast.makeText(this,"Camera permission and PRECISE location are required. Approximate location alone is not enough for this GPS prototype.",Toast.LENGTH_LONG).show();}
    private void tile(LinearLayout parent,String code,String title,String detail,Runnable action,int weight){
        LinearLayout card=new LinearLayout(this);card.setOrientation(LinearLayout.VERTICAL);card.setGravity(Gravity.CENTER);card.setPadding(dp(12),dp(10),dp(12),dp(10));card.setBackgroundColor(PANEL);LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(0,dp(124),weight);p.setMargins(dp(5),dp(5),dp(5),dp(5));parent.addView(card,p);
        TextView num=text(code,12,GOLD,true);num.setGravity(Gravity.CENTER);card.addView(num);TextView t=text(title,16,WHITE,true);t.setGravity(Gravity.CENTER);card.addView(t);TextView d=text(detail,11,MUTED,false);d.setGravity(Gravity.CENTER);card.addView(d);View stripe=new View(this);stripe.setBackgroundColor(GOLD);LinearLayout.LayoutParams sp=new LinearLayout.LayoutParams(dp(32),dp(2));sp.gravity=Gravity.CENTER;sp.topMargin=dp(8);card.addView(stripe,sp);card.setOnClickListener(v->action.run());card.setFocusable(true);
    }
    private void tileSingle(String title,String detail,Runnable action){LinearLayout c=new LinearLayout(this);c.setOrientation(LinearLayout.VERTICAL);c.setPadding(dp(12),dp(6),dp(12),dp(6));c.setBackgroundColor(PANEL);LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(-1,-2);p.setMargins(dp(2),dp(3),dp(2),dp(3));content.addView(c,p);TextView t=text(title,14,GOLD,true);c.addView(t);c.addView(text(detail,11,MUTED,false));c.setOnClickListener(v->action.run());}
    private Button button(String s,Runnable click){Button b=new Button(this);b.setText(s);b.setTextColor(WHITE);b.setBackgroundColor(PANEL2);b.setOnClickListener(v->click.run());return b;}
    private void addHint(String s){TextView h=text(s,11,MUTED,false);h.setGravity(Gravity.CENTER);content.addView(h);}
    private TextView text(String s,int size,int color,boolean bold){TextView t=new TextView(this);t.setText(s);t.setTextColor(color);t.setTextSize(size);if(bold)t.setTypeface(Typeface.DEFAULT,Typeface.BOLD);t.setPadding(0,dp(3),0,dp(3));return t;}
    private void showStartupError(RuntimeException e){
        TextView error=new TextView(this);error.setTextColor(WHITE);error.setTextSize(16);error.setPadding(dp(20),dp(20),dp(20),dp(20));error.setText("ZONE HUNT STARTUP ERROR\n\n"+e.getClass().getSimpleName()+": "+String.valueOf(e.getMessage())+"\n\nPlease send this screen to the developer.");setContentView(error);}
    private int dp(int v){return (int)(v*getResources().getDisplayMetrics().density+.5f);}
}
// CI fix note: keep shell() overload declarations separated by real source newlines.
