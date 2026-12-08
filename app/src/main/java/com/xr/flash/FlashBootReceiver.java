package com.xr.flash;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.util.Log;

/** 开机广播：若存在进行中的掉电重启测试，则拉起主页续跑下一轮。 */
public class FlashBootReceiver extends BroadcastReceiver {

    private static final String TAG = "FlashBootReceiver";

    @Override
    public void onReceive(Context context, Intent intent) {
        String action = intent == null ? null : intent.getAction();
        if (!Intent.ACTION_BOOT_COMPLETED.equals(action)
                && !Intent.ACTION_LOCKED_BOOT_COMPLETED.equals(action)) {
            return;
        }
        if (!FlashState.getBoolean(context, FlashState.K_ACTIVE, false)) return;
        if (!"rebooting".equals(FlashState.getString(context, FlashState.K_PHASE, ""))) return;

        Log.i(TAG, "检测到掉电测试进行中，开机后自动续跑");
        Intent i = new Intent(context, FlashTestActivity.class);
        i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        context.startActivity(i);
    }
}
