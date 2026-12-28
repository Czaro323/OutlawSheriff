package pl.outlawrp.sheriff.util;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.TextDecoration;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;

public final class Text {
    private static final LegacyComponentSerializer LEGACY =
            LegacyComponentSerializer.builder().character('&').hexColors().build();

    private Text() {}

    public static Component of(String s) {
        return LEGACY.deserialize(s).decorationIfAbsent(TextDecoration.ITALIC, TextDecoration.State.FALSE);
    }

    public static String stars(int n, int max) {
        return "★".repeat(Math.max(0, n)) + "&8" + "★".repeat(Math.max(0, max - n));
    }

    public static String time(long seconds) {
        return String.format("%d:%02d", seconds / 60, seconds % 60);
    }
}
