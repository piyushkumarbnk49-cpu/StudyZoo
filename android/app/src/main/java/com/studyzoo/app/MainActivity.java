package com.studyzoo.app;

import android.Manifest;
import android.util.Log;
import android.content.pm.PackageManager;
import android.content.SharedPreferences;
import android.content.ComponentName;
import android.app.AlertDialog;
import android.app.Activity;
import android.app.AlarmManager;
import android.app.PendingIntent;
import android.content.Intent;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.CancellationSignal;
import android.webkit.JavascriptInterface;
import android.webkit.WebResourceRequest;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.Toast;
import androidx.credentials.Credential;
import androidx.credentials.CredentialManager;
import androidx.credentials.CredentialManagerCallback;
import androidx.credentials.CustomCredential;
import androidx.credentials.GetCredentialRequest;
import androidx.credentials.GetCredentialResponse;
import androidx.credentials.exceptions.GetCredentialException;
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption;
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential;
import org.json.JSONObject;

public class MainActivity extends Activity {
    private static final String HOST = "piyushkumarbnk49-cpu.github.io";
    private static final String URL = "https://" + HOST + "/StudyZoo/";
    private WebView web;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        keepCrashReports();
        web = new WebView(this);
        web.getSettings().setJavaScriptEnabled(true);
        web.getSettings().setDomStorageEnabled(true);
        web.setFitsSystemWindows(true);
        web.addJavascriptInterface(new Bridge(), "StudyZooNative");
        // Only our own pages load inside the app, so no other site can reach the bridge.
        web.setWebViewClient(new WebViewClient() {
            @Override
            public boolean shouldOverrideUrlLoading(WebView view, WebResourceRequest req) {
                Uri u = req.getUrl();
                if ("https".equals(u.getScheme()) && HOST.equals(u.getHost())) return false;
                startActivity(new Intent(Intent.ACTION_VIEW, u));
                return true;
            }
        });
        setContentView(web);
        web.loadUrl(URL);
        if (Build.VERSION.SDK_INT >= 33) requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS}, 1);
    }

    // Saves the error if the app closes unexpectedly and shows it at the next start, so it can be reported.
    private void keepCrashReports() {
        SharedPreferences p = getSharedPreferences("studyzoo", MODE_PRIVATE);
        Thread.UncaughtExceptionHandler old = Thread.getDefaultUncaughtExceptionHandler();
        Thread.setDefaultUncaughtExceptionHandler((thread, error) -> {
            String trace = Log.getStackTraceString(error);
            p.edit().putString("crash", Build.MANUFACTURER + " " + Build.MODEL + ", Android " + Build.VERSION.RELEASE + "\n"
                    + trace.substring(0, Math.min(1500, trace.length()))).commit();
            if (old != null) old.uncaughtException(thread, error);
        });
        String last = p.getString("crash", null);
        if (last == null) return;
        p.edit().remove("crash").apply();
        new AlertDialog.Builder(this).setTitle("The app closed last time")
                .setMessage("Send a screenshot of this to the developer.\n\n" + last)
                .setPositiveButton("OK", null).show();
    }

    private void toast(String text) {
        runOnUiThread(() -> Toast.makeText(this, text, Toast.LENGTH_LONG).show());
    }

    private class Bridge {
        @JavascriptInterface
        public boolean hasBlocker() {
            try {
                getPackageManager().getServiceInfo(new ComponentName(MainActivity.this, BlockerService.class), 0);
                return true;
            } catch (PackageManager.NameNotFoundException e) {
                return false;
            }
        }

        @JavascriptInterface
        public void blockedApps() {
            startActivity(new Intent(MainActivity.this, AppsActivity.class));
        }

        /** blockUntil and alarmAt are epoch milliseconds; 0 means none. */
        @JavascriptInterface
        public void session(double blockUntil, double alarmAt, boolean brk) {
            getSharedPreferences("studyzoo", MODE_PRIVATE).edit().putLong("blockUntil", (long) blockUntil).apply();
            AlarmManager am = getSystemService(AlarmManager.class);
            PendingIntent pi = PendingIntent.getBroadcast(MainActivity.this, 0,
                    new Intent(MainActivity.this, AlarmReceiver.class).putExtra("brk", brk),
                    PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
            am.cancel(pi);
            if (alarmAt <= System.currentTimeMillis()) return;
            try {
                am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, (long) alarmAt, pi);
            } catch (SecurityException e) {
                am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, (long) alarmAt, pi);
            }
        }

        @JavascriptInterface
        public void signIn(String webClientId) {
            runOnUiThread(() -> {
                try {
                GetCredentialRequest req = new GetCredentialRequest.Builder()
                        .addCredentialOption(new GetSignInWithGoogleOption.Builder(webClientId).build()).build();
                CredentialManager.create(MainActivity.this).getCredentialAsync(MainActivity.this, req, new CancellationSignal(),
                        getMainExecutor(), new CredentialManagerCallback<GetCredentialResponse, GetCredentialException>() {
                            @Override
                            public void onResult(GetCredentialResponse res) {
                                try {
                                Credential c = res.getCredential();
                                if (!(c instanceof CustomCredential)) { toast("Sign-in failed."); return; }
                                String token = GoogleIdTokenCredential.createFrom(((CustomCredential) c).getData()).getIdToken();
                                web.evaluateJavascript("window.nativeGoogleToken(" + JSONObject.quote(token) + ")", null);
                                } catch (Throwable t) {
                                    toast("Sign-in failed: " + t);
                                }
                            }

                            @Override
                            public void onError(GetCredentialException e) {
                                toast("Sign-in failed: " + e.getMessage());
                            }
                        });
                } catch (Throwable t) {
                    toast("Sign-in failed: " + t);
                }
            });
        }
    }

    @Override
    public void onBackPressed() {
        if (web.canGoBack()) web.goBack(); else super.onBackPressed();
    }
}
