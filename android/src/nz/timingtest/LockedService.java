package nz.timingtest;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.Service;
import android.content.Intent;
import android.media.VolumeProvider;
import android.media.session.MediaSession;
import android.media.session.PlaybackState;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;

/**
 * Tests whether presses arrive while the phone is locked. Android sends locked volume presses to whatever
 * is "playing", so this presents itself as a media player. It plays no sound.
 */
public class LockedService extends Service {
    private MediaSession session;

    @Override public void onCreate() {
        super.onCreate();
        Record.load(this);
        NotificationManager nm = (NotificationManager) getSystemService(NOTIFICATION_SERVICE);
        nm.createNotificationChannel(new NotificationChannel("timing", "Timing", NotificationManager.IMPORTANCE_LOW));
        startForeground(1, new Notification.Builder(this, "timing").setSmallIcon(android.R.drawable.ic_media_play)
                .setContentTitle("Timing test is running").setOngoing(true).build());
        session = new MediaSession(this, "TimingTest");
        session.setPlaybackState(new PlaybackState.Builder().setState(PlaybackState.STATE_PLAYING, 0, 1f).build());
        final Handler main = new Handler(Looper.getMainLooper());
        session.setPlaybackToRemote(new VolumeProvider(VolumeProvider.VOLUME_CONTROL_RELATIVE, 100, 50) {
            @Override public void onAdjustVolume(int direction) { // 1 = up, -1 = down, 0 = button released
                if (direction == 0) return;
                main.post(() -> Record.add(LockedService.this, direction > 0 ? "lap" : "rep", "volume, background", 0));
            }
        });
        session.setActive(true);
    }

    @Override public int onStartCommand(Intent i, int flags, int id) { return START_NOT_STICKY; }
    @Override public void onDestroy() { session.release(); super.onDestroy(); }
    @Override public IBinder onBind(Intent i) { return null; }
}
