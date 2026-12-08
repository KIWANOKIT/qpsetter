package com.qpsetter.exam;

import android.app.Activity;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Bundle;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;

/**
 * First screen: the college address + the 8-character setup code from "Exam App & Proctoring".
 * Scanning the QR code there with the phone camera opens this screen already filled in
 * (qpsetterexam://setup?host=...&code=...). After setup the app always opens the exam browser.
 */
public class SetupActivity extends Activity {
    private EditText host, code;
    private TextView msg;
    private Button go;

    @Override
    protected void onCreate(Bundle saved) {
        super.onCreate(saved);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_SECURE);
        Uri link = getIntent() != null ? getIntent().getData() : null;
        boolean again = getIntent() != null && getIntent().getBooleanExtra("again", false);
        if (link == null && !again && Config.ready(this)) { openExam(); return; }

        int pad = dp(28);
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(pad, dp(32), pad, dp(24));
        box.setGravity(Gravity.CENTER);

        TextView badge = new TextView(this);
        badge.setText("QP");
        badge.setTextColor(Color.WHITE);
        badge.setTypeface(Typeface.DEFAULT_BOLD);
        badge.setTextSize(26);
        badge.setGravity(Gravity.CENTER);
        GradientDrawable g = new GradientDrawable();
        g.setColor(Color.parseColor("#059669"));
        g.setCornerRadius(dp(22));
        badge.setBackground(g);
        badge.setElevation(dp(4));
        box.addView(badge, new LinearLayout.LayoutParams(dp(76), dp(76)));

        TextView title = new TextView(this);
        title.setText("QPSetter Exam");
        title.setTextSize(26);
        title.setTypeface(Typeface.create("serif", Typeface.BOLD));
        title.setTextColor(Color.parseColor("#111827"));
        title.setGravity(Gravity.CENTER);
        title.setPadding(0, dp(20), 0, 0);
        box.addView(title);

        View line = new View(this);
        line.setBackgroundColor(Color.parseColor("#059669"));
        LinearLayout.LayoutParams ll = new LinearLayout.LayoutParams(dp(44), dp(2));
        ll.topMargin = dp(12);
        ll.bottomMargin = dp(12);
        box.addView(line, ll);

        TextView sub = new TextView(this);
        sub.setText("Locked exam browser. Set up once with the details from your college's exam cell.");
        sub.setTextSize(14);
        sub.setLineSpacing(0, 1.25f);
        sub.setTextColor(Color.parseColor("#6B7280"));
        sub.setGravity(Gravity.CENTER);
        sub.setPadding(dp(8), 0, dp(8), dp(24));
        box.addView(sub);

        // Form card
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setGravity(Gravity.CENTER_HORIZONTAL);
        card.setPadding(dp(20), dp(20), dp(20), dp(20));
        GradientDrawable cardBg = new GradientDrawable();
        cardBg.setColor(Color.parseColor("#F9FAFB"));
        cardBg.setCornerRadius(dp(16));
        cardBg.setStroke(dp(1), Color.parseColor("#E5E7EB"));
        card.setBackground(cardBg);

        host = field(card, "COLLEGE ADDRESS", "sgm.qpsetter.com", InputType.TYPE_TEXT_VARIATION_URI);
        code = field(card, "SETUP CODE", "8-character code", InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_CHARACTERS);
        if (link != null) {
            String h = link.getQueryParameter("host"), c = link.getQueryParameter("code");
            if (h != null) host.setText(h);
            if (c != null) code.setText(c);
        } else if (Config.ready(this)) {
            host.setText(Config.get(this, "base"));
        }

