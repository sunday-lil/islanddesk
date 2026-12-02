package com.dog51.islanddesk;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

/**
 * 调试/自动化入口：
 *   adb shell am broadcast -a com.dog51.islanddesk.TEST_RING \
 *       --es name 张老师 --es number 13800000000 --ei delay 3
 *   adb shell am broadcast -a com.dog51.islanddesk.TOGGLE_ISLAND
 */
public class TestReceiver extends BroadcastReceiver {

    @Override
    public void onReceive(Context ctx, Intent intent) {
        String action = intent.getAction();
        if ("com.dog51.islanddesk.TOGGLE_ISLAND".equals(action)) {
            if (IslandService.isRunning()) {
                ctx.stopService(new Intent(ctx, IslandService.class));
            } else {
                ctx.startService(new Intent(ctx, IslandService.class));
            }
            return;
        }
        if ("com.dog51.islanddesk.SHOW_APP".equals(action)) {
            Intent i = new Intent(ctx, IslandService.class);
            i.setAction(IslandService.ACTION_SHOW_APP);
            i.putExtra(IslandService.EXTRA_PKG, intent.getStringExtra("pkg"));
            i.putExtra(IslandService.EXTRA_LABEL, intent.getStringExtra("label"));
            ctx.startService(i);
            return;
        }
        if ("com.dog51.islanddesk.TEST_RING".equals(action)) {
            String name = intent.getStringExtra("name");
            String number = intent.getStringExtra("number");
            int delay = intent.getIntExtra("delay", 0);
            if (delay <= 0) {
                IncomingCallActivity.start(ctx, name, number);
            } else {
                Intent i = new Intent(ctx, FakeCallService.class);
                i.setAction(FakeCallService.ACTION_SCHEDULE);
                i.putExtra(FakeCallService.EXTRA_NAME, name);
                i.putExtra(FakeCallService.EXTRA_NUMBER, number);
                i.putExtra(FakeCallService.EXTRA_DELAY, delay);
                ctx.startService(i);
            }
        }
    }
}
