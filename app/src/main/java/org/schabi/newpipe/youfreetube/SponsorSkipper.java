package org.schabi.newpipe.youfreetube;

import android.content.Context;
import android.os.Handler;
import android.os.Looper;
import android.widget.Toast;

import com.grack.nanojson.JsonArray;
import com.grack.nanojson.JsonObject;
import com.grack.nanojson.JsonParser;

import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.function.LongConsumer;

/**
 * Skips sponsor segments listed by SponsorBlock (sponsor.ajay.app). Only the first four
 * characters of a hash of the video id are sent. All methods are called on the main thread.
 */
public final class SponsorSkipper {
    private static final ExecutorService NETWORK = Executors.newSingleThreadExecutor();
    private static final List<long[]> SEGMENTS = new ArrayList<>();
    private static String videoId = "";

    private SponsorSkipper() { }

    public static void onProgress(final Context context, final String id,
                                  final long position, final LongConsumer seek) {
        if (!context.getSharedPreferences("youfreetube", Context.MODE_PRIVATE)
                .getBoolean("skip_sponsors", true)) {
            return;
        }
        if (!id.equals(videoId)) {
            videoId = id;
            SEGMENTS.clear();
            load(id);
            return;
        }
        for (int i = 0; i < SEGMENTS.size(); i++) {
            final long[] segment = SEGMENTS.get(i);
            if (position >= segment[0] && position < segment[1] - 1000) {
                SEGMENTS.remove(i); // skip once, so the viewer can still seek back
                seek.accept(segment[1]);
                Toast.makeText(context, "Sponsor skipped", Toast.LENGTH_SHORT).show();
                return;
            }
        }
    }

    private static void load(final String id) {
        final Handler main = new Handler(Looper.getMainLooper());
        NETWORK.execute(() -> {
            HttpURLConnection connection = null;
            try {
                final byte[] hash = MessageDigest.getInstance("SHA-256")
                        .digest(id.getBytes(StandardCharsets.UTF_8));
                final String prefix = String.format(Locale.ROOT, "%02x%02x", hash[0], hash[1]);
                connection = (HttpURLConnection) new URL(
                        "https://sponsor.ajay.app/api/skipSegments/" + prefix
                                + "?category=sponsor").openConnection();
                connection.setConnectTimeout(8000);
                connection.setReadTimeout(8000);
                if (connection.getResponseCode() != 200) {
                    return;
                }
                final List<long[]> found = new ArrayList<>();
                try (InputStream stream = connection.getInputStream()) {
                    for (final Object entry : JsonParser.array().from(stream)) {
                        final JsonObject video = (JsonObject) entry;
                        if (!id.equals(video.getString("videoID"))) {
                            continue;
                        }
                        for (final Object item : video.getArray("segments")) {
                            final JsonArray range = ((JsonObject) item).getArray("segment");
                            found.add(new long[] {(long) (range.getDouble(0) * 1000),
                                    (long) (range.getDouble(1) * 1000)});
                        }
                    }
                }
                main.post(() -> {
                    if (id.equals(videoId)) {
                        SEGMENTS.addAll(found);
                    }
                });
            } catch (final Exception e) {
                android.util.Log.w("SponsorSkipper", "Could not load segments", e);
            } finally {
                if (connection != null) {
                    connection.disconnect();
                }
            }
        });
    }
}
