package dev.melodyselector;

import java.io.IOException;
import java.io.InputStream;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

/**
 * Reads title/artist out of the file itself so imported songs are labelled
 * automatically: Vorbis comments for ogg, ID3v2 for mp3 and RIFF INFO for wav.
 */
public final class MediaProbe {
    public String title = "";
    public String artist = "";
    public String album = "";

    private MediaProbe() {
    }

    public static MediaProbe probe(Path file) {
        MediaProbe probe = new MediaProbe();
        String ext = TrackCatalog.extension(file.getFileName().toString());
        try {
            switch (ext) {
                case "ogg" -> probe.readOgg(file);
                case "mp3" -> probe.readId3(file);
                case "wav" -> probe.readRiff(file);
                default -> {
                }
            }
        } catch (Exception e) {
            MelodySelector.LOG.debug("[MelodySelector] Tag read failed for {}", file, e);
        }
        if (probe.title.isBlank() || probe.artist.isBlank()) {
            probe.applyFileName(file.getFileName().toString());
        }
        return probe;
    }

    private void applyFileName(String name) {
        int dot = name.lastIndexOf('.');
        String base = dot > 0 ? name.substring(0, dot) : name;
        String[] parts = base.split(" - ", 2);
        if (parts.length == 2) {
            if (this.artist.isBlank()) {
                this.artist = parts[0].trim();
            }
            if (this.title.isBlank()) {
                this.title = parts[1].trim();
            }
        } else if (this.title.isBlank()) {
            this.title = base.trim();
        }
    }

    private void readOgg(Path file) throws IOException {
        byte[] data;
        try (InputStream in = Files.newInputStream(file)) {
            data = in.readNBytes(262144);
        }
        int index = indexOf(data, "\u0003vorbis".getBytes(StandardCharsets.ISO_8859_1));
        if (index < 0) {
            return;
        }
        ByteBuffer buffer = ByteBuffer.wrap(data).order(ByteOrder.LITTLE_ENDIAN);
        int pos = index + 7;
        if (pos + 4 > data.length) {
            return;
        }
        int vendorLength = buffer.getInt(pos);
        pos += 4 + vendorLength;
        if (pos + 4 > data.length) {
            return;
        }
        int count = buffer.getInt(pos);
        pos += 4;
        Map<String, String> comments = new HashMap<>();
        for (int i = 0; i < count && pos + 4 <= data.length; i++) {
            int length = buffer.getInt(pos);
            pos += 4;
            if (length < 0 || pos + length > data.length) {
                break;
            }
            String entry = new String(data, pos, length, StandardCharsets.UTF_8);
            pos += length;
            int equals = entry.indexOf('=');
            if (equals > 0) {
                comments.put(entry.substring(0, equals).toUpperCase(Locale.ROOT), entry.substring(equals + 1).trim());
            }
        }
        this.title = comments.getOrDefault("TITLE", "");
        this.artist = comments.getOrDefault("ARTIST", "");
        this.album = comments.getOrDefault("ALBUM", "");
    }

    private void readId3(Path file) throws IOException {
        byte[] head;
        try (InputStream in = Files.newInputStream(file)) {
            head = in.readNBytes(10);
            if (head.length < 10 || head[0] != 'I' || head[1] != 'D' || head[2] != '3') {
                return;
            }
            int version = head[3] & 0xFF;
            int size = ((head[6] & 0x7F) << 21) | ((head[7] & 0x7F) << 14) | ((head[8] & 0x7F) << 7) | (head[9] & 0x7F);
            byte[] body = in.readNBytes(Math.min(size, 1 << 20));
            int pos = 0;
            while (pos + 10 <= body.length) {
                String id = new String(body, pos, 4, StandardCharsets.ISO_8859_1);
                if (id.charAt(0) == 0) {
                    break;
                }
                int frameSize = version >= 4
                        ? ((body[pos + 4] & 0x7F) << 21) | ((body[pos + 5] & 0x7F) << 14) | ((body[pos + 6] & 0x7F) << 7) | (body[pos + 7] & 0x7F)
                        : ((body[pos + 4] & 0xFF) << 24) | ((body[pos + 5] & 0xFF) << 16) | ((body[pos + 6] & 0xFF) << 8) | (body[pos + 7] & 0xFF);
                int start = pos + 10;
                if (frameSize <= 0 || start + frameSize > body.length) {
                    break;
                }
                String value = decodeId3Text(body, start, frameSize);
                switch (id) {
                    case "TIT2" -> this.title = value;
                    case "TPE1" -> this.artist = value;
                    case "TALB" -> this.album = value;
                    default -> {
                    }
                }
                pos = start + frameSize;
            }
        }
    }

    private static String decodeId3Text(byte[] body, int start, int length) {
        if (length <= 1) {
            return "";
        }
        int encoding = body[start] & 0xFF;
        int offset = start + 1;
        int size = length - 1;
        Charset charset = switch (encoding) {
            case 1 -> StandardCharsets.UTF_16;
            case 2 -> StandardCharsets.UTF_16BE;
            case 3 -> StandardCharsets.UTF_8;
            default -> StandardCharsets.ISO_8859_1;
        };
        String value = new String(body, offset, size, charset);
        int nul = value.indexOf('\u0000');
        return (nul >= 0 ? value.substring(0, nul) : value).trim();
    }

    private void readRiff(Path file) throws IOException {
        byte[] data;
        try (InputStream in = Files.newInputStream(file)) {
            data = in.readNBytes((int) Math.min(Files.size(file), 1 << 20));
        }
        if (data.length < 12 || data[0] != 'R' || data[1] != 'I' || data[2] != 'F' || data[3] != 'F') {
            return;
        }
        int pos = 12;
        while (pos + 8 <= data.length) {
            String id = new String(data, pos, 4, StandardCharsets.ISO_8859_1);
            int size = ByteBuffer.wrap(data, pos + 4, 4).order(ByteOrder.LITTLE_ENDIAN).getInt();
            int start = pos + 8;
            if (size < 0 || start + size > data.length) {
                break;
            }
            if ("LIST".equals(id) && size >= 4 && "INFO".equals(new String(data, start, 4, StandardCharsets.ISO_8859_1))) {
                int sub = start + 4;
                while (sub + 8 <= start + size) {
                    String subId = new String(data, sub, 4, StandardCharsets.ISO_8859_1);
                    int subSize = ByteBuffer.wrap(data, sub + 4, 4).order(ByteOrder.LITTLE_ENDIAN).getInt();
                    int valueStart = sub + 8;
                    if (subSize < 0 || valueStart + subSize > data.length) {
                        break;
                    }
                    String value = new String(data, valueStart, subSize, StandardCharsets.UTF_8).trim();
                    switch (subId) {
                        case "INAM" -> this.title = value;
                        case "IART" -> this.artist = value;
                        case "IPRD" -> this.album = value;
                        default -> {
                        }
                    }
                    sub = valueStart + subSize + (subSize & 1);
                }
            }
            pos = start + size + (size & 1);
        }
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
