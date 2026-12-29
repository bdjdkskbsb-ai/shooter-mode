# Protected preparation → native local settings: acceptance matrix

Baseline: 5805e09379491d031febb46e403ae21590ce2798 (integration/alpha136-candidate, Net 49).
This is a client-only draft; no protocol, economy, lobby or persistence code is changed.
The acceptance matrix below is **pending real Forge 1.20.1 / Java 17 gameplay**.
No game build or in-game result is asserted by this document.

1. Start in actual protected post-return preparation. Esc must cancel a held item,
   focused edit, confirmation and incomplete basket/kit before allowing pause
   (existing behavior); verify each from the stock screen. Fresh setup and
   ordinary gameplay Esc behavior must remain unchanged.
2. On the resulting protected pause, open Options. Verify its ordinary display,
   sounds, controls, language, accessibility and resource-pack submenus open;
   close with Done and Esc, including nested screens and GUI scale changes.
   Root Options must not expose difficulty cycling/lock in an integrated world.
   No arbitrary callback from the original PauseScreen is reused except native quit.
3. Change a harmless local setting (e.g. sound volume), go back, and ensure the
   same pause returns with no automatic recovery-resume request. Repeat.
   Explicit Return to preparation should send one existing recovery request,
   await a fresh quote and reopen the protected shop. Compare balance, stock,
   slots/counts/NBT and preparation status before/after.
4. While waiting for the existing recovery response, Options is disabled.
   With a timeout, late or mismatched response, and fresh-quote retry, ensure
   the previous preparation quote is never reused. Unsolicited prompts/classes
   received during nested settings must not issue recovery automatically or
   replace the settings screen.
5. On a preparation cancel, invalid owner/session, game-mode change, death or
   disconnect while settings are open, verify old pause cannot resume and no
   stale guard affects a new session. A child that returns to no screen while
   the same protected owner is active must return to the guarded pause.
6. Native quit from the guarded pause: expected menu/disconnect; existing report
   draft guard must remain. Compare persistent preparation/equipment/cash
   after reconnect/restart; no changes other than ordinary local settings.
7. On the exact draft JAR, run single-player and LAN/dedicated connected client
   tests, including a second player keeping preparation and lobby unchanged.
   Record real screenshots/clean logs, SHA-256, base/head and untested profiles.
