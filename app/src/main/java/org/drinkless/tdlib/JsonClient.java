//
// Copyright Aliaksei Levin (levlam@telegram.org), Arseny Smirnov (arseny30@gmail.com) 2014-2027
//
// Distributed under the Boost Software License, Version 1.0. (See accompanying
// file LICENSE_1_0.txt or copy at http://www.boost.org/LICENSE_1_0.txt)
//
package org.drinkless.tdlib;

import androidx.annotation.Keep;

@Keep
public final class JsonClient {
    private static final boolean NATIVE_AVAILABLE;

    static {
        boolean loaded;
        try {
            System.loadLibrary("tdjsonjava");
            loaded = true;
        } catch (UnsatisfiedLinkError error) {
            loaded = false;
        }
        NATIVE_AVAILABLE = loaded;
    }

    public static boolean isNativeAvailable() {
        return NATIVE_AVAILABLE;
    }

    public static native int createClientId();

    public static native void send(int clientId, String request);

    public static native String receive(double timeout);

    public static native String execute(String request);

    @Keep
    public interface LogMessageHandler {
        void onLogMessage(int verbosityLevel, String message);
    }

    public static native void setLogMessageHandler(
        int maxVerbosityLevel,
        LogMessageHandler logMessageHandler
    );

    private JsonClient() {
    }
}
