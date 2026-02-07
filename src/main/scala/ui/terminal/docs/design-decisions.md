# nblesses — Design Decisions

This document captures concrete design choices made during the PRD & discussion phase. It is actionable guidance for the PoC implementation.

## 1) Scrollback & Wrapping

- Newlines are always split when appending text. `append(String)` splits on `\n` and preserves trailing empty lines (i.e. `"a\n"` -> `["a", ""]`).
- Wrapping is a view concern, not a model concern. The buffer stores logical lines; rendering computes wrapped display lines on each render.
- Public rendering helper:

  ```scala
  def getDisplayLines(
    viewportWidth: Int,
    startDisplayLine: Int,
    maxDisplayLines: Int,
    wrapBehavior: WrapBehavior
  ): Vector[Line]
  ```

- Scroll positions are tracked in display-line units (so scrolling by one moves by one rendered line).
- For the PoC we recalculate wraps every render (no cache). Caching may be added later if profiling shows it's necessary.

## 2) WrapBehavior

- `NoWrap` — truncate at width (PoC: silent truncate; future option: ellipsis)
- `Wrap` — wrap without prefix
- `PrefixedWrap(prefix: String)` — wrap and prepend `prefix` on wrapped continuation lines (helps visually indicate wrapped content)

## 3) Newline handling & API guarantees

- Appending text that contains one or more `\n` will be split into multiple logical lines automatically.
- Appending a `Line` will also split any spans that contain `\n` (defensive but convenient).
- This prevents invalid buffer states and avoids relying on caller documentation alone.

## 4) Theming

- Themes are flat key → style mappings. Keys are arbitrary strings (dot-separated namespaces encouraged by convention).
- API: `themed(key: String, default: Style)(using Theme): Style` — explicit and simple.
- Theme lookup does not mutate state; `Theme` is provided at render/build time (via `using`/`given` or passed explicitly).
- Default style passed at call site acts as fallback.

## 5) Components & Layout

- Keep the AST small for the PoC. Core widgets:
  - `Text` (static), `Binding` (dynamic), `HStack`, `VStack`, `ScrollPane`, `Window`, `FlexibleSpace`, `HSpace`, `VSpace`, `Clock`.
- Prefer `HSpace`/`VSpace` over padding/margin for PoC.
- No built-in focus model; input handling and focus are the application's responsibility.

## 6) Input & Event Loop

- Input handling is outside the display AST. The application reads non-blocking keys and updates state/buffers.
- Provide a simple utility: `pollKey(backend: TerminalBackend): Option[Key]` for apps to use.

## 7) Performance

- Target workload: a few thousand logical lines; wrapping on each render is acceptable for the PoC.
- If performance becomes a problem, add an invalidated wrap cache keyed by buffer + width.

---

If anything here needs to be stricter (types, invariants), we can iterate — these decisions are chosen to keep the PoC simple, safe, and predictable.
