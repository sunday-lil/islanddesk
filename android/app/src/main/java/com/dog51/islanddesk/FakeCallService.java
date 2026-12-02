package com.dog51.islanddesk;

import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.util.Log;

/** 定时触发来电：延迟 N 秒后启动全屏来电界面。 */
public class FakeCallService extends Service {

    static final String ACTION_SCHEDULE = "com.dog51.fakecall.SCHEDULE";
    static final String EXTRA_NAME = "name";
    static final String EXTRA_NUMBER = "number";
    static final String EXTRA_DELAY = "delay";

    private static final String TAG = "FakeCall";
    private final Handler handler = new Handler(Looper.getMainLooper());
    private Runnable pending;

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        if (intent == null || !ACTION_SCHEDULE.equals(intent.getAction())) {
            stopSelf();
            return START_NOT_STICKY;
        }
        final String name = intent.getStringExtra(EXTRA_NAME);
        final String number = intent.getStringExtra(EXTRA_NUMBER);
        int delay = intent.getIntExtra(EXTRA_DELAY, 3);
        if (delay < 0) delay = 0;

        if (pending != null) {
            handler.removeCallbacks(pending);
        }
        pending = new Runnable() {
            @Override
            public void run() {
                Log.i(TAG, "触发来电: " + name);
                IncomingCallActivity.start(FakeCallService.this, name, number);
                stopSelf();
            }
        };
        handler.postDelayed(pending, delay * 1000L);
        return START_NOT_STICKY;
    }

    @Override
    public void onDestroy() {
        if (pending != null) handler.removeCallbacks(pending);
        super.onDestroy();
    }

    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }
}
