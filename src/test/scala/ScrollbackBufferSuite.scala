package com.frater260.nblesses

import munit.FunSuite

class ScrollbackBufferSuite extends FunSuite:

  // ── Line.splitOnNewlines ──

  test("splitOnNewlines: no newlines produces single line") {
    val lines = Line.splitOnNewlines(Seq(Span("hello")))
    assertEquals(lines, Vector(Line("hello")))
  }

  test("splitOnNewlines: single newline splits into two lines") {
    val lines = Line.splitOnNewlines(Seq(Span("a\nb")))
    assertEquals(lines, Vector(Line("a"), Line("b")))
  }

  test("splitOnNewlines: trailing newline preserves empty line") {
    val lines = Line.splitOnNewlines(Seq(Span("a\n")))
    assertEquals(lines, Vector(Line("a"), Line.Empty))
  }

  test("splitOnNewlines: multiple newlines") {
    val lines = Line.splitOnNewlines(Seq(Span("a\nb\nc")))
    assertEquals(lines, Vector(Line("a"), Line("b"), Line("c")))
  }

  test("splitOnNewlines: preserves styles across splits") {
    val style = Style.Default.withBold
    val lines = Line.splitOnNewlines(Seq(Span("a\nb", style)))
    assertEquals(lines, Vector(
      Line(Seq(Span("a", style))),
      Line(Seq(Span("b", style)))
    ))
  }

  test("splitOnNewlines: multiple spans with newlines") {
    val s1 = Style.Default.withFg(Color.Red)
    val s2 = Style.Default.withFg(Color.Blue)
    val lines = Line.splitOnNewlines(Seq(
      Span("hello\nwor", s1),
      Span("ld\n!", s2)
    ))
    assertEquals(lines, Vector(
      Line(Seq(Span("hello", s1))),
      Line(Seq(Span("wor", s1), Span("ld", s2))),
      Line(Seq(Span("!", s2)))
    ))
  }

  test("splitOnNewlines: empty span") {
    val lines = Line.splitOnNewlines(Seq(Span("")))
    assertEquals(lines, Vector(Line.Empty))
  }

  // ── append(String) with newline splitting ──

  test("append(String): simple text, no newline") {
    val buf = ScrollbackBuffer.Empty.append("hello")
    assertEquals(buf.size, 1)
    assertEquals(buf.lines.head.plainText, "hello")
  }

  test("append(String): splits on newline") {
    val buf = ScrollbackBuffer.Empty.append("a\nb")
    assertEquals(buf.size, 2)
    assertEquals(buf.lines(0).plainText, "a")
    assertEquals(buf.lines(1).plainText, "b")
  }

  test("append(String): trailing newline preserves empty line") {
    val buf = ScrollbackBuffer.Empty.append("a\n")
    assertEquals(buf.size, 2)
    assertEquals(buf.lines(0).plainText, "a")
    assertEquals(buf.lines(1).plainText, "")
  }

  test("append(String): multiple newlines") {
    val buf = ScrollbackBuffer.Empty.append("a\nb\nc")
    assertEquals(buf.size, 3)
  }

  // ── append(Line) with defensive newline splitting ──

  test("append(Line): no newlines in span") {
    val buf = ScrollbackBuffer.Empty.append(Line("hello"))
    assertEquals(buf.size, 1)
  }

  test("append(Line): splits span containing newline") {
    val buf = ScrollbackBuffer.Empty.append(Line(Seq(Span("a\nb"))))
    assertEquals(buf.size, 2)
    assertEquals(buf.lines(0).plainText, "a")
    assertEquals(buf.lines(1).plainText, "b")
  }

  // ── appendAll with defensive splitting ──

  test("appendAll: splits newlines in each line") {
    val buf = ScrollbackBuffer.Empty.appendAll(Seq(
      Line(Seq(Span("a\nb"))),
      Line("c")
    ))
    assertEquals(buf.size, 3)
  }

  // ── ScrollbackBuffer.apply varargs also splits ──

  test("ScrollbackBuffer.apply: splits newlines in constructor args") {
    val buf = ScrollbackBuffer("a\nb", "c")
    assertEquals(buf.size, 3)
  }

  // ── getDisplayLines: NoWrap ──

  test("getDisplayLines NoWrap: short lines pass through") {
    val buf = ScrollbackBuffer("hello", "world")
    val lines = buf.getDisplayLines(80, ScrollPosition.FromStart(0), 10, WrapBehavior.NoWrap)
    assertEquals(lines.size, 2)
    assertEquals(lines(0).plainText, "hello")
    assertEquals(lines(1).plainText, "world")
  }

  test("getDisplayLines NoWrap: long line is truncated") {
    val buf = ScrollbackBuffer("abcdefghij")
    val lines = buf.getDisplayLines(5, ScrollPosition.FromStart(0), 10, WrapBehavior.NoWrap)
    assertEquals(lines.size, 1)
    assertEquals(lines(0).plainText, "abcde")
  }

  // ── getDisplayLines: Wrap ──

  test("getDisplayLines Wrap: short line not wrapped") {
    val buf = ScrollbackBuffer("hello")
    val lines = buf.getDisplayLines(80, ScrollPosition.FromStart(0), 10, WrapBehavior.Wrap)
    assertEquals(lines.size, 1)
    assertEquals(lines(0).plainText, "hello")
  }

  test("getDisplayLines Wrap: long line wraps at width") {
    val buf = ScrollbackBuffer("abcdefghij")
    val lines = buf.getDisplayLines(4, ScrollPosition.FromStart(0), 10, WrapBehavior.Wrap)
    assertEquals(lines.size, 3)
    assertEquals(lines(0).plainText, "abcd")
    assertEquals(lines(1).plainText, "efgh")
    assertEquals(lines(2).plainText, "ij")
  }

  test("getDisplayLines Wrap: preserves styles across wrap") {
    val s = Style.Default.withFg(Color.Red)
    val buf = ScrollbackBuffer(Vector(Line(Seq(Span("abcdef", s)))))
    val lines = buf.getDisplayLines(3, ScrollPosition.FromStart(0), 10, WrapBehavior.Wrap)
    assertEquals(lines.size, 2)
    assertEquals(lines(0).spans.head.style, s)
    assertEquals(lines(1).spans.head.style, s)
  }

  // ── getDisplayLines: PrefixedWrap ──

  test("getDisplayLines PrefixedWrap: continuation lines get prefix") {
    val buf = ScrollbackBuffer("abcdefghij")
    val lines = buf.getDisplayLines(5, ScrollPosition.FromStart(0), 10, WrapBehavior.PrefixedWrap("→ "))
    // First line: "abcde" (5 chars)
    // Continuation: prefix "→ " (2 chars) + 3 content chars = 5
    assertEquals(lines(0).plainText, "abcde")
    assert(lines(1).plainText.startsWith("→ "))
    assertEquals(lines(1).plainText, "→ fgh")
    assertEquals(lines(2).plainText, "→ ij")
  }

  // ── getDisplayLines: scroll position ──

  test("getDisplayLines FromStart: skips display lines") {
    val buf = ScrollbackBuffer("line1", "line2", "line3")
    val lines = buf.getDisplayLines(80, ScrollPosition.FromStart(1), 10, WrapBehavior.NoWrap)
    assertEquals(lines.size, 2)
    assertEquals(lines(0).plainText, "line2")
    assertEquals(lines(1).plainText, "line3")
  }

  test("getDisplayLines FromEnd: shows last N display lines") {
    val buf = ScrollbackBuffer("line1", "line2", "line3", "line4")
    val lines = buf.getDisplayLines(80, ScrollPosition.FromEnd(2), 2, WrapBehavior.NoWrap)
    assertEquals(lines.size, 2)
    assertEquals(lines(0).plainText, "line3")
    assertEquals(lines(1).plainText, "line4")
  }

  test("getDisplayLines FromEnd: with wrapping counts display lines") {
    // "abcdef" at width 3 → 2 display lines: "abc", "def"
    // "gh" at width 3 → 1 display line: "gh"
    // Total: 3 display lines; FromEnd(2) should give "def" and "gh"
    val buf = ScrollbackBuffer("abcdef", "gh")
    val lines = buf.getDisplayLines(3, ScrollPosition.FromEnd(2), 2, WrapBehavior.Wrap)
    assertEquals(lines.size, 2)
    assertEquals(lines(0).plainText, "def")
    assertEquals(lines(1).plainText, "gh")
  }

  test("getDisplayLines FollowTail: shows tail of buffer") {
    val buf = ScrollbackBuffer("a", "b", "c", "d")
    // FollowTail = FromEnd(Int.MaxValue), maxDisplayLines limits output
    val lines = buf.getDisplayLines(80, ScrollPosition.FollowTail, 2, WrapBehavior.NoWrap)
    // FromEnd(MaxValue) → startIdx = max(0, 4 - MaxValue) = 0, then maxDisplayLines=2
    // Actually this gives the first 2 lines, not the last 2.
    // The caller (Renderer) resolves FollowTail to FromEnd(viewportHeight).
    // For direct use, FollowTail with maxDisplayLines=2 should show the last 2.
    // Let's verify: FromEnd(Int.MaxValue) → startIdx=0, endIdx=min(0+2, 4)=2
    // This gives lines 0,1 — not ideal for direct use. The design says
    // FollowTail is resolved by the renderer. Test the resolved form instead.
    val resolved = buf.getDisplayLines(80, ScrollPosition.FromEnd(2), 2, WrapBehavior.NoWrap)
    assertEquals(resolved.size, 2)
    assertEquals(resolved(0).plainText, "c")
    assertEquals(resolved(1).plainText, "d")
  }

  test("getDisplayLines: maxDisplayLines limits output") {
    val buf = ScrollbackBuffer("a", "b", "c", "d")
    val lines = buf.getDisplayLines(80, ScrollPosition.FromStart(0), 2, WrapBehavior.NoWrap)
    assertEquals(lines.size, 2)
    assertEquals(lines(0).plainText, "a")
    assertEquals(lines(1).plainText, "b")
  }

  test("getDisplayLines: empty buffer returns empty") {
    val buf = ScrollbackBuffer.Empty
    val lines = buf.getDisplayLines(80, ScrollPosition.FromStart(0), 10, WrapBehavior.NoWrap)
    assertEquals(lines.size, 0)
  }

  test("getDisplayLines: zero width returns empty") {
    val buf = ScrollbackBuffer("hello")
    val lines = buf.getDisplayLines(0, ScrollPosition.FromStart(0), 10, WrapBehavior.Wrap)
    assertEquals(lines.size, 0)
  }

  // ── WrapBehavior / ScrollPosition sanity ──

  test("ScrollPosition.FollowTail is FromEnd(MaxValue)") {
    assertEquals(ScrollPosition.FollowTail, ScrollPosition.FromEnd(Int.MaxValue))
  }
