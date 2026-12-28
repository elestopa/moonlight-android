package com.limelight;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import static org.mockito.Mockito.mock;

import com.limelight.nvstream.http.ComputerDetails;
import com.limelight.nvstream.http.PairingManager;

import org.junit.Test;

import java.security.cert.X509Certificate;

public class TurnOnTest {
    private static ComputerDetails pc(ComputerDetails.State state) {
        ComputerDetails pc = new ComputerDetails();
        pc.state = state;
        pc.macAddress = "00:11:22:33:44:55";
        pc.serverCert = mock(X509Certificate.class);
        return pc;
    }

    @Test
    public void offeredOnlyIfItCanWork() {
        assertTrue(ShortcutTrampoline.canTurnOn(pc(ComputerDetails.State.OFFLINE)));
        assertTrue(ShortcutTrampoline.canTurnOn(pc(ComputerDetails.State.UNKNOWN)));
        assertFalse(ShortcutTrampoline.canTurnOn(pc(ComputerDetails.State.ONLINE)));
        ComputerDetails unpaired = pc(ComputerDetails.State.OFFLINE);
        unpaired.serverCert = null;
        assertFalse(ShortcutTrampoline.canTurnOn(unpaired));
        ComputerDetails noAddress = pc(ComputerDetails.State.OFFLINE);
        noAddress.macAddress = null;
        assertFalse(ShortcutTrampoline.canTurnOn(noAddress));
    }

    @Test
    public void waitsForAPcThatHasJustStarted() {
        ComputerDetails pc = pc(ComputerDetails.State.ONLINE);
        pc.pairState = PairingManager.PairState.NOT_PAIRED;
        assertTrue(ShortcutTrampoline.stillStarting(pc));
        pc.pairState = PairingManager.PairState.PAIRED;
        assertFalse(ShortcutTrampoline.stillStarting(pc));
    }
}
