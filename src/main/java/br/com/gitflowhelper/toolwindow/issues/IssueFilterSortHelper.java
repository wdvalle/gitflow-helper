package br.com.gitflowhelper.toolwindow.issues;

import br.com.gitflow.tracker.GFTask;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.*;

/**
 * Pure filtering, state-collection, and sorting logic for the Issues tab.
 */
public final class IssueFilterSortHelper {

    public static final String ALL_STATES = "All States";

    public enum SortOrder {
        ID("ID"),
        UPDATED("Recently Updated"),
        STATE("State");

        private final String label;

        SortOrder(String label) {
            this.label = label;
        }

        public @NotNull String getLabel() {
            return label;
        }

        @Override
        public String toString() {
            return label;
        }
    }

    private IssueFilterSortHelper() {
    }

    /**
     * Collects all distinct, non-blank task states in case-insensitive alphabetical order,
     * prefixed by {@link #ALL_STATES}.
     */
    public static @NotNull List<String> collectDistinctStates(@Nullable List<GFTask> tasks) {
        List<String> result = new ArrayList<>();
        result.add(ALL_STATES);
        if (tasks == null || tasks.isEmpty()) {
            return result;
        }
        Map<String, String> uniqueByLower = new TreeMap<>(String.CASE_INSENSITIVE_ORDER);
        for (GFTask task : tasks) {
            if (task == null) continue;
            String state = safeTrim(task.getState());
            if (!state.isEmpty()) {
                uniqueByLower.putIfAbsent(state, state);
            }
        }
        result.addAll(uniqueByLower.values());
        return result;
    }

    /**
     * Filters and sorts {@code tasks} according to the free-text query, selected state filter, and sort order.
     */
    public static @NotNull List<GFTask> filterAndSort(
            @Nullable List<GFTask> tasks,
            @Nullable String query,
            @Nullable String stateFilter,
            @Nullable SortOrder sortOrder
    ) {
        if (tasks == null || tasks.isEmpty()) {
            return Collections.emptyList();
        }
        String normalizedQuery = safeTrim(query).toLowerCase(Locale.ROOT);
        String normalizedState = safeTrim(stateFilter);
        boolean filterByState = !normalizedState.isEmpty() && !ALL_STATES.equalsIgnoreCase(normalizedState);
        SortOrder effectiveSort = sortOrder != null ? sortOrder : SortOrder.ID;

        return tasks.stream()
                .filter(Objects::nonNull)
                .filter(task -> !filterByState || normalizedState.equalsIgnoreCase(safeTrim(task.getState())))
                .filter(task -> matchesQuery(task, normalizedQuery))
                .sorted(comparatorFor(effectiveSort))
                .toList();
    }

    private static boolean matchesQuery(@NotNull GFTask task, @NotNull String lowerQuery) {
        if (lowerQuery.isEmpty()) {
            return true;
        }
        return containsIgnoreCase(task.getPresentableId(), lowerQuery)
                || containsIgnoreCase(task.getSummary(), lowerQuery)
                || containsIgnoreCase(task.getState(), lowerQuery)
                || containsIgnoreCase(task.getAssignees(), lowerQuery);
    }

    private static boolean containsIgnoreCase(@Nullable String value, @NotNull String lowerQuery) {
        return value != null && value.toLowerCase(Locale.ROOT).contains(lowerQuery);
    }

    private static @NotNull Comparator<GFTask> comparatorFor(@NotNull SortOrder sortOrder) {
        Comparator<GFTask> byId = Comparator.comparing(
                t -> safeTrim(t.getPresentableId()),
                String.CASE_INSENSITIVE_ORDER
        );
        return switch (sortOrder) {
            case ID -> byId;
            case UPDATED -> Comparator.comparing(
                    IssueFilterSortHelper::effectiveDate,
                    Comparator.nullsLast(Comparator.reverseOrder())
            ).thenComparing(byId);
            case STATE -> Comparator.comparing(
                    (GFTask t) -> safeTrim(t.getState()),
                    String.CASE_INSENSITIVE_ORDER
            ).thenComparing(byId);
        };
    }

    private static @Nullable Date effectiveDate(@NotNull GFTask task) {
        Date updated = task.getUpdatedDate();
        return updated != null ? updated : task.getCreatedDate();
    }

    private static @NotNull String safeTrim(@Nullable String value) {
        return value == null ? "" : value.trim();
    }
}
