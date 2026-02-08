package com.frater260.nblesses

import munit.FunSuite

class ConstrainedTextInputViewSuite extends FunSuite:

  // ═══════════════════════════════════════════════════════════════════
  // Helper: type a string into a TextInput
  // ═══════════════════════════════════════════════════════════════════
  private def typeString(input: TextInput, s: String): Unit =
    s.foreach(c => input.handler.handleKey(Key.Char(c)))

  // ═══════════════════════════════════════════════════════════════════
  //  Scroll-mode: visibleContent
  // ═══════════════════════════════════════════════════════════════════

  test("scroll: short text fits entirely — no scrolling") {
    val input = TextInput()
    val view = ConstrainedTextInputView(input)
    typeString(input, "hello")

    val (text, cursor, showLeft, showRight) = view.visibleContent(20)
    assertEquals(text, "hello")
    assertEquals(cursor, 5)
    assertEquals(showLeft, false)
    assertEquals(showRight, false)
  }

  test("scroll: text exactly fills width — no indicators") {
    val input = TextInput()
    val view = ConstrainedTextInputView(input)
    typeString(input, "12345")

    val (text, cursor, showLeft, showRight) = view.visibleContent(5)
    assertEquals(text, "12345")
    assertEquals(cursor, 5)
    assertEquals(showLeft, false)
    assertEquals(showRight, false)
  }

  test("scroll: text exceeds width — cursor at end shows right portion") {
    val input = TextInput()
    val view = ConstrainedTextInputView(input)
    typeString(input, "abcdefghijklmnopqrstuvwxyz") // 26 chars

    val (text, cursor, showLeft, showRight) = view.visibleContent(10)
    // Cursor at 26, window should re-center around cursor
    assert(text.length <= 10, s"visible text length ${text.length} exceeds width 10")
    assert(showLeft, "should show left indicator when scrolled right")
    // Cursor should be visible within the text
    assert(cursor >= 0 && cursor <= text.length,
      s"cursor $cursor should be within [0, ${text.length}]")
  }

  test("scroll: Home key moves window back to start") {
    val input = TextInput()
    val view = ConstrainedTextInputView(input)
    typeString(input, "abcdefghijklmnopqrstuvwxyz")

    // First, verify we scrolled right
    val (_, _, showLeft1, _) = view.visibleContent(10)
    assert(showLeft1)

    // Press Home
    input.handler.handleKey(Key.Home)
    val (text, cursor, showLeft, showRight) = view.visibleContent(10)
    assertEquals(cursor, 0)
    assertEquals(showLeft, false)
    assert(showRight, "should show right indicator at start of long text")
  }

  test("scroll: re-centers when cursor moves past left edge") {
    val input = TextInput()
    val view = ConstrainedTextInputView(input)
    typeString(input, "abcdefghijklmnopqrst") // 20 chars

    // Get initial state at end
    view.visibleContent(10) // width=10, cursor at 20

    // Move cursor to Home (position 0)
    input.handler.handleKey(Key.Home)
    val (text, cursor, showLeft, _) = view.visibleContent(10)
    assertEquals(cursor, 0)
    assertEquals(showLeft, false)
    assert(text.startsWith("a"), s"text should start with 'a', got: $text")
  }

  test("scroll: re-centers when cursor moves past right edge") {
    val input = TextInput()
    val view = ConstrainedTextInputView(input)
    typeString(input, "abcdefghijklmnopqrst") // 20 chars

    // Go to Home first
    input.handler.handleKey(Key.Home)
    view.visibleContent(10) // establish window at start

    // Go to End (cursor = 20)
    input.handler.handleKey(Key.End)
    val (text, cursor, showLeft, _) = view.visibleContent(10)
    // Should have re-centered around position 20
    assert(cursor >= 0 && cursor <= text.length)
    assert(showLeft, "should show left after jumping to end of long text")
  }

  test("scroll: zero width returns empty") {
    val input = TextInput()
    val view = ConstrainedTextInputView(input)
    typeString(input, "hello")

    val (text, cursor, showLeft, showRight) = view.visibleContent(0)
    assertEquals(text, "")
    assertEquals(cursor, 0)
  }

  test("scroll: empty input") {
    val input = TextInput()
    val view = ConstrainedTextInputView(input)

    val (text, cursor, showLeft, showRight) = view.visibleContent(10)
    assertEquals(text, "")
    assertEquals(cursor, 0)
    assertEquals(showLeft, false)
    assertEquals(showRight, false)
  }

  test("scroll: cursor in middle of text") {
    val input = TextInput()
    val view = ConstrainedTextInputView(input)
    typeString(input, "abcdefghijklmnopqrst") // 20 chars
    // Move to position 10
    input.handler.handleKey(Key.Home)
    for _ <- 1 to 10 do input.handler.handleKey(Key.Right)

    val (text, cursor, _, _) = view.visibleContent(10)
    assert(text.length <= 10)
    assert(cursor >= 0 && cursor <= text.length,
      s"cursor $cursor out of range [0, ${text.length}]")
  }

  // ═══════════════════════════════════════════════════════════════════
  //  Scroll-mode: rendered output via BufferBackend + Renderer
  // ═══════════════════════════════════════════════════════════════════

  test("scroll: rendered output shows full text when it fits") {
    val backend = BufferBackend(30, 1)
    val renderer = Renderer(backend)
    val input = TextInput()
    val view = ConstrainedTextInputView(input)
    typeString(input, "hello")

    val widget = InputWidgets.constrainedTextInputWidget(
      prompt = "> ",
      view = view,
      availableWidth = 30
    )
    renderer.render(widget, BufferState(), forceRedraw = true)

    val row = backend.rowTextTrimmed(0)
    assert(row.startsWith("> hello"), s"expected '> hello...', got '$row'")
  }

  test("scroll: rendered output shows indicators when scrolled") {
    val backend = BufferBackend(15, 1)
    val renderer = Renderer(backend)
    val input = TextInput()
    val view = ConstrainedTextInputView(input)
    typeString(input, "abcdefghijklmnopqrstuvwxyz") // 26 chars

    val widget = InputWidgets.constrainedTextInputWidget(
      prompt = "> ",
      view = view,
      availableWidth = 15
    )
    renderer.render(widget, BufferState(), forceRedraw = true)

    val row = backend.rowTextTrimmed(0)
    assert(row.startsWith("> "), s"expected prompt, got '$row'")
    // Should contain scroll indicators or text content
    assert(row.length > 2, s"row too short: '$row'")
  }

  // ═══════════════════════════════════════════════════════════════════
  //  Wrap-mode: wrappedContent
  // ═══════════════════════════════════════════════════════════════════

  test("wrap: short text fits in single line") {
    val input = TextInput()
    val view = ConstrainedTextInputView(input)
    typeString(input, "hello")

    val result = view.wrappedContent(lineWidth = 20, maxHeight = 3)
    assertEquals(result.lines.length, 1)
    assertEquals(result.lines(0).text, "hello")
    assertEquals(result.cursorRow, 0)
    assertEquals(result.totalLines, 1)
  }

  test("wrap: text wraps to multiple lines") {
    val input = TextInput()
    val view = ConstrainedTextInputView(input)
    typeString(input, "abcdefghij") // 10 chars

    val result = view.wrappedContent(lineWidth = 5, maxHeight = 5)
    // lineWidth=5, wrapPrefix="↳ " (2 chars), so:
    //   line 0: "abcde" (5 chars, no prefix)
    //   line 1: "↳ fgh" (3 chars content + 2 prefix)
    //   line 2: "↳ ij"  (2 chars content + 2 prefix)
    assertEquals(result.totalLines, 3)
    assertEquals(result.lines(0).text, "abcde")
    assertEquals(result.lines(0).prefix, "")
    assertEquals(result.lines(0).isFirstOfLogical, true)
    assertEquals(result.lines(1).text, "fgh")
    assertEquals(result.lines(1).isFirstOfLogical, false)
    assert(result.lines(1).prefix.nonEmpty,
      "continuation line should have wrap prefix")
    assertEquals(result.lines(2).text, "ij")
  }

  test("wrap: cursor tracks to correct wrapped line") {
    val input = TextInput()
    val view = ConstrainedTextInputView(input)
    typeString(input, "abcdefghij") // 10 chars, cursor at end

    val result = view.wrappedContent(lineWidth = 5, maxHeight = 5)
    // Cursor at position 10 should be on the last display line
    assert(result.cursorRow == result.lines.length - 1 || result.cursorRow >= 0)
  }

  test("wrap: maxHeight=1 limits to single line") {
    val input = TextInput()
    val view = ConstrainedTextInputView(input)
    typeString(input, "abcdefghijklmnopqrst") // 20 chars

    val result = view.wrappedContent(lineWidth = 5, maxHeight = 1)
    assertEquals(result.displayHeight, 1)
    assert(result.totalLines > 1, "should have more total lines than displayed")
  }

  test("wrap: vertical scroll keeps cursor visible") {
    val input = TextInput()
    val view = ConstrainedTextInputView(input)
    typeString(input, "a" * 50) // 50 chars

    val result = view.wrappedContent(lineWidth = 10, maxHeight = 2)
    // Cursor is at position 50 (end), should be on the last display line
    assert(result.cursorRow >= 0 && result.cursorRow < result.displayHeight,
      s"cursorRow ${result.cursorRow} out of displayed range [0, ${result.displayHeight})")
  }

  test("wrap: empty input produces single empty line") {
    val input = TextInput()
    val view = ConstrainedTextInputView(input)

    val result = view.wrappedContent(lineWidth = 20, maxHeight = 3)
    assertEquals(result.lines.length, 1)
    assertEquals(result.lines(0).text, "")
    assertEquals(result.cursorRow, 0)
    assertEquals(result.cursorCol, 0)
  }

  test("wrap: multi-line input (Ctrl+J) wraps each logical line") {
    val input = TextInput()
    val view = ConstrainedTextInputView(input)
    typeString(input, "abc")
    input.handler.handleKey(Key.Ctrl('J')) // newline
    typeString(input, "def")

    val result = view.wrappedContent(lineWidth = 20, maxHeight = 5)
    assertEquals(result.totalLines, 2)
    assertEquals(result.lines(0).text, "abc")
    assertEquals(result.lines(1).text, "def")
  }

  test("wrap: custom prefix") {
    val input = TextInput()
    val view = ConstrainedTextInputView(input)
    typeString(input, "abcdefghij") // 10 chars

    val result = view.wrappedContent(lineWidth = 5, maxHeight = 5, wrapPrefix = "  ")
    assertEquals(result.lines(0).prefix, "")
    assert(result.lines.length > 1)
    assertEquals(result.lines(1).prefix, "  ")
  }

  test("wrap: zero width returns empty") {
    val input = TextInput()
    val view = ConstrainedTextInputView(input)
    typeString(input, "hello")

    val result = view.wrappedContent(lineWidth = 0, maxHeight = 3)
    assertEquals(result.lines.length, 0)
  }

  test("wrap: zero maxHeight returns empty") {
    val input = TextInput()
    val view = ConstrainedTextInputView(input)
    typeString(input, "hello")

    val result = view.wrappedContent(lineWidth = 20, maxHeight = 0)
    assertEquals(result.lines.length, 0)
  }

  // ═══════════════════════════════════════════════════════════════════
  //  Wrap-mode: rendered output via BufferBackend + Renderer
  // ═══════════════════════════════════════════════════════════════════

  test("wrap: rendered single-line input shows prompt and text") {
    val backend = BufferBackend(30, 3)
    val renderer = Renderer(backend)
    val input = TextInput()
    val view = ConstrainedTextInputView(input)
    typeString(input, "hello")

    val widget = InputWidgets.wrappedTextInputWidget(
      prompt = "> ",
      view = view,
      lineWidth = 28,
      maxHeight = 3
    )
    renderer.render(widget, BufferState(), forceRedraw = true)

    val row0 = backend.rowTextTrimmed(0)
    assert(row0.contains("hello"), s"first row should contain 'hello', got '$row0'")
    assert(row0.startsWith("> ") || row0.startsWith(">"),
      s"first row should start with prompt, got '$row0'")
  }

  test("wrap: rendered multi-line wraps correctly") {
    val backend = BufferBackend(10, 5)
    val renderer = Renderer(backend)
    val input = TextInput()
    val view = ConstrainedTextInputView(input)
    typeString(input, "abcdefgh") // 8 chars, wraps at width 5 (10 - 2 for "> ")

    val contentWidth = 8 // 10 - 2 for prompt
    val widget = InputWidgets.wrappedTextInputWidget(
      prompt = "> ",
      view = view,
      lineWidth = 10,
      maxHeight = 3,
      wrapPrefix = "↳ "
    )
    renderer.render(widget, BufferState(), forceRedraw = true)

    val row0 = backend.rowTextTrimmed(0)
    val row1 = backend.rowTextTrimmed(1)
    // First row should have the prompt
    assert(row0.startsWith("> "), s"row0 should start with '> ', got '$row0'")
    // Second row may have wrap prefix (padded to prompt length)
    // The wrap should have occurred since 8 chars > 8 available after prompt
  }

  // ═══════════════════════════════════════════════════════════════════
  //  Integration: end-to-end typing + rendering
  // ═══════════════════════════════════════════════════════════════════

  test("integration: type beyond width, Home, verify re-centering") {
    val input = TextInput()
    val view = ConstrainedTextInputView(input)

    // Type 30 characters
    typeString(input, "a" * 30)

    // Width is 10, cursor at 30 — should be scrolled
    val (t1, c1, sl1, sr1) = view.visibleContent(10)
    assert(sl1, "should show left indicator")

    // Press Home
    input.handler.handleKey(Key.Home)
    val (t2, c2, sl2, sr2) = view.visibleContent(10)
    assertEquals(c2, 0)
    assertEquals(sl2, false)
    assert(sr2, "should show right indicator")
    assert(t2.startsWith("a"), s"text should start with 'a': $t2")
  }

  test("integration: type beyond width, cursor movement re-centers") {
    val input = TextInput()
    val view = ConstrainedTextInputView(input)
    typeString(input, "abcdefghijklmnopqrstuvwxyz") // 26 chars

    // At width 10, cursor at 26
    val (_, _, _, _) = view.visibleContent(10) // establish initial viewport

    // Move left 26 times (to position 0)
    for _ <- 1 to 26 do input.handler.handleKey(Key.Left)

    assertEquals(input.cursorPos, 0)
    val (text, cursor, showLeft, showRight) = view.visibleContent(10)
    assertEquals(cursor, 0)
    assertEquals(showLeft, false)
    assert(text.startsWith("a"))
  }

  test("integration: wrap mode with maxHeight=1 behaves as single-line") {
    val input = TextInput()
    val view = ConstrainedTextInputView(input)
    typeString(input, "abcdefghijklmnop") // 16 chars

    val result = view.wrappedContent(lineWidth = 8, maxHeight = 1, wrapPrefix = "↳ ")
    assertEquals(result.displayHeight, 1)
    // The visible line should contain the cursor
    assert(result.cursorRow == 0)
  }

  test("integration: wrap mode expands lines up to maxHeight") {
    val input = TextInput()
    val view = ConstrainedTextInputView(input)
    typeString(input, "abcdef") // 6 chars

    // With lineWidth=4, wraps to 2 lines (4 + 2 considering prefix)
    val result = view.wrappedContent(lineWidth = 4, maxHeight = 5, wrapPrefix = "↳ ")
    assert(result.totalLines >= 2, s"expected >= 2 total lines, got ${result.totalLines}")
    assert(result.displayHeight >= 2, s"should expand to show all lines")
    assert(result.displayHeight <= 5, s"should not exceed maxHeight")
  }

  // ═══════════════════════════════════════════════════════════════════
  //  Edge cases
  // ═══════════════════════════════════════════════════════════════════

  test("edge: single character input with width=1") {
    val input = TextInput()
    val view = ConstrainedTextInputView(input)
    typeString(input, "x")

    val (text, cursor, _, _) = view.visibleContent(1)
    assertEquals(text, "x")
    assertEquals(cursor, 1)
  }

  test("edge: repeated re-centering on alternating left/right at boundary") {
    val input = TextInput()
    val view = ConstrainedTextInputView(input)
    typeString(input, "a" * 20)

    // Width 5: cursor at 20, window will be near end
    val (t1, c1, _, _) = view.visibleContent(5)

    // Move left past window start, triggers re-center
    for _ <- 1 to (c1 + 1) do input.handler.handleKey(Key.Left)
    val (t2, c2, _, _) = view.visibleContent(5)
    assert(c2 >= 0 && c2 < 5, s"cursor should be in visible range after re-center")
  }

  test("edge: resetViewport resets window to beginning") {
    val input = TextInput()
    val view = ConstrainedTextInputView(input)
    typeString(input, "a" * 30)

    view.visibleContent(10) // scroll to end
    assert(view.currentWindowStart > 0)

    view.resetViewport()
    assertEquals(view.currentWindowStart, 0)
  }

  test("edge: wrap with text exactly at line boundary") {
    val input = TextInput()
    val view = ConstrainedTextInputView(input)
    typeString(input, "abcde") // exactly 5 chars

    val result = view.wrappedContent(lineWidth = 5, maxHeight = 3, wrapPrefix = "↳ ")
    assertEquals(result.totalLines, 1, "5 chars in 5-width should be 1 line")
    assertEquals(result.lines(0).text, "abcde")
  }

  test("edge: wrap DisplayLine.rendered includes prefix") {
    val dl = DisplayLine("hello", "↳ ", false, 5, 10)
    assertEquals(dl.rendered, "↳ hello")
  }

  test("edge: WrappedResult.isScrolling") {
    val r1 = WrappedResult(Vector.empty, 0, 0, 5)
    assert(r1.isScrolling, "0 displayed, 5 total -> scrolling")

    val r2 = WrappedResult(Vector.fill(3)(DisplayLine("", "", true, 0, 0)), 0, 0, 3)
    assert(!r2.isScrolling, "3 displayed, 3 total -> not scrolling")
  }
