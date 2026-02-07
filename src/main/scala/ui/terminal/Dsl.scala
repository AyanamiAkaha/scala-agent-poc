package com.frater260.nblesses

/** High-level, declarative API for constructing widget trees.
  *
  * This is the primary entry point for building UIs with nblesses. Import
  * `Dsl.*` to get access to all layout combinators and widget constructors.
  *
  * {{{
  *   import com.frater260.nblesses.Dsl.*
  *   import com.frater260.nblesses.UiInterpolator.*
  *
  *   def currentWindow: String = ...  // any expression
  *   def unread: Int = ...
  *   def total: Int = ...
  *
  *   val statusBar = fixedLineWidget(
  *     contents = horizontally(Seq(
  *       text(() => s"Current window: $currentWindow"),
  *       text(() => s"[$unread / $total]"),
  *       flexibleSpace(),
  *       clock()
  *     ))
  *   )
  *
  *   val mainLayout = vertically(Seq(
  *     scrollPane("main", height = Size.Full),
  *     statusBar
  *   ))
  * }}}
  */
object Dsl:

  // ── Widget constructors ──

  /** Static text widget. */
  def text(content: String, style: Style = Style.Default): Widget =
    Widget.Text(content, style)

  /** Reactive text binding. The thunk is evaluated each frame. */
  def text(thunk: () => String): Widget =
    Widget.Binding(s"text_${thunk.hashCode}", thunk)

  /** Reactive text binding with explicit id and optional style. */
  def binding(id: String, thunk: () => String, style: Style = Style.Default): Widget =
    Widget.Binding(id, thunk, style)

  /** Flexible space — expands to fill remaining space in an HStack. */
  def flexibleSpace(): Widget =
    Widget.FlexibleSpace()

  /** Horizontal gap — renders as blank space of the given width. */
  def hSpace(width: Size = Size.Fixed(1)): Widget =
    Widget.HSpace(width)

  /** Vertical spacer — renders as blank lines of the given height. */
  def vSpace(height: Size = Size.Fixed(1)): Widget =
    Widget.VSpace(height)

  /** Live clock widget. */
  def clock(format: String = "HH:mm:ss", style: Style = Style.Default): Widget =
    Widget.Clock(format, style)

  /** A scrollable pane backed by a named `ScrollbackBuffer`. */
  def scrollPane(
      bufferId: String,
      width: Size = Size.Full,
      height: Size = Size.Full,
      style: Style = Style.Default
  ): Widget =
    Widget.ScrollPane(bufferId, width, height, style)

  /** A bordered window containing a child widget. */
  def window(
      title: String,
      child: Widget,
      width: Size = Size.Full,
      height: Size = Size.Full
  ): Widget =
    Widget.Window(title, child, width, height)

  // ── Layout combinators ──

  /** Lay out children horizontally (left-to-right). */
  def horizontally(children: Seq[Widget], width: Size = Size.Full): Widget =
    Widget.HStack(children, width)

  /** Lay out children vertically (top-to-bottom). */
  def vertically(children: Seq[Widget], height: Size = Size.Full): Widget =
    Widget.VStack(children, height)

  /** Convenience: a single-line-high widget for status bars, headers, etc. */
  def fixedLineWidget(
      contents: Widget,
      width: Size = Size.Full,
      height: Size = Size.Fixed(1)
  ): Widget =
    contents match
      case hs: Widget.HStack => Widget.HStack(hs.children, width)
      case vs: Widget.VStack => Widget.VStack(vs.children, height)
      case other             => Widget.VStack(Seq(other), height)
