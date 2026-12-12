package de.alkhemeia.sentinel.plugin;

import android.os.Binder;
import android.os.IBinder;
import android.os.IInterface;
import android.os.Parcel;
import android.os.RemoteException;

/**
 * Inter-Process Communication (IPC) contract for external and embedded Sentinel plugins.
 * Binary-compatible with the AIDL-generated Binder protocol for
 * {@code de.alkhemeia.sentinel.plugin.ISentinelPluginService} so third-party Community Plugins
 * compiled from {@code ISentinelPluginService.aidl} interoperate seamlessly without requiring
 * the native {@code aidl} build-tools binary during host compilation.
 */
public interface ISentinelPluginService extends IInterface {

    /**
     * Binder interface descriptor matching {@code ISentinelPluginService.aidl}.
     */
    String DESCRIPTOR = "de.alkhemeia.sentinel.plugin.ISentinelPluginService";

    /**
     * Returns JSON-encoded metadata string containing plugin title, icon, category, vendor, and version.
     */
    String getPluginMetadataJson() throws RemoteException;

    /**
     * Returns structured JSON UI schema for rendering full-screen Material 3 views inside Sentinel.
     */
    String getScreenLayoutJson() throws RemoteException;

    /**
     * Processes user interaction (button click, switch toggle, text input) and returns updated layout JSON string.
     */
    String onUserAction(String actionId, String payloadJson) throws RemoteException;

    /**
     * Returns anonymized diagnostic metrics JSON string.
     */
    String getPluginDiagnosticsJson() throws RemoteException;

    /**
     * Returns JSON-encoded notification settings entry & sheet specification for Sentinel's Settings screen,
     * or empty string / null if this plugin does not contribute notification settings.
     */
    String getNotificationSettingsJson() throws RemoteException;

    /**
     * Processes a user change inside the plugin's notification settings sheet
     * ({@code field} is {@code "master"}, {@code "mode"}, or {@code "sound"})
     * and returns the updated notification settings JSON string.
     */
    String onNotificationSettingChanged(String groupId, String field, String value) throws RemoteException;

    /**
     * Returns true if this plugin provides active Layer-2 DNS domain filtering.
     * Optional extension (defaults to {@code false} for plugins without DNS filtering).
     */
    boolean isDnsFilterActive() throws RemoteException;

    /**
     * Evaluates a DNS domain query for an optional calling Android package name.
     * Returns an empty string {@code ""} if allowed, or a non-empty filter category
     * (e.g. {@code "ads"}, {@code "trackers"}, {@code "malware"}, {@code "custom"}) if blocked.
     */
    String evaluateDnsDomain(String domain, String packageName) throws RemoteException;

    /**
     * Default no-op implementation for {@link ISentinelPluginService}.
     */
    class Default implements ISentinelPluginService {
        @Override
        public String getPluginMetadataJson() throws RemoteException {
            return null;
        }

        @Override
        public String getScreenLayoutJson() throws RemoteException {
            return null;
        }

        @Override
        public String onUserAction(String actionId, String payloadJson) throws RemoteException {
            return null;
        }

        @Override
        public String getPluginDiagnosticsJson() throws RemoteException {
            return null;
        }

        @Override
        public String getNotificationSettingsJson() throws RemoteException {
            return "";
        }

        @Override
        public String onNotificationSettingChanged(String groupId, String field, String value) throws RemoteException {
            return "";
        }

        @Override
        public boolean isDnsFilterActive() throws RemoteException {
            return false;
        }

        @Override
        public String evaluateDnsDomain(String domain, String packageName) throws RemoteException {
            return "";
        }

        @Override
        public IBinder asBinder() {
            return null;
        }
    }

    /**
     * Local-side IPC implementation stub class.
     */
    abstract class Stub extends Binder implements ISentinelPluginService {

        static final int TRANSACTION_getPluginMetadataJson = (IBinder.FIRST_CALL_TRANSACTION + 0);
        static final int TRANSACTION_getScreenLayoutJson = (IBinder.FIRST_CALL_TRANSACTION + 1);
        static final int TRANSACTION_onUserAction = (IBinder.FIRST_CALL_TRANSACTION + 2);
        static final int TRANSACTION_getPluginDiagnosticsJson = (IBinder.FIRST_CALL_TRANSACTION + 3);
        static final int TRANSACTION_getNotificationSettingsJson = (IBinder.FIRST_CALL_TRANSACTION + 4);
        static final int TRANSACTION_onNotificationSettingChanged = (IBinder.FIRST_CALL_TRANSACTION + 5);
        static final int TRANSACTION_isDnsFilterActive = (IBinder.FIRST_CALL_TRANSACTION + 6);
        static final int TRANSACTION_evaluateDnsDomain = (IBinder.FIRST_CALL_TRANSACTION + 7);

