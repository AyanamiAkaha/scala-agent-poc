# Theming

This document captures the theming format and usage conventions for `nblesses`.

## Theme format

- Flat key-value mappings. Keys are arbitrary strings; dot-separated namespacing is encouraged by convention, e.g. `chat.message.self.fg`.
- Use `:` as the key/value separator in simple files (human-editable):

```
status.bg: blue
status.fg: white
error.fg: bright-red
timestamp.dim: true
```

- Theme files are parsed into `Map[String, StyleAttrs]` where `StyleAttrs` is a small struct representing foreground/background/color flags, bold/dim/underline, etc.

## API

- Loading: `val theme = Theme.load("path/to/file")`
- Lookup: `theme.get(key): Option[Style]`
- Convenience helper (explicit default):

```scala
def themed(key: String, default: Style)(using theme: Theme): Style =
  theme.get(key).getOrElse(default)
```

- Usage: the call site provides an explicit default style so behavior is deterministic and easy to reason about:

```scala
text("Error", themed("error", Style.Default.withFg(Color.Red)))
```

## Propagation

- Theme is provided to widgets/rendering via `using`/`given` or by passing a `Theme` instance explicitly to the renderer.
- No global mutable theme state — theme is a pure configuration object.

## Extensibility

- The parser is intentionally simple; we can add TOML/YAML loaders later if users want richer features.
- The theme map may later support inheritance/overrides, but for PoC a flat map is sufficient.

---

If you'd like, I can add a small `Theme` implementation and unit tests for parsing the simple `key: value` format.
