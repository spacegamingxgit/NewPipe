package org.schabi.newpipe.youfreetube;

import android.content.ContentResolver;
import android.content.ContentValues;
import android.content.Context;
import android.media.MediaCodec;
import android.media.MediaExtractor;
import android.media.MediaFormat;
import android.media.MediaScannerConnection;
import android.net.Uri;
import android.os.Build;
import android.os.Environment;
import android.os.Handler;
import android.os.Looper;
import android.os.PowerManager;
import android.provider.MediaStore;
import android.util.Log;
import android.widget.Toast;
import java.io.File;
import java.io.FileOutputStream;
import java.io.OutputStream;
import java.nio.ByteBuffer;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** Saves an MP3 copy in Music/YouFreeTube when an M4A download finishes. */
public final class Mp3Converter {
    private static final ExecutorService QUEUE = Executors.newSingleThreadExecutor();

    public static void onFinished(Context context, Object storage) {
        try {
            final Context app = context.getApplicationContext();
            if (!app.getSharedPreferences("youfreetube", Context.MODE_PRIVATE).getBoolean("auto_mp3", true)) return;
            final String name = (String) storage.getClass().getMethod("getName").invoke(storage);
            final Uri uri = (Uri) storage.getClass().getMethod("getUri").invoke(storage);
            if (name == null || uri == null || !name.toLowerCase(java.util.Locale.ROOT).endsWith(".m4a")) return;
            final String target = name.substring(0, name.length() - 4) + ".mp3";
            QUEUE.execute(new Runnable() {
                public void run() { convert(app, uri, target); }
            });
        } catch (Throwable t) {
            Log.e("Mp3Converter", "could not start", t);
        }
    }

    private static void toast(final Context c, final String text) {
        new Handler(Looper.getMainLooper()).post(new Runnable() {
            public void run() { Toast.makeText(c, text, Toast.LENGTH_LONG).show(); }
        });
    }

    private static void convert(Context c, Uri source, String name) {
        ContentResolver resolver = c.getContentResolver();
        Uri item = null;
        File file = null;
        PowerManager.WakeLock lock = ((PowerManager) c.getSystemService(Context.POWER_SERVICE))
                .newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "youfreetube:mp3");
        try {
            lock.acquire(30 * 60 * 1000L);
            toast(c, "Converting to MP3...");
            OutputStream out;
            if (Build.VERSION.SDK_INT >= 29) {
                ContentValues v = new ContentValues();
                v.put("_display_name", name);
                v.put("mime_type", "audio/mpeg");
                v.put("relative_path", "Music/YouFreeTube");
                v.put("is_pending", 1);
                item = resolver.insert(MediaStore.Audio.Media.getContentUri("external_primary"), v);
                out = resolver.openOutputStream(item);
            } else {
                File dir = new File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_MUSIC), "YouFreeTube");
                dir.mkdirs();
                file = new File(dir, name);
                for (int i = 1; file.exists(); i++) file = new File(dir, i + " " + name);
                out = new FileOutputStream(file);
            }
            try {
                transcode(c, source, out);
            } finally {
                out.close();
            }
            if (item != null) {
                ContentValues done = new ContentValues();
                done.put("is_pending", 0);
                resolver.update(item, done, null, null);
            } else {
                MediaScannerConnection.scanFile(c, new String[] {file.getAbsolutePath()}, null, null);
            }
            toast(c, "MP3 saved in Music/YouFreeTube");
        } catch (Throwable t) {
            Log.e("Mp3Converter", "conversion failed", t);
            if (item != null) resolver.delete(item, null, null);
            if (file != null) file.delete();
            toast(c, "MP3 conversion failed. Your M4A file is unchanged.");
        } finally {
            if (lock.isHeld()) lock.release();
        }
    }

    private static void transcode(Context c, Uri source, OutputStream out) throws Exception {
        MediaExtractor extractor = new MediaExtractor();
        MediaCodec codec = null;
        try {
            extractor.setDataSource(c, source, null);
            MediaFormat format = null;
            for (int i = 0; i < extractor.getTrackCount(); i++) {
                MediaFormat f = extractor.getTrackFormat(i);
                if (f.getString(MediaFormat.KEY_MIME).startsWith("audio/")) {
                    format = f;
                    extractor.selectTrack(i);
                    break;
                }
            }
            if (format == null) throw new IllegalStateException("No audio track");
            codec = MediaCodec.createDecoderByType(format.getString(MediaFormat.KEY_MIME));
            codec.configure(format, null, null, 0);
            codec.start();
            MediaCodec.BufferInfo info = new MediaCodec.BufferInfo();
            Mp3Encoder encoder = null;
            boolean inputDone = false;
            byte[] pcm = new byte[0];
            long last = System.currentTimeMillis();
            while (true) {
                if (!inputDone) {
                    int in = codec.dequeueInputBuffer(10000);
                    if (in >= 0) {
                        int size = extractor.readSampleData(codec.getInputBuffer(in), 0);
                        if (size < 0) {
                            codec.queueInputBuffer(in, 0, 0, 0, MediaCodec.BUFFER_FLAG_END_OF_STREAM);
                            inputDone = true;
                        } else {
                            codec.queueInputBuffer(in, 0, size, extractor.getSampleTime(), 0);
                            extractor.advance();
                        }
                    }
                }
                int index = codec.dequeueOutputBuffer(info, 10000);
                if (index < 0) {
                    if (System.currentTimeMillis() - last > 30000) throw new IllegalStateException("Decoder stalled");
                    continue;
                }
                last = System.currentTimeMillis();
                if (info.size > 0) {
                    if (encoder == null) {
                        MediaFormat o = codec.getOutputFormat();
                        encoder = new Mp3Encoder(out, o.getInteger(MediaFormat.KEY_SAMPLE_RATE),
                                o.getInteger(MediaFormat.KEY_CHANNEL_COUNT));
                    }
                    if (pcm.length < info.size) pcm = new byte[info.size];
                    ByteBuffer buffer = codec.getOutputBuffer(index);
                    buffer.position(info.offset);
                    buffer.get(pcm, 0, info.size);
                    encoder.write(pcm, info.size);
                }
                codec.releaseOutputBuffer(index, false);
                if ((info.flags & MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) break;
            }
            if (encoder == null) throw new IllegalStateException("No audio decoded");
            encoder.finish();
        } finally {
            if (codec != null) codec.release();
            extractor.release();
        }
    }
}
