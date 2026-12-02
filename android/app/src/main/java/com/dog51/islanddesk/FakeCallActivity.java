package com.dog51.islanddesk;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.text.TextUtils;
import android.widget.Button;
import android.widget.EditText;
import android.widget.Toast;

/** 假来电设置页：备注名 + 号码 + 延迟，两条路径（系统界面 / 全屏模拟）。 */
public class FakeCallActivity extends Activity {

    private static final String PREF = "fakecall";
    private static final String KEY_NAME = "last_name";
    private static final String KEY_NUMBER = "last_number";
    private static final String KEY_DELAY = "last_delay";

    private EditText etName, etNumber, etDelay;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_fakecall);

        etName = findViewById(R.id.et_name);
        etNumber = findViewById(R.id.et_number);
        etDelay = findViewById(R.id.et_delay);
        Button btnTelecom = findViewById(R.id.btn_telecom);
        Button btnOverlay = findViewById(R.id.btn_overlay);
        Button btnBack = findViewById(R.id.btn_back);

        SharedPreferences sp = getSharedPreferences(PREF, MODE_PRIVATE);
        etName.setText(sp.getString(KEY_NAME, "张老师"));
        etNumber.setText(sp.getString(KEY_NUMBER, "13800000000"));
        etDelay.setText(sp.getString(KEY_DELAY, "5"));

        btnTelecom.setOnClickListener(v -> {
            save();
            TelecomHelper.Result r = TelecomHelper.ring(this, name(), number());
            if (r.ok) {
                toast("已请求系统通话界面…");
            } else if (r.needsAccountEnable) {
                new AlertDialog.Builder(this)
                        .setTitle("通话账户未启用")
                        .setMessage("需要执行一次：\n\nadb shell telecom set-phone-account-enabled "
                                + getPackageName() + "/" + getPackageName() + ".FakeCallConnectionService "
                                + "fake_call_account 0")
                        .setPositiveButton("用模拟界面", (d, w) -> fireOverlay())
                        .setNegativeButton("取消", null)
                        .show();
            } else {
                new AlertDialog.Builder(this)
                        .setTitle("系统界面不可用")
                        .setMessage(r.message + "\n\n改用全屏模拟界面？")
                        .setPositiveButton("用模拟界面", (d, w) -> fireOverlay())
                        .setNegativeButton("取消", null)
                        .show();
            }
        });

        btnOverlay.setOnClickListener(v -> fireOverlay());
        btnBack.setOnClickListener(v -> finish());
    }

    private void save() {
        getSharedPreferences(PREF, MODE_PRIVATE).edit()
                .putString(KEY_NAME, name())
                .putString(KEY_NUMBER, number())
                .putString(KEY_DELAY, etDelay.getText().toString().trim())
                .apply();
    }

    private String name() {
        String s = etName.getText().toString().trim();
        return TextUtils.isEmpty(s) ? "未知号码" : s;
    }

    private String number() {
        String s = etNumber.getText().toString().trim().replace(" ", "");
        return TextUtils.isEmpty(s) ? "13800000000" : s;
    }

    private void fireOverlay() {
        save();
        int delay;
        try {
            delay = Integer.parseInt(etDelay.getText().toString().trim());
        } catch (Exception e) {
            delay = 3;
        }
        delay = Math.max(0, Math.min(delay, 600));
        toast(delay == 0 ? "马上响铃" : delay + " 秒后响铃");

        Intent i = new Intent(this, FakeCallService.class);
        i.setAction(FakeCallService.ACTION_SCHEDULE);
        i.putExtra(FakeCallService.EXTRA_NAME, name());
        i.putExtra(FakeCallService.EXTRA_NUMBER, number());
        i.putExtra(FakeCallService.EXTRA_DELAY, delay);
        startService(i);
        finish();
    }

    private void toast(String s) {
        Toast.makeText(this, s, Toast.LENGTH_SHORT).show();
    }
}
