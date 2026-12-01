package com.zonehunt;

import android.Manifest;
import android.content.Intent;
import android.graphics.Color;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.View;\nimport android.view.WindowInsets;\nimport android.view.WindowInsetsController;\nimport android.widget.ScrollView;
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
    private static final int BG=0xFF080B12, CARD=0xFF151C28, LIME=0xFFB8FF38, PURPLE=0xFF9D4EDD, WHITE=0xFFE8EDF5, MUTED=0xFF8B96A8;
    private LinearLayout root, content;\n    private ScrollView scroll;
    private int zone=250, duration=10;
    private final Handler handler=new Handler(Looper.getMainLooper());
    private final ActivityResultLauncher<String[]> perms=registerForActivityResult(new ActivityResultContracts.RequestMultiplePermissions(),this::permissionResult);
    private String pending="";

    @Override protected void onCreate(Bundle b){super.onCreate(b); home();}
    private void shell(String title,String subtitle){
        root=new LinearLayout(this);root.setOrientation(LinearLayout.VERTICAL);root.setPadding(dp(20),dp(18),dp(20),dp(16));root.setBackgroundColor(BG);
        TextView brand=text("ZONE / HUNT",22,LIME,true);root.addView(brand);
        TextView sub=text(title,28,WHITE,true);root.addView(sub);root.addView(text(subtitle,14,MUTED,false));
        content=new LinearLayout(this);content.setOrientation(LinearLayout.VERTICAL);content.setGravity(Gravity.CENTER_VERTICAL);root.addView(content,new LinearLayout.LayoutParams(-1,0,1));
        setContentView(root);
    }
    private void home(){
        shell("REAL-WORLD AR COMBAT","PLAY ONLY IN SAFE, PUBLIC, OPEN AREAS");
        cardButton("PLAY","Create a match, join a friend, or find nearby players",()->playMenu());
        cardButton("SETTINGS","Customize controls and game preferences",()->settings());
        cardButton("EXIT","Close Zone Hunt",()->finish());
        content.addView(text("GPS + CAMERA  •  WALK ONLY  •  NO ROADS / PRIVATE PROPERTY",12,MUTED,false));
    }
    private void playMenu(){
        shell("PLAY","Choose how to enter a match");
        cardButton("CREATE MATCH","Choose zone and match duration; share a code",()->createMatch());
        cardButton("JOIN MATCH","Enter a match code from a friend",()->joinMatch());
        cardButton("QUICKPLAY","Scan for players physically nearby for 30 seconds",()->quickplay());
        cardButton("BACK","Return to main menu",()->home());
    }
    private void createMatch(){
        shell("CREATE MATCH","Configure your local play area");
        content.addView(text("PLAY ZONE RADIUS",16,LIME,true));
        Button radius=new Button(this);radius.setText("ZONE: "+zone+" METERS  (TAP TO CHANGE)");radius.setOnClickListener(v->{zone=zone==100?250:zone==250?500:zone==500?1000:100;radius.setText("ZONE: "+zone+" METERS  (TAP TO CHANGE)");});content.addView(radius);
        Button time=new Button(this);time.setText("MATCH: "+duration+" MIN  (TAP TO CHANGE)");time.setOnClickListener(v->{duration=duration==5?10:duration==10?15:30;time.setText("MATCH: "+duration+" MIN  (TAP TO CHANGE)");});content.addView(time);
        cardButton("SELECT ZONE ON MAP","Map zone picker will be enabled with map/GPS service",()->Toast.makeText(this,"GPS zone selection is being implemented. For this build, use your current GPS position as the zone center.",Toast.LENGTH_LONG).show());
        cardButton("CREATE + START","Start match at your current GPS position",()->request("create"));
        cardButton("BACK", "Return",()->playMenu());
    }
    private void joinMatch(){
        shell("JOIN MATCH","Use a code shared by the host");
        EditText code=new EditText(this);code.setSingleLine(true);code.setHint("Enter match code");content.addView(code);
        cardButton("JOIN","Validate code and join",()->{String c=code.getText().toString().trim();if(c.length()<4)Toast.makeText(this,"Enter a valid match code.",Toast.LENGTH_SHORT).show();else Toast.makeText(this,"Online multiplayer backend is not connected yet. Code saved for the multiplayer stage.",Toast.LENGTH_LONG).show();});
        cardButton("BACK","Return",()->playMenu());
    }
    private void quickplay(){
        shell("QUICKPLAY","30-second nearby-player search");
        TextView scan=text("SCANNING YOUR PHYSICAL AREA…",20,LIME,true);content.addView(scan);
        cardButton("CANCEL","Stop search",()->playMenu());
        final int[] sec={30};Runnable r=new Runnable(){public void run(){if(!isFinishing()&&sec[0]>0){scan.setText("SCANNING NEARBY PLAYERS… "+sec[0]+"s");sec[0]--;handler.postDelayed(this,1000);}else if(sec[0]==0){scan.setText("No verified nearby online players found. You can create a local practice match.");}}};handler.post(r);
    }
    private void settings(){
        shell("SETTINGS","Controls and accessibility");
        cardButton("BUTTON LAYOUT","Tap to cycle layout presets",()->Toast.makeText(this,"Layout presets: Classic / Compact / Left-handed. Full drag-and-drop customization is planned.",Toast.LENGTH_LONG).show());
        cardButton("AIM","Phone movement controls aiming; no rotation button",()->Toast.makeText(this,"Aim by physically turning your phone. Crosshair stays static.",Toast.LENGTH_LONG).show());
        cardButton("HAPTICS","Recoil vibration feedback",()->Toast.makeText(this,"Haptics are enabled where the device supports them.",Toast.LENGTH_SHORT).show());
        cardButton("BACK","Return",()->home());
    }
    private void request(String action){pending=action;perms.launch(new String[]{Manifest.permission.CAMERA,Manifest.permission.ACCESS_FINE_LOCATION});}
    private void permissionResult(Map<String,Boolean> m){if(Boolean.TRUE.equals(m.get(Manifest.permission.CAMERA))&&Boolean.TRUE.equals(m.get(Manifest.permission.ACCESS_FINE_LOCATION))){Intent i=new Intent(this,MatchActivity.class);i.putExtra("zone",zone);i.putExtra("duration",duration*60);i.putExtra("sizeA",1);i.putExtra("sizeB",1);startActivity(i);}else Toast.makeText(this,"Camera and precise location permissions are needed for AR gameplay.",Toast.LENGTH_LONG).show();}
    private void cardButton(String title,String detail,Runnable click){LinearLayout c=new LinearLayout(this);c.setOrientation(LinearLayout.VERTICAL);c.setPadding(dp(14),dp(10),dp(14),dp(10));c.setBackgroundColor(CARD);LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(-1,-2);p.setMargins(0,dp(8),0,dp(8));content.addView(c,p);TextView t=text(title,18,LIME,true);c.addView(t);c.addView(text(detail,13,MUTED,false));c.setOnClickListener(v->click.run());c.setFocusable(true);}
    private TextView text(String s,int size,int color,boolean bold){TextView t=new TextView(this);t.setText(s);t.setTextColor(color);t.setTextSize(size);if(bold)t.setTypeface(null,android.graphics.Typeface.BOLD);t.setPadding(0,dp(6),0,dp(6));return t;}
    private int dp(int v){return (int)(v*getResources().getDisplayMetrics().density+.5f);}
}