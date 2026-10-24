package br.com.gitflowhelper;

import br.com.gitflowhelper.actions.ReleaseFinishAction;
import com.intellij.openapi.project.Project;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

public class ReleaseFinishActionTest {

    static class TestableReleaseFinishAction extends ReleaseFinishAction {
        private String prefix;

        public TestableReleaseFinishAction(String prefix) {
            this.prefix = prefix;
        }

        @Override
        public String getVersionTagPrefix(Project project) {
            return prefix;
        }
    }

    @Test
    public void testGetTagNameWithoutPrefix() {
        TestableReleaseFinishAction action = new TestableReleaseFinishAction("");
        assertEquals("1.0.0", action.getTagName(null, "release/1.0.0"));

        TestableReleaseFinishAction actionNull = new TestableReleaseFinishAction(null);
        assertEquals("1.0.0", actionNull.getTagName(null, "release/1.0.0"));

        TestableReleaseFinishAction actionBlank = new TestableReleaseFinishAction("   ");
        assertEquals("1.0.0", actionBlank.getTagName(null, "release/1.0.0"));
    }

    @Test
    public void testGetTagNameWithPrefix() {
        TestableReleaseFinishAction action = new TestableReleaseFinishAction("v");
        assertEquals("v1.0.0", action.getTagName(null, "release/1.0.0"));

        TestableReleaseFinishAction actionWithSpaces = new TestableReleaseFinishAction("  v  ");
        assertEquals("v1.0.0", actionWithSpaces.getTagName(null, "release/1.0.0"));

        TestableReleaseFinishAction actionCustom = new TestableReleaseFinishAction("rel-");
        assertEquals("rel-2.1.0", actionCustom.getTagName(null, "release/2.1.0"));
    }

    @Test
    public void testGetTagNameBranchWithoutSlash() {
        TestableReleaseFinishAction action = new TestableReleaseFinishAction("v");
        assertEquals("v1.0.0", action.getTagName(null, "1.0.0"));

        TestableReleaseFinishAction actionNoPrefix = new TestableReleaseFinishAction("");
        assertEquals("1.0.0", actionNoPrefix.getTagName(null, "1.0.0"));
    }

    @Test
    public void testGetTagNameWithNullBranch() {
        TestableReleaseFinishAction action = new TestableReleaseFinishAction("v");
        assertEquals("", action.getTagName(null, null));
    }
}
