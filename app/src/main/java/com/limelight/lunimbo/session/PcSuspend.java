package com.limelight.lunimbo.session;

import android.app.AlertDialog;
import android.content.Context;

import com.limelight.Game;
import com.limelight.R;
import com.limelight.lunimbo.ui.TvFocus;

import java.text.Normalizer;
import java.util.List;
import java.util.Locale;

/**
 * "Close the game and suspend the PC". The PC only runs what its owner wrote in Apollo's server
 * commands, so this looks for one named like that, and explains how to add it if there is none.
 */
public final class PcSuspend {
    private PcSuspend() {}

    private static final String[] NAMES = {"suspend", "suspens", "sleep", "dormir", "hibern"};

    /** Position of the command that suspends the PC, or -1. By the start of its name, so "Don't sleep" isn't one. */
    static int commandIndex(List<String> commands) {
        if (commands == null) {
            return -1;
        }
        for (int i = 0; i < commands.size(); i++) {
            String name = commands.get(i);
            if (name == null) {
                continue;
            }
            name = Normalizer.normalize(name, Normalizer.Form.NFD).replaceAll("\\p{M}", "")
                    .trim().toLowerCase(Locale.ROOT);
            for (String start : NAMES) {
                if (name.startsWith(start)) {
                    return i;
                }
            }
        }
        return -1;
    }

    /** Always asks first: whatever isn't saved in the game is lost. */
    public static void show(Game game, Context dialogContext) {
        List<String> commands = game.getServerCmds();
        int index = commandIndex(commands);
        AlertDialog.Builder b = new AlertDialog.Builder(dialogContext).setTitle(R.string.pc_suspend_title);
        if (index >= 0) {
            b.setMessage(game.getString(R.string.pc_suspend_confirm, commands.get(index)))
                    .setPositiveButton(R.string.yes, (d, w) -> game.quitAndRunServerCmd(index))
                    .setNegativeButton(R.string.no, null);
        } else {
            b.setMessage(R.string.pc_suspend_how).setPositiveButton(R.string.diagnosis_close, null);
        }
        TvFocus.style(b.show());
    }
}
