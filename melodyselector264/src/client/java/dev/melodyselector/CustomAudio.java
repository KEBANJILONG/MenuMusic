package dev.melodyselector;

import javazoom.jl.decoder.Bitstream;
import javazoom.jl.decoder.Decoder;
import javazoom.jl.decoder.Header;
import javazoom.jl.decoder.SampleBuffer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.sounds.AudioStream;
import net.minecraft.client.sounds.JOrbisAudioStream;
import net.minecraft.resources.Identifier;

import javax.sound.sampled.AudioFormat;
import javax.sound.sampled.AudioInputStream;
import javax.sound.sampled.AudioSystem;
import java.io.BufferedInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.ByteBuffer;
import java.nio.file.Files;
import java.nio.file.Path;

/**
 * Turns a file on disk (ogg / wav / mp3) into the little PCM stream interface
 * Minecraft's sound engine consumes. Everything is converted to signed 16 bit
 * little endian at the source sample rate, which is what OpenAL expects.
 */
public final class CustomAudio {
    private CustomAudio() {
    }

    public static boolean isSupported(String ext) {
        return "ogg".equals(ext) || "wav".equals(ext) || "mp3".equals(ext);
    }

    /** Resolves a synthetic {@code melodyselector:sounds/track/...} identifier back to a file. */
    public static AudioStream open(Identifier location) throws Exception {
        return open(location, 0.0);
    }

    /**
     * Opens whatever {@code location} points at when a seek was requested for it.
     * Vanilla/resource-pack tracks normally stream through vanilla's own code, so
     * seeking them means taking over this one stream and skipping inside it.
     */
    public static AudioStream openSeeked(Identifier location, double offsetSeconds) throws Exception {
        CustomTrack entry = MelodySelector.config().findCustom(customName(location));
        if (entry != null && entry.exists()) {
            return open(location, offsetSeconds);
        }
        var input = Minecraft.getInstance().getResourceManager().open(location);
        AudioStream stream = new JOrbisAudioStream(input);
        try {
            return AudioStreams.skip(stream, offsetSeconds);
        } catch (Exception e) {
            stream.close();
            throw e;
        }
    }

    private static String customName(Identifier location) {
        String path = location.getPath();
        String name = path.substring(path.lastIndexOf('/') + 1);
        if (name.endsWith(".ogg")) {
            name = name.substring(0, name.length() - 4);
        }
        if (name.startsWith("custom_")) {
            name = name.substring("custom_".length());
        }
        return name;
    }

    /**
     * Opens the file behind a synthetic identifier, optionally skipping
     * {@code offsetSeconds} of audio. Skipping decodes and discards, so it costs
     * roughly one decode pass over the skipped part.
     */
    public static AudioStream open(Identifier location, double offsetSeconds) throws Exception {
        String name = customName(location);
        CustomTrack entry = MelodySelector.config().findCustom(name);
        if (entry == null || !entry.exists()) {
            throw new IOException("Unknown custom track: " + name);
        }
        Path file = entry.path();
        String ext = TrackCatalog.extension(file.getFileName().toString());
        AudioStream stream = switch (ext) {
            case "ogg" -> new JOrbisAudioStream(Files.newInputStream(file));
            case "wav" -> new WavStream(file);
            case "mp3" -> new Mp3Stream(file);
            default -> throw new IOException("Unsupported format: " + ext);
        };
        try {
            return AudioStreams.skip(stream, offsetSeconds);
        } catch (Exception e) {
            stream.close();
            throw e;
        }
    }

    /** Decodes a file completely once to learn its exact length. */
    public static double measureDuration(Path file) {
        try (AudioStream stream = openFile(file)) {
            AudioFormat format = stream.getFormat();
            int frameSize = Math.max(1, format.getSampleSizeInBits() / 8 * format.getChannels());
            long bytes = 0L;
            while (true) {
                ByteBuffer buffer = stream.read(65536);
                if (buffer == null || !buffer.hasRemaining()) {
                    break;
                }
                bytes += buffer.remaining();
            }
            if (bytes <= 0 || format.getSampleRate() <= 0) {
                return -1.0;
            }
            return bytes / (double) frameSize / format.getSampleRate();
        } catch (Exception e) {
            MelodySelector.LOG.warn("[MelodySelector] Could not measure duration of {}", file, e);
            return -1.0;
        }
    }

    public static AudioStream openFile(Path file) throws Exception {
        String ext = TrackCatalog.extension(file.getFileName().toString());
        return switch (ext) {
            case "ogg" -> new JOrbisAudioStream(Files.newInputStream(file));
            case "wav" -> new WavStream(file);
            case "mp3" -> new Mp3Stream(file);
            default -> throw new IOException("Unsupported format: " + ext);
        };
    }

    /** PCM WAV via javax.sound, converted to 16 bit signed little endian. */
    static final class WavStream implements AudioStream {
        private final AudioInputStream in;
        private final AudioFormat format;
        private final byte[] scratch = new byte[32768];

