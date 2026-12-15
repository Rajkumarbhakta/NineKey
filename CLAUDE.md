# NineKey — rules for Claude

NineKey is a fork of J2ME Loader (Apache 2.0) with a new Material 3 Expressive UI. These rules apply to every session.

1. **Plan:** follow `docs/NineKey — Product Plan.md` (features, guardrails, architecture, roadmap).
2. **UI design:** follow `docs/NineKey app design.html` (large bundled page — read in parts or search it, never whole).
3. **Android skills:** always load and use the relevant Android skills for Android work (e.g. material-3-expressive, navigation-3, adaptive, edge-to-edge, testing-setup, jetpack-compose-performance, android-cli).
4. **Chat history:** read `docs/chat_history.md` before starting work in a new chat.
5. **Chat history:** always add a dated entry to `docs/chat_history.md` with what was discussed, decided and done.
6. **Decisions:** always ask Rajkumar about doubts and decisions; don't decide on his behalf when the plan or design doesn't settle it.

## Guardrails from the plan (never break)
- No game distribution, download links or "free games" wording.
- Keep Apache 2.0 notices; credit "Based on J2ME Loader by Nikita Shakarun" (and JL-Mod for ported code).
- No "Java", "J2ME", "Nokia" or "T9" in the name, icon or store listing.
- Keep the emulator core untouched; new UI talks to the core only through the bridge.
