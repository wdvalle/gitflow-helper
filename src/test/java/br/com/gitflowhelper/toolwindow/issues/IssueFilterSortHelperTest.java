package br.com.gitflowhelper.toolwindow.issues;

import br.com.gitflow.tracker.GFTask;
import org.junit.jupiter.api.Test;

import java.util.Date;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

public class IssueFilterSortHelperTest {

    private static class FakeGFTask extends GFTask {
        private final String presentableId;
        private final String summary;
        private final String state;
        private final String assignees;
        private final Date updated;

        FakeGFTask(String presentableId, String summary, String state, String assignees, Date updated) {
            super(null);
            this.presentableId = presentableId;
            this.summary = summary;
            this.state = state;
            this.assignees = assignees;
            this.updated = updated;
        }

        @Override
        public String getPresentableId() {
            return presentableId;
        }

        @Override
        public String getSummary() {
            return summary;
        }

        @Override
        public String getState() {
            return state;
        }

        @Override
        public String getAssignees() {
            return assignees;
        }

        @Override
        public Date getUpdatedDate() {
            return updated;
        }
    }

    @Test
    public void collectsDistinctStatesSortedWithAllPrefix() {
        List<GFTask> tasks = List.of(
                new FakeGFTask("PROJ-1", "A", "Open", "walter", null),
                new FakeGFTask("PROJ-2", "B", "In Progress", "ana", null),
                new FakeGFTask("PROJ-3", "C", "open", "", null),
                new FakeGFTask("PROJ-4", "D", "", "", null)
        );

        List<String> states = IssueFilterSortHelper.collectDistinctStates(tasks);
        assertEquals(List.of(IssueFilterSortHelper.ALL_STATES, "In Progress", "Open"), states);
    }

    @Test
    public void filtersByQueryAcrossIdSummaryAssigneeAndState() {
        List<GFTask> tasks = List.of(
                new FakeGFTask("PROJ-10", "OAuth login flow", "In Progress", "walter", new Date(1000)),
                new FakeGFTask("PROJ-2", "Fix webhook timeout", "Open", "ana", new Date(3000)),
                new FakeGFTask("PROJ-3", "Refactor token cache", "Closed", "carlos", new Date(2000))
        );

        assertEquals(1, IssueFilterSortHelper.filterAndSort(tasks, "PROJ-10", null, null).size());
        assertEquals(1, IssueFilterSortHelper.filterAndSort(tasks, "webhook", null, null).size());
        assertEquals(1, IssueFilterSortHelper.filterAndSort(tasks, "carlos", null, null).size());
        assertEquals(1, IssueFilterSortHelper.filterAndSort(tasks, "in progress", null, null).size());
    }

    @Test
    public void filtersByStateCombinedWithQuery() {
        List<GFTask> tasks = List.of(
                new FakeGFTask("PROJ-1", "Login page", "Open", "walter", null),
                new FakeGFTask("PROJ-2", "Login API", "In Progress", "walter", null)
        );

        List<GFTask> filtered = IssueFilterSortHelper.filterAndSort(
                tasks, "login", "In Progress", IssueFilterSortHelper.SortOrder.ID);
        assertEquals(1, filtered.size());
        assertEquals("PROJ-2", filtered.get(0).getPresentableId());
    }

    @Test
    public void sortsByIdUpdatedAndStateHandlingNullDates() {
        List<GFTask> tasks = List.of(
                new FakeGFTask("PROJ-3", "Oldest", "Open", "", new Date(1000)),
                new FakeGFTask("PROJ-1", "Newest", "Closed", "", new Date(5000)),
                new FakeGFTask("PROJ-2", "No Date", "In Progress", "", null)
        );

        List<GFTask> byId = IssueFilterSortHelper.filterAndSort(tasks, "", null, IssueFilterSortHelper.SortOrder.ID);
        assertEquals(List.of("PROJ-1", "PROJ-2", "PROJ-3"),
                byId.stream().map(GFTask::getPresentableId).toList());

        List<GFTask> byUpdated = IssueFilterSortHelper.filterAndSort(tasks, "", null, IssueFilterSortHelper.SortOrder.UPDATED);
        assertEquals(List.of("PROJ-1", "PROJ-3", "PROJ-2"),
                byUpdated.stream().map(GFTask::getPresentableId).toList());

        List<GFTask> byState = IssueFilterSortHelper.filterAndSort(tasks, "", null, IssueFilterSortHelper.SortOrder.STATE);
        assertEquals(List.of("PROJ-1", "PROJ-2", "PROJ-3"),
                byState.stream().map(GFTask::getPresentableId).toList());
    }
}
