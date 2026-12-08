package com.qpsetter.exam;

import android.Manifest;
import android.app.Activity;
import android.app.ActivityManager;
import android.app.AlertDialog;
import android.app.admin.DevicePolicyManager;
import android.content.ClipboardManager;
import android.content.ComponentName;
import android.content.Context;
import android.content.DialogInterface;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.graphics.Typeface;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.text.InputType;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.view.WindowInsets;
import android.view.WindowInsetsController;
import android.view.WindowManager;
import android.webkit.JavascriptInterface;
import android.webkit.PermissionRequest;
import android.webkit.ValueCallback;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceRequest;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import org.json.JSONObject;

import java.util.HashMap;
import java.util.Map;

/**
 * The locked exam browser.
 *  - opens only the college portal; every other address is blocked
 *  - signs every page request (header / form field) so in-college exams accept only this app
 *  - pins itself to the screen (full kiosk on a device-owner lab tablet), hides system bars,
 *    blocks screenshots / screen recording (FLAG_SECURE), split-screen and overlay windows
 *  - reports leaving the app to the exam (counted like switching tabs)
 *  - camera for webcam proctoring and for photographing answer pages inside the page
 *  - leaving needs the invigilator's quit password, unless the exam has been submitted
 */
public class ExamActivity extends Activity {
    private static final int REQ_CAMERA = 7;
    private WebView web;
    private ProgressBar bar;
    private TextView title;
    private volatile boolean examFinished = false;
    private PermissionRequest pendingPermission;
    private long lastHidden = 0;

    @Override
    protected void onCreate(Bundle saved) {
        super.onCreate(saved);
        if (!Config.ready(this)) { startActivity(new Intent(this, SetupActivity.class)); finish(); return; }
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_SECURE | WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        if (Build.VERSION.SDK_INT >= 31) getWindow().setHideOverlayWindows(true);
        prepareKiosk();
        buildUi();
        clearClipboard();
        refreshSettings();
        String start = Config.get(this, "start");
        web.loadUrl(start, signed(start));
    }

    // ------------------------------------------------------------------ UI
    private void buildUi() {
        int brand;
        try { brand = Color.parseColor(Config.get(this, "theme")); } catch (Exception e) { brand = Color.parseColor("#059669"); }

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(Color.WHITE);

        LinearLayout top = new LinearLayout(this);
        top.setOrientation(LinearLayout.HORIZONTAL);
        top.setGravity(Gravity.CENTER_VERTICAL);
        top.setBackgroundColor(brand);
        top.setPadding(dp(12), dp(6), dp(6), dp(6));
        title = new TextView(this);
        title.setText(Config.get(this, "name"));
        title.setTextColor(Color.WHITE);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        title.setSingleLine(true);
        top.addView(title, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
        TextView lock = new TextView(this);
        lock.setText("LOCKED");
        lock.setTextColor(Color.WHITE);
        lock.setTextSize(10);
        lock.setPadding(dp(6), 0, dp(10), 0);
        top.addView(lock);
        TextView exit = new TextView(this);
        exit.setText("Exit");
        exit.setTextColor(Color.WHITE);
        exit.setPadding(dp(12), dp(8), dp(12), dp(8));
        exit.setOnClickListener(new View.OnClickListener() { @Override public void onClick(View v) { askExit(); } });
        top.addView(exit);
        root.addView(top, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));

        bar = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
        bar.setMax(100);
        root.addView(bar, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(3)));

