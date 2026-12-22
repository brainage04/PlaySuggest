# Add a custom queue

A configured code appears with its own name.

## Sub-features

- `local` loads a custom entry on connection.

## How to get to it (user POV)

Run `/playsuggest config queues set custom_local Custom Local Queue`, or add it under `queues` in `config/playsuggest.json` before joining localhost.

## Driving it with Fabric GameTest

Preconditions: Use the config that Launch writes before connection.

- **Search.** The batch types `/play custom` and checks `custom_local` with tooltip `Custom Local Queue`. Require `config entry present` before accepting the run.

## Gotchas

The batch presses Escape. It verifies the suggestion, not whether a server accepts that queue.
