---
name: verify-playsuggest
description: Verify PlaySuggest chat completions, command delivery and custom queue names on localhost with a Fabric client.
---

# Verify PlaySuggest

## Doctor

Read `skill://verify-playsuggest/features/README.md`. Run `test -x ./gradlew && test ! -e chat-proof && nomad-heavy --status` in a fresh checkout. Require a ready node that fits the 12G chat-completion gate. Repeat after any failure.

## Launch

```bash
proof=~/agent-work/PlaySuggest/verify/chat/$(date +%s)
mkdir -p "$proof"
nomad-heavy --mem 12G --checkout "$PWD" --fetch chat-proof --cleanup -- bash -ec '
  mkdir chat-proof
  ./gradlew --no-daemon --console=plain :fabric:runProductionClientGameTest
  cp fabric/build/run/clientGameTest/screenshots/*_playsuggest-play-bri.png chat-proof/
' > "$proof/run.log" 2>&1
```

## Drive

Wait for `joined the game`. The batch types `/play bri`, `/playsuggest_echo bri` and `/play custom` on one connection. It opens chat directly and types characters through client input (`PlaySuggestGameTest.java:172-175`).

## Evidence

Check the screenshot path against the current run. The reference job copied `0000_playsuggest-play-bri.png` from `clientGameTest` even though the task name contains `Production`.

Require exit zero, `PlaySuggest GameTest PASS: configured localhost` and `BUILD SUCCESSFUL`. Compare the PASS line with each recipe. Open the numbered PNG to check the merged list. The image shows the preview, not the text the server received.

## Cleanup

Move `chat-proof` into `"$proof"` after fetch. The client disconnects and restores its config (`PlaySuggestGameTest.java:115-128`). Discard the disposable checkout after Nomad cleanup. Confirm the log and PNG still open under `"$proof"`.
