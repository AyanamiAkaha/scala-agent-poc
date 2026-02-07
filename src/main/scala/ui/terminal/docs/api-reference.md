# API Reference (PoC surface)

This document provides short, practical signatures and examples for PoC implementation.

## ScrollbackBuffer

- Type: `final case class ScrollbackBuffer(lines: Vector[Line])`
- Methods:
  - `def append(text: String): ScrollbackBuffer` — splits on `\n`, preserves trailing empty lines.
  - `def append(line: Line): ScrollbackBuffer` — splits spans containing `\n`.
  - `def appendAll(newLines: Seq[Line]): ScrollbackBuffer`
  - `def slice(offset: Int, count: Int): Vector[Line]` — logical lines
  - `def tail(count: Int): Vector[Line]` — bottom `count` logical lines

## Wrapping / Display

- `enum WrapBehavior { NoWrap, Wrap, PrefixedWrap(prefix: String) }`
- `def getDisplayLines(viewportWidth: Int, startDisplayLine: Int, maxDisplayLines: Int, wrapBehavior: WrapBehavior): Vector[Line]`
  - Returns lines adjusted to `viewportWidth` (wrapped/truncated), starting from display-line index `startDisplayLine`.

## Theme

- `object Theme { def load(path: String): Theme }`
- `trait Theme { def get(key: String): Option[Style] }`
- Helper: `def themed(key: String, default: Style)(using theme: Theme): Style`

## Widgets (constructors)

- `text(content: String, style: Style = Style.Default): Widget`
- `text(thunk: () => String): Widget` — binding shorthand
- `binding(id: String, thunk: () => String, style: Style = Style.Default): Widget`
- `flexibleSpace(): Widget`
- `horizontally(children: Seq[Widget], width: Size = Size.Full): Widget`
- `vertically(children: Seq[Widget], height: Size = Size.Full): Widget`
- `fixedLineWidget(contents: Widget, width: Size = Size.Full, height: Size = Size.Fixed(1)): Widget`
- `scrollPane(bufferId: String, width: Size = Size.Full, height: Size = Size.Full, style: Style = Style.Default): Widget`
- `window(title: String, child: Widget, width: Size = Size.Full, height: Size = Size.Full): Widget`
- `HSpace(width: Size)`, `VSpace(height: Size)`

## BufferState

- `case class BufferState(buffers: Map[String, ScrollbackBuffer] = Map.empty, scrollPositions: Map[String, Int] = Map.empty)`
- `getBuffer(id: String): ScrollbackBuffer`
- `getScrollPos(id: String): Int` — display-line offset; `-1` means auto-scroll to bottom

## Renderer

- `class Renderer(backend: TerminalBackend)`
- `def render(root: Widget, bufferState: BufferState, forceRedraw: Boolean = false): Unit`
- Uses binding evaluation and frame diffing to emit minimal updates

## Backend utility

- `object InputHandler { def pollKey(backend: TerminalBackend): Option[Key] }` — simple, non-blocking key polling

---

This reference is intentionally short to support rapid PoC development; we can expand with examples and full signatures as we implement the PoC.
