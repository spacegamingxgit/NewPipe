package org.schabi.newpipe.youfreetube;

import android.app.Activity;
import android.content.Context;
import android.content.SharedPreferences;
import android.media.AudioManager;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.view.KeyEvent;
import android.view.View;
import android.widget.Button;
import android.widget.CompoundButton;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Switch;
import android.widget.TextView;

/** MP3 switch, sleep timer and short guide. */
public final class ToolsActivity extends Activity {
    private static final int BLUE = 0xff0288d1;
    private static final Handler HANDLER = new Handler(Looper.getMainLooper());
    private static Runnable timer;
    private static long endsAt;
    private TextView status;
    private LinearLayout page;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        setTitle("YouFreeTube tools");
        page = new LinearLayout(this);
        page.setOrientation(LinearLayout.VERTICAL);
        int pad = (int) (20 * getResources().getDisplayMetrics().density);
        page.setPadding(pad, pad, pad, pad);

        heading("Downloads");
        final SharedPreferences prefs = getSharedPreferences("youfreetube", Context.MODE_PRIVATE);
        Switch mp3 = new Switch(this);
        mp3.setText("Make an MP3 copy of M4A downloads");
        mp3.setTextSize(16);
        mp3.setChecked(prefs.getBoolean("auto_mp3", true));
        mp3.setOnCheckedChangeListener(new CompoundButton.OnCheckedChangeListener() {
            public void onCheckedChanged(CompoundButton b, boolean on) {
                prefs.edit().putBoolean("auto_mp3", on).apply();
            }
        });
        page.addView(mp3);

        Switch sponsors = new Switch(this);
        sponsors.setText("Skip sponsor segments (SponsorBlock)");
        sponsors.setTextSize(16);
        sponsors.setChecked(prefs.getBoolean("skip_sponsors", true));
        sponsors.setOnCheckedChangeListener(new CompoundButton.OnCheckedChangeListener() {
            public void onCheckedChanged(CompoundButton b, boolean on) {
                prefs.edit().putBoolean("skip_sponsors", on).apply();
            }
        });
        page.addView(sponsors);

        heading("Sleep timer");
        status = text("");
        timerButton("Pause in 15 minutes", 15);
        timerButton("Pause in 30 minutes", 30);
        timerButton("Pause in 60 minutes", 60);
        timerButton("Turn timer off", 0);
        showStatus();

        heading("How to use");
        text("Watch: tap the search icon, then pick a video.\n\n"
                + "Full screen: tap the full screen button on the player.\n\n"
                + "Quality: tap the quality label on top of the player.\n\n"
                + "Background or popup: use the buttons under the video.\n\n"
                + "Download: tap Download, then choose video or audio. For MP3, choose an M4A audio format. "
                + "MP3 files are saved in Music/YouFreeTube.\n\n"
                + "Sleep timer: start your video or music, then pick a time above.\n\n"
                + "YouFreeTube is based on NewPipe (GPLv3). MP3 encoding uses java-lame (LGPL). Sponsor data from SponsorBlock, sponsor.ajay.app (CC BY-NC-SA 4.0).");

        ScrollView scroll = new ScrollView(this);
        scroll.setFitsSystemWindows(true);
        scroll.addView(page);
        setContentView(scroll);
    }

    private void heading(String s) {
        TextView v = text(s);
        v.setTextColor(BLUE);
        v.setTextSize(20);
        v.setPadding(0, 36, 0, 12);
    }

    private TextView text(String s) {
        TextView v = new TextView(this);
        v.setText(s);
        v.setTextSize(16);
        page.addView(v);
        return v;
    }

    private void timerButton(String label, final int minutes) {
        Button b = new Button(this);
        b.setText(label);
        b.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                setTimer(minutes);
                showStatus();
            }
        });
        page.addView(b);
    }

    private void setTimer(int minutes) {
        if (timer != null) HANDLER.removeCallbacks(timer);
        timer = null;
        if (minutes == 0) return;
        final AudioManager audio = (AudioManager) getApplicationContext().getSystemService(Context.AUDIO_SERVICE);
        timer = new Runnable() {
            public void run() {
                MusicActivity.pause();
                audio.dispatchMediaKeyEvent(new KeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_MEDIA_PAUSE));
                audio.dispatchMediaKeyEvent(new KeyEvent(KeyEvent.ACTION_UP, KeyEvent.KEYCODE_MEDIA_PAUSE));
                timer = null;
            }
        };
        endsAt = SystemClock.uptimeMillis() + minutes * 60000L;
        HANDLER.postAtTime(timer, endsAt);
    }

    private void showStatus() {
        status.setText(timer == null ? "Timer is off."
                : "Playback will pause in about " + ((endsAt - SystemClock.uptimeMillis() + 59999) / 60000) + " min.");
    }
}
