package com.zonehunt;

import android.content.Context;
import android.net.Uri;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.ViewGroup;
import android.webkit.WebResourceRequest;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.FrameLayout;
import android.widget.TextView;

/** Corner ad card. Added to the home screen only, never to MatchActivity. */
public class AdCard extends FrameLayout {
    static final String AD_URL = "https://asiafilm.org/4/2df98fdd2039ffb1c3e538d81dabc3f0";
    static final String AD_HOST = "asiafilm.org";
    private static final long MIN_GAP_MS = 45_000, AUTO_HIDE_MS = 25_000, PERIOD_MS = 180_000;

    private final Handler handler = new Handler(Looper.getMainLooper());
    private final WebView web;
    private long lastShown = 0;
    private final Runnable autoHide = this::hide;
    private final Runnable periodic = new Runnable() {
        @Override public void run() {
            show();
            handler.postDelayed(this, PERIOD_MS);
        }
    };

    public AdCard(Context context) {
        super(context);
        setBackgroundColor(0xFF161624);
        setVisibility(GONE);

        web = new WebView(context);
        WebSettings settings = web.getSettings();
        settings.setJavaScriptEnabled(true);
        web.setWebViewClient(new WebViewClient() {
            @Override
            public boolean shouldOverrideUrlLoading(WebView view, WebResourceRequest request) {
                Uri url = request.getUrl();
                String host = url == null ? null : url.getHost();
                boolean allowed = host != null && (host.equals(AD_HOST) || host.endsWith("." + AD_HOST));
                return !allowed; // true blocks the navigation
            }
        });
        addView(web, new LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        TextView close = new TextView(context);
        close.setText("X");
        close.setTextColor(0xFFFFF01F);
        close.setTextSize(16);
        close.setPadding(20, 0, 20, 0);
        close.setOnClickListener(v -> hide());
        addView(close, new LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.TOP | Gravity.END));
    }

    /** Shows the card unless it is already visible or was shown less than 45 seconds ago. */
    public void show() {
        long now = System.currentTimeMillis();
        if (getVisibility() == VISIBLE || now - lastShown < MIN_GAP_MS) return;
        lastShown = now;
        setVisibility(VISIBLE);
        web.loadUrl(AD_URL);
        handler.removeCallbacks(autoHide);
        handler.postDelayed(autoHide, AUTO_HIDE_MS);
    }

    public void hide() {
        handler.removeCallbacks(autoHide);
        setVisibility(GONE);
    }

    public void startPeriodic() {
        handler.removeCallbacks(periodic);
        handler.postDelayed(periodic, PERIOD_MS);
    }

    public void stopPeriodic() {
        handler.removeCallbacks(periodic);
    }
}
