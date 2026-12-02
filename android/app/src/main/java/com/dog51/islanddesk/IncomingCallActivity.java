package com.dog51.islanddesk;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.media.AudioManager;
import android.media.Ringtone;
import android.media.RingtoneManager;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.Vibrator;
import android.view.View;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.TextView;

/**
 * 全屏模拟来电界面。
 *
 * 设计要点：
 *  · 锁屏可显示：FLAG_SHOW_WHEN_LOCKED + 在 manifest 里 showOnLockScreen
 *  · 亮屏：FLAG_KEEP_SCREEN_ON + turnScreenOn
 *  · 响铃：RingtoneManager 取系统铃声并循环
 *  · 震动：Vibrator 周期性 pattern
 *  · 40 秒未接自动挂断
 */
public class IncomingCallActivity extends Activity {

    private static final String EXTRA_NAME = "name";
    private static final String EXTRA_NUMBER = "number";
    private static final long AUTO_HANGUP_MS = 40_000L;

    private Ringtone ringtone;
    private Vibrator vibrator;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private boolean answered;

    public static void start(Context ctx, String name, String number) {
        Intent i = new Intent(ctx, IncomingCallActivity.class);
        i.putExtra(EXTRA_NAME, name);
        i.putExtra(EXTRA_NUMBER, number);
        i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        ctx.startActivity(i);
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        getWindow().addFlags(
                WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED
                        | WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON
                        | WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON
                        | WindowManager.LayoutParams.FLAG_DISMISS_KEYGUARD);

        setContentView(R.layout.activity_incoming);

        String name = getIntent().getStringExtra(EXTRA_NAME);
        String number = getIntent().getStringExtra(EXTRA_NUMBER);
        if (name == null || name.trim().isEmpty()) name = "未知号码";
        if (number == null) number = "";

        ((TextView) findViewById(R.id.tv_caller)).setText(name);
        ((TextView) findViewById(R.id.tv_number)).setText(number);

        Button answer = findViewById(R.id.btn_answer);
        Button decline = findViewById(R.id.btn_decline);
        answer.setOnClickListener(v -> onAnswered());
        decline.setOnClickListener(v -> hangUp());

        startRinging();
        handler.postDelayed(this::hangUp, AUTO_HANGUP_MS);
    }

    private void startRinging() {
        try {
            Uri uri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_RINGTONE);
            ringtone = RingtoneManager.getRingtone(getApplicationContext(), uri);
            if (ringtone != null) {
                if (android.os.Build.VERSION.SDK_INT >= 28) {
                    ringtone.setLooping(true);
                } else {
                    // 低版本 Ringtone 不支持 setLooping，用 AudioManager 循环播放在部分机型不生效，
                    // 这里退化为单次播放 + 手动重播
                    handler.postDelayed(new Runnable() {
                        @Override
                        public void run() {
                            if (!answered && ringtone != null) {
                                ringtone.play();
                                handler.postDelayed(this, 6000);
                            }
                        }
                    }, 6000);
                }
                ringtone.play();
            }
        } catch (Exception ignored) {
        }

        try {
            vibrator = (Vibrator) getSystemService(Context.VIBRATOR_SERVICE);
            if (vibrator != null && vibrator.hasVibrator()) {
                long[] pattern = {0, 800, 600, 800, 600, 800, 1800};
                vibrator.vibrate(pattern, 0);
            }
        } catch (Exception ignored) {
        }
    }

    private void stopRinging() {
        try {
            if (ringtone != null && ringtone.isPlaying()) ringtone.stop();
        } catch (Exception ignored) {
        }
        try {
            if (vibrator != null) vibrator.cancel();
        } catch (Exception ignored) {
        }
        handler.removeCallbacksAndMessages(null);
    }

    private void onAnswered() {
        answered = true;
        stopRinging();
        // 接听状态：换成通话中界面
        TextView status = findViewById(R.id.tv_status);
        status.setText("通话中");
        findViewById(R.id.btn_answer).setVisibility(View.GONE);
        ((Button) findViewById(R.id.btn_decline)).setText("挂断");

        final long start = System.currentTimeMillis();
        handler.postDelayed(new Runnable() {
            @Override
            public void run() {
                long s = (System.currentTimeMillis() - start) / 1000;
                TextView st = findViewById(R.id.tv_status);
                st.setText(String.format("通话中  %02d:%02d", s / 60, s % 60));
                handler.postDelayed(this, 1000);
            }
        }, 1000);
    }

    private void hangUp() {
        stopRinging();
        finish();
    }

    @Override
    public void onBackPressed() {
        // 来电时按返回键不挂断（和真实来电一致）
    }

    @Override
    protected void onDestroy() {
        stopRinging();
        super.onDestroy();
    }
}
