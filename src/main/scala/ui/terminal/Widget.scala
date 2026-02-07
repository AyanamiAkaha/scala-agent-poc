package com.frater260.nblesses

/** Immutable widget AST.
  *
  * The widget tree is built once and remains structurally stable across frames.
  * Dynamic content is expressed through `Binding` nodes whose thunks are
  * evaluated (and diffed) on every render pass.
  */
enum Widget derives CanEqual:

  /** Static text — never changes between frames. */
  case Text(content: String, style: Style = Style.Default)

  /** A reactive binding node.
    *
    * Identified by a stable `id` (derived from position in the `ui`
    * interpolator or assigned manually). The renderer evaluates `thunk` each
    * frame and compares the result to the previous value; only dirty nodes
    * trigger re-rendering.
    */
  case Binding(id: String, thunk: () => String, style: Style = Style.Default)

  /** Horizontal composition — children laid out left-to-right. */
  case HStack(children: Seq[Widget], width: Size = Size.Full)

  /** Vertical composition — children laid out top-to-bottom. */
  case VStack(children: Seq[Widget], height: Size = Size.Full)

  /** A scrollable pane wrapping a `ScrollbackBuffer`. */
  case ScrollPane(
      bufferId: String,
      width: Size = Size.Full,
      height: Size = Size.Full,
      style: Style = Style.Default
  )

  /** A bordered / titled window container. */
  case Window(
      title: String,
      child: Widget,
      width: Size = Size.Full,
      height: Size = Size.Full
  )

  /** Expands to fill remaining horizontal space in an `HStack`. */
  case FlexibleSpace()

  /** A live clock widget — special-cased binding that ticks every second. */
  case Clock(format: String = "HH:mm:ss", style: Style = Style.Default)
