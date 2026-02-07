package com.frater260.nblesses

/** A single styled span within a line. */
case class Span(text: String, style: Style = Style.Default) derives CanEqual

/** A single line in the scrollback buffer, composed of styled spans. */
case class Line(spans: Seq[Span] = Seq.empty) derives CanEqual:
  /** Plain-text length of this line. */
  def length: Int = spans.map(_.text.length).sum

  /** Plain-text content. */
  def plainText: String = spans.map(_.text).mkString

  /** Append a span. */
  def append(span: Span): Line = Line(spans :+ span)

  /** Append plain text with default style. */
  def append(text: String): Line = append(Span(text))

object Line:
  def apply(text: String): Line = Line(Seq(Span(text)))
  def apply(text: String, style: Style): Line = Line(Seq(Span(text, style)))
  val Empty: Line = Line(Seq.empty)

  /** Split a sequence of spans on embedded `\n` characters, producing one
    * `Line` per segment. Styles are preserved across splits.
    *
    * A trailing `\n` produces a final empty `Line` — this matches the
    * "preserve trailing empty lines" contract from the spec.
    */
  def splitOnNewlines(spans: Seq[Span]): Vector[Line] =
    val result = Vector.newBuilder[Line]
    var current = Vector.newBuilder[Span]

    for span <- spans do
      val parts = span.text.split("\n", -1) // -1 keeps trailing empties
      for (part, idx) <- parts.zipWithIndex do
        if idx > 0 then
          // Every \n boundary flushes to a new Line
          result += Line(current.result())
          current = Vector.newBuilder[Span]
        if part.nonEmpty then current += Span(part, span.style)

    // Flush the last accumulated line (may be empty — that's intentional)
    result += Line(current.result())
    result.result()

// XXX: WrapBehavior and ScrollPosition are colocated here because they are
// tightly coupled to ScrollbackBuffer.getDisplayLines. If they end up being
// reused elsewhere (e.g. theming, input handling), split them into their own
// files.

/** Controls how logical lines are wrapped to fit a viewport width. */
enum WrapBehavior derives CanEqual:
  /** Truncate lines that exceed the viewport width. */
  case NoWrap

  /** Hard-wrap at viewport width, continuing on the next display line. */
  case Wrap

  /** Wrap with a visible prefix prepended to each continuation line. */
  case PrefixedWrap(prefix: String)

/** A scroll position expressed in display-line coordinates.
  *
  * Display lines are the wrapped/rendered lines produced by
  * `getDisplayLines`. Scroll positions reference these, not logical lines.
  */
enum ScrollPosition derives CanEqual:
  /** Show display lines starting at `line` from the top of the buffer. */
  case FromStart(line: Int)

  /** Show `line` display lines from the end of the buffer.
    *
    * `FromEnd(viewportHeight)` means the very last display line is visible
    * at the bottom of the viewport — i.e. "follow tail" / auto-scroll.
    */
  case FromEnd(line: Int)

object ScrollPosition:
  /** Convenience: follow the tail of the buffer (auto-scroll).
    * Equivalent to `FromEnd(viewportHeight)` — but the exact viewport
    * height is resolved at render time, so callers should use this
    * sentinel and let the renderer fill in the real height.
    */
  val FollowTail: ScrollPosition = FromEnd(Int.MaxValue)

/** Immutable scrollback buffer.
  *
  * Designed for ~10k lines. Append and replace return new snapshots; the
  * underlying `Vector` provides efficient structural sharing.
  *
  * Viewport slicing is a cheap `O(1)` operation on `Vector`.
  */
