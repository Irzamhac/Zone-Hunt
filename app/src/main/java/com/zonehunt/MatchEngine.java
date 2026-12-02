package com.zonehunt;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * Match rules in plain Java (no Android imports), so the logic can be tested on a computer.
 * Call tick() once per second and setHumanPosition() from GPS updates.
 */
public final class MatchEngine {
    public enum Phase { HIDING, LIVE, ENDED }

    public interface Listener { void onEvent(String text); }

    public static final int DEFAULT_MATCH_SEC = 600;
    public static final int DRAW = 2; // winner value when both sides fall together
    static final int HIDE_SEC = 50, GRACE_SEC = 30, MAX_TEAM = 4;
    static final double BASE_RADIUS_M = 150, FIRE_RANGE_M = 90;
    static final int SHRINK_STAGES = 5; // five announced closures, ending at the centre
    static final int[] ZONE_DAMAGE = {2, 3, 5, 8, 12};
    static final int HUMAN_HIT = 26, BOT_HIT = 18;        // damage per hit

    public static final class Player {
        final String name;
        final int team;
        final boolean bot;
        double x, y; // meters from zone center (x east, y north)
        int health = 100, kills, damageDealt, outsideSec;
        boolean alive = true;

        Player(String name, int team, boolean bot) {
            this.name = name;
            this.team = team;
            this.bot = bot;
        }
    }

    private final Listener listener;
    private final Random rnd = new Random();
    private final List<Player> players = new ArrayList<>();
    private final Player human;
    private final int matchSec;
    private Phase phase = Phase.HIDING;
    private int hideLeft = HIDE_SEC, elapsed, shrinkIndex, winner = -1;
    private double radius = BASE_RADIUS_M;
    private double initialRadius = BASE_RADIUS_M;
    private double botAggression = 0.10; // chance per second that a bot fires
    private double[][] originalPolygon;

    /** sizeA and sizeB are 1 to 4. Player 0 is the human on Team A. */
    public MatchEngine(int sizeA, int sizeB, int matchSec, Listener listener) {
        this.matchSec = matchSec;
        this.listener = listener;
        for (int i = 0; i < clamp(sizeA); i++) {
            players.add(new Player(i == 0 ? "You" : "A" + (i + 1), 0, i != 0));
        }
        for (int i = 0; i < clamp(sizeB); i++) {
            players.add(new Player("B" + (i + 1), 1, true));
        }
        human = players.get(0);
        for (Player p : players) {
            if (p.bot) placeInZone(p);
        }
    }

    private static int clamp(int n) {
        return Math.max(1, Math.min(MAX_TEAM, n));
    }

    public void setZoneRadius(double meters) {
        radius = Math.max(50, Math.min(2000, meters));
        initialRadius = radius;
        shrinkIndex = 0;
        // Re-place bots after radius changes so they spawn inside the selected zone.
        originalPolygon = null;
        for (Player p : players) if (p.bot) placeInZone(p);
    }

    public void setZonePolygon(double[][] vertices) {
        if (vertices == null || vertices.length < 3) return;
        originalPolygon = new double[vertices.length][2];
        double max = 0;
        for (int i=0;i<vertices.length;i++) {
            originalPolygon[i][0] = vertices[i][0];
            originalPolygon[i][1] = vertices[i][1];
            max = Math.max(max, Math.hypot(vertices[i][0], vertices[i][1]));
        }
        initialRadius = Math.max(50, max);
        radius = initialRadius;
        shrinkIndex = 0;
    }

    public void setHumanPosition(double x, double y) {
        human.x = x;
        human.y = y;
    }

    void setBotAggression(double chance) { // used by EngineCheck
        botAggression = chance;
    }

    /** Call once per second. */
    public void tick() {
        if (phase == Phase.ENDED) return;
        if (phase == Phase.HIDING) {
            if (--hideLeft <= 0) {
                phase = Phase.LIVE;
                say("Match started. Stay inside the zone.");
            }
            return;
        }
        elapsed++;
        moveBots();
        applyShrinks();
        for (Player p : new ArrayList<>(players)) {
            if (!p.alive) continue;
            if (outside(p)) {
                if (++p.outsideSec >= GRACE_SEC) eliminate(p, null, "out of zone");
            } else {
                p.outsideSec = 0;
            }
        }
        botsFire();
        checkWinner();
        if (phase == Phase.LIVE && elapsed >= matchSec) timeUp();
    }

    /** The human fires at the nearest enemy in range. Returns true if a shot hit. */
    public boolean fire() {
        if (phase != Phase.LIVE || !human.alive) { say("Weapon unavailable during hiding phase."); return false; }
        Player target = nearestEnemy(human, FIRE_RANGE_M);
        if (target == null) { say("SHOT FIRED — MISS. No target in range."); return false; }
        damage(target, HUMAN_HIT, human);
        checkWinner();
        return true;
    }

    private void applyShrinks() {
        while (shrinkIndex < SHRINK_STAGES && elapsed >= Math.max(1, (matchSec * (shrinkIndex + 1)) / SHRINK_STAGES)) {
            shrinkIndex++;
            double factor = Math.max(0.0, (SHRINK_STAGES - shrinkIndex) / (double) SHRINK_STAGES);
            radius = initialRadius * factor;
            say("ZONE " + shrinkIndex + "/5 CLOSING — safe radius " + Math.round(radius) + " m.");
            for (Player p : new ArrayList<>(players)) {
                if (p.alive && outside(p)) damage(p, ZONE_DAMAGE[shrinkIndex - 1], null);
            }
        }
    }

