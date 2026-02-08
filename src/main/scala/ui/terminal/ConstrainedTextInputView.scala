package com.frater260.nblesses

/** Viewport state for rendering a `TextInput` within a constrained width.
  *
  * Tracks a horizontal "window" into the text buffer. When the cursor
  * would move outside the visible window (either direction), the window
  * re-centers so the cursor is in the middle of the available width.
  *
  * This is a **view model** — it doesn't own the text, it just computes
  * what portion of the text should be visible given the cursor position
  * and available width.
  *
  * Two modes are supported:
  *   - '''Scroll mode''' (default): horizontally scrolls to keep cursor visible,
  *     re-centering when the cursor reaches either edge.
  *   - '''Wrap mode''': wraps text with a continuation prefix (↳), producing
  *     multiple display lines. Supports a configurable `maxHeight` and
  *     vertical scrolling when content exceeds it.
  *
  * {{{
  *   val input = TextInput()
  *   val view = ConstrainedTextInputView(input, availableWidth = 20)
  *
  *   // After typing beyond 20 chars and cursor moves past edge:
  *   val (visibleText, cursorOffset) = view.visibleContent
  *   // visibleText is the windowed substring, cursorOffset is cursor
  *   // position within that substring
  * }}}
  */
class ConstrainedTextInputView(
    val input: TextInput,
    val promptLength: Int = 0
):

  // ── Scroll-mode state ──

  /** Start offset of the visible window into the buffer. */
  private var windowStart: Int = 0

  // ── Scroll-mode API ──

  /** Compute the visible text and cursor offset for a given available width.
    *
    * The `availableWidth` is the number of columns available for the text
    * content (excluding prompt — prompt width should already be subtracted).
    *
    * When the cursor would be outside `[windowStart, windowStart + width)`,
    * the window re-centers around the cursor.
    *
    * @param availableWidth columns available for text content
    * @return `(visibleText, cursorOffsetInVisible, showLeftIndicator, showRightIndicator)`
    */
  def visibleContent(availableWidth: Int): (String, Int, Boolean, Boolean) =
    if availableWidth <= 0 then return ("", 0, false, false)

    val text = input.contents
    val cursor = input.cursorPos

    // If text fits entirely, no scrolling needed
    if text.length <= availableWidth then
      windowStart = 0
      return (text, cursor, false, false)

    // Re-center if cursor is outside visible window
    if cursor < windowStart || cursor >= windowStart + availableWidth then
      windowStart = math.max(0, cursor - availableWidth / 2)

    // Clamp window start
    windowStart = math.max(0, math.min(windowStart, text.length - availableWidth))

    val visibleEnd = math.min(windowStart + availableWidth, text.length)
    val visibleText = text.substring(windowStart, visibleEnd)
    val cursorOffset = cursor - windowStart
    val showLeft = windowStart > 0
    val showRight = visibleEnd < text.length

    (visibleText, cursorOffset, showLeft, showRight)

  /** The current window start position (for testing/debugging). */
  def currentWindowStart: Int = windowStart

  /** Reset the viewport to the beginning. */
  def resetViewport(): Unit =
    windowStart = 0


  // ── Wrap-mode API ──

  /** Compute wrapped display lines for the text input content.
    *
    * Wraps the text at `lineWidth` columns, prepending `wrapPrefix` to
    * continuation lines. Returns the visible lines (respecting `maxHeight`
    * and vertical scrolling based on cursor position), plus the cursor's
    * (row, col) within the visible area.
    *
    * @param lineWidth     columns available per line (excluding prompt on first line)
    * @param maxHeight     maximum number of display lines
    * @param wrapPrefix    prefix for continuation lines (e.g. "↳ ")
    * @return `(displayLines, cursorRow, cursorCol, totalLines)`
    *         where displayLines has at most `maxHeight` entries
    */
  def wrappedContent(
      lineWidth: Int,
      maxHeight: Int,
      wrapPrefix: String = "↳ "
  ): WrappedResult =
    if lineWidth <= 0 || maxHeight <= 0 then
      return WrappedResult(Vector.empty, 0, 0, 0)

    val text = input.contents
    val cursor = input.cursorPos
    val prefixLen = wrapPrefix.length

    // Split text on actual newlines first (multi-line support via Ctrl+J)
    val logicalLines = text.split("\n", -1).toVector

    // For each logical line, wrap at lineWidth
    // First line of each logical line gets full lineWidth
    // Continuation lines get (lineWidth - prefixLen) for content
    val allDisplayLines = Vector.newBuilder[DisplayLine]
    var globalCharOffset = 0 // tracks position in the flat buffer

    for (logLine, logIdx) <- logicalLines.zipWithIndex do
      if logLine.isEmpty then
        allDisplayLines += DisplayLine(
          text = "",
          prefix = if logIdx > 0 || globalCharOffset > 0 then "" else "",
          isFirstOfLogical = true,
          charStartOffset = globalCharOffset,
          charEndOffset = globalCharOffset
        )
      else
        var lineOffset = 0
        var isFirst = true
        while lineOffset < logLine.length do
          val availWidth = if isFirst then lineWidth else math.max(1, lineWidth - prefixLen)
          val chunkEnd = math.min(lineOffset + availWidth, logLine.length)
          val chunk = logLine.substring(lineOffset, chunkEnd)
          val prefix = if isFirst then "" else wrapPrefix
          allDisplayLines += DisplayLine(
            text = chunk,
            prefix = prefix,
            isFirstOfLogical = isFirst,
            charStartOffset = globalCharOffset + lineOffset,
            charEndOffset = globalCharOffset + chunkEnd
          )
          lineOffset = chunkEnd
          isFirst = false

      // Account for the newline character between logical lines
      globalCharOffset += logLine.length
      if logIdx < logicalLines.length - 1 then
        globalCharOffset += 1 // the \n character

    val displayLines = allDisplayLines.result()
    val totalLines = displayLines.length

    // Find which display line the cursor is on
    val cursorLineIdx = displayLines.indexWhere { dl =>
      cursor >= dl.charStartOffset && cursor <= dl.charEndOffset &&
        (cursor < dl.charEndOffset || dl == displayLines.last ||
          displayLines(displayLines.indexOf(dl) + 1).charStartOffset > cursor)
    } match
      case -1 => math.max(0, totalLines - 1)
      case idx => idx

    val cursorDl = if displayLines.nonEmpty then displayLines(cursorLineIdx) else
      DisplayLine("", "", true, 0, 0)
    val cursorCol = cursorDl.prefix.length + (cursor - cursorDl.charStartOffset)

    // Vertical scrolling: ensure cursor line is visible
    val scrollStart =
      if totalLines <= maxHeight then 0
      else
        // Keep cursor visible, scroll up/down as needed
        val idealStart = cursorLineIdx - maxHeight / 2
        math.max(0, math.min(idealStart, totalLines - maxHeight))

    // Adjust: ensure cursor line is in the viewport
    val adjustedStart =
      if cursorLineIdx < scrollStart then cursorLineIdx
      else if cursorLineIdx >= scrollStart + maxHeight then cursorLineIdx - maxHeight + 1
      else scrollStart

    val visibleLines = displayLines.slice(adjustedStart, adjustedStart + maxHeight)
    val visibleCursorRow = cursorLineIdx - adjustedStart

    WrappedResult(visibleLines, visibleCursorRow, cursorCol, totalLines)


/** A single display line produced by wrapping. */
case class DisplayLine(
    text: String,
    prefix: String,
    isFirstOfLogical: Boolean,
    charStartOffset: Int,
    charEndOffset: Int
) derives CanEqual:
  /** Full rendered content (prefix + text). */
  def rendered: String = prefix + text

/** Result of wrapped content computation. */
case class WrappedResult(
    lines: Vector[DisplayLine],
    cursorRow: Int,
    cursorCol: Int,
    totalLines: Int
) derives CanEqual:
  /** How many lines are being displayed. */
  def displayHeight: Int = lines.length

  /** Whether vertical scrolling is active. */
  def isScrolling: Boolean = totalLines > lines.length
