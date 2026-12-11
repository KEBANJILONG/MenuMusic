package dev.melodyselector;

import net.minecraft.client.sounds.AudioStream;

import javax.sound.sampled.AudioFormat;
import java.io.IOException;
import java.nio.ByteBuffer;

/**
 * Small helpers for handing PCM data to the sound engine.
 *
 * <p>OpenAL only accepts <b>direct</b> buffers: {@code alBufferData} takes the raw
 * address of the buffer and the driver copies from it. Handing it a heap
 * {@link ByteBuffer} (what {@code ByteBuffer.wrap} produces) makes LWJGL compute the
 * address from the {@code byte[]} field offset, which is a few dozen bytes — the
 * driver then reads from that bogus address and the JVM dies with SIGSEGV on the
 * sound engine thread. Every buffer returned from {@code AudioStream#read} must
 * therefore live in native memory.
 */
public final class AudioStreams {
    private AudioStreams() {
    }

    /** An empty direct buffer, used to signal end of stream. */
    public static ByteBuffer empty() {
        return ByteBuffer.allocateDirect(0);
    }

    /** Copies {@code length} bytes into a fresh direct buffer ready for OpenAL. */
    public static ByteBuffer direct(byte[] source, int offset, int length) {
        ByteBuffer buffer = ByteBuffer.allocateDirect(Math.max(0, length));
        buffer.put(source, offset, Math.max(0, length));
        buffer.flip();
        return buffer;
    }

    public static ByteBuffer direct(byte[] source) {
        return direct(source, 0, source.length);
    }

    /** Copies whatever is left in {@code source} into a direct buffer. */
    public static ByteBuffer direct(ByteBuffer source) {
        if (source == null) {
            return empty();
        }
        if (source.isDirect()) {
            return source;
        }
        ByteBuffer copy = ByteBuffer.allocateDirect(source.remaining());
        copy.put(source.duplicate());
        copy.flip();
        return copy;
    }

    /**
     * Seeks by decoding and discarding {@code seconds} worth of PCM. The formats
     * we support (ogg / wav / mp3) have no cheap random access through the
     * vanilla {@link AudioStream} interface, so this is a linear scan; it runs on
     * the sound-library IO thread, never on the game thread.
     *
     * <p>Reads are frame aligned and never ask for more than what is still
     * missing, so seeking lands on the exact sample instead of overshooting by a
     * buffer.
     */
    public static AudioStream skip(AudioStream stream, double seconds) throws IOException {
        if (stream == null || seconds <= 0.02) {
            return stream;
        }
        AudioFormat format = stream.getFormat();
        int frame = Math.max(1, format.getFrameSize());
        double rate = format.getSampleRate() > 0 ? format.getSampleRate() : 44100.0;
        long remaining = (long) Math.ceil(seconds * rate) * frame;
        MelodySelector.LOG.info("[MelodySelector] Seeking {}s into stream ({} bytes)",
                String.format(java.util.Locale.ROOT, "%.1f", seconds), remaining);
        while (remaining > 0) {
            int want = (int) Math.min(65536L, remaining);
            want -= want % frame;
            if (want <= 0) {
                want = frame;
            }
            ByteBuffer chunk = stream.read(want);
            if (chunk == null || !chunk.hasRemaining()) {
                break;
            }
            remaining -= chunk.remaining();
        }
        return stream;
    }
}
