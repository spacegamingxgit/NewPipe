package org.schabi.newpipe.youfreetube;

import android.app.Activity;
import android.content.ContentUris;
import android.content.Context;
import android.database.Cursor;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.media.AudioAttributes;
import android.media.AudioManager;
import android.media.MediaPlayer;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.provider.MediaStore;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ArrayAdapter;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.SeekBar;
import android.widget.TextView;
import android.widget.Toast;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/** Simple offline player for the audio files this app can see, mainly its MP3 copies. */
public final class MusicActivity extends Activity {
    private static final int BLUE = 0xff039be5;
    private static final int INK = 0xff0f2233;

    // Kept static so the music keeps playing when this screen is closed
    private static MediaPlayer player;
    private static final List<Long> IDS = new ArrayList<>();
    private static final List<String> NAMES = new ArrayList<>();
    private static int current = -1;
    private static boolean shuffle;
    private static boolean repeat;
    private static AudioManager.OnAudioFocusChangeListener focus;

    private final Handler handler = new Handler(Looper.getMainLooper());
    private TextView title;
    private TextView time;
    private TextView playButton;
    private TextView shuffleButton;
    private TextView repeatButton;
    private SeekBar seek;

    private final Runnable tick = new Runnable() {
        @Override
        public void run() {
            refresh();
            handler.postDelayed(this, 500);
        }
    };

    /** Pause from outside, used by the sleep timer. */
    static void pause() {
        if (player != null && player.isPlaying()) {
            player.pause();
        }
    }

    @Override
    protected void onCreate(final Bundle state) {
        super.onCreate(state);
        setTitle("Music");
        load();

        final LinearLayout page = new LinearLayout(this);
        page.setOrientation(LinearLayout.VERTICAL);
        page.setGravity(Gravity.CENTER_HORIZONTAL);
        page.setPadding(dp(20), dp(12), dp(20), dp(8));
        page.setBackground(new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
                new int[] {0xffbfe6ff, Color.WHITE, Color.WHITE}));
        page.setFitsSystemWindows(true);

        final TextView cover = new TextView(this);
        cover.setText("\u266B");
        cover.setTextSize(72);
        cover.setTextColor(Color.WHITE);
        cover.setGravity(Gravity.CENTER);
        final GradientDrawable circle = new GradientDrawable(GradientDrawable.Orientation.TL_BR,
                new int[] {0xff4fd0ff, 0xff0278d4});
        circle.setShape(GradientDrawable.OVAL);
        circle.setStroke(dp(8), Color.WHITE);
        cover.setBackground(circle);
        cover.setElevation(dp(8));
        page.addView(cover, new LinearLayout.LayoutParams(dp(190), dp(190)));

        title = label("", 19, INK);
        title.setMaxLines(2);
        title.setPadding(0, dp(14), 0, 0);
        page.addView(title);
        seek = new SeekBar(this);
        seek.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(final SeekBar bar, final int value,
                                          final boolean fromUser) {
                if (fromUser && player != null) {
                    player.seekTo(value);
                }
            }

            @Override
            public void onStartTrackingTouch(final SeekBar bar) { }

