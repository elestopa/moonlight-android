package com.limelight.lunimbo.stats;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.util.Arrays;

public class ReportTest {
    private static final long DAY = 24L * 60 * 60 * 1000;

    @Test
    public void reportsGoNextToTheStats() {
        assertEquals("https://x.dev/v1/report", ReportSender.reportUrl("https://x.dev/v1/session"));
        assertEquals("https://x.dev/v1/report", ReportSender.reportUrl("https://x.dev/"));
    }

    @Test
    public void longReportsAreCutToTheLimit() {
        char[] c = new char[ReportSender.MAX_CHARS + 1];
        Arrays.fill(c, 'a');
        String cut = ReportSender.fit(new String(c));
        assertEquals(ReportSender.MAX_CHARS, cut.length());
        assertTrue(cut.endsWith("[cut]"));
        assertEquals("short", ReportSender.fit("short"));
    }

    @Test
    public void pcNamesAndAddressesAreRemoved() {
        assertEquals("<pc> is offline, <pc> too, in a pc",
                CrashLog.redact("Mi.PC (1) is offline, casa.duckdns.org too, in a pc",
                        Arrays.asList("mi.pc (1)", "casa.duckdns.org", "pc", null)));
    }

    @Test
    public void unresolvedHostsAreRemoved() {
        assertEquals("Unable to resolve host \"<host>\": No address",
                CrashLog.sanitize("Unable to resolve host \"casa.duckdns.org\": No address"));
    }

    @Test
    public void hostsThatDidNotAnswerAreRemoved() {
        assertEquals("java.net.ConnectException: Failed to connect to <host>/<ip>:8123",
                CrashLog.sanitize("java.net.ConnectException: Failed to connect to casa.duckdns.org/83.44.1.2:8123"));
        assertEquals("failed to connect to <host>/<ip> (port 80) after 5000ms",
                CrashLog.sanitize("failed to connect to router/192.168.1.1 (port 80) after 5000ms"));
        assertEquals("Could not connect to the server", CrashLog.sanitize("Could not connect to the server"));
    }

    @Test
    public void shortenedIpv6AddressesAreRemovedWhole() {
        assertEquals("from <ip> to <ip>", CrashLog.sanitize("from 2a02:9130:84a1::5 to fe80::1234:5678"));
        assertEquals("at Foo::bar 12:30:45", CrashLog.sanitize("at Foo::bar 12:30:45"));
    }

    @Test
    public void wakeAddressGivesItsPrivateParts() {
        assertEquals(Arrays.asList("https://ana:clave@casa.org:8123/api/webhook/abc", "/api/webhook/abc",
                        "ana:clave", "clave", "casa.org"),
                CrashLog.urlSecrets(" https://ana:clave@casa.org:8123/api/webhook/abc"));
        assertEquals(Arrays.asList("casa.org/wol", "casa.org"), CrashLog.urlSecrets("casa.org/wol"));
        assertTrue(CrashLog.urlSecrets("").isEmpty());
    }

    @Test
    public void asksOnlyAfterLongSessionsAndNotOften() {
        long now = 100 * DAY;
        assertTrue(DeviceReport.shouldAsk(false, 0, now, 600));
        assertFalse(DeviceReport.shouldAsk(false, 0, now, 599));
        assertFalse(DeviceReport.shouldAsk(true, 0, now, 600));
        assertFalse(DeviceReport.shouldAsk(false, now - 13 * DAY, now, 600));
        assertTrue(DeviceReport.shouldAsk(false, now - 14 * DAY, now, 600));
    }

    @Test
    public void afterABadSessionOnceAWeekAtMost() {
        assertTrue(DeviceReport.shouldAskAfterBad(false, 0, 100 * DAY));
        assertFalse(DeviceReport.shouldAskAfterBad(false, 95 * DAY, 100 * DAY));
        assertTrue(DeviceReport.shouldAskAfterBad(false, 93 * DAY, 100 * DAY));
        assertFalse(DeviceReport.shouldAskAfterBad(true, 0, 100 * DAY));
    }
}