        go = new Button(this);
        go.setText("Set up");
        go.setAllCaps(false);
        go.setTextSize(16);
        go.setTypeface(Typeface.DEFAULT_BOLD);
        go.setTextColor(Color.WHITE);
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(Color.parseColor("#059669"));
        bg.setCornerRadius(dp(12));
        go.setBackground(bg);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(52));
        lp.topMargin = dp(8);
        card.addView(go, lp);
        go.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { setup(); }
        });

        msg = new TextView(this);
        msg.setTextSize(14);
        msg.setPadding(0, dp(14), 0, 0);
        msg.setGravity(Gravity.CENTER);
        card.addView(msg);

        LinearLayout.LayoutParams cardLp = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        box.addView(card, cardLp);

        TextView foot = new TextView(this);
        foot.setText("Version " + BuildConfig.VERSION_NAME);
        foot.setTextSize(12);
        foot.setTextColor(Color.parseColor("#9CA3AF"));
        foot.setGravity(Gravity.CENTER);
        foot.setPadding(0, dp(24), 0, 0);
        box.addView(foot);

        ScrollView sv = new ScrollView(this);
        sv.setBackgroundColor(Color.WHITE);
        sv.setFillViewport(true);
        sv.addView(box, new ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        setContentView(sv);
        if (link != null && code.getText().length() > 0) setup();
    }

    private EditText field(LinearLayout box, String label, String hint, int type) {
        TextView l = new TextView(this);
        l.setText(label);
        l.setTextSize(11);
        l.setLetterSpacing(0.12f);
        l.setTypeface(Typeface.DEFAULT_BOLD);
        l.setTextColor(Color.parseColor("#6B7280"));
        l.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams llp = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        llp.bottomMargin = dp(6);
        box.addView(l, llp);

        EditText e = new EditText(this);
        e.setHint(hint);
        e.setHintTextColor(Color.parseColor("#9CA3AF"));
        e.setTextColor(Color.parseColor("#111827"));
        e.setTextSize(16);
        e.setGravity(Gravity.CENTER);
        e.setSingleLine(true);
        e.setInputType(InputType.TYPE_CLASS_TEXT | type);
        e.setPadding(dp(14), 0, dp(14), 0);
        GradientDrawable fbg = new GradientDrawable();
        fbg.setColor(Color.WHITE);
        fbg.setCornerRadius(dp(10));
        fbg.setStroke(dp(1), Color.parseColor("#D1D5DB"));
        e.setBackground(fbg);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(50));
        lp.bottomMargin = dp(16);
        box.addView(e, lp);
        return e;
    }

    private int dp(int v) {
        return Math.round(v * getResources().getDisplayMetrics().density);
    }

    private void say(final String text, final boolean error) {
        runOnUiThread(new Runnable() {
            @Override public void run() {
                msg.setText(text);
                msg.setTextColor(Color.parseColor(error ? "#B91C1C" : "#15803D"));
                go.setEnabled(true);
            }
        });
    }

    /** Normalises what was typed into the portal base URL, ending with "/". */
    static String base(String typed) {
        String b = typed.trim();
        if (!b.startsWith("http://") && !b.startsWith("https://")) b = "https://" + b;
        int q = b.indexOf('?');
        if (q > 0) b = b.substring(0, q);
        if (b.endsWith("login.php")) b = b.substring(0, b.length() - "login.php".length());
        if (!b.endsWith("/")) b = b + "/";
        return b;
    }

    private void setup() {
        final String b = base(host.getText().toString());
        final String c = code.getText().toString().trim().toUpperCase();
        if (c.length() < 6) { say("Enter the setup code.", true); return; }
        if (b.startsWith("http://") && !BuildConfig.DEBUG) { say("The college address must use https://", true); return; }
        go.setEnabled(false);
        msg.setTextColor(Color.parseColor("#6B7280"));
        msg.setText("Connecting…");
        new Thread(new Runnable() {
            @Override public void run() {
                try {
                    JSONObject j = fetch(b + "app_api.php?code=" + URLEncoder.encode(c, "UTF-8"), null);
                    if (!j.optBoolean("ok")) { say(j.optString("error", "Setup failed."), true); return; }
                    save(SetupActivity.this.getSharedPreferences("qpx", MODE_PRIVATE), j);
                    say("Ready: " + j.optString("name"), false);
                    runOnUiThread(new Runnable() { @Override public void run() { openExam(); } });
                } catch (Exception e) {
                    say("Could not reach the college portal. Check the address and the internet connection.", true);
                }
            }
        }).start();
    }

    static void save(SharedPreferences p, JSONObject j) {
        p.edit()
            .putString("base", j.optString("base"))
            .putString("start", j.optString("start_url"))
            .putString("key", j.optString("app_key"))
            .putString("name", j.optString("name"))
            .putString("quit_hash", j.isNull("quit_hash") ? "" : j.optString("quit_hash"))
            .putString("quit_salt", j.optString("quit_salt"))
            .putString("theme", j.optString("theme", "#059669"))
            .apply();
    }

    /** GET returning JSON; when signHeader is given it is sent as the SEB-style request hash. */
    static JSONObject fetch(String url, String signHeader) throws Exception {
        HttpURLConnection h = (HttpURLConnection) new URL(url).openConnection();
        h.setConnectTimeout(15000);
        h.setReadTimeout(15000);
        h.setRequestProperty("User-Agent", "QPSetterExam/" + BuildConfig.VERSION_NAME + " (Android)");
        if (signHeader != null) h.setRequestProperty("X-SafeExamBrowser-ConfigKeyHash", signHeader);
        int status = h.getResponseCode();
        InputStream in = status >= 400 ? h.getErrorStream() : h.getInputStream();
        StringBuilder sb = new StringBuilder();
        if (in != null) {
            BufferedReader r = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8));
            String line;
            while ((line = r.readLine()) != null) sb.append(line);
            r.close();
        }
        h.disconnect();
        return new JSONObject(sb.length() > 0 ? sb.toString() : "{}");
    }

    private void openExam() {
        startActivity(new Intent(this, ExamActivity.class));
        finish();
    }
}
