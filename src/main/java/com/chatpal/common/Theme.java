package com.chatpal.common;

/** The colours someone can choose, for the whole app or for one chat. The colours themselves are in themes.css. */
public enum Theme {
    SKY, MINT, ROSE, LAVENDER, SUNSET, STONE;

    /** Null if nothing was chosen, or a theme that no longer exists. */
    public static Theme of(String name) {
        for (Theme theme : values()) {
            if (theme.name().equals(name)) {
                return theme;
            }
        }
        return null;
    }
}
