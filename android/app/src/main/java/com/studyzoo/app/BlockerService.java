package com.studyzoo.app;

import android.accessibilityservice.AccessibilityService;
import android.content.SharedPreferences;
import android.view.accessibility.AccessibilityEvent;
import android.widget.Toast;
import java.util.Collections;

public class BlockerService extends AccessibilityService {
    @Override
    public void onAccessibilityEvent(AccessibilityEvent event) {
        if (event.getPackageName() == null) return;
        SharedPreferences p = getSharedPreferences("studyzoo", MODE_PRIVATE);
        if (System.currentTimeMillis() >= p.getLong("blockUntil", 0)) return;
        if (p.getStringSet("blocked", Collections.emptySet()).contains(event.getPackageName().toString())) {
            performGlobalAction(GLOBAL_ACTION_HOME);
            Toast.makeText(this, "Blocked while you focus", Toast.LENGTH_SHORT).show();
        }
    }

    @Override
    public void onInterrupt() {}
}
