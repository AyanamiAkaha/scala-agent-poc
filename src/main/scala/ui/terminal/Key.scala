package com.frater260.nblesses

/** Represents a terminal input key event.
  *
  * Covers printable characters, navigation keys, modifier combinations, and
  * special keys. The companion object provides `parse` for reading and
  * decoding raw bytes (including ANSI escape sequences) from a
  * `TerminalBackend`.
  */
enum Key derives CanEqual:
  /** A printable character. */
  case Char(c: scala.Char)

  /** Arrow / navigation keys. */
  case Up, Down, Left, Right

  /** Common editing & control keys. */
  case Enter, Escape, Backspace, Delete, Tab

  /** Page navigation keys. */
  case PageUp, PageDown

  /** Line navigation keys. */
  case Home, End

  /** Ctrl+character combination (character stored as uppercase). */
  case Ctrl(c: scala.Char)

  /** Alt+character combination. */
  case Alt(c: scala.Char)

  /** Function keys F1–F12. */
  case FunctionKey(n: Int)

  /** An unrecognized escape sequence. */
  case Unknown(bytes: Seq[Int])

object Key:

  /** Read and decode a single key event from the backend.
    *
    * Blocks until at least one byte is available. Decodes ANSI escape
    * sequences for arrow keys, home/end, page up/down, delete, and function
    * keys.
    */
  def parse(backend: TerminalBackend): Key =
    val b = backend.readByte()
    if b == -1 then return Key.Unknown(Seq(-1))

    b match
      // ── Ctrl combinations ──
      case 0  => Key.Ctrl('@')
      case 10 => Key.Enter           // Ctrl+J / Line Feed — used as Shift+Enter substitute
      case 13 => Key.Enter           // Carriage Return
      case 9  => Key.Tab             // Ctrl+I
      case 27 => parseEscape(backend) // ESC — start of escape sequence
      case 127 => Key.Backspace      // DEL
      case c if c >= 1 && c <= 26 =>
        Key.Ctrl((c + 64).toChar)    // Ctrl+A through Ctrl+Z
      case c if c >= 28 && c <= 31 =>
        Key.Ctrl((c + 64).toChar)    // Ctrl+\ through Ctrl+_
      // ── Printable characters ──
      case c if c >= 32 && c <= 126 =>
        Key.Char(c.toChar)
      // ── UTF-8 multi-byte sequences ──
      case c if (c & 0xe0) == 0xc0 => parseUtf8(backend, c, 1)
      case c if (c & 0xf0) == 0xe0 => parseUtf8(backend, c, 2)
      case c if (c & 0xf8) == 0xf0 => parseUtf8(backend, c, 3)
      case other =>
        Key.Unknown(Seq(other))

  /** Decode a UTF-8 multi-byte character (2–4 bytes total). */
  private def parseUtf8(backend: TerminalBackend, first: Int, remaining: Int): Key =
    val bytes = new Array[Byte](remaining + 1)
    bytes(0) = first.toByte
    var i = 1
    while i <= remaining do
      val b = backend.readByte()
      if b == -1 then return Key.Unknown(bytes.take(i).map(_.toInt).toSeq)
      bytes(i) = b.toByte
      i += 1
    val str = new String(bytes, "UTF-8")
    if str.length == 1 then Key.Char(str.charAt(0))
    else Key.Unknown(bytes.map(_.toInt).toSeq)

  /** Parse an escape sequence (ESC has already been consumed). */
  private def parseEscape(backend: TerminalBackend): Key =
    // Check if there's a follow-up byte available quickly.
    // If stdin has nothing buffered, this is a bare Escape press.
    // We use a short poll via available().
    if backend.available() == 0 then
      // Give a brief window for multi-byte sequence arrival
      Thread.sleep(50)
      if backend.available() == 0 then return Key.Escape

    val b = backend.readByte()
    if b == -1 then return Key.Escape

    b match
      case '[' => parseCsi(backend)
      case 'O' => parseSS3(backend)
      // Alt+char
      case c if c >= 32 && c <= 126 => Key.Alt(c.toChar)
      case other => Key.Unknown(Seq(27, other))

  /** Parse a CSI sequence: ESC [ ... */
  private def parseCsi(backend: TerminalBackend): Key =
    val buf = scala.collection.mutable.ArrayBuffer.empty[Int]
    var done = false
    var finalByte = 0

    while !done do
      val b = backend.readByte()
      if b == -1 then
        done = true
      else if b >= 0x40 && b <= 0x7e then
        // Final byte of CSI sequence
        finalByte = b
        done = true
      else
        buf += b

    val params = String(buf.map(_.toByte).toArray, "UTF-8")

    finalByte match
      case 'A' => Key.Up
      case 'B' => Key.Down
      case 'C' => Key.Right
      case 'D' => Key.Left
      case 'H' => Key.Home
      case 'F' => Key.End
      case '~' =>
        params match
          case "1"  => Key.Home
          case "3"  => Key.Delete
          case "4"  => Key.End
          case "5"  => Key.PageUp
          case "6"  => Key.PageDown
          case "15" => Key.FunctionKey(5)
          case "17" => Key.FunctionKey(6)
          case "18" => Key.FunctionKey(7)
          case "19" => Key.FunctionKey(8)
          case "20" => Key.FunctionKey(9)
          case "21" => Key.FunctionKey(10)
          case "23" => Key.FunctionKey(11)
          case "24" => Key.FunctionKey(12)
          case _    => Key.Unknown(Seq(27, '['.toInt) ++ params.map(_.toInt) ++ Seq('~'.toInt))
      case 'P' => Key.FunctionKey(1)
      case 'Q' => Key.FunctionKey(2)
      case 'R' => Key.FunctionKey(3)
      case 'S' => Key.FunctionKey(4)
      case _ =>
        Key.Unknown(Seq(27, '['.toInt) ++ params.map(_.toInt) ++ Seq(finalByte))

  /** Parse an SS3 sequence: ESC O ... (alternate function key encoding). */
  private def parseSS3(backend: TerminalBackend): Key =
    val b = backend.readByte()
    if b == -1 then return Key.Unknown(Seq(27, 'O'))

    b match
      case 'A' => Key.Up
      case 'B' => Key.Down
      case 'C' => Key.Right
      case 'D' => Key.Left
      case 'H' => Key.Home
      case 'F' => Key.End
      case 'P' => Key.FunctionKey(1)
      case 'Q' => Key.FunctionKey(2)
      case 'R' => Key.FunctionKey(3)
      case 'S' => Key.FunctionKey(4)
      case c   => Key.Unknown(Seq(27, 'O', c))