            @Override
            public void onStopTrackingTouch(final SeekBar bar) { }
        });
        page.addView(seek, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(40)));
        time = label("", 13, 0xff6a8397);
        page.addView(time);

        final LinearLayout controls = new LinearLayout(this);
        controls.setGravity(Gravity.CENTER);
        shuffleButton = button(controls, "Shuffle", 13, () -> shuffle = !shuffle);
        button(controls, "\u23EE", 28, () -> step(-1));
        playButton = button(controls, "\u25B6", 34, this::toggle);
        button(controls, "\u23ED", 28, () -> step(1));
        repeatButton = button(controls, "Repeat", 13, () -> repeat = !repeat);
        page.addView(controls);

        if (IDS.isEmpty()) {
            final TextView empty = label("No music yet.\nDownload a video as audio (M4A) "
                    + "and the MP3 copy will appear here.", 15, 0xff6a8397);
            empty.setPadding(0, dp(24), 0, 0);
            page.addView(empty);
        }
        final ListView list = new ListView(this);
        list.setAdapter(new ArrayAdapter<String>(this, android.R.layout.simple_list_item_1, NAMES));
        list.setOnItemClickListener((parent, view, position, id) -> play(position));
        page.addView(list, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1));
        setContentView(page);
    }

    @Override
    protected void onResume() {
        super.onResume();
        handler.post(tick);
    }

    @Override
    protected void onPause() {
        super.onPause();
        handler.removeCallbacks(tick);
    }

    private void load() {
        final long playing = current >= 0 && current < IDS.size() ? IDS.get(current) : -1;
        IDS.clear();
        NAMES.clear();
        try (Cursor c = getContentResolver().query(
                MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,
                new String[] {MediaStore.Audio.Media._ID, MediaStore.Audio.Media.DISPLAY_NAME},
                null, null, MediaStore.Audio.Media.DATE_ADDED + " DESC")) {
            while (c != null && c.moveToNext()) {
                final String name = c.getString(1);
                IDS.add(c.getLong(0));
                NAMES.add(name == null ? "Unknown" : name.replaceFirst("\\.[A-Za-z0-9]+$", ""));
            }
        } catch (final SecurityException e) {
            Toast.makeText(this, "Allow storage access to see your music",
                    Toast.LENGTH_LONG).show();
        }
        current = IDS.indexOf(playing);
    }

    private void play(final int index) {
        if (index < 0 || index >= IDS.size()) {
            return;
        }
        final Context app = getApplicationContext();
        final AudioManager audio = (AudioManager) app.getSystemService(Context.AUDIO_SERVICE);
        if (focus == null) {
            focus = change -> {
                if (change < 0) {
                    pause();
                }
            };
        }
        audio.requestAudioFocus(focus, AudioManager.STREAM_MUSIC, AudioManager.AUDIOFOCUS_GAIN);
        if (player != null) {
            player.release();
        }
        player = new MediaPlayer();
        current = index;
        final Uri uri = ContentUris.withAppendedId(
                MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, IDS.get(index));
        try {
            player.setAudioAttributes(new AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_MEDIA).build());
            player.setWakeMode(app, android.os.PowerManager.PARTIAL_WAKE_LOCK);
            player.setDataSource(app, uri);
            player.setOnCompletionListener(done -> next());
            player.prepare();
            player.start();
        } catch (final Exception e) {
            Toast.makeText(this, "Cannot play this file", Toast.LENGTH_SHORT).show();
        }
        refresh();
    }

    // Moves on when a song ends
    private void next() {
        if (IDS.isEmpty()) {
            return;
        }
        if (repeat) {
            player.start();
        } else {
            play(shuffle ? new Random().nextInt(IDS.size()) : (current + 1) % IDS.size());
        }
    }

    private void step(final int direction) {
        if (IDS.isEmpty()) {
            return;
        }
        play(shuffle ? new Random().nextInt(IDS.size())
                : (Math.max(current, 0) + direction + IDS.size()) % IDS.size());
    }

    private void toggle() {
        if (player == null) {
            play(0);
        } else if (player.isPlaying()) {
            player.pause();
        } else {
            player.start();
        }
    }

    private void refresh() {
        title.setText(current >= 0 && current < NAMES.size() ? NAMES.get(current)
                : "Choose a song");
        final boolean playing = player != null && player.isPlaying();
        playButton.setText(playing ? "\u23F8" : "\u25B6");
        shuffleButton.setTextColor(shuffle ? BLUE : 0xff8a9cab);
        repeatButton.setTextColor(repeat ? BLUE : 0xff8a9cab);
        if (player != null) {
            final int length = Math.max(player.getDuration(), 0);
            final int position = player.getCurrentPosition();
            seek.setMax(length);
            seek.setProgress(position);
            time.setText(clock(position) + " / " + clock(length));
        }
    }

    private static String clock(final int millis) {
        final int seconds = millis / 1000;
        return String.format(java.util.Locale.ROOT, "%d:%02d", seconds / 60, seconds % 60);
    }

    private TextView label(final String text, final int size, final int color) {
        final TextView view = new TextView(this);
        view.setText(text);
        view.setTextSize(size);
        view.setTextColor(color);
        view.setGravity(Gravity.CENTER);
        return view;
    }

    private TextView button(final LinearLayout row, final String text, final int size,
                            final Runnable action) {
        final TextView view = label(text, size, BLUE);
        view.setMinWidth(dp(60));
        view.setMinHeight(dp(56));
        view.setFocusable(true);
        view.setOnClickListener((View v) -> {
            action.run();
            refresh();
        });
        row.addView(view);
        return view;
    }

    private int dp(final int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }
}
