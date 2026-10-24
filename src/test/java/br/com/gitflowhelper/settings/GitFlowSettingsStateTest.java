package br.com.gitflowhelper.settings;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

public class GitFlowSettingsStateTest {

    @Test
    public void testVersionTagPrefixDefault() {
        GitFlowSettingsState state = new GitFlowSettingsState();
        assertEquals("", state.getVersionTagPrefix());
    }

    @Test
    public void testSetVersionTagPrefix() {
        GitFlowSettingsState state = new GitFlowSettingsState();
        state.setVersionTagPrefix("v");
        assertEquals("v", state.getVersionTagPrefix());
    }

    @Test
    public void testEqualsAndHashCode() {
        GitFlowSettingsState s1 = new GitFlowSettingsState();
        GitFlowSettingsState s2 = new GitFlowSettingsState();
        assertEquals(s1, s2);
        assertEquals(s1.hashCode(), s2.hashCode());

        s1.setVersionTagPrefix("v");
        assertNotEquals(s1, s2);

        s2.setVersionTagPrefix("v");
        assertEquals(s1, s2);
        assertEquals(s1.hashCode(), s2.hashCode());
    }

    @Test
    public void testToString() {
        GitFlowSettingsState state = new GitFlowSettingsState();
        state.setVersionTagPrefix("v");
        assertTrue(state.toString().contains("versionTagPrefix='v'"));
    }
}
