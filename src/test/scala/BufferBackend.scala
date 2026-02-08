package com.frater260.nblesses

/** In-memory terminal backend for testing.
  *
  * Captures all rendered output into a 2D character grid that can be
  * inspected by test assertions. Supports styled cells for style-aware
  * testing.
  *
  * {{{
  *   val backend = BufferBackend(40, 5)
  *   val renderer = Renderer(backend)
  *   renderer.render(widget, BufferState(), forceRedraw = true)
  *
  *   assertEquals(backend.textAt(0, 0, 10), "prompt> hi")
  * }}}
  */
class BufferBackend(cols: Int, rows: Int) extends TerminalBackend:

  // ── Internal state ──

  private val grid: Array[Array[Cell]] =
    Array.fill(rows)(Array.fill(cols)(Cell(' ')))

  private val styleGrid: Array[Array[Style]] =
    Array.fill(rows)(Array.fill(cols)(Style.Default))

  private var cursorCol: Int = 0
  private var cursorRow: Int = 0

  // ── TerminalBackend implementation ──

  override def size: (Int, Int) = (cols, rows)

  override def moveTo(col: Int, row: Int): Unit =
    cursorCol = col
    cursorRow = row

  override def print(text: String, style: Style): Unit =
    for ch <- text do
      if cursorRow >= 0 && cursorRow < rows && cursorCol >= 0 && cursorCol < cols then
        grid(cursorRow)(cursorCol) = Cell(ch, style)
        styleGrid(cursorRow)(cursorCol) = style
      cursorCol += 1

  override def clear(): Unit =
    for r <- 0 until rows; c <- 0 until cols do
      grid(r)(c) = Cell(' ')
      styleGrid(r)(c) = Style.Default

  override def clearToEol(): Unit =
    for c <- cursorCol until cols do
      if cursorRow >= 0 && cursorRow < rows then
        grid(cursorRow)(c) = Cell(' ')
        styleGrid(cursorRow)(c) = Style.Default

  override def flush(): Unit = () // no-op

  override def enterRawMode(): Unit = () // no-op

  override def leaveRawMode(): Unit = () // no-op

  override def readByte(): Int = -1 // no input in test backend

  override def available(): Int = 0

  override def hideCursor(): Unit = ()

  override def showCursor(): Unit = ()

  // ── Test inspection API ──

  /** Get the plain text content of an entire row (trailing spaces included). */
  def rowText(row: Int): String =
    if row < 0 || row >= rows then ""
    else grid(row).map(_.char).mkString

  /** Get a substring of a row from `startCol` for `length` characters. */
  def textAt(row: Int, startCol: Int, length: Int): String =
    if row < 0 || row >= rows then ""
    else
      val end = math.min(startCol + length, cols)
      (startCol until end).map(c => grid(row)(c).char).mkString

  /** Get the plain text of a row, trimmed of trailing spaces. */
  def rowTextTrimmed(row: Int): String =
    rowText(row).stripTrailing()

  /** Get the cell (char + style) at a specific position. */
  def cellAt(row: Int, col: Int): Cell =
    if row >= 0 && row < rows && col >= 0 && col < cols then grid(row)(col)
    else Cell(' ')

  /** Get the style at a specific position. */
  def styleAt(row: Int, col: Int): Style =
    if row >= 0 && row < rows && col >= 0 && col < cols then styleGrid(row)(col)
    else Style.Default

  /** Get all row texts, trimmed. Useful for snapshot-style assertions. */
  def allRowsTrimmed: Seq[String] =
    (0 until rows).map(rowTextTrimmed)

  /** Get the full grid as a multi-line string (trimmed rows). */
  def snapshot: String =
    allRowsTrimmed.mkString("\n")

  /** Reset the buffer to blank state. */
  def reset(): Unit = clear()
