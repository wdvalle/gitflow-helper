package br.com.gitflowhelper.util;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

public class GitLabMrOptionsFormatterTest {

    @Test
    public void parsesMultilineMessageWithoutHtmlBreakTags() {
        String input = "My fancy title\n\nMy fancy description\nSome more description";

        GitLabMrOptionsFormatter.MrMetadata metadata = GitLabMrOptionsFormatter.parseMessage(input);
        assertEquals("My fancy title", metadata.title());
        assertEquals("My fancy description\nSome more description", metadata.description());

        List<String> args = GitLabMrOptionsFormatter.buildPushOptions("develop", input);
        assertEquals(List.of(
                "-o", "merge_request.create",
                "-o", "merge_request.target=develop",
                "-o", "merge_request.title=My fancy title",
                "-o", "merge_request.description=My fancy description\\nSome more description"
        ), args);

        for (String arg : args) {
            assertFalse(arg.contains("<br"), "Push options must never contain HTML <br> tags: " + arg);
            assertFalse(arg.contains("\n") || arg.contains("\r"), "Push options must never contain raw newlines: " + arg);
        }
    }

    @Test
    public void handlesSingleLineMessageWithoutThrowing() {
        String input = "Merge branch 'feature/login' into develop";

        GitLabMrOptionsFormatter.MrMetadata metadata = GitLabMrOptionsFormatter.parseMessage(input);
        assertEquals("Merge branch 'feature/login' into develop", metadata.title());
        assertEquals("", metadata.description());

        List<String> args = GitLabMrOptionsFormatter.buildPushOptions("develop", input);
        assertEquals(List.of(
                "-o", "merge_request.create",
                "-o", "merge_request.target=develop",
                "-o", "merge_request.title=Merge branch 'feature/login' into develop"
        ), args);
    }

    @Test
    public void normalizesWindowsLineEndingsAndTrimsBlankEdgeLines() {
        String input = "Title\r\n\r\n  \r\nParagraph 1\r\n\r\nParagraph 2\r\n\r\n";

        GitLabMrOptionsFormatter.MrMetadata metadata = GitLabMrOptionsFormatter.parseMessage(input);
        assertEquals("Title", metadata.title());
        assertEquals("Paragraph 1\n\nParagraph 2", metadata.description());

        String escaped = GitLabMrOptionsFormatter.escapeForPushOption(metadata.description());
        assertEquals("Paragraph 1\\n\\nParagraph 2", escaped);
    }

    @Test
    public void handlesNullOrBlankMessageSafely() {
        assertEquals(new GitLabMrOptionsFormatter.MrMetadata("", ""), GitLabMrOptionsFormatter.parseMessage(null));
        assertEquals(new GitLabMrOptionsFormatter.MrMetadata("", ""), GitLabMrOptionsFormatter.parseMessage("   \n  "));

        List<String> args = GitLabMrOptionsFormatter.buildPushOptions("main", "   ");
        assertEquals(List.of(
                "-o", "merge_request.create",
                "-o", "merge_request.target=main"
        ), args);
    }
}
