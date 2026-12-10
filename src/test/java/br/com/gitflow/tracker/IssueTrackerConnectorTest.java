package br.com.gitflow.tracker;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

public class IssueTrackerConnectorTest {

    @Test
    public void normalIdsAreUnchanged() {
        assertEquals("ABC-123", IssueTrackerConnector.encodePathSegment("ABC-123"));
        assertEquals("42", IssueTrackerConnector.encodePathSegment("42"));
    }

    @Test
    public void specialCharactersAreEncoded() {
        assertEquals("..%2Fadmin", IssueTrackerConnector.encodePathSegment("../admin"));
        assertEquals("a%20b%3Fc%3Dd", IssueTrackerConnector.encodePathSegment("a b?c=d"));
        assertEquals("", IssueTrackerConnector.encodePathSegment(null));
    }
}
