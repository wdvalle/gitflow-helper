package br.com.gitflowhelper.util;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/**
 * Formats GitLab merge request push options ({@code -o merge_request.*}) from a user-entered
 * commit/MR message.
 * <p>
 * Git forbids literal newline characters inside {@code -o} push options. GitLab officially
 * supports the literal two-character escape sequence {@code \n} in
 * {@code merge_request.description} and converts it back into plain-text newlines, preserving
 * project merge-commit templates without injecting HTML {@code <br/>} tags.
 * </p>
 */
public final class GitLabMrOptionsFormatter {

    public record MrMetadata(@NotNull String title, @NotNull String description) {
    }

    private GitLabMrOptionsFormatter() {
    }

    /**
     * Splits {@code rawMessage} into a single-line title (first line) and an optional
     * multi-line plain-text description (remaining lines with leading/trailing blank lines trimmed).
     */
    public static @NotNull MrMetadata parseMessage(@Nullable String rawMessage) {
        if (rawMessage == null || rawMessage.isBlank()) {
            return new MrMetadata("", "");
        }
        String normalized = rawMessage.replace("\r\n", "\n").replace("\r", "\n");
        int newlineIdx = normalized.indexOf('\n');
        if (newlineIdx < 0) {
            return new MrMetadata(normalized.trim(), "");
        }

        String title = normalized.substring(0, newlineIdx).trim();
        String rawBody = normalized.substring(newlineIdx + 1);
        String description = trimBlankEdgeLines(rawBody);
        return new MrMetadata(title, description);
    }

    /**
     * Encodes plain-text newlines into the literal {@code \n} escape sequence accepted by
     * GitLab's {@code merge_request.description} push option.
     */
    public static @NotNull String escapeForPushOption(@Nullable String description) {
        if (description == null || description.isEmpty()) {
            return "";
        }
        return description
                .replace("\r\n", "\n")
                .replace("\r", "\n")
                .replace("\n", "\\n");
    }

    /**
     * Builds the {@code -o merge_request.*} CLI arguments for {@code git push}.
     */
    public static @NotNull List<String> buildPushOptions(@NotNull String targetBranch, @Nullable String rawMessage) {
        MrMetadata metadata = parseMessage(rawMessage);
        List<String> args = new ArrayList<>();
        args.add("-o");
        args.add("merge_request.create");
        args.add("-o");
        args.add("merge_request.target=" + targetBranch);

        if (!metadata.title().isEmpty()) {
            args.add("-o");
            args.add("merge_request.title=" + metadata.title());
        }
        if (!metadata.description().isEmpty()) {
            args.add("-o");
            args.add("merge_request.description=" + escapeForPushOption(metadata.description()));
        }
        return args;
    }

    private static @NotNull String trimBlankEdgeLines(@NotNull String text) {
        String[] lines = text.split("\n", -1);
        int start = 0;
        int end = lines.length - 1;
        while (start <= end && lines[start].isBlank()) {
            start++;
        }
        while (end >= start && lines[end].isBlank()) {
            end--;
        }
        if (start > end) {
            return "";
        }
        StringBuilder sb = new StringBuilder();
        for (int i = start; i <= end; i++) {
            if (i > start) {
                sb.append('\n');
            }
            sb.append(lines[i]);
        }
        return sb.toString();
    }
}
