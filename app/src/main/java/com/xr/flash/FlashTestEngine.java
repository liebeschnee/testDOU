package com.xr.flash;

import android.os.SystemClock;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.RandomAccessFile;
import java.nio.MappedByteBuffer;
import java.nio.channels.FileChannel;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Random;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

/** Flash 专项测试执行器：可自动化的存储/内存压力用例实现。 */
public final class FlashTestEngine {

    public static final class Config {
        public int rounds = 20;          // 迭代轮数
        public int fileCount = 200;      // 每轮文件数
        public int fileSizeKb = 1;       // 单文件大小 KB
        public int writeCount = 2000;    // 随机写次数
        public int maxFileMb = 4;        // 顺序写单文件上限 MB
        public int threads = 8;          // 并发线程数
        public int durationSec = 10;     // 混合读写持续秒数
        public int sleepSec = 5;         // 休眠模拟秒数（真实息屏需手动）
        public int capacityMb = 256;     // 寿命测试填充容量 MB
    }

    public static final class Result {
        public final boolean pass;
        public final String detail;
        public Result(boolean pass, String detail) {
            this.pass = pass;
            this.detail = detail;
        }
        static Result ok(String d) { return new Result(true, d); }
        static Result fail(String d) { return new Result(false, d); }
    }

    public interface Listener {
        void log(String line);
        void progress(int percent);
    }

    private volatile boolean stopped;
    private final Config config;
    private final File workDir;

    public FlashTestEngine(File workDir, Config config) {
        this.workDir = workDir;
        this.config = config;
    }

    public void stop() { stopped = true; }

    public boolean isStoppedFlag() { return stopped; }

    private boolean check(Listener l, int pct) {
        if (stopped) {
            l.log("已停止");
            return false;
        }
        l.progress(pct);
        return true;
    }

    private File dir(String name) {
        File d = new File(workDir, name);
        if (!d.exists()) d.mkdirs();
        return d;
    }

    public Result run(FlashCases.Case c, Listener l) {
        l.log("开始: " + c.title + " [" + c.id + "]");
        try {
            switch (c.key) {
                case "powercut":
                    // 掉电测试由 Activity + PowerCutService 跨重启执行，不走同步引擎
                    return Result.ok("掉电测试由独立流程执行（写入大文件→重启→开机校验）");
                case "file_create_delete": return fileCreateDelete(l);
                case "folder_delete": return folderDelete(l);
                case "random_rw": return randomRW(l);
                case "sequential_rw": return sequentialRW(l);
                case "folder_jump": return folderJump(l);
                case "multi_thread": return multiThread(l);
                case "mixed_rw": return mixedRW(l);
                case "lifetime": return lifetime(l);
                case "sleep_wake": return sleepWake(l);
                case "new_lifetime": return newLifetime(l);
                case "fs_sync": return fsSync(l);
                case "md5_check": return md5Check(l);
                default:
                    return Result.ok("手工用例：请按测试步骤在现场执行并在报告备注中记录结果");
            }
        } catch (Throwable t) {
            return Result.fail("异常: " + t);
        }
    }

    // ---------- 文件创建删除压力 ----------
    private Result fileCreateDelete(Listener l) {
        File d = dir("file_create_delete");
        int n = config.fileCount, rounds = config.rounds;
        byte[] data = pattern(config.fileSizeKb * 1024);
        for (int r = 1; r <= rounds; r++) {
            if (!check(l, r * 100 / rounds)) return Result.fail("用户停止");
            List<File> created = new ArrayList<>();
            for (int i = 0; i < n; i++) {
                File f = new File(d, "r" + r + "_" + i + ".bin");
                if (!writeBytes(f, data)) return Result.fail("创建失败 " + f);
                created.add(f);
            }
            for (File f : created) {
                if (!f.delete() && f.exists()) return Result.fail("删除失败 " + f);
            }
        }
        return Result.ok("创建/删除 " + rounds + " 轮 × " + n + " 个文件（" + config.fileSizeKb + "KB），PASS");
    }

    // ---------- 文件夹删除压力 ----------
    private Result folderDelete(Listener l) {
        File root = dir("folder_delete");
        int rounds = Math.max(3, config.rounds / 2);
        byte[] data = pattern(1024);
        for (int r = 1; r <= rounds; r++) {
            if (!check(l, r * 100 / rounds)) return Result.fail("用户停止");
            File roundDir = new File(root, "round" + r);
            for (int i = 0; i < 8; i++) {
                File sub = new File(roundDir, "sub" + i);
                sub.mkdirs();
                for (int j = 0; j < 10; j++) {
                    if (!writeBytes(new File(sub, "f" + j + ".bin"), data)) {
                        return Result.fail("创建失败 " + sub);
                    }
                }
            }
            if (!deleteRecursive(roundDir)) return Result.fail("删除目录失败 " + roundDir);
            if (roundDir.exists()) return Result.fail("目录残留 " + roundDir);
        }
        return Result.ok("文件夹创建/删除 " + rounds + " 轮 × 80 文件，PASS");
    }