        FrameLayout frame = new FrameLayout(this);
        web = new WebView(this);
        frame.addView(web, new FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));
        root.addView(frame, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1));
        setContentView(root);

        // Android 15+ draws behind the system bars: keep our top bar below the status bar
        root.setOnApplyWindowInsetsListener(new View.OnApplyWindowInsetsListener() {
            @Override public WindowInsets onApplyWindowInsets(View v, WindowInsets in) {
                int topInset = Build.VERSION.SDK_INT >= 30 ? in.getInsets(WindowInsets.Type.systemBars()).top : in.getSystemWindowInsetTop();
                int bottom = Build.VERSION.SDK_INT >= 30 ? in.getInsets(WindowInsets.Type.systemBars() | WindowInsets.Type.ime()).bottom : in.getSystemWindowInsetBottom();
                v.setPadding(0, topInset, 0, bottom);
                return in;
            }
        });

        WebSettings s = web.getSettings();
        s.setJavaScriptEnabled(true);
        s.setDomStorageEnabled(true);
        s.setMediaPlaybackRequiresUserGesture(false);
        s.setAllowFileAccess(false);
        s.setAllowContentAccess(false);
        s.setSupportMultipleWindows(false);
        s.setJavaScriptCanOpenWindowsAutomatically(false);
        s.setBuiltInZoomControls(true);
        s.setDisplayZoomControls(false);
        s.setSaveFormData(false);
        s.setUserAgentString(s.getUserAgentString() + " QPSetterExam/" + BuildConfig.VERSION_NAME);
        if (Build.VERSION.SDK_INT >= 26) s.setSafeBrowsingEnabled(true);
        WebView.setWebContentsDebuggingEnabled(BuildConfig.DEBUG);
        web.addJavascriptInterface(new Bridge(), "QPXApp");
        web.setLongClickable(false);
        web.setOnLongClickListener(new View.OnLongClickListener() { @Override public boolean onLongClick(View v) { return true; } });

        web.setWebViewClient(new WebViewClient() {
            @Override
            public boolean shouldOverrideUrlLoading(WebView view, WebResourceRequest req) {
                String u = req.getUrl().toString();
                if (!Config.allowed(ExamActivity.this, u)) {
                    Toast.makeText(ExamActivity.this, "Blocked: only the exam portal can be opened.", Toast.LENGTH_SHORT).show();
                    return true;
                }
                if (!req.isForMainFrame()) return false;
                view.loadUrl(u, signed(u));        // every page request carries the app signature
                return true;
            }

            @Override
            public void onPageStarted(WebView view, String url, android.graphics.Bitmap icon) {
                examFinished = false;          // the "submitted" page sets it again while it loads
            }

            @Override
            public void onPageFinished(WebView view, String url) {
                bar.setVisibility(View.GONE);
            }
        });

        web.setWebChromeClient(new WebChromeClient() {
            @Override
            public void onProgressChanged(WebView view, int p) {
                bar.setVisibility(p < 100 ? View.VISIBLE : View.GONE);
                bar.setProgress(p);
            }

            @Override
            public void onPermissionRequest(final PermissionRequest req) {
                runOnUiThread(new Runnable() {
                    @Override public void run() {
                        boolean camera = false;
                        for (String r : req.getResources()) if (PermissionRequest.RESOURCE_VIDEO_CAPTURE.equals(r)) camera = true;
                        if (!camera || !Config.allowed(ExamActivity.this, req.getOrigin().toString())) { req.deny(); return; }
                        if (checkSelfPermission(Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED) {
                            req.grant(new String[]{PermissionRequest.RESOURCE_VIDEO_CAPTURE});
                        } else {
                            pendingPermission = req;
                            requestPermissions(new String[]{Manifest.permission.CAMERA}, REQ_CAMERA);
                        }
                    }
                });
            }

            @Override
            public boolean onShowFileChooser(WebView v, ValueCallback<Uri[]> cb, FileChooserParams p) {
                // Other apps cannot open while the exam is locked; pages are photographed inside the exam page
                cb.onReceiveValue(null);
                Toast.makeText(ExamActivity.this, "Use \"Photograph pages\" on the exam screen.", Toast.LENGTH_LONG).show();
                return true;
            }
        });
    }

    private int dp(int v) {
        return Math.round(v * getResources().getDisplayMetrics().density);
    }

    private Map<String, String> signed(String url) {
        Map<String, String> h = new HashMap<String, String>();
        h.put("X-SafeExamBrowser-ConfigKeyHash", Config.sign(this, url));
        return h;
    }

    // ------------------------------------------------------------------ locking
    /** On a lab tablet made "device owner" (see the manual) the app becomes a true kiosk: no home, no notifications. */
    private void prepareKiosk() {
        DevicePolicyManager dpm = (DevicePolicyManager) getSystemService(Context.DEVICE_POLICY_SERVICE);
        if (dpm != null && dpm.isDeviceOwnerApp(getPackageName())) {
            ComponentName admin = new ComponentName(this, AdminReceiver.class);
            dpm.setLockTaskPackages(admin, new String[]{getPackageName()});
            if (Build.VERSION.SDK_INT >= 28) dpm.setLockTaskFeatures(admin, DevicePolicyManager.LOCK_TASK_FEATURE_NONE);
        }
    }

    private void lock() {
        try {
            ActivityManager am = (ActivityManager) getSystemService(Context.ACTIVITY_SERVICE);
            if (am != null && am.getLockTaskModeState() == ActivityManager.LOCK_TASK_MODE_NONE) startLockTask();   // screen pinning, or kiosk if allowed
        } catch (Exception ignored) { }
        hideBars();
    }

    private void hideBars() {
        if (Build.VERSION.SDK_INT >= 30) {
            WindowInsetsController c = getWindow().getInsetsController();
            if (c != null) {
                c.hide(WindowInsets.Type.statusBars() | WindowInsets.Type.navigationBars());
                c.setSystemBarsBehavior(WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE);
            }
        } else {
            getWindow().getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY | View.SYSTEM_UI_FLAG_FULLSCREEN
                | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION | View.SYSTEM_UI_FLAG_LAYOUT_STABLE);
        }
    }

    private void clearClipboard() {
        try {
            ClipboardManager cm = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
            if (cm != null && Build.VERSION.SDK_INT >= 28) cm.clearPrimaryClip();
        } catch (Exception ignored) { }
    }

    private void report(String type) {
        if (web == null) return;
        if ("hidden".equals(type)) {
            if (System.currentTimeMillis() - lastHidden < 3000) return;
            lastHidden = System.currentTimeMillis();
        }
        web.evaluateJavascript("window.qpxAppEvent && qpxAppEvent('" + type + "')", null);
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (web != null) { web.onResume(); lock(); report("visible"); }
    }

    @Override
    protected void onPause() {
        if (web != null) report("hidden");
        super.onPause();
    }

    @Override
    public void onWindowFocusChanged(boolean hasFocus) {
        super.onWindowFocusChanged(hasFocus);
        if (hasFocus) hideBars();
        else if (!isFinishing()) report("hidden");      // notification shade, assistant, pop-up from another app
    }

    @Override
    public boolean onKeyDown(int keyCode, KeyEvent event) {
        if (keyCode == KeyEvent.KEYCODE_BACK) {
            String u = web.getUrl();
            if (web.canGoBack() && (u == null || !u.contains("/student/exam.php"))) web.goBack();
            return true;   // never leave with Back
        }
        return super.onKeyDown(keyCode, event);
    }

    @Override
    public void onRequestPermissionsResult(int code, String[] perms, int[] res) {
        super.onRequestPermissionsResult(code, perms, res);
        if (code == REQ_CAMERA && pendingPermission != null) {
            if (res.length > 0 && res[0] == PackageManager.PERMISSION_GRANTED) pendingPermission.grant(new String[]{PermissionRequest.RESOURCE_VIDEO_CAPTURE});
            else pendingPermission.deny();
            pendingPermission = null;
        }
    }

    // ------------------------------------------------------------------ leaving
    private boolean inExam() {
        String u = web.getUrl();
        return u != null && u.contains("/student/exam.php") && !examFinished;
    }

    private void askExit() {
        final String hash = Config.get(this, "quit_hash");
        if (!inExam()) {
            new AlertDialog.Builder(this).setTitle("Leave the exam app?")
                .setItems(new CharSequence[]{"Exit", "Set up for another college", "Cancel"}, new DialogInterface.OnClickListener() {
                    @Override public void onClick(DialogInterface d, int which) {
                        if (which == 0) leave(false);
                        else if (which == 1) leave(true);
                    }
                }).show();
            return;
        }
        if (hash.isEmpty()) {
            Toast.makeText(this, "Submit your exam first. The invigilator can unlock this phone.", Toast.LENGTH_LONG).show();
            return;
        }
        final EditText pw = new EditText(this);
        pw.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
        pw.setHint("Invigilator quit password");
        new AlertDialog.Builder(this).setTitle("The exam is still running").setMessage("Only the invigilator can close the app now.").setView(pw)
            .setPositiveButton("Close app", new DialogInterface.OnClickListener() {
                @Override public void onClick(DialogInterface d, int w) {
                    if (Config.pbkdf2Hex(pw.getText().toString(), Config.get(ExamActivity.this, "quit_salt")).equals(hash)) leave(false);
                    else Toast.makeText(ExamActivity.this, "Wrong password.", Toast.LENGTH_SHORT).show();
                }
            }).setNegativeButton("Cancel", null).show();
    }

    private void leave(boolean setupAgain) {
        try { stopLockTask(); } catch (Exception ignored) { }
        if (web != null) {
            web.clearCache(true);
            android.webkit.CookieManager.getInstance().removeAllCookies(null);   // next student starts signed out
        }
        if (setupAgain) {
            Intent i = new Intent(this, SetupActivity.class);
            i.putExtra("again", true);
            startActivity(i);
        }
        finishAndRemoveTask();
    }

    /** Picks up a new quit password etc. in the background (signed request, no setup code needed). */
    private void refreshSettings() {
        final String url = Config.get(this, "base") + "app_api.php";
        final String sig = Config.sign(this, url);
        new Thread(new Runnable() {
            @Override public void run() {
                try {
                    JSONObject j = SetupActivity.fetch(url, sig);
                    if (j.optBoolean("ok")) SetupActivity.save(Config.prefs(ExamActivity.this), j);
                } catch (Exception ignored) { }
            }
        }).start();
    }

    // ------------------------------------------------------------------ page bridge (window.QPXApp)
    private class Bridge {
        @JavascriptInterface
        public String hash(String url) {
            return Config.allowed(ExamActivity.this, url) ? Config.sign(ExamActivity.this, url) : "";
        }

        @JavascriptInterface
        public void reloadSigned() {
            runOnUiThread(new Runnable() {
                @Override public void run() { String u = web.getUrl(); if (Config.allowed(ExamActivity.this, u)) web.loadUrl(u, signed(u)); }
            });
        }

        @JavascriptInterface
        public void examFinished() {
            examFinished = true;
        }

        @JavascriptInterface
        public String version() {
            return BuildConfig.VERSION_NAME;
        }
    }
}
