package com.permanentdelete.app;

import java.io.*;
import java.security.SecureRandom;
import java.nio.file.Files;
import java.nio.file.LinkOption;

/** Only creates and deletes its own temporary files. Never scans user files. */
final class WipeEngine {
    static final long MIB = 1024L * 1024, GIB = 1024 * MIB;
    interface Space { long available(); }
    interface Cancel { boolean requested(); }
    interface Progress { void update(long written, long target); }
    static final class Result {
        long written, target;
        boolean cancelled, cleaned;
        String error;
    }
    static long reserve(long total) { return Math.max(5 * GIB, total / 10); }
    static long headroom(long available, long reserve) { return available > reserve && reserve >= 0 ? available - reserve : 0; }
    static boolean owned(File f) { return f.getName().matches("overwrite-[0-9a-f-]+\\.tmp"); }
    static boolean cleanup(File dir) {
        if (!Files.exists(dir.toPath(), LinkOption.NOFOLLOW_LINKS)) return true;
        if (Files.isSymbolicLink(dir.toPath()) || !dir.isDirectory()) return false;
        File[] files = dir.listFiles();
        if (files == null) return false;
        boolean ok = true;
        for (File f : files) {
            if (owned(f) && !Files.isDirectory(f.toPath(), LinkOption.NOFOLLOW_LINKS) && !f.delete()) ok = false;
        }
        return ok;
    }
    static Result run(File dir, Space space, long reserve, long limit, Cancel cancel, Progress progress) {
        Result r = new Result();
        try {
            if (reserve < 0 || limit < 0) throw new IOException("Invalid storage limits");
            if (Files.isSymbolicLink(dir.toPath())) throw new IOException("Invalid temporary folder");
            if (!dir.isDirectory() && !dir.mkdirs()) throw new IOException("Cannot create temporary folder");
            if (!cleanup(dir)) throw new IOException("Could not remove previous temporary files");
            r.target = Math.min(limit, headroom(space.available(), reserve));
            progress.update(0, r.target);
            byte[] buf = new byte[1024 * 1024];
            SecureRandom random = new SecureRandom();
            boolean low = false;
            while (r.written < r.target && !cancel.requested() && !low) {
                File file = new File(dir, "overwrite-" + java.util.UUID.randomUUID() + ".tmp");
                if (!file.createNewFile()) throw new IOException("Cannot create unique temporary file");
                try (FileOutputStream out = new FileOutputStream(file)) {
                    long inFile = 0;
                    while (inFile < 256 * MIB && r.written < r.target && !cancel.requested()) {
                        long remaining = Math.min(r.target - r.written, headroom(space.available(), reserve));
                        if (remaining <= 0) { low = true; break; }
                        int n = (int) Math.min(buf.length, Math.min(remaining, 256 * MIB - inFile));
                        random.nextBytes(buf);
                        if (cancel.requested()) break;
                        long nowAvailable = headroom(space.available(), reserve);
                        if (nowAvailable <= 0) { low = true; break; }
                        n = (int) Math.min(n, nowAvailable);
                        out.write(buf, 0, n);
                        inFile += n; r.written += n;
                        progress.update(r.written, r.target);
                    }
                    if (!cancel.requested()) out.getFD().sync();
                }
            }
            r.cancelled = cancel.requested();
            if (low && r.written < r.target) r.error = "Stopped at the storage safety limit";
        } catch (IOException | RuntimeException e) {
            r.error = e.getClass().getSimpleName() + ": " + (e.getMessage() == null ? "Storage operation failed" : e.getMessage());
            r.cancelled = cancel.requested();
        } finally {
            try { r.cleaned = cleanup(dir); } catch (RuntimeException e) { r.cleaned = false; }
        }
        return r;
    }
}
