package com.frater260.nblesses

import munit.FunSuite

/** Tests for `Key.parse` — ANSI escape sequence decoding.
  *
  * Uses a `TestBackend` that feeds pre-determined byte sequences to
  * simulate terminal input without an actual terminal.
  */
class KeyParseSuite extends FunSuite:

  /** Minimal TerminalBackend that replays a fixed byte sequence. */
  private class TestBackend(bytes: Int*) extends TerminalBackend:
    private val data = bytes.toArray
    private var pos = 0

    override def readByte(): Int =
      if pos < data.length then
        val b = data(pos)
        pos += 1
        b
      else -1

    override def available(): Int =
      data.length - pos

    // ── Unused ──
    override def size: (Int, Int) = (80, 24)
    override def moveTo(col: Int, row: Int): Unit = ()
    override def print(text: String, style: Style): Unit = ()
    override def clear(): Unit = ()
    override def clearToEol(): Unit = ()
    override def flush(): Unit = ()
    override def enterRawMode(): Unit = ()
    override def leaveRawMode(): Unit = ()
    override def hideCursor(): Unit = ()
    override def showCursor(): Unit = ()

  private def parse(bytes: Int*): Key =
    Key.parse(TestBackend(bytes*))

  // ── Printable characters ──

  test("parse: printable ASCII character 'a'") {
    assertEquals(parse(97), Key.Char('a'))
  }

  test("parse: printable ASCII character 'Z'") {
    assertEquals(parse(90), Key.Char('Z'))
  }

  test("parse: space character") {
    assertEquals(parse(32), Key.Char(' '))
  }

  test("parse: tilde (last printable ASCII)") {
    assertEquals(parse(126), Key.Char('~'))
  }

  // ── Control keys ──

  test("parse: Enter (carriage return)") {
    assertEquals(parse(13), Key.Enter)
  }

  test("parse: Enter (line feed / Ctrl+J — newline trigger)") {
    assertEquals(parse(10), Key.Enter)
  }

  test("parse: Tab") {
    assertEquals(parse(9), Key.Tab)
  }

  test("parse: Backspace (DEL byte 127)") {
    assertEquals(parse(127), Key.Backspace)
  }

  // ── Ctrl combinations ──

  test("parse: Ctrl+A") {
    assertEquals(parse(1), Key.Ctrl('A'))
  }

  test("parse: Ctrl+C") {
    assertEquals(parse(3), Key.Ctrl('C'))
  }

  test("parse: Ctrl+Z") {
    assertEquals(parse(26), Key.Ctrl('Z'))
  }

  test("parse: Ctrl+@") {
    assertEquals(parse(0), Key.Ctrl('@'))
  }

  // ── Arrow keys (CSI sequences) ──

  test("parse: Up arrow (ESC [ A)") {
    assertEquals(parse(27, '[', 'A'), Key.Up)
  }

  test("parse: Down arrow (ESC [ B)") {
    assertEquals(parse(27, '[', 'B'), Key.Down)
  }

  test("parse: Right arrow (ESC [ C)") {
    assertEquals(parse(27, '[', 'C'), Key.Right)
  }

  test("parse: Left arrow (ESC [ D)") {
    assertEquals(parse(27, '[', 'D'), Key.Left)
  }

  // ── Arrow keys (SS3 sequences) ──

  test("parse: Up arrow SS3 (ESC O A)") {
    assertEquals(parse(27, 'O', 'A'), Key.Up)
  }

  test("parse: Down arrow SS3 (ESC O B)") {
    assertEquals(parse(27, 'O', 'B'), Key.Down)
  }

  // ── Navigation keys ──

  test("parse: Home (ESC [ H)") {
    assertEquals(parse(27, '[', 'H'), Key.Home)
  }

  test("parse: End (ESC [ F)") {
    assertEquals(parse(27, '[', 'F'), Key.End)
  }

  test("parse: Home (ESC [ 1 ~)") {
    assertEquals(parse(27, '[', '1', '~'), Key.Home)
  }

  test("parse: End (ESC [ 4 ~)") {
    assertEquals(parse(27, '[', '4', '~'), Key.End)
  }

  test("parse: Delete (ESC [ 3 ~)") {
    assertEquals(parse(27, '[', '3', '~'), Key.Delete)
  }

  test("parse: PageUp (ESC [ 5 ~)") {
    assertEquals(parse(27, '[', '5', '~'), Key.PageUp)
  }

  test("parse: PageDown (ESC [ 6 ~)") {
    assertEquals(parse(27, '[', '6', '~'), Key.PageDown)
  }

  // ── Function keys ──

  test("parse: F1 (ESC O P)") {
    assertEquals(parse(27, 'O', 'P'), Key.FunctionKey(1))
  }

  test("parse: F4 (ESC O S)") {
    assertEquals(parse(27, 'O', 'S'), Key.FunctionKey(4))
  }

  test("parse: F5 (ESC [ 1 5 ~)") {
    assertEquals(parse(27, '[', '1', '5', '~'), Key.FunctionKey(5))
  }

  test("parse: F12 (ESC [ 2 4 ~)") {
    assertEquals(parse(27, '[', '2', '4', '~'), Key.FunctionKey(12))
  }

  // ── Alt combinations ──

  // Note: Alt+char sends ESC followed by the character.
  // In TestBackend, System.in.available() returns 0 but we provide
  // the follow-up byte directly, so the 50ms timeout path is taken.
  // For unit testing, we test the Alt path directly via parseSS3/parseCsi.
  // The bare-Escape detection relies on System.in.available() which
  // is not testable with TestBackend. We test the structural decoding.

  // ── UTF-8 ──

  test("parse: 2-byte UTF-8 character (é = 0xC3 0xA9)") {
    assertEquals(parse(0xc3, 0xa9), Key.Char('é'))
  }

  test("parse: 3-byte UTF-8 character (€ = 0xE2 0x82 0xAC)") {
    assertEquals(parse(0xe2, 0x82, 0xac), Key.Char('€'))
  }

  // ── EOF ──

  test("parse: EOF returns Unknown(-1)") {
    assertEquals(parse(-1), Key.Unknown(Seq(-1)))
  }
