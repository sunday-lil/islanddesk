package com.dog51.islanddesk;

import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.telecom.PhoneAccount;
import android.telecom.PhoneAccountHandle;
import android.telecom.TelecomManager;
import android.util.Log;

/**
 * 调用系统原生通话界面（Android Telecom 框架）。
 *
 * 原理：
 *   1. 注册一个 PhoneAccount（本应用 = 一个"通话服务提供方"）
 *   2. 用 addNewIncomingCall 让系统去画自己的来电界面
 *   3. 用户在系统里接听/挂断时，会回调 FakeCallConnectionService
 *
 * 版本差异（关键）：
 *   · API < 26：只有 CAPABILITY_CALL_PROVIDER，**通话账户必须由用户在系统设置里手动启用**，
 *               否则 addNewIncomingCall 抛 "this phoneAccountHandle is not enabled for this user"
 *   · API ≥ 26：可以用 CAPABILITY_SELF_MANAGED + MANAGE_OWN_CALLS 自动启用
 */
public final class TelecomHelper {

    private static final String TAG = "FakeCallTelecom";
    private static final String ACCOUNT_ID = "fake_call_account";

    /** 系统「通话账户」列表页（Android 6.0+ 存在，部分 ROM 会隐藏）。 */
    public static final String ACTION_CHANGE_PHONE_ACCOUNTS = "android.telecom.action.CHANGE_PHONE_ACCOUNTS";

    private TelecomHelper() {
    }

    public static final class Result {
        public final boolean ok;
        public final String message;
        /** 是否是「账户未启用」这一类可引导修复的失败 */
        public final boolean needsAccountEnable;

        Result(boolean ok, String message, boolean needsAccountEnable) {
            this.ok = ok;
            this.message = message;
            this.needsAccountEnable = needsAccountEnable;
        }
    }

    private static PhoneAccountHandle handle(Context ctx) {
        ComponentName cn = new ComponentName(ctx, FakeCallConnectionService.class);
        return new PhoneAccountHandle(cn, ACCOUNT_ID);
    }

    /** 注册（或刷新）通话账户。可重复调用。 */
    public static boolean register(Context ctx) {
        try {
            TelecomManager tm = (TelecomManager) ctx.getSystemService(Context.TELECOM_SERVICE);
            if (tm == null) return false;

            int caps = Build.VERSION.SDK_INT >= 26
                    ? PhoneAccount.CAPABILITY_SELF_MANAGED
                    : PhoneAccount.CAPABILITY_CALL_PROVIDER;

            PhoneAccount account = PhoneAccount.builder(handle(ctx), "模拟来电")
                    .setCapabilities(caps)
                    .build();
            tm.registerPhoneAccount(account);
            return true;
        } catch (Exception e) {
            Log.w(TAG, "registerPhoneAccount 失败", e);
            return false;
        }
    }

    /** 尝试打开系统「通话账户」设置页。返回是否成功拉起。 */
    public static boolean openPhoneAccountsSettings(Context ctx) {
        // 1) Telecom 自己的通话账户页
        try {
            Intent i = new Intent(ACTION_CHANGE_PHONE_ACCOUNTS);
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            if (ctx.getPackageManager().resolveActivity(i, 0) != null) {
                ctx.startActivity(i);
                return true;
            }
        } catch (Exception e) {
            Log.w(TAG, "CHANGE_PHONE_ACCOUNTS 打不开", e);
        }
        // 2) 退到「默认应用」设置页
        try {
            Intent i = new Intent(android.provider.Settings.ACTION_MANAGE_DEFAULT_APPS_SETTINGS);
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            if (ctx.getPackageManager().resolveActivity(i, 0) != null) {
                ctx.startActivity(i);
                return true;
            }
        } catch (Exception e) {
            Log.w(TAG, "MANAGE_DEFAULT_APPS_SETTINGS 打不开", e);
        }
        // 3) 再退到应用详情页
        try {
            Intent i = new Intent(android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS);
            i.setData(android.net.Uri.parse("package:" + ctx.getPackageName()));
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            ctx.startActivity(i);
            return true;
        } catch (Exception e) {
            Log.w(TAG, "应用详情页也打不开", e);
        }
        return false;
    }

    /** 发起一通"来电"。 */
    public static Result ring(Context ctx, String name, String number) {
        TelecomManager tm = (TelecomManager) ctx.getSystemService(Context.TELECOM_SERVICE);
        if (tm == null) {
            return new Result(false, "本机没有 Telecom 服务", false);
        }
        if (!register(ctx)) {
            return new Result(false, "通话账户注册失败", false);
        }

        try {
            Bundle extras = new Bundle();
            extras.putString(FakeCallConnectionService.EXTRA_NAME, name);
            // 号码必须是 Uri（tel:xxx）；传 String 系统读不到，来电页会显示「未知号码」
            String digits = number == null ? "" : number.replaceAll("[^0-9+]", "");
            if (digits.isEmpty()) digits = "10000000000";
            extras.putParcelable(TelecomManager.EXTRA_INCOMING_CALL_ADDRESS,
                    Uri.fromParts("tel", digits, null));
            tm.addNewIncomingCall(handle(ctx), extras);
            return new Result(true, "已请求系统通话界面", false);
        } catch (SecurityException se) {
            String msg = String.valueOf(se.getMessage());
            boolean notEnabled = msg.contains("not enabled") || msg.contains("not registered");
            return new Result(false, msg, notEnabled);
        } catch (Exception e) {
            String msg = e.getClass().getSimpleName() + " " + e.getMessage();
            return new Result(false, msg, msg.contains("not enabled"));
        }
    }
}