    // ---------- 随机读写 ----------
    private Result randomRW(Listener l) {
        File d = dir("random_rw");
        File f = new File(d, "random.bin");
        int size = 16 * 1024 * 1024;
        byte[] data = pattern(1024);
        int count = config.writeCount;
        try (RandomAccessFile raf = new RandomAccessFile(f, "rw")) {
            raf.setLength(size);
            Random rnd = new Random(12345);
            int[] offsets = new int[count];
            for (int i = 0; i < count; i++) {
                if (!check(l, (i + 1) * 50 / count)) return Result.fail("用户停止");
                int off = rnd.nextInt(size - 1024);
                offsets[i] = off;
                raf.seek(off);
                raf.write(data);
            }
            for (int i = 0; i < count; i++) {
                if (!check(l, 50 + (i + 1) * 50 / count)) return Result.fail("用户停止");
                byte[] back = new byte[1024];
                raf.seek(offsets[i]);
                raf.readFully(back);
                if (!Arrays.equals(back, data)) return Result.fail("随机读校验失败 @" + offsets[i]);
            }
        } catch (IOException e) {
            return Result.fail("IO 异常: " + e.getMessage());
        }
        return Result.ok("16MB 文件 " + count + " 次随机 1KB 写 + 校验，PASS");
    }

    // ---------- 顺序读写 ----------
    private Result sequentialRW(Listener l) {
        File d = dir("sequential_rw");
        int max = config.maxFileMb;
        int n = Math.max(5, config.rounds / 2);
        Random rnd = new Random(99);
        for (int i = 0; i < n; i++) {
            if (!check(l, (i + 1) * 100 / n)) return Result.fail("用户停止");
            int kb = 1 + rnd.nextInt(max * 1024);
            byte[] data = pattern(kb * 1024);
            File f = new File(d, "seq" + i + ".bin");
            if (!writeBytes(f, data)) return Result.fail("写入失败 " + f);
            byte[] back = readBytes(f);
            if (back == null || !Arrays.equals(back, data)) return Result.fail("读校验失败 " + f);
            if (!f.delete()) return Result.fail("删除失败 " + f);
        }
        return Result.ok("顺序读写 " + n + " 个文件（1KB~" + max + "MB 随机大小），PASS");
    }

    // ---------- 文件夹跳变 ----------
    private Result folderJump(Listener l) {
        File d = dir("folder_jump");
        int n = Math.max(100, config.fileCount * 5);
        Random rnd = new Random(7);
        List<File> files = new ArrayList<>();
        for (int i = 0; i < n; i++) {
            if (!check(l, (i + 1) * 40 / n)) return Result.fail("用户停止");
            int kb = 1 + rnd.nextInt(1024);
            File f = new File(d, "jump" + i + ".bin");
            if (!writeBytes(f, pattern(kb * 1024))) return Result.fail("创建失败 " + f);
            files.add(f);
        }
        for (int i = 0; i < n / 5; i++) {
            if (!check(l, 40 + (i + 1) * 40 / (n / 5))) return Result.fail("用户停止");
            File f = files.get(rnd.nextInt(files.size()));
            byte[] back = readBytes(f);
            if (back == null) return Result.fail("读取失败 " + f);
        }
        for (int i = 0; i < n; i++) {
            if (!check(l, 80 + (i + 1) * 20 / n)) return Result.fail("用户停止");
            if (!files.get(i).delete()) return Result.fail("删除失败 " + files.get(i));
        }
        return Result.ok("跳变测试 " + n + " 个文件（1~1024KB 随机），PASS");
    }

    // ---------- 多线程同时写 ----------
    private Result multiThread(Listener l) {
        File d = dir("multi_thread");
        int threads = config.threads, per = Math.max(10, config.fileCount / 5);
        byte[] data = pattern(1024);
        final AtomicInteger okCount = new AtomicInteger();
        final AtomicReference<String> err = new AtomicReference<>();
        CountDownLatch latch = new CountDownLatch(threads);
        for (int t = 0; t < threads; t++) {
            final int id = t;
            new Thread(() -> {
                try {
                    for (int i = 0; i < per; i++) {
                        if (stopped) return;
                        File f = new File(d, "t" + id + "_" + i + ".bin");
                        if (!writeBytes(f, data)) { err.set("写入失败 " + f); return; }
                        byte[] back = readBytes(f);
                        if (back == null || !Arrays.equals(back, data)) { err.set("校验失败 " + f); return; }
                        okCount.incrementAndGet();
                    }
                } finally {
                    latch.countDown();
                }
            }, "flash-mt-" + t).start();
        }
        try {
            latch.await();
        } catch (InterruptedException e) {
            return Result.fail("被中断");
        }
        if (err.get() != null) return Result.fail(err.get());
        if (okCount.get() != threads * per) return Result.fail("未完成: " + okCount.get());
        deleteRecursive(d);
        return Result.ok("并发 " + threads + " 线程 × " + per + " 文件读写校验，PASS");
    }

