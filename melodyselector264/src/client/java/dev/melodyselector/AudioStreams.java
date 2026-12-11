package dev.melodyselector;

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
}
