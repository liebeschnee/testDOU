package com.xr.flash;

import android.content.Context;
import android.content.Intent;
import android.os.Build;

import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;

/** 掉电重启测试辅助：大文件写入 / 重启触发 / 开机后校验与续跑。 */
public final class PowerCutHelper {

    public static final int CHUNK_MB = 8;          // 每次写入块大小
    public static final int REBOOT_TRIGGER_MB = 64; // 写入到该大小时触发重启（写入过程中掉电）
    public static final int VERIFY_MB = 32;        // 重启后校验前 N MB 内容

    private PowerCutHelper() {}

    public static File workDir(Context c) {
        File base = new File(c.getExternalFilesDir(null), "powercut");
        if (!base.exists()) base.mkdirs();
        return base;
    }

    /** 由测试页发起：初始化状态并启动第一轮。 */
    public static void begin(Context c, int rounds, FlashCases.Case testCase) {
        FlashState.setAll(c,
                FlashState.K_ACTIVE, true,
                FlashState.K_CASE_ID, testCase.id,
                FlashState.K_CASE_TITLE, testCase.title,
                FlashState.K_TOTAL, rounds,
                FlashState.K_DONE, 0,
                FlashState.K_PASS_COUNT, 0,
                FlashState.K_PHASE, "writing",
                FlashState.K_FILE, "",
                FlashState.K_REBOOT_AT_MS, 0L,
                FlashState.K_LAST_RESULT, "",
                FlashState.K_LAST_DETAIL, "",
                FlashState.K_LOG, "");
        append(c, "掉电测试开始：共 " + rounds + " 轮，每轮写入 "
                + REBOOT_TRIGGER_MB + "MB 后触发重启");
        startRoundService(c);
    }

    /** 启动前台服务执行当前轮（写入大文件 → 重启）。 */
    public static void startRoundService(Context c) {
        Intent i = new Intent(c, PowerCutService.class);
        i.setAction(PowerCutService.ACTION_WRITE_AND_REBOOT);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            c.startForegroundService(i);
        } else {
            c.startService(i);
        }
    }

    /** 当前写入轮次 = 已完成 + 1。 */
    public static int currentRound(Context c) {
        return FlashState.getInt(c, FlashState.K_DONE, 0) + 1;
    }

    public static File roundFile(Context c) {
        return new File(workDir(c), "powercut_" + currentRound(c) + ".bin");
    }

    /** 确定性填充：第 i 个 8MB 块填 (byte)(i % 251)，便于重启后校验。 */
    public static byte[] chunk(int indexMB) {
        byte[] b = new byte[1024 * 1024];
        java.util.Arrays.fill(b, (byte) (indexMB % 251));
        return b;
    }

    public static void append(Context c, String line) {
        FlashState.appendLog(c, line);
    }

    /** 开机后由 BootReceiver 拉起 Activity 调用：校验上一轮写入结果并决定是否续跑。 */
    public static void onBootResume(Context c) {
        if (!FlashState.getBoolean(c, FlashState.K_ACTIVE, false)) return;
        String phase = FlashState.getString(c, FlashState.K_PHASE, "");
        if (!"rebooting".equals(phase)) return;

        long rebootAt = FlashState.getLong(c, FlashState.K_REBOOT_AT_MS, 0);
        long bootNow = System.currentTimeMillis();
        long elapsed = rebootAt > 0 ? (bootNow - rebootAt) / 1000 : -1;

        String path = FlashState.getString(c, FlashState.K_FILE, "");
        File f = new File(path);
        boolean ok = f.exists() && verify(f, VERIFY_MB);
        int done = FlashState.getInt(c, FlashState.K_DONE, 0) + 1;
        int total = FlashState.getInt(c, FlashState.K_TOTAL, 1);
        int pass = FlashState.getInt(c, FlashState.K_PASS_COUNT, 0) + (ok ? 1 : 0);

        append(c, "第 " + done + "/" + total + " 轮重启后校验："
                + (ok ? "PASS" : "FAIL") + "，重启耗时 " + elapsed + "s");

        FlashState.setAll(c,
                FlashState.K_DONE, done,
                FlashState.K_PASS_COUNT, pass,
                FlashState.K_PHASE, "idle");

        if (done < total) {
            FlashState.set(c, FlashState.K_PHASE, "writing");
            append(c, "自动开始第 " + (done + 1) + " 轮");
            startRoundService(c);
        } else {
            boolean allPass = pass >= total;
            String result = allPass ? "PASS" : "FAIL";
            String detail = "共 " + total + " 轮，写入过程中重启 " + total + " 次，"
                    + "校验通过 " + pass + " 轮";
            FlashState.setAll(c,
                    FlashState.K_ACTIVE, false,
                    FlashState.K_PHASE, "idle",
                    FlashState.K_LAST_RESULT, result,
                    FlashState.K_LAST_DETAIL, detail);
            append(c, "掉电测试结束：" + result + " - " + detail);
        }
    }

    /** 重启后校验文件内容是否与写入时的确定性 pattern 一致。 */
    public static boolean verify(File f, int mb) {
        if (!f.exists() || f.length() < (long) mb * 1024 * 1024) return false;
        try (FileInputStream fis = new FileInputStream(f)) {
            byte[] buf = new byte[1024 * 1024];
            for (int i = 0; i < mb; i++) {
                int off = 0;
                while (off < buf.length) {
                    int n = fis.read(buf, off, buf.length - off);
                    if (n < 0) return false;
                    off += n;
                }
                byte expected = (byte) (i % 251);
                for (byte b : buf) if (b != expected) return false;
            }
            return true;
        } catch (IOException e) {
            return false;
        }
    }

    /** 供报告导出：从持久化状态构造掉电测试的最终结果行。 */
    public static FlashReport.Row buildResultRow(Context c) {
        String result = FlashState.getString(c, FlashState.K_LAST_RESULT, "");
        if (result == null || result.isEmpty()) return null;
        String detail = FlashState.getString(c, FlashState.K_LAST_DETAIL, "");
        String title = FlashState.getString(c, FlashState.K_CASE_TITLE, "突然掉电测试（单独测试）");
        FlashCases.Case found = null;
        for (FlashCases.Case x : FlashCases.ALL) {
            if ("powercut".equals(x.key)) { found = x; break; }
        }
        FlashCases.Case fc = found != null ? found : new FlashCases.Case(
                "powercut", "", title, "", "", "", "", "必选", "powercut", true, 1);
        String log = FlashState.getString(c, FlashState.K_LOG, "");
        return new FlashReport.Row(fc, result, detail + "\n" + log);
    }
}
