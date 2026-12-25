package com.arzh.atomicforge;
import com.arzh.atomicforge.machine.ProcessingLogic;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
class Phase51LogicTest {
    @Test void ringGate() {
        assertTrue(ProcessingLogic.ringAllows(7, 7));
        assertFalse(ProcessingLogic.ringAllows(7, 11));
        assertFalse(ProcessingLogic.ringAllows(7, 16));
        assertTrue(ProcessingLogic.ringAllows(11, 7));
        assertTrue(ProcessingLogic.ringAllows(11, 11));
        assertFalse(ProcessingLogic.ringAllows(11, 16));
        assertTrue(ProcessingLogic.ringAllows(16, 7));
        assertTrue(ProcessingLogic.ringAllows(16, 11));
        assertTrue(ProcessingLogic.ringAllows(16, 16));
        assertFalse(ProcessingLogic.ringAllows(0, 7));
    }
    @Test void ringTooSmallStatus() {
        assertEquals("Unavailable: Ring Too Narrow",
            ProcessingLogic.Detail.RING_TOO_SMALL.label);
        assertEquals(ProcessingLogic.Detail.RING_TOO_SMALL,
            ProcessingLogic.Detail.byCode(
                ProcessingLogic.Detail.RING_TOO_SMALL.ordinal()));
    }
}
