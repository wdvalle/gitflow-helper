package br.com.gitflowhelper;

import br.com.gitflowhelper.actions.HotfixFinishAction;
import com.intellij.openapi.project.Project;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

public class HotfixFinishActionTest {

    static class TestableHotfixFinishAction extends HotfixFinishAction {
        private String prefix;
        private String hotfixPrefix = "hotfix/";

        public TestableHotfixFinishAction(String prefix) {
            this.prefix = prefix;
        }

        public TestableHotfixFinishAction(String prefix, String hotfixPrefix) {
            this.prefix = prefix;
            this.hotfixPrefix = hotfixPrefix;
        }

        @Override
        public String getVersionTagPrefix(Project project) {
            return prefix;
        }

        @Override
        public String getHotfixPrefix(Project project) {
            return hotfixPrefix;
        }
    }

    @Test
    public void testGetTagNameWithoutPrefix() {
        TestableHotfixFinishAction action = new TestableHotfixFinishAction("");
        assertEquals("1.0.1", action.getTagName(null, "hotfix/1.0.1"));

        TestableHotfixFinishAction actionNull = new TestableHotfixFinishAction(null);
        assertEquals("1.0.1", actionNull.getTagName(null, "hotfix/1.0.1"));

        TestableHotfixFinishAction actionBlank = new TestableHotfixFinishAction("   ");
        assertEquals("1.0.1", actionBlank.getTagName(null, "hotfix/1.0.1"));
    }

    @Test
    public void testGetTagNameWithPrefix() {
        TestableHotfixFinishAction action = new TestableHotfixFinishAction("v");
        assertEquals("v1.0.1", action.getTagName(null, "hotfix/1.0.1"));

        TestableHotfixFinishAction actionWithSpaces = new TestableHotfixFinishAction("  v  ");
        assertEquals("v1.0.1", actionWithSpaces.getTagName(null, "hotfix/1.0.1"));

        TestableHotfixFinishAction actionCustom = new TestableHotfixFinishAction("hf-");
        assertEquals("hf-1.0.1", actionCustom.getTagName(null, "hotfix/1.0.1"));
    }

    @Test
    public void testGetTagNameCustomHotfixPrefix() {
        TestableHotfixFinishAction action = new TestableHotfixFinishAction("v", "fix/");
        assertEquals("v1.0.1", action.getTagName(null, "fix/1.0.1"));
    }

    @Test
    public void testGetTagNameBranchWithoutPrefix() {
        TestableHotfixFinishAction action = new TestableHotfixFinishAction("v");
        assertEquals("v1.0.1", action.getTagName(null, "1.0.1"));
    }

    @Test
    public void testGetTagNameWithNullBranch() {
        TestableHotfixFinishAction action = new TestableHotfixFinishAction("v");
        assertEquals("", action.getTagName(null, null));
    }
}
