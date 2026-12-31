package com.limelight.lunimbo.net;

import static com.limelight.lunimbo.net.ConnectCheck.Answer.NO_NAME;
import static com.limelight.lunimbo.net.ConnectCheck.Answer.OPEN;
import static com.limelight.lunimbo.net.ConnectCheck.Answer.REFUSED;
import static com.limelight.lunimbo.net.ConnectCheck.Answer.SILENT;
import static org.junit.Assert.assertEquals;

import com.limelight.lunimbo.net.ConnectCheck.Answer;
import com.limelight.lunimbo.net.ConnectCheck.Target;
import com.limelight.lunimbo.net.ConnectCheck.Verdict;

import org.junit.Test;

import java.util.Arrays;

public class ConnectCheckTest {
    private static Target home(Answer a) {
        return new Target(a, true, true);
    }

    private static Target otherHome(Answer a) {
        return new Target(a, true, false);
    }

    private static Target internet(Answer a) {
        return new Target(a, false, false);
    }

    private static Verdict of(Target... targets) {
        return ConnectCheck.verdict(true, false, Arrays.asList(targets));
    }

    @Test
    public void theNetworkOfTheDeviceComesFirst() {
        assertEquals(Verdict.NO_NETWORK, ConnectCheck.verdict(false, false, Arrays.asList(home(SILENT))));
        assertEquals(Verdict.NO_PC, of());
    }

    @Test
    public void oneAddressThatAnswersIsEnough() {
        assertEquals(Verdict.ANSWERS, of(home(SILENT), internet(OPEN)));
        assertEquals(Verdict.ANSWERS, of(home(REFUSED), home(OPEN)));
    }

    @Test
    public void refusedOnlyCountsAtHome() {
        assertEquals(Verdict.REFUSED, of(internet(SILENT), home(REFUSED)));
        // That is the router
        assertEquals(Verdict.SILENT, of(home(SILENT), internet(REFUSED)));
        assertEquals(Verdict.AWAY, of(internet(REFUSED)));
    }

    @Test
    public void silenceDependsOnWhereTheDeviceIs() {
        assertEquals(Verdict.SILENT, of(home(SILENT), internet(SILENT)));
        assertEquals(Verdict.OTHER_NETWORK, of(otherHome(SILENT), internet(SILENT)));
        assertEquals(Verdict.AWAY, of(internet(SILENT)));
        // A VPN may lead there without an address in that network
        assertEquals(Verdict.SILENT, ConnectCheck.verdict(true, true, Arrays.asList(otherHome(SILENT))));
    }

    @Test
    public void aWrongNameOnlyMattersIfThereIsNothingElse() {
        assertEquals(Verdict.NO_NAME, of(internet(NO_NAME)));
        assertEquals(Verdict.SILENT, of(internet(NO_NAME), home(SILENT)));
    }
}
