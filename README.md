# Zone Hunt v3 — Multiplayer prototype

This is an experimental development build, not a production-ready real-world game.

## Added in v3
- GameRelay real-time rooms and quick-match flow (public key embedded)
- GPS zone-presence gate for joining quick match (saved polygon; GPS accuracy must be <=35m)
- Live GPS player entities synced to room
- Host-validated **virtual** game action: target player entity, 30m virtual range limit, 1.2s cooldown, GPS accuracy/staleness checks, client anomaly flags, shared score
- Basic client anti-cheat warnings: poor accuracy, teleport jump, high/extreme speed
- OpenStreetMap Overpass hazard scan advisory for major roads, waterways, rail, industrial/construction/military/aeroway and school/hospital features within the zone bounding box
- Camera preview UI only; no real-person recognition/tracking/weapon-targeting

## Run
Open `www/index.html` from a secure HTTPS static host. GPS and camera APIs generally require HTTPS. SDK/map/hazard services require internet.

## Important limitations
- GameRelay is configured with a public key. Its free-plan/usage limits are not guaranteed here; check the service plan before real launch.
- Room quick-match does not guarantee the players are physically in the same zone unless they use the same saved polygon. The current presence check is client-side and can be bypassed.
- Host request validation is an MVP fairness layer, not a robust anti-cheat backend. GPS can be spoofed; the host's validation logic is not fully server-authoritative because room state and player entities are still client-managed.
- OSM/Overpass hazard results are bounding-box based, incomplete and advisory. They do not certify an area safe. Always physically verify and avoid roads, water, rail, buildings, crowds, private/restricted land and unsafe terrain.
- This build has no full AR anchoring, reliable camera-based hit tracking, real-person detection, or weapon-like aiming at people. Virtual actions only.
- No authentication, moderation/ban tooling, backend persistence, privacy retention controls, or production account system yet.
