package com.dog51.islanddesk;

import android.net.Uri;
import android.os.Bundle;
import android.telecom.Connection;
import android.telecom.ConnectionRequest;
import android.telecom.ConnectionService;
import android.telecom.DisconnectCause;
import android.telecom.PhoneAccountHandle;
import android.telecom.TelecomManager;
import android.util.Log;

/**
 * 系统来电界面模式的回调入口。
 * 用户接听/挂断时，系统会在这里调 onCreateIncomingConnection / onAnswer / onReject。
 *
 * 备注名与号码的来源：
 *   addNewIncomingCall 时传的 Bundle → ConnectionRequest.getExtras()
 *   → setCallerDisplayName(备注名) + setAddress(号码)
 */
public class FakeCallConnectionService extends ConnectionService {

    static final String EXTRA_NAME = "fake_name";

    private static final String TAG = "FakeCallCS";

    @Override
    public Connection onCreateIncomingConnection(PhoneAccountHandle handle, ConnectionRequest request) {
        Bundle extras = request.getExtras();
        String name = extras == null ? null : extras.getString(EXTRA_NAME);
        if (name == null || name.trim().isEmpty()) {
            name = "未知号码";
        }
        final String callerName = name;
        Log.i(TAG, "onCreateIncomingConnection name=" + callerName);

        Connection c = new Connection() {
            @Override
            public void onAnswer() {
                super.onAnswer();
                setActive();
            }

            @Override
            public void onReject() {
                super.onReject();
                setDisconnected(new DisconnectCause(DisconnectCause.REJECTED));
                destroy();
            }

            @Override
            public void onDisconnect() {
                setDisconnected(new DisconnectCause(DisconnectCause.LOCAL));
                destroy();
            }

            @Override
            public void onAbort() {
                setDisconnected(new DisconnectCause(DisconnectCause.CANCELED));
                destroy();
            }
        };
        c.setConnectionProperties(Connection.PROPERTY_SELF_MANAGED);

        Uri addr = request.getAddress();
        if (addr != null) {
            c.setAddress(addr, TelecomManager.PRESENTATION_ALLOWED);
        }
        // 备注名：系统来电页会显示这一串
        c.setCallerDisplayName(callerName, TelecomManager.PRESENTATION_ALLOWED);
        c.setRinging();
        return c;
    }

    @Override
    public void onCreateIncomingConnectionFailed(PhoneAccountHandle handle, ConnectionRequest request) {
        Log.w(TAG, "onCreateIncomingConnectionFailed");
    }

    @Override
    public Connection onCreateOutgoingConnection(PhoneAccountHandle handle, ConnectionRequest request) {
        return null;
    }
}
