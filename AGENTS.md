# HandyReader-rish — Repository Rules (`AGENTS.md`)

1. **No local Gradle builds:** Never run `./gradlew` (or Gradle tasks) locally. CI builds and verifies APKs on GitHub Actions.
2. **Strict file allowlists:** Only edit files explicitly permitted by the active task/plan. Never touch unrelated files.
3. **Isolate passes:** Keep audio/DSP, translation, theme, and UI layout passes strictly separate; do not combine visual redesigns with backend fixes.
4. **Protected UI/theme files:** Never alter `TtsPlayer.kt`, `Theme.kt`, `HomeScreen.kt`, `LibraryScreen.kt`, `ReaderSettings.kt`, or `ReaderUISettings.kt` unless explicitly approved.
5. **Audio thread safety:** Never call `Thread.sleep` on the Android Main Looper. Run volume fades/flushes off Main via `AudioSoftShutdown`, and keep all ExoPlayer/MediaSession calls strictly on the Main Looper.
6. **Secrets & keys:** Never commit API keys, tokens, signing configs, keystores, or local credentials. Always send Gemini keys via `x-goog-api-key` header (never query strings).
7. **TTS & cache discipline:** Bump version tags (e.g. `GeminiPcmPolish.POLISH_VERSION`) when changing audio DSP or prompt formats so stale caches never mask fixes. Never blindly mark unpolished chunks as polished.
8. **Pre-commit verification:** Always run `git status` and `git diff --stat` before committing to confirm zero unintended files or secrets are staged.
9. **Clean commits:** Use descriptive stage-prefixed commit messages and push directly to `main` only when explicitly requested.
