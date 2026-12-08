package com.qpsetter.exam;

import android.app.Activity;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

/**
 * Launch screen: brand mark, name and tagline centred on a clean white background.
 * Shown for 2 seconds, then hands over to SetupActivity (which opens the exam browser
 * straight away when the app is already set up).
 */
public class SplashActivity extends Activity {
    private static final long SPLASH_MS = 2000;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Runnable next = new Runnable() {
        @Override public void run() {
            startActivity(new Intent(SplashActivity.this, SetupActivity.class));
            overridePendingTransition(android.R.anim.fade_in, android.R.anim.fade_out);
            finish();
        }
    };

    @Override
    protected void onCreate(Bundle saved) {
        super.onCreate(saved);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_SECURE);

        FrameLayout root = new FrameLayout(this);
        root.setBackgroundColor(Color.WHITE);

        // Centred column: logo, title, divider, tagline
        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setGravity(Gravity.CENTER_HORIZONTAL);

        TextView badge = new TextView(this);
        badge.setText("QP");
        badge.setTextColor(Color.WHITE);
        badge.setTypeface(Typeface.DEFAULT_BOLD);
        badge.setTextSize(34);
        badge.setGravity(Gravity.CENTER);
        GradientDrawable g = new GradientDrawable();
        g.setColor(Color.parseColor("#059669"));
        g.setCornerRadius(dp(28));
        badge.setBackground(g);
        badge.setElevation(dp(6));
        col.addView(badge, new LinearLayout.LayoutParams(dp(104), dp(104)));

        TextView title = new TextView(this);
        title.setText("QPSetter Exam");
        title.setTextSize(28);
        title.setTypeface(Typeface.create("serif", Typeface.BOLD));
        title.setTextColor(Color.parseColor("#111827"));
        title.setGravity(Gravity.CENTER);
        title.setLetterSpacing(0.02f);
        title.setPadding(0, dp(28), 0, 0);
        col.addView(title);

        View line = new View(this);
        line.setBackgroundColor(Color.parseColor("#059669"));
        LinearLayout.LayoutParams ll = new LinearLayout.LayoutParams(dp(48), dp(2));
        ll.topMargin = dp(14);
        ll.bottomMargin = dp(14);
        col.addView(line, ll);

        TextView tag = new TextView(this);
        tag.setText("SECURE EXAMINATION BROWSER");
        tag.setTextSize(12);
        tag.setLetterSpacing(0.18f);
        tag.setTextColor(Color.parseColor("#6B7280"));
        tag.setGravity(Gravity.CENTER);
        col.addView(tag);

        FrameLayout.LayoutParams cp = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.CENTER);
        root.addView(col, cp);

        // Version, bottom centre
        TextView ver = new TextView(this);
        ver.setText("Version " + BuildConfig.VERSION_NAME);
        ver.setTextSize(12);
        ver.setTextColor(Color.parseColor("#9CA3AF"));
        ver.setGravity(Gravity.CENTER);
        FrameLayout.LayoutParams vp = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT,
                Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL);
        vp.bottomMargin = dp(32);
        root.addView(ver, vp);

        setContentView(root);

        // Gentle fade-in of the content
        col.setAlpha(0f);
        col.animate().alpha(1f).setDuration(600).start();
        ver.setAlpha(0f);
        ver.animate().alpha(1f).setDuration(600).start();

        handler.postDelayed(next, SPLASH_MS);
    }

    @Override
    public void onBackPressed() {
        // ignore back during the 2-second splash
    }

    @Override
    protected void onDestroy() {
        handler.removeCallbacks(next);
        super.onDestroy();
    }

    private int dp(int v) {
        return Math.round(v * getResources().getDisplayMetrics().density);
    }
}
