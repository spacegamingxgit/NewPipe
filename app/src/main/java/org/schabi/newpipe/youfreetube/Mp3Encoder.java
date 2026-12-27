package org.schabi.newpipe.youfreetube;
import java.io.IOException;
import java.io.OutputStream;
import net.sourceforge.lame.mp3.Lame;
import net.sourceforge.lame.mp3.VbrMode;

/** Streams 16-bit little-endian PCM into a 192 kbit/s MP3 using LAME (Java port). */
public final class Mp3Encoder {
    private final Lame lame = new Lame();
    private final OutputStream out;
    private final int channels;

    public Mp3Encoder(OutputStream out, int sampleRate, int channels) {
        this.out = out;
        this.channels = channels;
        lame.getFlags().setInNumChannels(Math.min(channels, 2));
        lame.getFlags().setInSampleRate(sampleRate);
        lame.getFlags().setVBR(VbrMode.vbr_off);
        lame.getFlags().setBitRate(192);
        lame.getFlags().setQuality(5);
        lame.getId3().init(lame.getFlags());
        lame.getFlags().setWriteId3tagAutomatic(false);
        lame.getFlags().setFindReplayGain(false);
        if (lame.initParams() < 0) throw new IllegalArgumentException("Unsupported audio format");
    }

    public void write(byte[] pcm, int length) throws IOException {
        int frames = length / (2 * channels);
        float[] left = new float[frames];
        float[] right = new float[frames];
        for (int i = 0; i < frames; i++) {
            int p = i * 2 * channels;
            left[i] = ((pcm[p] & 0xff) << 16) | ((pcm[p + 1] & 0xff) << 24);
            int q = channels > 1 ? p + 2 : p;
            right[i] = ((pcm[q] & 0xff) << 16) | ((pcm[q + 1] & 0xff) << 24);
        }
        byte[] mp3 = new byte[frames * 2 + 16384];
        int n = lame.encodeBuffer(left, right, frames, mp3);
        if (n < 0) throw new IOException("MP3 encoding failed: " + n);
        out.write(mp3, 0, n);
    }

    public void finish() throws IOException {
        byte[] mp3 = new byte[16384];
        int n = lame.encodeFlush(mp3);
        if (n > 0) out.write(mp3, 0, n);
        lame.close();
    }
}
