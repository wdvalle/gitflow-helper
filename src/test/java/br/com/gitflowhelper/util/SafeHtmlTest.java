package br.com.gitflowhelper.util;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

public class SafeHtmlTest {

    @Test
    public void escapesHtmlTags() {
        assertEquals("&lt;img src=&quot;http://example.com/x.png&quot;&gt;",
                SafeHtml.escape("<img src=\"http://example.com/x.png\">"));
        assertEquals("Tom &amp; Jerry&#39;s", SafeHtml.escape("Tom & Jerry's"));
    }

    @Test
    public void escapeHandlesNullAndEmpty() {
        assertEquals("", SafeHtml.escape(null));
        assertEquals("", SafeHtml.escape(""));
    }

    @Test
    public void escapeMultilineKeepsLineBreaks() {
        assertEquals("a &lt;b&gt;<br>c<br>d", SafeHtml.escapeMultiline("a <b>\nc\r\nd"));
    }

    @Test
    public void onlyHttpAndHttpsAreWebUrls() {
        assertTrue(SafeHtml.isWebUrl("https://jira.example.com/browse/ABC-1"));
        assertTrue(SafeHtml.isWebUrl("http://redmine.local/issues/42"));
        assertFalse(SafeHtml.isWebUrl("file:///etc/passwd"));
        assertFalse(SafeHtml.isWebUrl("file://host/share/x.png"));
        assertFalse(SafeHtml.isWebUrl("javascript:alert(1)"));
        assertFalse(SafeHtml.isWebUrl("not a url"));
        assertFalse(SafeHtml.isWebUrl(null));
    }
}