        @Override
        public String getNotificationSettingsJson() throws RemoteException {
            return "";
        }

        @Override
        public String onNotificationSettingChanged(String groupId, String field, String value) throws RemoteException {
            return "";
        }

        @Override
        public boolean isDnsFilterActive() throws RemoteException {
            return false;
        }

        @Override
        public String evaluateDnsDomain(String domain, String packageName) throws RemoteException {
            return "";
        }

        @SuppressWarnings("this-escape")
        public Stub() {
            this.attachInterface(this, DESCRIPTOR);
        }

        /**
         * Cast an {@link IBinder} object into an {@link ISentinelPluginService} interface,
         * generating a remote {@link Proxy} if needed.
         */
        public static ISentinelPluginService asInterface(IBinder obj) {
            if (obj == null) {
                return null;
            }
            IInterface iin = obj.queryLocalInterface(DESCRIPTOR);
            if (iin instanceof ISentinelPluginService) {
                return (ISentinelPluginService) iin;
            }
            return new Proxy(obj);
        }

        @Override
        public IBinder asBinder() {
            return this;
        }

        @Override
        public boolean onTransact(int code, Parcel data, Parcel reply, int flags) throws RemoteException {
            String descriptor = DESCRIPTOR;
            if (code >= IBinder.FIRST_CALL_TRANSACTION && code <= IBinder.LAST_CALL_TRANSACTION) {
                data.enforceInterface(descriptor);
            }
            if (code == INTERFACE_TRANSACTION) {
                reply.writeString(descriptor);
                return true;
            }
            switch (code) {
                case TRANSACTION_getPluginMetadataJson: {
                    String result = this.getPluginMetadataJson();
                    reply.writeNoException();
                    reply.writeString(result);
                    return true;
                }
                case TRANSACTION_getScreenLayoutJson: {
                    String result = this.getScreenLayoutJson();
                    reply.writeNoException();
                    reply.writeString(result);
                    return true;
                }
                case TRANSACTION_onUserAction: {
                    String arg0 = data.readString();
                    String arg1 = data.readString();
                    String result = this.onUserAction(arg0, arg1);
                    reply.writeNoException();
                    reply.writeString(result);
                    return true;
                }
                case TRANSACTION_getPluginDiagnosticsJson: {
                    String result = this.getPluginDiagnosticsJson();
                    reply.writeNoException();
                    reply.writeString(result);
                    return true;
                }
                case TRANSACTION_getNotificationSettingsJson: {
                    String result = this.getNotificationSettingsJson();
                    reply.writeNoException();
                    reply.writeString(result);
                    return true;
                }
                case TRANSACTION_onNotificationSettingChanged: {
                    String arg0 = data.readString();
                    String arg1 = data.readString();
                    String arg2 = data.readString();
                    String result = this.onNotificationSettingChanged(arg0, arg1, arg2);
                    reply.writeNoException();
                    reply.writeString(result);
                    return true;
                }
                case TRANSACTION_isDnsFilterActive: {
                    boolean result = this.isDnsFilterActive();
                    reply.writeNoException();
                    reply.writeInt(result ? 1 : 0);
                    return true;
                }
                case TRANSACTION_evaluateDnsDomain: {
                    String arg0 = data.readString();
                    String arg1 = data.readString();
                    String result = this.evaluateDnsDomain(arg0, arg1);
                    reply.writeNoException();
                    reply.writeString(result);
                    return true;
                }
                default: {
                    return super.onTransact(code, data, reply, flags);
                }
            }
        }

        private static class Proxy implements ISentinelPluginService {
            private final IBinder mRemote;

            Proxy(IBinder remote) {
                mRemote = remote;
            }

            @Override
            public IBinder asBinder() {
                return mRemote;
            }

            public String getInterfaceDescriptor() {
                return DESCRIPTOR;
            }

