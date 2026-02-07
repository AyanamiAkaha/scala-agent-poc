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

  /** Append a single line and return a new buffer. */
  def append(line: Line): ScrollbackBuffer =
    ScrollbackBuffer(lines :+ line)

  /** Append plain text as a new line. */
  def append(text: String): ScrollbackBuffer =
    append(Line(text))

  /** Append multiple lines. */
  def appendAll(newLines: Seq[Line]): ScrollbackBuffer =
    ScrollbackBuffer(lines ++ newLines)

  /** Replace the line at `index` with `line`. */
  def replace(index: Int, line: Line): ScrollbackBuffer =
    require(index >= 0 && index < lines.size, s"Index $index out of bounds [0, ${lines.size})")
    ScrollbackBuffer(lines.updated(index, line))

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

object ScrollbackBuffer:
  val Empty: ScrollbackBuffer = ScrollbackBuffer()

  def apply(text: String*): ScrollbackBuffer =
    ScrollbackBuffer(text.map(Line(_)).toVector)
