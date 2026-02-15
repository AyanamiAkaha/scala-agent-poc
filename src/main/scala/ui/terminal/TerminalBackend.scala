package com.frater260.nblesses

/** Abstraction over the actual terminal output mechanism.
  *
  * The initial implementation targets ANSI escape sequences written to stdout.
  * Future backends could target ncurses, Crossterm, or even HTML.
  */
trait TerminalBackend:

  /** Query or return the current terminal dimensions. */
  def size: (Int, Int) // (columns, rows)

  /** Move the cursor to (col, row), 0-indexed. */
  def moveTo(col: Int, row: Int): Unit

  /** Write styled text at the current cursor position. */
  def print(text: String, style: Style): Unit

  /** Write unstyled text at the current cursor position. */
  def print(text: String): Unit = print(text, Style.Default)

  /** Clear the entire screen. */
  def clear(): Unit

  /** Clear from the cursor to end of line. */
  def clearToEol(): Unit

  /** Flush any buffered output to the terminal. */
  def flush(): Unit

  /** Enter raw / alternate-screen mode. */
  def enterRawMode(): Unit

  /** Leave raw / alternate-screen mode. */
  def leaveRawMode(): Unit

  /** Read a single byte from stdin. Blocks until available.
    *
    * Returns the byte value, or -1 on EOF.
    */
  def readByte(): Int

  /** Return the number of bytes available for reading without blocking.
    *
    * Used by the key parser to distinguish a bare Escape press from an
    * escape sequence.
    */
  def available(): Int

  /** Hide the cursor. */
  def hideCursor(): Unit

  /** Show the cursor. */
  def showCursor(): Unit

/** ANSI-escape-sequence backend writing to stdout. */
class AnsiBackend extends TerminalBackend:
  import java.io.{BufferedOutputStream, FileOutputStream}

  private val out = BufferedOutputStream(FileOutputStream(java.io.FileDescriptor.out))

  private def write(s: String): Unit =
    out.write(s.getBytes("UTF-8"))

  private def esc(code: String): Unit = write(s"\u001b[$code")

  override def size: (Int, Int) =
    // Try to read from stty; fall back to 80x24
    try
      val process = ProcessBuilder("stty", "size")
        .redirectInput(ProcessBuilder.Redirect.INHERIT)
        .start()
      val output = String(process.getInputStream.readAllBytes()).trim
      process.waitFor()
      val parts = output.split("\\s+")
      if parts.length == 2 then (parts(1).toInt, parts(0).toInt) // (cols, rows)
      else (80, 24)
    catch case _: Exception => (80, 24)

  override def moveTo(col: Int, row: Int): Unit =
    esc(s"${row + 1};${col + 1}H")

  override def print(text: String, style: Style): Unit =
    val codes = scala.collection.mutable.ArrayBuffer.empty[String]

    if style.bold then codes += "1"
    if style.dim then codes += "2"
    if style.italic then codes += "3"
    if style.underline then codes += "4"
    if style.reverse then codes += "7"

    style.fg.foreach(c => codes += fgCode(c))
    style.bg.foreach(c => codes += bgCode(c))

    if codes.nonEmpty then
      esc(codes.mkString(";") + "m")

    write(text)

    if codes.nonEmpty then
      esc("0m") // reset

  private def fgCode(c: Color): String = c match
    case Color.Black         => "30"
    case Color.Red           => "31"
    case Color.Green         => "32"
    case Color.Yellow        => "33"
    case Color.Blue          => "34"
    case Color.Magenta       => "35"
    case Color.Cyan          => "36"
    case Color.White         => "37"
    case Color.BrightBlack   => "90"
    case Color.BrightRed     => "91"
    case Color.BrightGreen   => "92"
    case Color.BrightYellow  => "93"
    case Color.BrightBlue    => "94"
    case Color.BrightMagenta => "95"
    case Color.BrightCyan    => "96"
    case Color.BrightWhite   => "97"
    case Color.Rgb(r, g, b)  => s"38;2;$r;$g;$b"
    case Color.Ansi256(n)    => s"38;5;$n"

  private def bgCode(c: Color): String = c match
    case Color.Black         => "40"
    case Color.Red           => "41"
    case Color.Green         => "42"
    case Color.Yellow        => "43"
    case Color.Blue          => "44"
    case Color.Magenta       => "45"
    case Color.Cyan          => "46"
    case Color.White         => "47"
    case Color.BrightBlack   => "100"
    case Color.BrightRed     => "101"
    case Color.BrightGreen   => "102"
    case Color.BrightYellow  => "103"
    case Color.BrightBlue    => "104"
    case Color.BrightMagenta => "105"
    case Color.BrightCyan    => "106"
    case Color.BrightWhite   => "107"
    case Color.Rgb(r, g, b)  => s"48;2;$r;$g;$b"
    case Color.Ansi256(n)    => s"48;5;$n"

  override def clear(): Unit = esc("2J")

  override def clearToEol(): Unit = esc("K")

  override def flush(): Unit = out.flush()

  override def enterRawMode(): Unit =
    // Put terminal into raw mode (no line buffering, no echo, no CR->LF translation)
    ProcessBuilder("stty", "-icanon", "-echo", "-icrnl", "min", "1")
      .redirectInput(ProcessBuilder.Redirect.INHERIT)
      .start()
      .waitFor()
    write("\u001b[?1049h") // enter alternate screen
    esc("?25l")            // hide cursor
    flush()

  override def leaveRawMode(): Unit =
    write("\u001b[?1049l") // leave alternate screen
    esc("?25h")            // show cursor
    flush()
    // Restore terminal to cooked mode
    ProcessBuilder("stty", "sane")
      .redirectInput(ProcessBuilder.Redirect.INHERIT)
      .start()
      .waitFor()

  override def hideCursor(): Unit =
    esc("?25l")

  override def readByte(): Int =
    System.in.read()

  override def available(): Int =
    System.in.available()

  override def showCursor(): Unit =
    esc("?25h")