            @Override
            public String getPluginMetadataJson() throws RemoteException {
                Parcel data = Parcel.obtain();
                Parcel reply = Parcel.obtain();
                final String result;
                try {
                    data.writeInterfaceToken(DESCRIPTOR);
                    mRemote.transact(Stub.TRANSACTION_getPluginMetadataJson, data, reply, 0);
                    reply.readException();
                    result = reply.readString();
                } finally {
                    reply.recycle();
                    data.recycle();
                }
                return result;
            }

            @Override
            public String getScreenLayoutJson() throws RemoteException {
                Parcel data = Parcel.obtain();
                Parcel reply = Parcel.obtain();
                final String result;
                try {
                    data.writeInterfaceToken(DESCRIPTOR);
                    mRemote.transact(Stub.TRANSACTION_getScreenLayoutJson, data, reply, 0);
                    reply.readException();
                    result = reply.readString();
                } finally {
                    reply.recycle();
                    data.recycle();
                }
                return result;
            }

            @Override
            public String onUserAction(String actionId, String payloadJson) throws RemoteException {
                Parcel data = Parcel.obtain();
                Parcel reply = Parcel.obtain();
                final String result;
                try {
                    data.writeInterfaceToken(DESCRIPTOR);
                    data.writeString(actionId);
                    data.writeString(payloadJson);
                    mRemote.transact(Stub.TRANSACTION_onUserAction, data, reply, 0);
                    reply.readException();
                    result = reply.readString();
                } finally {
                    reply.recycle();
                    data.recycle();
                }
                return result;
            }

            @Override
            public String getPluginDiagnosticsJson() throws RemoteException {
                Parcel data = Parcel.obtain();
                Parcel reply = Parcel.obtain();
                final String result;
                try {
                    data.writeInterfaceToken(DESCRIPTOR);
                    mRemote.transact(Stub.TRANSACTION_getPluginDiagnosticsJson, data, reply, 0);
                    reply.readException();
                    result = reply.readString();
                } finally {
                    reply.recycle();
                    data.recycle();
                }
                return result;
            }

            @Override
            public String getNotificationSettingsJson() throws RemoteException {
                Parcel data = Parcel.obtain();
                Parcel reply = Parcel.obtain();
                final String result;
                try {
                    data.writeInterfaceToken(DESCRIPTOR);
                    boolean handled = mRemote.transact(Stub.TRANSACTION_getNotificationSettingsJson, data, reply, 0);
                    if (!handled) {
                        return "";
                    }
                    reply.readException();
                    result = reply.readString();
                } finally {
                    reply.recycle();
                    data.recycle();
                }
                return result;
            }

            @Override
            public String onNotificationSettingChanged(String groupId, String field, String value) throws RemoteException {
                Parcel data = Parcel.obtain();
                Parcel reply = Parcel.obtain();
                final String result;
                try {
                    data.writeInterfaceToken(DESCRIPTOR);
                    data.writeString(groupId);
                    data.writeString(field);
                    data.writeString(value);
                    boolean handled = mRemote.transact(Stub.TRANSACTION_onNotificationSettingChanged, data, reply, 0);
                    if (!handled) {
                        return "";
                    }
                    reply.readException();
                    result = reply.readString();
                } finally {
                    reply.recycle();
                    data.recycle();
                }
                return result;
            }

            @Override
            public boolean isDnsFilterActive() throws RemoteException {
                Parcel data = Parcel.obtain();
                Parcel reply = Parcel.obtain();
                final boolean result;
                try {
                    data.writeInterfaceToken(DESCRIPTOR);
                    boolean handled = mRemote.transact(Stub.TRANSACTION_isDnsFilterActive, data, reply, 0);
                    if (!handled) {
                        return false;
                    }
                    reply.readException();
                    result = (reply.readInt() != 0);
                } finally {
                    reply.recycle();
                    data.recycle();
                }
                return result;
            }

            @Override
            public String evaluateDnsDomain(String domain, String packageName) throws RemoteException {
                Parcel data = Parcel.obtain();
                Parcel reply = Parcel.obtain();
                final String result;
                try {
                    data.writeInterfaceToken(DESCRIPTOR);
                    data.writeString(domain);
                    data.writeString(packageName);
                    boolean handled = mRemote.transact(Stub.TRANSACTION_evaluateDnsDomain, data, reply, 0);
                    if (!handled) {
                        return "";
                    }
                    reply.readException();
                    result = reply.readString();
                } finally {
                    reply.recycle();
                    data.recycle();
                }
                return result;
            }
        }
    }
}
