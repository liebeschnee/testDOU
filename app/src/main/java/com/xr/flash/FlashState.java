package com.xr.flash;

import android.content.Context;
import android.content.SharedPreferences;

/** 掉电重启测试持久化状态：重启会杀掉进程，用 SharedPreferences 跨重启保存轮次与结果。 */
public final class FlashState {

    private static final String PREF = "flash_powercut_state";

    public static final String K_ACTIVE = "active";        // 是否有进行中的掉电测试
    public static final String K_CASE_ID = "case_id";       // 当前测试项 id
    public static final String K_CASE_TITLE = "case_title";
    public static final String K_TOTAL = "total_rounds";    // 总轮数
    public static final String K_DONE = "done_rounds";      // 已完成轮数
    public static final String K_PASS_COUNT = "pass_count";  // 校验通过轮数
    public static final String K_PHASE = "phase";           // idle / writing / rebooting
    public static final String K_FILE = "file";             // 当前写入文件路径
    public static final String K_REBOOT_AT_MS = "reboot_at_ms"; // 触发重启的时刻
    public static final String K_LAST_RESULT = "last_result";
    public static final String K_LAST_DETAIL = "last_detail";
    public static final String K_LOG = "log";

    private FlashState() {}

    private static SharedPreferences sp(Context c) {
        return c.getSharedPreferences(PREF, Context.MODE_PRIVATE);
    }

    public static boolean getBoolean(Context c, String k, boolean def) { return sp(c).getBoolean(k, def); }
    public static int getInt(Context c, String k, int def) { return sp(c).getInt(k, def); }
    public static long getLong(Context c, String k, long def) { return sp(c).getLong(k, def); }
    public static String getString(Context c, String k, String def) { return sp(c).getString(k, def); }

    public static void putBoolean(Context c, String k, boolean v) { sp(c).edit().putBoolean(k, v).apply(); }
    public static void putInt(Context c, String k, int v) { sp(c).edit().putInt(k, v).apply(); }
    public static void putLong(Context c, String k, long v) { sp(c).edit().putLong(k, v).apply(); }
    public static void putString(Context c, String k, String v) { sp(c).edit().putString(k, v).apply(); }

    public static void set(Context c, String k, Object v) {
        SharedPreferences.Editor e = sp(c).edit();
        if (v instanceof Boolean) e.putBoolean(k, (Boolean) v);
        else if (v instanceof Integer) e.putInt(k, (Integer) v);
        else if (v instanceof Long) e.putLong(k, (Long) v);
        else if (v instanceof String) e.putString(k, (String) v);
        e.apply();
    }

    public static void setAll(Context c, Object... kv) {
        SharedPreferences.Editor e = sp(c).edit();
        for (int i = 0; i + 1 < kv.length; i += 2) {
            String k = (String) kv[i];
            Object v = kv[i + 1];
            if (v instanceof Boolean) e.putBoolean(k, (Boolean) v);
            else if (v instanceof Integer) e.putInt(k, (Integer) v);
            else if (v instanceof Long) e.putLong(k, (Long) v);
            else if (v instanceof String) e.putString(k, (String) v);
        }
        e.apply();
    }

    public static void appendLog(Context c, String line) {
        String old = getString(c, K_LOG, "");
        String next = old + (old.isEmpty() ? "" : "\n") + line;
        if (next.length() > 8000) next = next.substring(next.length() - 8000);
        putString(c, K_LOG, next);
    }

    public static void clear(Context c) {
        sp(c).edit().clear().apply();
    }
}
