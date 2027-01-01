package com.chatpal.user;

public enum Brightness {
    LIGHT, DARK,
    /** Light or dark, whichever the device is set to. */
    DEVICE;

    /** Null if nothing was chosen. */
    static Brightness of(String name) {
        for (Brightness brightness : values()) {
            if (brightness.name().equals(name)) {
                return brightness;
            }
        }
        return null;
    }
}
