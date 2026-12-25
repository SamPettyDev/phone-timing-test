package nz.timingtest;

import android.app.Activity;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.Typeface;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

public class MainActivity extends Activity {
    private final Handler ticker = new Handler(Looper.getMainLooper());
    private TextView clock, results;
    private Button start, lap, rep, clear;
    private long armedAt = -10000;
    private final Runnable tick = new Runnable() {
        @Override public void run() {
            if (Record.startedAt < 0) return;
            clock.setText(Record.clock(SystemClock.elapsedRealtime() - Record.startedAt));
            ticker.postDelayed(this, 50);
        }
    };

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(16), dp(12), dp(16), dp(24));
        clock = text(68, true); clock.setGravity(Gravity.CENTER); clock.setTypeface(Typeface.create("sans-serif", Typeface.BOLD));
        clock.setFontFeatureSettings("tnum");
        box.addView(clock);
        start = button("Start", 0xFF0B6B43, 130, 28);
        lap = button("Lap\n(volume up)", 0xFF0B6B43, 130, 24);
        rep = button("Rep complete\n(volume down)", 0xFF8A3B12, 84, 20);
        box.addView(start); box.addView(lap); box.addView(rep);
        results = text(16, true); results.setPadding(0, dp(12), 0, dp(8)); box.addView(results);
        TextView how = text(16, false);
        how.setText("1. Press Start.\n2. Press volume up 8 times as fast as you can, then volume down once.\n"
                + "3. Turn the phone's volume to full before opening this app and repeat.\n"
                + "4. Lock the phone. Press volume up 5 times, then volume down once. Unlock it.\n"
                + "5. Press Copy results and paste them into the chat.");
        box.addView(how);
        Button copy = button("Copy results", 0xFF3A4A43, 54, 17);
        clear = button("Clear and start again", 0xFF3A4A43, 54, 17);
        box.addView(copy); box.addView(clear);
        ScrollView scroll = new ScrollView(this);
        scroll.setBackgroundColor(0xFFF3F6F2);
        scroll.addView(box);
        setContentView(scroll);

        start.setOnClickListener(v -> { Record.start(this); startLocked(); show(); });
        onTouch(lap, "lap");
        onTouch(rep, "rep");
        copy.setOnClickListener(v -> {
            ((ClipboardManager) getSystemService(CLIPBOARD_SERVICE)).setPrimaryClip(ClipData.newPlainText("Results", Record.report()));
            Toast.makeText(this, "Copied", Toast.LENGTH_SHORT).show();
        });
        clear.setOnClickListener(v -> {
            if (SystemClock.elapsedRealtime() - armedAt > 4000) {
                armedAt = SystemClock.elapsedRealtime(); clear.setText("Tap again to clear");
                ticker.postDelayed(() -> clear.setText("Clear and start again"), 4000);
                return;
            }
            armedAt = -10000; stopService(new Intent(this, LockedService.class)); Record.clear(this);
        });
        Record.load(this);
    }

    /** With the app open, Android offers it each volume press before changing the volume. */
    @Override public boolean dispatchKeyEvent(KeyEvent e) {
        int k = e.getKeyCode();
        if (Record.startedAt < 0 || (k != KeyEvent.KEYCODE_VOLUME_UP && k != KeyEvent.KEYCODE_VOLUME_DOWN)) return super.dispatchKeyEvent(e);
        if (e.getAction() == KeyEvent.ACTION_DOWN && e.getRepeatCount() == 0)
            Record.add(this, k == KeyEvent.KEYCODE_VOLUME_UP ? "lap" : "rep", "volume", SystemClock.uptimeMillis() - e.getEventTime());
        return true;
    }

    @Override protected void onResume() {
        super.onResume();
        Record.onChange = this::show;
        if (Record.startedAt >= 0) startLocked();
        show();
    }
    @Override protected void onPause() { ticker.removeCallbacks(tick); super.onPause(); }
    @Override protected void onDestroy() { Record.onChange = null; super.onDestroy(); }

    private void startLocked() {
        try { startForegroundService(new Intent(this, LockedService.class)); }
        catch (RuntimeException e) { Record.add(this, "locked test unavailable", e.getClass().getSimpleName(), 0); }
    }

    private void show() {
        boolean on = Record.startedAt >= 0;
        start.setVisibility(on ? View.GONE : View.VISIBLE);
        lap.setVisibility(on ? View.VISIBLE : View.GONE);
        rep.setVisibility(on ? View.VISIBLE : View.GONE);
        results.setText(Record.summary());
        ticker.removeCallbacks(tick);
        if (on) tick.run(); else clock.setText("0:00.0");
    }

    private void onTouch(Button b, String type) {
        b.setOnTouchListener((v, e) -> {
            if (e.getActionMasked() == MotionEvent.ACTION_DOWN)
                Record.add(this, type, "screen", SystemClock.uptimeMillis() - e.getEventTime());
            return false;
        });
    }
    private int dp(int n) { return Math.round(n * getResources().getDisplayMetrics().density); }
    private TextView text(int sp, boolean bold) {
        TextView t = new TextView(this);
        t.setTextSize(sp); t.setTextColor(0xFF10201A);
        if (bold) t.setTypeface(Typeface.DEFAULT_BOLD);
        return t;
    }
    private Button button(String label, int colour, int height, int sp) {
        Button b = new Button(this);
        b.setText(label); b.setAllCaps(false); b.setTextSize(sp); b.setTextColor(Color.WHITE);
        b.setBackgroundTintList(android.content.res.ColorStateList.valueOf(colour));
        b.setLayoutParams(new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(height)));
        return b;
    }
}
