package br.com.gitflowhelper.util;

import com.intellij.ide.BrowserUtil;
import org.jetbrains.annotations.Nullable;

import java.net.URI;
import java.net.URL;

/**
 * Helpers for rendering text that comes from issue trackers (summaries, descriptions, URLs)
 * inside Swing HTML panes, and for opening links clicked in those panes.
 * <p>
 * Tracker content is written by third parties, so it must be escaped before it is
 * inserted into HTML. Otherwise tags such as {@code <img src=...>} are interpreted by
 * Swing and fetched automatically when the task is displayed.
 */
public final class SafeHtml {

    private SafeHtml() {
    }

    /** Escapes the characters that have a meaning in HTML. Returns "" for null. */
    public static String escape(@Nullable String text) {
        if (text == null || text.isEmpty()) return "";
        StringBuilder sb = new StringBuilder(text.length() + 16);
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            switch (c) {
                case '&' -> sb.append("&amp;");
                case '<' -> sb.append("&lt;");
                case '>' -> sb.append("&gt;");
                case '"' -> sb.append("&quot;");
                case '\'' -> sb.append("&#39;");
                default -> sb.append(c);
            }
        }
        return sb.toString();
    }

    /** Escapes the text and turns line breaks into {@code <br>}. */
    public static String escapeMultiline(@Nullable String text) {
        return escape(text).replace("\r\n", "\n").replace("\n", "<br>");
    }

    /** True if the given string is an absolute http or https URL. */
    public static boolean isWebUrl(@Nullable String url) {
        if (url == null || url.isBlank()) return false;
        try {
            String scheme = new URI(url.trim()).getScheme();
            return "http".equalsIgnoreCase(scheme) || "https".equalsIgnoreCase(scheme);
        } catch (Exception e) {
            return false;
        }
    }

    /** Opens the URL in the browser only if it is an http or https URL; other schemes are ignored. */
    public static void browseIfWebUrl(@Nullable URL url) {
        if (url != null && isWebUrl(url.toString())) {
            BrowserUtil.browse(url);
        }
    }
}
