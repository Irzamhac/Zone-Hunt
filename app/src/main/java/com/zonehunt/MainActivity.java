package com.zonehunt;

import android.Manifest;
import android.content.Intent;
import android.os.Bundle;
import android.view.Gravity;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.ComponentActivity;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;

import java.util.Map;

public class MainActivity extends ComponentActivity {
    private static final int LIME = 0xFF39FF14, PURPLE = 0xFFB026FF, MIDNIGHT = 0xFF0A0A12, WHITE = 0xFFF2F2F8;
    private Spinner teamA, teamB;
    private AdCard ads;

    private final ActivityResultLauncher<String[]> permissionLauncher = registerForActivityResult(
            new ActivityResultContracts.RequestMultiplePermissions(), this::onPermissions);

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);

        LinearLayout menu = new LinearLayout(this);
        menu.setOrientation(LinearLayout.VERTICAL);
        menu.setGravity(Gravity.CENTER);
        menu.setBackgroundColor(MIDNIGHT);
        menu.addView(label("ZONE HUNT", 48, LIME));
        menu.addView(label("Hide and seek in the real world", 16, PURPLE));

        LinearLayout row = new LinearLayout(this);
        row.setGravity(Gravity.CENTER);
        teamA = sizeSpinner();
        teamB = sizeSpinner();
        row.addView(label("Team A  ", 16, WHITE));
        row.addView(teamA);
        row.addView(label("   vs   ", 16, WHITE));
        row.addView(teamB);
        row.addView(label("  Team B", 16, WHITE));
        menu.addView(row);

        Button play = new Button(this);
        play.setText("QUICK PLAY");
        play.setBackgroundColor(LIME);
        play.setTextColor(MIDNIGHT);
        play.setOnClickListener(v -> permissionLauncher.launch(
                new String[]{Manifest.permission.CAMERA, Manifest.permission.ACCESS_FINE_LOCATION}));
        menu.addView(play);

        FrameLayout root = new FrameLayout(this);
        root.addView(menu, new FrameLayout.LayoutParams(-1, -1));
        ads = new AdCard(this);
        root.addView(ads, new FrameLayout.LayoutParams(dp(260), dp(146), Gravity.TOP | Gravity.END));
        setContentView(root);
    }

    @Override
    protected void onResume() {
        super.onResume();
        ads.show();          // ad when the app opens, or when you come back from a match
        ads.startPeriodic(); // periodic ad while on home
    }

    @Override
    protected void onPause() {
        ads.stopPeriodic();
        ads.hide();
        super.onPause();
    }

    private void onPermissions(Map<String, Boolean> granted) {
        if (!Boolean.TRUE.equals(granted.get(Manifest.permission.CAMERA))
                || !Boolean.TRUE.equals(granted.get(Manifest.permission.ACCESS_FINE_LOCATION))) {
            Toast.makeText(this, "Camera and location are required.", Toast.LENGTH_LONG).show();
            return;
        }
        int a = (Integer) teamA.getSelectedItem();
        int b = (Integer) teamB.getSelectedItem();
        startActivity(new Intent(this, MatchActivity.class).putExtra("sizeA", a).putExtra("sizeB", b));
    }

    private Spinner sizeSpinner() {
        Spinner s = new Spinner(this);
        s.setAdapter(new ArrayAdapter<>(this, android.R.layout.simple_spinner_item, new Integer[]{1, 2, 3, 4}));
        return s;
    }

    private TextView label(String text, int sp, int color) {
        TextView t = new TextView(this);
        t.setText(text);
        t.setTextSize(sp);
        t.setTextColor(color);
        t.setGravity(Gravity.CENTER);
        return t;
    }

    private int dp(int v) {
        return Math.round(v * getResources().getDisplayMetrics().density);
    }
}
