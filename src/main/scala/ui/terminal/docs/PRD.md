## nblesses — Product Requirements (clean)

### Overview

`nblesses` is a Scala-native, type-safe terminal UI toolkit with an emphasis on immutable models and simple reactive bindings. Its goal is to make building scrollback-heavy, chat-like, and agent-style terminal apps straightforward and predictable.

Key principles:
- Immutable model snapshots (buffers, window state, positions)
- Declarative widget AST + lightweight binding thunks for dynamic content
- Stateless renderer that diffs frames and emits minimal terminal updates

---

### Core capabilities

- Immutable ScrollbackBuffer: append lines, slice visible ranges, account for wrapping at render time
- Widget AST: Text, Binding, HStack, VStack, ScrollPane, Window, FlexibleSpace, HSpace, VSpace, Clock
- Bindings: evaluated each render; renderer diffs binding outputs to trigger partial redraws
- Renderer: produces frames and emits cell diffs to backends (ANSI / ncurses / etc.)

---

### Non-goals (v1)

- Complex overlay windowing or arbitrary popups
- Full vDOM-style dynamic AST replacement (deferred to v2)
- Built-in input focus management (apps manage focus/state externally)

---

### Roadmap (PoC)

1. Implement immutable ScrollbackBuffer with sane newline handling and a pure `getDisplayLines(...)` function (wraps recalculated on each render)
2. Implement WrapBehavior (NoWrap — truncate, Wrap, PrefixedWrap)
3. Implement theme loading and an explicit `themed(key: String, default: Style)(using Theme)` helper
4. Add HSpace/VSpace widgets and simple visual components for the demo
5. Build a small demo (read-only chat or agent output viewer) to validate APIs

---

### Design decisions (summary)

- Newlines are always split when appending text. `append(String)` splits on `\n` and preserves trailing empty lines.
- Wrapping is a view concern: `getDisplayLines(viewportWidth, startDisplayLine, maxLines, wrapBehavior)` returns already-wrapped `Line` objects for rendering.
- Scroll positions are tracked in display-line units (so scrolling moves by rendered lines, not logical lines).
- Theming uses a flat key namespace (e.g. `chat.message.self.fg`) and an explicit `themed(key, default)(using Theme)` call site API.
- For the PoC we will recalculate wrapping each render (no caching); optimizations can be added if needed.

---

If you'd like, I can split the design details and API examples into separate doc files (design decisions, scrollback design, theming, components, API reference).
