# Scrollback Buffer — Design and API

Purpose: describe the immutable ScrollbackBuffer model and the `getDisplayLines` rendering helper used by `ScrollPane` widgets.

## Core types

- `Span(text: String, style: Style)` — a contiguous styled segment
- `Line(spans: Seq[Span])` — a logical line composed of spans
- `ScrollbackBuffer(lines: Vector[Line])` — immutable container of logical lines

## Append semantics

- `append(text: String)` splits on `\n` and preserves trailing empty lines:
  - `"a\n"` -> two logical lines: `"a"` and `""`
- `append(line: Line)` will also split any spans containing `\n` into multiple `Line`s
- These rules make invalid states (lines containing newlines) impossible; callers cannot accidentally introduce embedded `\n` in logical lines.

## getDisplayLines

Signature:
```scala
def getDisplayLines(
  viewportWidth: Int,
  startDisplayLine: Int,
  maxDisplayLines: Int,
  wrapBehavior: WrapBehavior
): Vector[Line]
```

Behavior:
- Pure function: output depends only on `buffer + viewportWidth + wrapBehavior + startDisplayLine + maxDisplayLines`.
- Iterates logical lines, splits spans to fit `viewportWidth` (accounting for character width), and builds output `Line` objects representing *display* lines.
- Wrapped continuation lines may have the prefix prepended if `WrapBehavior.PrefixedWrap` is used.
- `startDisplayLine` and return vector operate in *display-line* coordinates (not logical lines).

Notes:
- For PoC, wraps are recalculated on each render (no caching).
- Multi-byte characters and combining sequences should be considered when computing visible widths.

## Example (conceptual)

Given a single logical line of length 200 and `viewportWidth = 80` with `WrapBehavior.Wrap`:
- `getDisplayLines(..., startDisplayLine = 0, maxDisplayLines = 10, Wrap)` returns first 3 display `Line`s (each up to 80 cols) and the caller uses them for rendering.

## Scroll semantics

- `BufferState` stores `scrollPositions: Map[String, Int]` as display-line offsets.
- Scrolling increments/decrements this display-line index; renderer requests `getDisplayLines` with that offset.

## Implementation guidance

- Implement splitting spans by width; preserve styles across splits.
- Do not mutate original `Line` / `Span` values; create new `Line`s for display lines.
- Keep the function pure to simplify reasoning and testing.

---

If you'd like, I can include a small reference implementation snippet (pure Scala) to guide the PoC work.