    private void damage(Player target, int amount, Player source) {
        if (!target.alive || phase == Phase.ENDED) return;
        target.health = Math.max(0, target.health - amount);
        if (source != null) source.damageDealt += amount;
        if (source == human) say("Hit " + target.name + " for " + amount + ".");
        if (target.health == 0) {
            eliminate(target, source, source == null ? "zone damage" : "shot by " + source.name);
        }
    }

    private void eliminate(Player p, Player killer, String cause) {
        p.alive = false;
        if (killer != null) killer.kills++;
        say(p.name + " eliminated: " + cause + ".");
    }

    private void moveBots() {
        for (Player p : players) {
            if (!p.alive || !p.bot) continue;
            p.x += (rnd.nextDouble() - 0.5) * 6;
            p.y += (rnd.nextDouble() - 0.5) * 6;
            double d = Math.hypot(p.x, p.y), limit = radius * 0.9;
            if (d > limit) {
                p.x *= limit / d;
                p.y *= limit / d;
            }
        }
    }

    private void botsFire() {
        for (Player p : players) {
            if (!p.alive || !p.bot || rnd.nextDouble() > botAggression) continue;
            Player target = nearestEnemy(p, FIRE_RANGE_M);
            if (target != null) damage(target, BOT_HIT, p);
        }
    }

    private void placeInZone(Player p) {
        double angle = rnd.nextDouble() * 2 * Math.PI;
        double r = radius * 0.9 * Math.sqrt(rnd.nextDouble());
        p.x = r * Math.cos(angle);
        p.y = r * Math.sin(angle);
    }

    private Player nearestEnemy(Player from, double range) {
        Player best = null;
        double bestDist = range;
        for (Player p : players) {
            if (!p.alive || p.team == from.team) continue;
            double d = Math.hypot(p.x - from.x, p.y - from.y);
            if (d <= bestDist) {
                best = p;
                bestDist = d;
            }
        }
        return best;
    }

    private boolean outside(Player p) {
        if (originalPolygon == null) return Math.hypot(p.x, p.y) > radius;
        if (radius <= 0.0) return Math.hypot(p.x, p.y) > 2.0;
        double factor = radius / initialRadius;
        boolean inside = false;
        for (int i=0,j=originalPolygon.length-1;i<originalPolygon.length;j=i++) {
            double xi=originalPolygon[i][0]*factor, yi=originalPolygon[i][1]*factor;
            double xj=originalPolygon[j][0]*factor, yj=originalPolygon[j][1]*factor;
            boolean crosses=((yi>p.y)!=(yj>p.y)) && (p.x < (xj-xi)*(p.y-yi)/((yj-yi)==0?1e-9:(yj-yi))+xi);
            if(crosses) inside=!inside;
        }
        return !inside;
    }

    /** A team wins when every player on the other team is eliminated. */
    private void checkWinner() {
        if (phase == Phase.ENDED) return;
        boolean aAlive = aliveOnTeam(0) > 0, bAlive = aliveOnTeam(1) > 0;
        if (aAlive && bAlive) return;
        winner = aAlive ? 0 : (bAlive ? 1 : DRAW);
        phase = Phase.ENDED;
        say(winner == DRAW ? "Draw: everyone was eliminated."
                : "Team " + (winner == 0 ? "A" : "B") + " wins as the last team standing.");
    }

    /** Timer ends with more than one team alive: most eliminations wins, then total damage. */
    private void timeUp() {
        int ka = teamKills(0), kb = teamKills(1);
        if (ka != kb) {
            winner = ka > kb ? 0 : 1;
        } else {
            int da = teamDamage(0), db = teamDamage(1);
            winner = da == db ? DRAW : (da > db ? 0 : 1);
        }
        phase = Phase.ENDED;
        say("Time is up. " + (winner == DRAW ? "Draw."
                : "Team " + (winner == 0 ? "A" : "B") + " wins on eliminations, then damage."));
    }

    public int aliveOnTeam(int team) {
        int n = 0;
        for (Player p : players) if (p.alive && p.team == team) n++;
        return n;
    }

    private int teamKills(int team) {
        int n = 0;
        for (Player p : players) if (p.team == team) n += p.kills;
        return n;
    }

    private int teamDamage(int team) {
        int n = 0;
        for (Player p : players) if (p.team == team) n += p.damageDealt;
        return n;
    }

    public Phase getPhase() { return phase; }
    public int getWinner() { return winner; }   // -1 while playing, 0 = Team A, 1 = Team B, DRAW
    public int getElapsed() { return elapsed; }
    public int getMatchSec() { return matchSec; }
    public int getHideLeft() { return hideLeft; }
    public double getRadius() { return radius; }
    public int getShrinkStage() { return shrinkIndex; }
    public int getSecondsToNextShrink() { return shrinkIndex >= SHRINK_STAGES ? 0 : Math.max(0, (matchSec * (shrinkIndex + 1)) / SHRINK_STAGES - elapsed); }
    public Player getHuman() { return human; }

    /** Seconds left to return to the zone, or -1 when inside. */
    public int getGraceLeft() {
        return human.alive && human.outsideSec > 0 ? Math.max(0, GRACE_SEC - human.outsideSec) : -1;
    }

    private void say(String text) {
        if (listener != null) listener.onEvent(text);
    }
}
