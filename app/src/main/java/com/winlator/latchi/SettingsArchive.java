package com.winlator.latchi;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.zip.*;

/** Settings only. Never extracts arbitrary files, games, executable code, or credentials. */
public final class SettingsArchive {
    public static final int MAX_BYTES = 8 * 1024 * 1024;
    public static final String ENTRY = "latchi-gamehub-settings.json";
    private SettingsArchive() {}

    public static void write(OutputStream output, String json) throws IOException {
        byte[] bytes = json.getBytes(StandardCharsets.UTF_8);
        if (bytes.length > MAX_BYTES) throw new IOException("Settings are too large");
        try (ZipOutputStream zip = new ZipOutputStream(output, StandardCharsets.UTF_8)) {
            ZipEntry entry = new ZipEntry(ENTRY);
            entry.setTime(0L);
            zip.putNextEntry(entry); zip.write(bytes); zip.closeEntry();
        }
    }
    public static String read(InputStream input) throws IOException {
        try (ZipInputStream zip = new ZipInputStream(new LimitedInputStream(input, MAX_BYTES), StandardCharsets.UTF_8)) {
            ZipEntry entry = zip.getNextEntry();
            if (entry == null || entry.isDirectory() || !ENTRY.equals(entry.getName())) throw new IOException("Not a LATCHI settings archive");
            if (entry.getSize() > MAX_BYTES) throw new IOException("Settings exceed size limit");
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            byte[] buffer = new byte[16384]; int n, total = 0;
            while ((n = zip.read(buffer)) != -1) {
                total += n;
                if (total > MAX_BYTES) throw new IOException("Settings exceed size limit");
                out.write(buffer, 0, n);
            }
            zip.closeEntry();
            if (zip.getNextEntry() != null) throw new IOException("Unexpected extra archive entries");
            return new String(out.toByteArray(), StandardCharsets.UTF_8);
        }
    }
    private static final class LimitedInputStream extends FilterInputStream {
        private long remaining;
        LimitedInputStream(InputStream in, long max) { super(in); remaining = max; }
        @Override public int read() throws IOException {
            int b = super.read(); if (b != -1 && --remaining < 0) throw new IOException("Archive too large"); return b;
        }
        @Override public int read(byte[] b, int off, int len) throws IOException {
            int n = in.read(b, off, len);
            if (n > 0 && (remaining -= n) < 0) throw new IOException("Archive too large"); return n;
        }
    }
}
