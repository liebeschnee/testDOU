package com.xr.flash;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.os.Build;
import android.os.IBinder;
import android.os.PowerManager;
import android.util.Log;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;

/** 前台服务：写入大文件，写到 REBOOT_TRIGGER_MB 时通过 PowerManager.reboot() 模拟突然掉电。 */
public class PowerCutService extends Service {

    public static final String ACTION_WRITE_AND_REBOOT = "com.xr.flash.powercut.WRITE_AND_REBOOT";
    private static final String TAG = "FlashPowerCut";
    private static final String CHANNEL_ID = "flash_powercut";
    private static final int NOTIFY_ID = 20240515;

    @Override
    public void onCreate() {
        super.onCreate();
        createChannel();
        startForeground(NOTIFY_ID, buildNotification());
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        if (intent == null || !ACTION_WRITE_AND_REBOOT.equals(intent.getAction())) {
            stopSelf();
            return START_NOT_STICKY;
        }
        new Thread(this::writeAndReboot, "flash-powercut-write").start();
        return START_NOT_STICKY;
    }

    private void writeAndReboot() {
        int round = PowerCutHelper.currentRound(this);
        int total = FlashState.getInt(this, FlashState.K_TOTAL, 1);
        File f = PowerCutHelper.roundFile(this);
        PowerCutHelper.append(this, "第 " + round + "/" + total + " 轮：开始写入 " + f.getName());

        try (FileOutputStream fos = new FileOutputStream(f)) {
            for (int mb = 0; mb < PowerCutHelper.REBOOT_TRIGGER_MB; mb++) {
                if (mb % 8 == 0) {
                    PowerCutHelper.append(this, "第 " + round + " 轮：已写入 " + mb + "MB");
                }
                fos.write(PowerCutHelper.chunk(mb));
                fos.flush();
                // 写到一半时记录状态并触发重启（模拟写入过程中掉电）
                if (mb + 1 == PowerCutHelper.REBOOT_TRIGGER_MB) {
                    FlashState.setAll(this,
                            FlashState.K_FILE, f.getAbsolutePath(),
                            FlashState.K_PHASE, "rebooting",
                            FlashState.K_REBOOT_AT_MS, System.currentTimeMillis());
                    PowerCutHelper.append(this, "第 " + round + " 轮：写入 " + (mb + 1)
                            + "MB，触发重启");
                    doReboot();
                    return;
                }
            }
        } catch (IOException e) {
            PowerCutHelper.append(this, "第 " + round + " 轮写入失败: " + e.getMessage());
            FlashState.set(this, FlashState.K_PHASE, "idle");
        }
        stopSelf();
    }

    /** 平台签名 + REBOOT 权限下调用 PowerManager.reboot()；参考 Reboot 项目做法。 */
    private void doReboot() {
        try {
            PowerManager pm = (PowerManager) getSystemService(Context.POWER_SERVICE);
            if (pm != null) {
                pm.reboot("flash_powercut_test");
                return;
            }
            throw new IllegalStateException("PowerManager 不可用");
        } catch (Throwable t) {
            Log.e(TAG, "reboot 失败", t);
            PowerCutHelper.append(this, "reboot 失败（需要平台签名 + REBOOT 权限）: " + t);
            FlashState.setAll(this,
                    FlashState.K_ACTIVE, false,
                    FlashState.K_PHASE, "idle",
                    FlashState.K_LAST_RESULT, "FAIL",
                    FlashState.K_LAST_DETAIL, "无法触发重启: " + t);
        }
        stopSelf();
    }

    private void createChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            NotificationChannel ch = new NotificationChannel(CHANNEL_ID, "Flash 掉电测试",
                    NotificationManager.IMPORTANCE_LOW);
            NotificationManager nm = (NotificationManager) getSystemService(NOTIFICATION_SERVICE);
            if (nm != null) nm.createNotificationChannel(ch);
        }
    }

    private Notification buildNotification() {
        Notification.Builder b;
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            b = new Notification.Builder(this, CHANNEL_ID);
        } else {
            b = new Notification.Builder(this);
        }
        return b.setSmallIcon(android.R.drawable.stat_notify_sdcard)
                .setContentTitle("Flash 掉电重启测试")
                .setContentText("正在写入大文件，即将重启…")
                .build();
    }

    @Override
    public IBinder onBind(Intent intent) { return null; }
}
