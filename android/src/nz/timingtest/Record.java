package nz.timingtest;

import android.app.KeyguardManager;
import android.content.Context;
import android.content.SharedPreferences;
import android.os.Build;
import android.os.PowerManager;
import android.os.SystemClock;
import android.util.Log;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** The list of presses. Each one is added to the end and saved straight away. Main thread only. */
final class Record {
    static final class Event {
        final long ms; final String type, source, state;
        Event(long ms, String type, String source, String state) { this.ms = ms; this.type = type; this.source = source; this.state = state; }
    }

    static final List<Event> events = new ArrayList<>();
    static long startedAt = -1; // phone's own running clock, which keeps going while the phone sleeps
    static Runnable onChange;
    private static boolean loaded;

    static SharedPreferences prefs(Context c) { return c.getSharedPreferences("record", Context.MODE_PRIVATE); }

    static void load(Context c) {
        if (loaded) return;
        loaded = true;
        long s = prefs(c).getLong("start", -1);
        if (s < 0 || s > SystemClock.elapsedRealtime()) return; // nothing saved, or the phone was restarted
        startedAt = s;
        for (String line : prefs(c).getString("events", "").split("\n")) {
            String[] p = line.split("\\|", -1);
            if (p.length == 4) events.add(new Event(Long.parseLong(p[0]), p[1], p[2], p[3]));
        }
        add(c, "reopened", "", 0);
    }

    static void start(Context c) {
        if (startedAt >= 0) return;
        startedAt = SystemClock.elapsedRealtime();
        add(c, "start", "", 0);
    }

    static void clear(Context c) {
        events.clear(); startedAt = -1;
        prefs(c).edit().clear().commit();
        if (onChange != null) onChange.run();
    }

    /** delay = how long ago the press really happened, so slow handling does not change the time. */
    static void add(Context c, String type, String source, long delay) {
        if (startedAt < 0) return;
        long ms = SystemClock.elapsedRealtime() - startedAt - Math.max(0, delay);
        boolean on = ((PowerManager) c.getSystemService(Context.POWER_SERVICE)).isInteractive();
        boolean locked = ((KeyguardManager) c.getSystemService(Context.KEYGUARD_SERVICE)).isKeyguardLocked();
        String state = !on ? "screen off" : locked ? "locked, screen on" : "";
        events.add(new Event(ms, type, source, state));
        StringBuilder b = new StringBuilder();
        for (Event e : events) b.append(e.ms).append('|').append(e.type).append('|').append(e.source).append('|').append(e.state).append('\n');
        boolean saved = prefs(c).edit().putLong("start", startedAt).putString("events", b.toString()).commit();
        Log.i("TimingTest", type + "," + source + "," + state + "," + ms + (saved ? "" : ",NOT SAVED"));
        if (onChange != null) onChange.run();
    }

    static String clock(long ms) {
        long t = Math.max(0, ms) / 100;
        return String.format(Locale.ROOT, "%d:%02d.%d", t / 600, t / 10 % 60, t % 10);
    }

    private static String repLine(int n, List<Event> laps, boolean done) {
        int volume = 0; long shortest = Long.MAX_VALUE;
        for (int i = 0; i < laps.size(); i++) {
            if (laps.get(i).source.startsWith("volume")) volume++;
            if (i > 0) shortest = Math.min(shortest, laps.get(i).ms - laps.get(i - 1).ms);
        }
        String s = "Rep " + n + (done ? ": " : " (running): ") + laps.size() + (laps.size() == 1 ? " lap" : " laps");
        if (laps.size() > 1) s += String.format(Locale.ROOT, " in %.2f s, shortest gap %.2f s",
                (laps.get(laps.size() - 1).ms - laps.get(0).ms) / 1000.0, shortest / 1000.0);
        return s + " (" + volume + " by volume button)";
    }

    static String summary() {
        if (startedAt < 0) return "Not started";
        StringBuilder b = new StringBuilder();
        List<Event> laps = new ArrayList<>();
        int rep = 1, away = 0;
        for (Event e : events) {
            if (e.source.startsWith("volume") && !e.state.isEmpty()) away++;
            if (e.type.equals("lap")) laps.add(e);
            if (e.type.equals("rep")) { b.append(repLine(rep++, laps, true)).append('\n'); laps.clear(); }
        }
        b.append(repLine(rep, laps, false)).append('\n');
        return b.append("Volume presses while locked or screen off: ").append(away).toString();
    }

    static String report() {
        StringBuilder b = new StringBuilder("ANDROID VOLUME BUTTON TEST\n");
        b.append(Build.MANUFACTURER).append(' ').append(Build.MODEL).append(", Android ").append(Build.VERSION.RELEASE).append('\n');
        b.append(summary()).append("\n\nTime since start | event\n");
        for (Event e : events) {
            b.append(clock(e.ms)).append(" | ").append(e.type);
            if (!e.source.isEmpty()) b.append(" (").append(e.source).append(')');
            if (!e.state.isEmpty()) b.append(" [").append(e.state).append(']');
            b.append('\n');
        }
        return b.toString();
    }

    private Record() {}
}
