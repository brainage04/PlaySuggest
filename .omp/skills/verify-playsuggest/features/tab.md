# Merge queue suggestions

Tab shows local and server choices together.

## Sub-features

- `merge` keeps the server entry.
- `tooltip` pairs the code with a readable name.

## How to get to it (user POV)

Type `/play bri` in chat and press Tab once.

## Driving it with Fabric GameTest

Preconditions: Use the local server with automatic suggestions off.

- **Open.** Check the launch PNG for `bridge_server` and `duels_bridge_duel` together.
- **Read.** Require `duels_bridge_duel (The Bridge Duel)` and `server suggestion retained` in the PASS line.

## Gotchas

The selected server row hides the other tooltip. The client checks its text, not hover placement.