    // ---------- 读写混合压力 ----------
    private Result mixedRW(Listener l) {
        File d = dir("mixed_rw");
        File f = new File(d, "mixed.bin");
        int size = 4 * 1024 * 1024;
        try (RandomAccessFile raf = new RandomAccessFile(f, "rw")) {
            raf.setLength(size);
            final AtomicReference<String> err = new AtomicReference<>();
            final long deadline = SystemClock.elapsedRealtime() + config.durationSec * 1000L;
            Thread writer = new Thread(() -> {
                Random rnd = new Random();
                byte[] data = pattern(1024);
                while (SystemClock.elapsedRealtime() < deadline && !stopped) {
                    try {
                        raf.seek(rnd.nextInt(size - 1024));
                        raf.write(data);
                    } catch (IOException e) { err.set(e.toString()); return; }
                }
            }, "flash-writer");
            Thread reader = new Thread(() -> {
                Random rnd = new Random(42);
                while (SystemClock.elapsedRealtime() < deadline && !stopped) {
                    try {
                        byte[] buf = new byte[1024];
                        raf.seek(rnd.nextInt(size - 1024));
                        raf.readFully(buf);
                    } catch (IOException e) { err.set(e.toString()); return; }
                }
            }, "flash-reader");
            writer.start(); reader.start();
            long start = SystemClock.elapsedRealtime();
            while (SystemClock.elapsedRealtime() < deadline) {
                if (!check(l, (int) ((SystemClock.elapsedRealtime() - start) * 100 / (config.durationSec * 1000L)))) {
                    break;
                }
                SystemClock.sleep(200);
            }
            writer.join(3000); reader.join(3000);
            if (err.get() != null) return Result.fail(err.get());
        } catch (IOException | InterruptedException e) {
            return Result.fail("异常: " + e);
        }
        deleteRecursive(d);
        return Result.ok("读写混合压力 " + config.durationSec + " 秒，PASS");
    }

    // ---------- 寿命测试 ----------
    private Result lifetime(Listener l) {
        File d = dir("lifetime");
        long target = config.capacityMb * 1024L * 1024L;
        long written = 0;
        int i = 0;
        byte[] data = pattern(64 * 1024);
        List<File> files = new ArrayList<>();
        while (written < target) {
            if (!check(l, (int) (written * 100 / target))) return Result.fail("用户停止");
            File f = new File(d, "life" + i++ + ".bin");
            if (!writeBytes(f, data)) return Result.fail("写入失败 " + f);
            files.add(f);
            written += data.length;
        }
        for (File f : files) {
            if (!f.delete()) return Result.fail("清除失败 " + f);
        }
        return Result.ok("寿命写入 " + (written / 1024 / 1024) + "MB 并清除，PASS");
    }

    // ---------- 睡眠唤醒写入（模拟：写入后等待再校验） ----------
    private Result sleepWake(Listener l) {
        File d = dir("sleep_wake");
        File f = new File(d, "wake.bin");
        byte[] data = pattern(1024);
        if (!writeBytes(f, data)) return Result.fail("写入失败");
        long ms = config.sleepSec * 1000L;
        long steps = Math.max(1, ms / 200);
        for (int i = 0; i < steps; i++) {
            if (!check(l, (i + 1) * 100 / (int) steps)) return Result.fail("用户停止");
            SystemClock.sleep(200);
        }
        byte[] back = readBytes(f);
        if (back == null || !Arrays.equals(back, data)) return Result.fail("唤醒后数据校验失败");
        if (!f.delete()) return Result.fail("删除失败");
        return Result.ok("写入→等待 " + config.sleepSec + "s→校验→删除，PASS（真实息屏需现场手动）");
    }

