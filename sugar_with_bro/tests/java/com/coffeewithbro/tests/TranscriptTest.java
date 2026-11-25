package com.coffeewithbro.tests;

import com.coffeewithbro.coffee_with_bro.service.TranscriptStabilizerService;
import org.junit.jupiter.api.Test;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;

class TranscriptTest {
    private final TranscriptStabilizerService service = new TranscriptStabilizerService();

    private void commit(String session, String label) {
        assertTrue(service.processPrediction(session, label, 0.9).isEmpty());
        assertTrue(service.processPrediction(session, label, 0.9).isEmpty());
        assertEquals(Optional.of(label), service.processPrediction(session, label, 0.9));
    }

    @Test
    void commitsOnlyOnThirdConfidentFrame() {
        commit("one", "A");
    }

    @Test
    void suppressesDuplicateCommitsDuringSameStreak() {
        commit("one", "A");
        for (int i = 0; i < 20; i++) {
            assertTrue(service.processPrediction("one", "A", 0.99).isEmpty());
        }
    }

    @Test
    void acceptsConfidenceExactlyAtThreshold() {
        service.processPrediction("one", "A", 0.75);
        service.processPrediction("one", "A", 0.75);
        assertEquals(Optional.of("A"), service.processPrediction("one", "A", 0.75));
    }

    @Test
    void lowConfidenceDoesNotCreateSessionState() {
        assertTrue(service.processPrediction("one", "A", 0.7499).isEmpty());
        assertEquals(0, service.getActiveBufferCount());
    }

    @Test
    void nullInputsDoNotCreateSessionState() {
        assertTrue(service.processPrediction(null, "A", 0.99).isEmpty());
        assertTrue(service.processPrediction("one", null, 0.99).isEmpty());
        assertEquals(0, service.getActiveBufferCount());
    }

    @Test
    void labelSwitchStartsNewStreak() {
        service.processPrediction("one", "A", 0.9);
        service.processPrediction("one", "A", 0.9);
        commit("one", "B");
    }

    @Test
    void sessionsKeepIndependentStreaks() {
        service.processPrediction("one", "A", 0.9);
        service.processPrediction("two", "B", 0.9);
        service.processPrediction("one", "A", 0.9);
        assertTrue(service.processPrediction("two", "B", 0.9).isEmpty());
        assertEquals(Optional.of("A"), service.processPrediction("one", "A", 0.9));
        assertEquals(Optional.of("B"), service.processPrediction("two", "B", 0.9));
        assertEquals(2, service.getActiveBufferCount());
    }

    @Test
    void resetAllowsSameLabelToBeCommittedAgain() {
        commit("one", "A");
        service.resetSession("one");
        assertEquals(0, service.getActiveBufferCount());
        commit("one", "A");
    }

    @Test
    void resetDoesNotAffectOtherSessions() {
        service.processPrediction("one", "A", 0.9);
        service.processPrediction("two", "B", 0.9);
        service.resetSession("one");
        service.resetSession(null);
        service.resetSession("missing");
        assertEquals(1, service.getActiveBufferCount());
        service.processPrediction("two", "B", 0.9);
        assertEquals(Optional.of("B"), service.processPrediction("two", "B", 0.9));
    }

    @Test
    void labelsAreComparedWithoutCaseSensitivity() {
        service.processPrediction("one", "hello", 0.9);
        service.processPrediction("one", "HELLO", 0.9);
        assertEquals(Optional.of("Hello"), service.processPrediction("one", "Hello", 0.9));
    }

    @Test
    void returningToEarlierLabelCanCommitAgain() {
        commit("one", "A");
        commit("one", "B");
        commit("one", "A");
    }

    @Test
    void customThresholdAndFrameCountAreRespected() {
        var custom = new TranscriptStabilizerService(0.95, 2);
        assertTrue(custom.processPrediction("one", "A", 0.94).isEmpty());
        assertTrue(custom.processPrediction("one", "A", 0.95).isEmpty());
        assertEquals(Optional.of("A"), custom.processPrediction("one", "A", 0.95));
    }
}