        WavStream(Path file) throws Exception {
            AudioInputStream raw = AudioSystem.getAudioInputStream(file.toFile());
            AudioFormat src = raw.getFormat();
            AudioFormat target = new AudioFormat(
                    AudioFormat.Encoding.PCM_SIGNED,
                    src.getSampleRate(),
                    16,
                    Math.max(1, src.getChannels()),
                    Math.max(1, src.getChannels()) * 2,
                    src.getSampleRate(),
                    false);
            this.format = target;
            this.in = AudioSystem.getAudioInputStream(target, raw);
        }

        @Override
        public AudioFormat getFormat() {
            return this.format;
        }

        @Override
        public ByteBuffer read(int expectedSize) throws IOException {
            int want = Math.min(Math.max(expectedSize, 1024), this.scratch.length);
            // Keep whole frames so OpenAL never sees a half sample.
            int frame = Math.max(1, this.format.getFrameSize());
            want -= want % frame;
            if (want <= 0) {
                want = frame;
            }
            int read = this.in.read(this.scratch, 0, want);
            if (read <= 0) {
                return AudioStreams.empty();
            }
            read -= read % frame;
            return AudioStreams.direct(this.scratch, 0, read);
        }

        @Override
        public void close() throws IOException {
            this.in.close();
        }
    }

    /** MP3 through jlayer, decoded straight to 16 bit PCM. */
    static final class Mp3Stream implements AudioStream {
        private final Bitstream bitstream;
        private final Decoder decoder = new Decoder();
        private final AudioFormat format;
        private byte[] pending;
        private int pendingOffset;
        private boolean finished;

        Mp3Stream(Path file) throws Exception {
            InputStream in = new BufferedInputStream(Files.newInputStream(file), 65536);
            this.bitstream = new Bitstream(in);
            Header header = this.bitstream.readFrame();
            if (header == null) {
                throw new IOException("Empty mp3 stream");
            }
            SampleBuffer first = (SampleBuffer) this.decoder.decodeFrame(header, this.bitstream);
            int rate = first.getSampleFrequency() > 0 ? first.getSampleFrequency() : 44100;
            int channels = Math.max(1, first.getChannelCount());
            this.format = new AudioFormat(rate, 16, channels, true, false);
            this.pending = toBytes(first);
            this.bitstream.closeFrame();
        }

        private static byte[] toBytes(SampleBuffer buffer) {
            short[] samples = buffer.getBuffer();
            int length = buffer.getBufferLength() * Math.max(1, buffer.getChannelCount());
            length = Math.min(length, samples.length);
            byte[] out = new byte[length * 2];
            for (int i = 0; i < length; i++) {
                short value = samples[i];
                out[i * 2] = (byte) (value & 0xFF);
                out[i * 2 + 1] = (byte) ((value >> 8) & 0xFF);
            }
            return out;
        }

        private boolean decodeNext() {
            if (this.finished) {
                return false;
            }
            try {
                Header header = this.bitstream.readFrame();
                if (header == null) {
                    this.finished = true;
                    return false;
                }
                SampleBuffer buffer = (SampleBuffer) this.decoder.decodeFrame(header, this.bitstream);
                this.pending = toBytes(buffer);
                this.pendingOffset = 0;
                this.bitstream.closeFrame();
                return this.pending.length > 0;
            } catch (Exception e) {
                this.finished = true;
                return false;
            }
        }

        @Override
        public AudioFormat getFormat() {
            return this.format;
        }

        @Override
        public ByteBuffer read(int expectedSize) throws IOException {
            ByteArrayOutputStream out = new ByteArrayOutputStream(Math.max(2048, expectedSize));
            while (out.size() < expectedSize) {
                if (this.pending == null || this.pendingOffset >= this.pending.length) {
                    if (!this.decodeNext()) {
                        break;
                    }
                }
                int available = this.pending.length - this.pendingOffset;
                int take = Math.min(available, expectedSize - out.size());
                if (take <= 0) {
                    break;
                }
                out.write(this.pending, this.pendingOffset, take);
                this.pendingOffset += take;
            }
            if (out.size() == 0) {
                return AudioStreams.empty();
            }
            return AudioStreams.direct(out.toByteArray());
        }

        @Override
        public void close() throws IOException {
            try {
                this.bitstream.close();
            } catch (Exception ignored) {
            }
        }
    }

    /** Silent fallback so a broken file never crashes the sound engine. */
    public static AudioStream silent() {
        return new AudioStream() {
            private final AudioFormat format = new AudioFormat(44100.0F, 16, 1, true, false);

            @Override
            public AudioFormat getFormat() {
                return this.format;
            }

            @Override
            public java.nio.ByteBuffer read(int expectedSize) {
                return AudioStreams.empty();
            }

            @Override
            public void close() {
            }
        };
    }
}
