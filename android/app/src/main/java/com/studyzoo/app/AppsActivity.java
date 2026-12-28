package com.studyzoo.app;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.os.Bundle;
import android.provider.Settings;
import android.view.View;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ListView;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

public class AppsActivity extends Activity {
    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        SharedPreferences prefs = getSharedPreferences("studyzoo", MODE_PRIVATE);
        Set<String> blocked = new HashSet<>(prefs.getStringSet("blocked", new HashSet<>()));
        PackageManager pm = getPackageManager();

        // Never offer the home screen, settings or the phone app: blocking them could lock the user out.
        Set<String> safe = new HashSet<>();
        safe.add(getPackageName());
        for (Intent it : new Intent[]{new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME),
                new Intent(Settings.ACTION_SETTINGS), new Intent(Intent.ACTION_DIAL)}) {
            for (ResolveInfo r : pm.queryIntentActivities(it, 0)) safe.add(r.activityInfo.packageName);
        }

        List<ResolveInfo> apps = pm.queryIntentActivities(new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER), 0);
        apps.removeIf(r -> safe.contains(r.activityInfo.packageName));
        apps.sort((a, b) -> a.loadLabel(pm).toString().compareToIgnoreCase(b.loadLabel(pm).toString()));
        List<String> names = new ArrayList<>();
        for (ResolveInfo r : apps) names.add(r.loadLabel(pm).toString());

        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setFitsSystemWindows(true);
        Button enable = new Button(this);
        enable.setText("Turn on the blocker in Accessibility settings");
        enable.setOnClickListener(v -> new AlertDialog.Builder(this)
                .setTitle("App blocker permission")
                .setMessage(getString(R.string.blocker_description))
                .setPositiveButton("Open settings", (d, w) -> startActivity(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)))
                .setNegativeButton("Not now", null).show());
        box.addView(enable);
        ListView list = new ListView(this);
        list.setChoiceMode(ListView.CHOICE_MODE_MULTIPLE);
        list.setAdapter(new ArrayAdapter<>(this, android.R.layout.simple_list_item_multiple_choice, names));
        for (int i = 0; i < apps.size(); i++) list.setItemChecked(i, blocked.contains(apps.get(i).activityInfo.packageName));
        list.setOnItemClickListener((parent, view, pos, id) -> {
            String pkg = apps.get(pos).activityInfo.packageName;
            if (list.isItemChecked(pos)) blocked.add(pkg); else blocked.remove(pkg);
            prefs.edit().putStringSet("blocked", new HashSet<>(blocked)).apply();
        });
        box.addView(list);
        setContentView(box);
    }
}
