package com.frater260.nblesses

import munit.FunSuite

class TextInputSuite extends FunSuite:

  // ── Basic text entry ──

  test("initial state: empty buffer and cursor at 0") {
    val input = TextInput()
    assertEquals(input.contents, "")
    assertEquals(input.cursorPos, 0)
  }

  test("typing characters appends to buffer") {
    val input = TextInput()
    input.handler.handleKey(Key.Char('h'))
    input.handler.handleKey(Key.Char('i'))
    assertEquals(input.contents, "hi")
    assertEquals(input.cursorPos, 2)
  }

  test("typing returns Consumed") {
    val input = TextInput()
    val result = input.handler.handleKey(Key.Char('a'))
    assertEquals(result, HandlerResult.Consumed)
  }

  // ── Backspace ──

  test("backspace deletes character before cursor") {
    val input = TextInput()
    input.handler.handleKey(Key.Char('a'))
    input.handler.handleKey(Key.Char('b'))
    input.handler.handleKey(Key.Char('c'))
    input.handler.handleKey(Key.Backspace)
    assertEquals(input.contents, "ab")
    assertEquals(input.cursorPos, 2)
  }

  test("backspace at position 0 does nothing") {
    val input = TextInput()
    val result = input.handler.handleKey(Key.Backspace)
    assertEquals(result, HandlerResult.Consumed)
    assertEquals(input.contents, "")
    assertEquals(input.cursorPos, 0)
  }

  // ── Delete ──

  test("delete removes character at cursor") {
    val input = TextInput()
    input.handler.handleKey(Key.Char('a'))
    input.handler.handleKey(Key.Char('b'))
    input.handler.handleKey(Key.Left)
    input.handler.handleKey(Key.Left)
    input.handler.handleKey(Key.Delete)
    assertEquals(input.contents, "b")
    assertEquals(input.cursorPos, 0)
  }

  test("delete at end of buffer does nothing") {
    val input = TextInput()
    input.handler.handleKey(Key.Char('a'))
    input.handler.handleKey(Key.Delete)
    assertEquals(input.contents, "a")
    assertEquals(input.cursorPos, 1)
  }

  // ── Cursor movement ──

  test("left arrow moves cursor left") {
    val input = TextInput()
    input.handler.handleKey(Key.Char('a'))
    input.handler.handleKey(Key.Char('b'))
    input.handler.handleKey(Key.Left)
    assertEquals(input.cursorPos, 1)
  }

  test("left arrow at 0 stays at 0") {
    val input = TextInput()
    input.handler.handleKey(Key.Left)
    assertEquals(input.cursorPos, 0)
  }

  test("right arrow moves cursor right") {
    val input = TextInput()
    input.handler.handleKey(Key.Char('a'))
    input.handler.handleKey(Key.Char('b'))
    input.handler.handleKey(Key.Left)
    input.handler.handleKey(Key.Left)
    input.handler.handleKey(Key.Right)
    assertEquals(input.cursorPos, 1)
  }

  test("right arrow at end stays at end") {
    val input = TextInput()
    input.handler.handleKey(Key.Char('a'))
    input.handler.handleKey(Key.Right)
    assertEquals(input.cursorPos, 1)
  }

  test("home moves cursor to start") {
    val input = TextInput()
    input.handler.handleKey(Key.Char('a'))
    input.handler.handleKey(Key.Char('b'))
    input.handler.handleKey(Key.Char('c'))
    input.handler.handleKey(Key.Home)
    assertEquals(input.cursorPos, 0)
  }

  test("end moves cursor to end") {
    val input = TextInput()
    input.handler.handleKey(Key.Char('a'))
    input.handler.handleKey(Key.Char('b'))
    input.handler.handleKey(Key.Home)
    input.handler.handleKey(Key.End)
    assertEquals(input.cursorPos, 2)
  }

  // ── Insert in middle ──

  test("typing with cursor in middle inserts at cursor position") {
    val input = TextInput()
    input.handler.handleKey(Key.Char('a'))
    input.handler.handleKey(Key.Char('c'))
    input.handler.handleKey(Key.Left)
    input.handler.handleKey(Key.Char('b'))
    assertEquals(input.contents, "abc")
    assertEquals(input.cursorPos, 2)
  }

  // ── Submit (Enter) ──

  test("enter fires onSubmit callback with buffer contents") {
    val input = TextInput()
    var submitted = ""
    input.onSubmit(text => submitted = text)
    input.handler.handleKey(Key.Char('h'))
    input.handler.handleKey(Key.Char('i'))
    input.handler.handleKey(Key.Enter)
    assertEquals(submitted, "hi")
  }

  test("enter with autoClear=true clears buffer after submit") {
    val input = TextInput(autoClear = true)
    input.onSubmit(_ => ())
    input.handler.handleKey(Key.Char('a'))
    input.handler.handleKey(Key.Enter)
    assertEquals(input.contents, "")
    assertEquals(input.cursorPos, 0)
  }

  test("enter with autoClear=false keeps buffer after submit") {
    val input = TextInput(autoClear = false)
    input.onSubmit(_ => ())
    input.handler.handleKey(Key.Char('a'))
    input.handler.handleKey(Key.Enter)
    assertEquals(input.contents, "a")
  }

  test("enter with autoPop=true returns ConsumedAndPop") {
    val input = TextInput(autoPop = true)
    input.onSubmit(_ => ())
    input.handler.handleKey(Key.Char('a'))
    val result = input.handler.handleKey(Key.Enter)
    assertEquals(result, HandlerResult.ConsumedAndPop)
  }

  test("enter with autoPop=false returns Consumed") {
    val input = TextInput(autoPop = false)
    input.onSubmit(_ => ())
    input.handler.handleKey(Key.Char('a'))
    val result = input.handler.handleKey(Key.Enter)
    assertEquals(result, HandlerResult.Consumed)
  }

  test("enter without onSubmit callback still returns Consumed") {
    val input = TextInput()
    input.handler.handleKey(Key.Char('a'))
    val result = input.handler.handleKey(Key.Enter)
    assertEquals(result, HandlerResult.Consumed)
  }

  // ── Multi-line (Ctrl+J) ──

  test("Ctrl+J inserts newline into buffer") {
    val input = TextInput()
    input.handler.handleKey(Key.Char('a'))
    input.handler.handleKey(Key.Ctrl('J'))
    input.handler.handleKey(Key.Char('b'))
    assertEquals(input.contents, "a\nb")
    assertEquals(input.cursorPos, 3)
  }

  // ── Pass-through ──

  test("Ctrl+C passes through") {
    val input = TextInput()
    val result = input.handler.handleKey(Key.Ctrl('C'))
    assertEquals(result, HandlerResult.PassThrough)
  }

  test("PageUp passes through") {
    val input = TextInput()
    val result = input.handler.handleKey(Key.PageUp)
    assertEquals(result, HandlerResult.PassThrough)
  }

  test("Escape passes through") {
    val input = TextInput()
    val result = input.handler.handleKey(Key.Escape)
    assertEquals(result, HandlerResult.PassThrough)
  }

  test("function keys pass through") {
    val input = TextInput()
    val result = input.handler.handleKey(Key.FunctionKey(1))
    assertEquals(result, HandlerResult.PassThrough)
  }

  // ── Clear ──

  test("clear resets buffer and cursor") {
    val input = TextInput()
    input.handler.handleKey(Key.Char('a'))
    input.handler.handleKey(Key.Char('b'))
    input.clear()
    assertEquals(input.contents, "")
    assertEquals(input.cursorPos, 0)
  }

  // ── beforeCursor / afterCursor ──

  test("beforeCursor and afterCursor split at cursor position") {
    val input = TextInput()
    input.handler.handleKey(Key.Char('a'))
    input.handler.handleKey(Key.Char('b'))
    input.handler.handleKey(Key.Char('c'))
    input.handler.handleKey(Key.Left)
    assertEquals(input.beforeCursor, "ab")
    assertEquals(input.afterCursor, "c")
  }
