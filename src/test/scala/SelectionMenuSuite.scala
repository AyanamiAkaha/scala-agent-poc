package com.frater260.nblesses

import munit.FunSuite

class SelectionMenuSuite extends FunSuite:

  private class MenuFixture(autoPop: Boolean = true):
    val log: scala.collection.mutable.ListBuffer[String] =
      scala.collection.mutable.ListBuffer.empty
    val menu: SelectionMenu = SelectionMenu(
      Seq(
        ('s', "Save", () => log += "save"),
        ('q', "Quit", () => log += "quit"),
        ('h', "Help", () => log += "help")
      ),
      autoPop = autoPop
    )

  // ── Initial state ──

  test("initial selectedIndex is 0") {
    val f = MenuFixture()
    assertEquals(f.menu.selectedIndex, 0)
  }

  test("initial selectedOption is first option") {
    val f = MenuFixture()
    val (key, label, _) = f.menu.selectedOption
    assertEquals(key, 's')
    assertEquals(label, "Save")
  }

  // ── Navigation ──

  test("Down arrow moves selection down") {
    val f = MenuFixture()
    f.menu.handler.handleKey(Key.Down)
    assertEquals(f.menu.selectedIndex, 1)
  }

  test("Up arrow moves selection up") {
    val f = MenuFixture()
    f.menu.handler.handleKey(Key.Down)
    f.menu.handler.handleKey(Key.Down)
    f.menu.handler.handleKey(Key.Up)
    assertEquals(f.menu.selectedIndex, 1)
  }

  test("Down arrow at bottom stays at bottom") {
    val f = MenuFixture()
    f.menu.handler.handleKey(Key.Down)
    f.menu.handler.handleKey(Key.Down)
    f.menu.handler.handleKey(Key.Down) // past end
    assertEquals(f.menu.selectedIndex, 2)
  }

  test("Up arrow at top stays at top") {
    val f = MenuFixture()
    f.menu.handler.handleKey(Key.Up)
    assertEquals(f.menu.selectedIndex, 0)
  }

  test("navigation returns Consumed") {
    val f = MenuFixture()
    assertEquals(f.menu.handler.handleKey(Key.Down), HandlerResult.Consumed)
    assertEquals(f.menu.handler.handleKey(Key.Up), HandlerResult.Consumed)
  }

  // ── Enter to confirm ──

  test("Enter triggers selected option's handler") {
    val f = MenuFixture(autoPop = false)
    f.menu.handler.handleKey(Key.Down) // select "Quit"
    f.menu.handler.handleKey(Key.Enter)
    assertEquals(f.log.toList, List("quit"))
  }

  test("Enter with autoPop=true returns ConsumedAndPop") {
    val f = MenuFixture(autoPop = true)
    val result = f.menu.handler.handleKey(Key.Enter)
    assertEquals(result, HandlerResult.ConsumedAndPop)
  }

  test("Enter with autoPop=false returns Consumed") {
    val f = MenuFixture(autoPop = false)
    val result = f.menu.handler.handleKey(Key.Enter)
    assertEquals(result, HandlerResult.Consumed)
  }

  // ── Direct shortcut key ──

  test("pressing shortcut key triggers matching option") {
    val f = MenuFixture(autoPop = false)
    f.menu.handler.handleKey(Key.Char('h'))
    assertEquals(f.log.toList, List("help"))
  }

  test("pressing shortcut key updates selectedIndex") {
    val f = MenuFixture(autoPop = false)
    f.menu.handler.handleKey(Key.Char('q'))
    assertEquals(f.menu.selectedIndex, 1)
  }

  test("shortcut key with autoPop=true returns ConsumedAndPop") {
    val f = MenuFixture(autoPop = true)
    val result = f.menu.handler.handleKey(Key.Char('s'))
    assertEquals(result, HandlerResult.ConsumedAndPop)
  }

  test("non-matching character is consumed (prevents leak-through)") {
    val f = MenuFixture()
    val result = f.menu.handler.handleKey(Key.Char('x'))
    assertEquals(result, HandlerResult.Consumed)
    assertEquals(f.log.toList, List.empty)
  }

  // ── Escape ──

  test("Escape triggers cancel callback") {
    val f = MenuFixture(autoPop = false)
    var cancelled = false
    f.menu.onCancel(() => cancelled = true)
    f.menu.handler.handleKey(Key.Escape)
    assert(cancelled)
  }

  test("Escape with autoPop=true returns ConsumedAndPop") {
    val f = MenuFixture(autoPop = true)
    val result = f.menu.handler.handleKey(Key.Escape)
    assertEquals(result, HandlerResult.ConsumedAndPop)
  }

  test("Escape without cancel callback still returns result") {
    val f = MenuFixture(autoPop = false)
    val result = f.menu.handler.handleKey(Key.Escape)
    assertEquals(result, HandlerResult.Consumed)
  }

  // ── Pass-through ──

  test("Ctrl combinations pass through") {
    val f = MenuFixture()
    val result = f.menu.handler.handleKey(Key.Ctrl('C'))
    assertEquals(result, HandlerResult.PassThrough)
  }

  // ── Consume other keys ──

  test("Tab is consumed") {
    val f = MenuFixture()
    val result = f.menu.handler.handleKey(Key.Tab)
    assertEquals(result, HandlerResult.Consumed)
  }

  test("Backspace is consumed") {
    val f = MenuFixture()
    val result = f.menu.handler.handleKey(Key.Backspace)
    assertEquals(result, HandlerResult.Consumed)
  }
