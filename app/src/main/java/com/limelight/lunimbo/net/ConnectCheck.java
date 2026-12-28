package com.limelight.lunimbo.net;

import java.util.List;

/**
 * Why a PC can't be reached, from what each of its addresses answers.
 * No Android calls, so it can be unit tested.
 */
final class ConnectCheck {
    private ConnectCheck() {}

    enum Answer {
        /** Apollo or Sunshine is listening. */
        OPEN,
        /** Something is on at that address, but nothing listens on that port. */
        REFUSED,
        SILENT,
        /** The name leads to no address. */
        NO_NAME
    }

    /** One address of the PC. */
    static final class Target {
        final Answer answer;
        /** A home address, like 192.168.x.x. */
        final boolean home;
        /** This device has an address in that same network. */
        final boolean sameNetwork;

        Target(Answer answer, boolean home, boolean sameNetwork) {
            this.answer = answer;
            this.home = home;
            this.sameNetwork = sameNetwork;
        }
    }

    enum Verdict {
        /** This device has no network at all. */
        NO_NETWORK,
        /** There is no PC to ask yet. */
        NO_PC,
        /** It does answer: what fails comes later. */
        ANSWERS,
        /** The PC is on, without Apollo. */
        REFUSED,
        /** Same network, no answer: off, asleep, another address or the firewall. */
        SILENT,
        OTHER_NETWORK,
        NO_NAME,
        /** Only known by an Internet or VPN address, and it doesn't answer. */
        AWAY
    }

    static Verdict verdict(boolean online, boolean vpn, List<Target> targets) {
        if (!online) {
            return Verdict.NO_NETWORK;
        }
        if (targets.isEmpty()) {
            return Verdict.NO_PC;
        }
        boolean refused = false, home = false, sameNetwork = false, named = false;
        for (Target t : targets) {
            if (t.answer == Answer.OPEN) {
                return Verdict.ANSWERS;
            }
            named |= t.answer != Answer.NO_NAME;
            // On an Internet address it's the router that refuses, and says nothing about the PC
            refused |= t.home && t.answer == Answer.REFUSED;
            home |= t.home;
            sameNetwork |= t.home && t.sameNetwork;
        }
        if (!named) {
            return Verdict.NO_NAME;
        }
        if (refused) {
            return Verdict.REFUSED;
        }
        if (home) {
            // A VPN can lead to the home network without an address in it
            return sameNetwork || vpn ? Verdict.SILENT : Verdict.OTHER_NETWORK;
        }
        return Verdict.AWAY;
    }
}
