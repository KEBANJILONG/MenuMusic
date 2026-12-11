package dev.melodyselector.util;

import java.io.IOException;
import java.io.InputStream;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.StandardCharsets;

/** Reads the length of an ogg file without decoding it (granulepos / sample rate). */
public final class OggInfo {
    private OggInfo() {
    }

    public static double durationSeconds(InputStream in) throws IOException {
        byte[] data = in.readAllBytes();
        int last = lastPage(data);
        if (last < 0) {
            return -1.0;
        }
        long granule = ByteBuffer.wrap(data, last + 6, 8).order(ByteOrder.LITTLE_ENDIAN).getLong();
        int rate = sampleRate(data);
        if (granule <= 0 || rate <= 0) {
            return -1.0;
        }
        return granule / (double) rate;
    }

    private static int sampleRate(byte[] data) {
        int vorbis = indexOf(data, "vorbis".getBytes(StandardCharsets.ISO_8859_1));
        if (vorbis < 0) {
            return -1;
        }
        int offset = vorbis + 11;
        if (offset + 4 > data.length) {
            return -1;
        }
        return ByteBuffer.wrap(data, offset, 4).order(ByteOrder.LITTLE_ENDIAN).getInt();
    }

    private static int lastPage(byte[] data) {
        byte[] marker = "OggS".getBytes(StandardCharsets.ISO_8859_1);
        for (int i = data.length - 27; i >= 0; i--) {
            if (data[i] == marker[0] && data[i + 1] == marker[1] && data[i + 2] == marker[2] && data[i + 3] == marker[3]) {
                return i;
            }
        }
        return -1;
    }

    private static int indexOf(byte[] haystack, byte[] needle) {
        outer:
        for (int i = 0; i <= haystack.length - needle.length; i++) {
            for (int j = 0; j < needle.length; j++) {
                if (haystack[i + j] != needle[j]) {
                    continue outer;
                }
            }
            return i;
        }
        return -1;
    }
}