    // ---------- 新版寿命测试 ----------
    private Result newLifetime(Listener l) {
        File d = dir("new_lifetime");
        int n = Math.max(50, config.fileCount);
        byte[] data = pattern(64 * 1024);
        List<File> files = new ArrayList<>();
        for (int i = 0; i < n; i++) {
            if (!check(l, (i + 1) * 40 / n)) return Result.fail("用户停止");
            File f = new File(d, "new" + i + ".bin");
            if (!writeBytes(f, data)) return Result.fail("填充失败 " + f);
            files.add(f);
        }
        Random rnd = new Random(2024);
        int del = n / 2;
        for (int i = 0; i < del; i++) {
            File f = files.remove(rnd.nextInt(files.size()));
            if (!f.delete()) return Result.fail("随机删除失败 " + f);
        }
        for (int i = 0; i < del; i++) {
            if (!check(l, 40 + (i + 1) * 60 / del)) return Result.fail("用户停止");
            File f = new File(d, "regen" + i + ".bin");
            if (!writeBytes(f, data)) return Result.fail("再生成失败 " + f);
        }
        deleteRecursive(d);
        return Result.ok("填充 " + n + "→随机删除 " + del + "→再生成 " + del + "，PASS");
    }

    // ---------- 文件系统同步测试 ----------
    private Result fsSync(Listener l) {
        File d = dir("fs_sync");
        File stream = new File(d, "stream.txt");
        File mapped = new File(d, "mapped.bin");
        byte[] data = "flash_sync_测试_12345\n".getBytes();
        try {
            if (!check(l, 20)) return Result.fail("用户停止");
            try (FileOutputStream fos = new FileOutputStream(stream)) { fos.write(data); }
            try (FileInputStream fis = new FileInputStream(stream)) {
                byte[] back = new byte[data.length];
                if (fis.read(back) != data.length || !Arrays.equals(back, data)) {
                    return Result.fail("BufferedStream 同步校验失败");
                }
            }
            if (!check(l, 60)) return Result.fail("用户停止");
            try (RandomAccessFile raf = new RandomAccessFile(mapped, "rw")) {
                raf.setLength(data.length);
                FileChannel ch = raf.getChannel();
                MappedByteBuffer buf = ch.map(FileChannel.MapMode.READ_WRITE, 0, data.length);
                buf.put(data);
                buf.force();
            }
            try (FileInputStream fis = new FileInputStream(mapped)) {
                byte[] back = new byte[data.length];
                if (fis.read(back) != data.length || !Arrays.equals(back, data)) {
                    return Result.fail("mmap 同步校验失败");
                }
            }
        } catch (IOException e) {
            return Result.fail("IO 异常: " + e.getMessage());
        }
        deleteRecursive(d);
        return Result.ok("BufferedStream 与 mmap 修改均实时同步，PASS");
    }

    // ---------- MD5 变化校验 ----------
    private Result md5Check(Listener l) {
        File d = dir("md5_check");
        int n = Math.max(20, config.fileCount / 5);
        byte[] data = pattern(64 * 1024);
        String expected = md5(data);
        List<File> files = new ArrayList<>();
        for (int i = 0; i < n; i++) {
            if (!check(l, (i + 1) * 50 / n)) return Result.fail("用户停止");
            File f = new File(d, "md5" + i + ".bin");
            if (!writeBytes(f, data)) return Result.fail("写入失败 " + f);
            files.add(f);
        }
        for (int i = 0; i < n; i++) {
            if (!check(l, 50 + (i + 1) * 50 / n)) return Result.fail("用户停止");
            byte[] back = readBytes(files.get(i));
            if (back == null || !expected.equals(md5(back))) {
                return Result.fail("MD5 变化: " + files.get(i));
            }
        }
        deleteRecursive(d);
        return Result.ok("老化填充 " + n + " 文件 MD5 校验一致，PASS");
    }

    // ---------- 工具 ----------
    private static byte[] pattern(int len) {
        byte[] b = new byte[len];
        new Random(20240515).nextBytes(b);
        return b;
    }

    private static boolean writeBytes(File f, byte[] data) {
        try (FileOutputStream fos = new FileOutputStream(f)) {
            fos.write(data);
            fos.flush();
            return true;
        } catch (IOException e) {
            return false;
        }
    }

    private static byte[] readBytes(File f) {
        try (FileInputStream fis = new FileInputStream(f)) {
            byte[] b = new byte[(int) f.length()];
            int off = 0;
            while (off < b.length) {
                int n = fis.read(b, off, b.length - off);
                if (n < 0) break;
                off += n;
            }
            return b;
        } catch (IOException e) {
            return null;
        }
    }

    private static boolean deleteRecursive(File f) {
        if (f == null || !f.exists()) return true;
        if (f.isDirectory()) {
            File[] children = f.listFiles();
            if (children != null) {
                for (File c : children) if (!deleteRecursive(c)) return false;
            }
        }
        return f.delete() || !f.exists();
    }

    private static String md5(byte[] data) {
        try {
            MessageDigest md = MessageDigest.getInstance("MD5");
            byte[] d = md.digest(data);
            StringBuilder sb = new StringBuilder();
            for (byte b : d) sb.append(String.format("%02x", b & 0xff));
            return sb.toString();
        } catch (NoSuchAlgorithmException e) {
            return "no-md5";
        }
    }
}
