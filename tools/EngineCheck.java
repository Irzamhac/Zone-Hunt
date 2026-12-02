package com.zonehunt;

/** Desktop check of the rules engine. Run with: javac ... && java com.zonehunt.EngineCheck */
public class EngineCheck {
    public static void main(String[] args) {
        // Zone damage: the human steps outside at each of the five closures (2:00, 4:00, 6:00, 8:00, 10:00).
        MatchEngine z = new MatchEngine(1, 1, 600, m -> {});
        z.setBotAggression(0);
        while (z.getPhase() != MatchEngine.Phase.ENDED) {
            int next = z.getElapsed() + 1;
            boolean shrinkNow = next == 120 || next == 240 || next == 360 || next == 480 || next == 600;
            z.setHumanPosition(shrinkNow ? 150 : 0, 0);
            z.tick();
        }
        System.out.println("Zone damage test: human health " + z.getHuman().health
                + " (expected 70 = 100 - 2 - 3 - 5 - 8 - 12)");

        // Random matches: every match must end with a valid winner.
        int[][] configs = {{1, 1}, {1, 2}, {2, 2}, {1, 4}, {3, 3}, {4, 4}};
        for (int[] c : configs) {
            int aWins = 0, bWins = 0, draws = 0, timeouts = 0, invalid = 0;
            for (int run = 0; run < 2000; run++) {
                MatchEngine e = new MatchEngine(c[0], c[1], 600, m -> {});
                int guard = 0;
                while (e.getPhase() != MatchEngine.Phase.ENDED && guard++ < 2000) {
                    e.setHumanPosition(0, 0);
                    e.fire();
                    e.tick();
                }
                int w = e.getWinner();
                if (w < 0) { invalid++; continue; }
                boolean timedOut = e.getElapsed() >= 600;
                if (timedOut) timeouts++;
                if (w == MatchEngine.DRAW) {
                    draws++;
                    if (!timedOut && e.aliveOnTeam(0) + e.aliveOnTeam(1) != 0) invalid++;
                } else {
                    if (w == 0) aWins++; else bWins++;
                    if (!timedOut && (e.aliveOnTeam(1 - w) != 0 || e.aliveOnTeam(w) == 0)) invalid++;
                }
            }
            System.out.printf("%dv%d  A wins %d  B wins %d  draws %d  timeouts %d  invalid %d%n",
                    c[0], c[1], aWins, bWins, draws, timeouts, invalid);
        }
    }
}
