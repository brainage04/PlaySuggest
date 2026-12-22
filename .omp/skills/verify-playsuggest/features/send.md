# Send the typed command

A preview leaves the original command intact and other commands retain their own suggestions.

## Sub-features

- `submit` preserves the argument.
- `other` keeps unrelated completions separate.

## How to get to it (user POV)

Press Enter after the first Tab. Open chat again and submit `/playsuggest_echo bri`.

## Driving it with Fabric GameTest

Preconditions: Keep the launch session connected.

- **Submit.** Require `server received 'play bri'` in the PASS line.
- **Compare.** The echo list must contain only `bridge_server_echo`. Require `unrelated suggestions and command unchanged`.

## Gotchas

The echo command belongs to the offline fixture. A second Tab would exercise a different path.
