# Components & Layout

This document lists the small set of components to include in the PoC and explains their behavior.

## Core PoC components

- Text: static text content
- Binding: dynamic text produced by a thunk `() => String`
- HStack: horizontal layout
- VStack: vertical layout
- FlexibleSpace: expands to fill remaining horizontal space in HStack
- HSpace(width: Size): fixed or flexible horizontal gap (preferred over padding)
- VSpace(height: Size): vertical spacer (blank lines)
- ScrollPane(bufferId: String): scrollable view backed by a named ScrollbackBuffer
- Window(title: String, child: Widget): bordered container with title
- Clock(format: String): a specialized binding for time display

## Deferred / future components

- TextField / TextArea (input): useful but deferred; apps can implement input handling for PoC
- Table: columnar display (future)
- ProgressBar / Sparkline: small visualization helpers (future)

## Layout notes

- Use `Size.Fixed(n)`, `Size.Flexible(weight)`, `Size.Full` to express dimensions.
- HSpace/VSpace keep the AST small and composable without introducing padding/margin complexity.

---

If you want, I can add examples of common compositions (status bar, main + status layout, multi-buffer chat layout) to this doc.