final case class ScrollbackBuffer(
    lines: Vector[Line] = Vector.empty
) derives CanEqual:

  /** Total number of lines in the buffer. */
  def size: Int = lines.size

  /** Whether the buffer is empty. */
  def isEmpty: Boolean = lines.isEmpty

  /** Append a single line and return a new buffer.
    *
    * Defensively splits any spans containing `\n` into multiple lines.
    */
  def append(line: Line): ScrollbackBuffer =
    val split = Line.splitOnNewlines(line.spans)
    ScrollbackBuffer(lines ++ split)

  /** Append plain text, splitting on `\n`.
    *
    * `"a\n"` produces two logical lines: `"a"` and `""`.
    * `"a\nb"` produces two logical lines: `"a"` and `"b"`.
    */
  def append(text: String): ScrollbackBuffer =
    val split = text.split("\n", -1) // -1 preserves trailing empties
    ScrollbackBuffer(lines ++ split.map(Line(_)).toVector)

  /** Append multiple lines (each is defensively split on `\n`). */
  def appendAll(newLines: Seq[Line]): ScrollbackBuffer =
    val split = newLines.flatMap(l => Line.splitOnNewlines(l.spans))
    ScrollbackBuffer(lines ++ split)

  /** Slice visible lines for viewport rendering.
    *
    * @param offset first visible line index (scroll position)
    * @param count  number of visible lines (viewport height)
    * @return the visible lines, possibly fewer than `count` if near the end
    */
  def slice(offset: Int, count: Int): Vector[Line] =
    val start = math.max(0, math.min(offset, lines.size))
    val end = math.min(start + count, lines.size)
    lines.slice(start, end)

  /** Return lines for the bottom of the buffer (auto-scroll). */
  def tail(count: Int): Vector[Line] =
    val start = math.max(0, lines.size - count)
    lines.slice(start, lines.size)

  /** Produce display lines for the viewport.
    *
    * Pure function: output depends only on `this.lines`, viewport params,
    * and wrap behavior. Wrapping is recalculated each call (no caching).
    *
    * @param viewportWidth   number of columns available
    * @param scrollPosition  where in the buffer to start rendering
    * @param maxDisplayLines maximum number of display lines to return
    * @param wrapBehavior    how to handle lines wider than `viewportWidth`
    * @return display lines ready for rendering (each fits within `viewportWidth`)
    */
  def getDisplayLines(
      viewportWidth: Int,
      scrollPosition: ScrollPosition,
      maxDisplayLines: Int,
      wrapBehavior: WrapBehavior
  ): Vector[Line] =
    if viewportWidth <= 0 || maxDisplayLines <= 0 || lines.isEmpty then return Vector.empty

    // Step 1: wrap all logical lines into display lines
    val allDisplayLines = lines.flatMap(line => wrapLine(line, viewportWidth, wrapBehavior))

    // Step 2: resolve scroll position to a start index
    val totalDisplay = allDisplayLines.size
    val startIdx = scrollPosition match
      case ScrollPosition.FromStart(n) =>
        math.max(0, math.min(n, totalDisplay))
      case ScrollPosition.FromEnd(n) =>
        // FromEnd(n) means "I want the last `n` display lines visible",
        // so startIdx = totalDisplay - n (clamped to 0).
        math.max(0, totalDisplay - n)

    // Step 3: slice the window
    val endIdx = math.min(startIdx + maxDisplayLines, totalDisplay)
    allDisplayLines.slice(startIdx, endIdx)

  /** Wrap a single logical line into one or more display lines. */
  private def wrapLine(
      line: Line,
      viewportWidth: Int,
      wrapBehavior: WrapBehavior
  ): Vector[Line] =
    wrapBehavior match
      case WrapBehavior.NoWrap =>
        // Truncate: keep spans up to viewportWidth characters
        Vector(truncateLine(line, viewportWidth))

      case WrapBehavior.Wrap =>
        wrapLineAtWidth(line, viewportWidth, prefixSpans = Seq.empty)

      case WrapBehavior.PrefixedWrap(prefix) =>
        val prefixSpans = Seq(Span(prefix))
        wrapLineAtWidth(line, viewportWidth, prefixSpans)

  /** Truncate a line to fit within `width` columns. */
  private def truncateLine(line: Line, width: Int): Line =
    var remaining = width
    val truncated = Vector.newBuilder[Span]
    for span <- line.spans if remaining > 0 do
      if span.text.length <= remaining then
        truncated += span
        remaining -= span.text.length
      else
        truncated += Span(span.text.take(remaining), span.style)
        remaining = 0
    Line(truncated.result())

  /** Wrap a line at `width` boundaries, optionally prepending `prefixSpans`
    * to each continuation line.
    */
  private def wrapLineAtWidth(
      line: Line,
      width: Int,
      prefixSpans: Seq[Span]
  ): Vector[Line] =
    if line.length == 0 then return Vector(line)

    val prefixWidth = prefixSpans.map(_.text.length).sum
    val result = Vector.newBuilder[Line]

    // Flatten spans into a sequence of (char, style) for easier splitting
    val chars: Vector[(Char, Style)] =
      line.spans.flatMap(s => s.text.map(ch => (ch, s.style))).toVector

    var pos = 0
    var isFirstDisplayLine = true

    while pos < chars.size do
      val lineWidth =
        if isFirstDisplayLine then width
        else math.max(1, width - prefixWidth) // leave room for prefix

      val end = math.min(pos + lineWidth, chars.size)
      val slice = chars.slice(pos, end)

      // Rebuild spans from the char slice, merging adjacent same-style chars
      val spans = rebuildSpans(slice)

      if isFirstDisplayLine then
        result += Line(spans)
        isFirstDisplayLine = false
      else
        result += Line(prefixSpans ++ spans)

      pos = end

    result.result()

  /** Rebuild `Span`s from a flat char+style sequence, merging adjacent
    * characters that share the same style into a single `Span`.
    */
  private def rebuildSpans(chars: Vector[(Char, Style)]): Seq[Span] =
    if chars.isEmpty then return Seq.empty
    val spans = Vector.newBuilder[Span]
    var curStyle = chars.head._2
    val buf = StringBuilder()
    for (ch, style) <- chars do
      if style == curStyle then
        buf.append(ch)
      else
        spans += Span(buf.toString(), curStyle)
        buf.clear()
        buf.append(ch)
        curStyle = style
    if buf.nonEmpty then spans += Span(buf.toString(), curStyle)
    spans.result()

object ScrollbackBuffer:
  val Empty: ScrollbackBuffer = ScrollbackBuffer()

  def apply(text: String*): ScrollbackBuffer =
    ScrollbackBuffer(text.flatMap(t => t.split("\n", -1).map(Line(_))).toVector)
