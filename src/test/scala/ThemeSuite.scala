package com.frater260.nblesses

import munit.FunSuite

class ThemeSuite extends FunSuite:

  test("empty theme returns None for all keys") {
    val theme = Theme.Empty
    assertEquals(theme.get("anything"), None)
  }

  test("parse fg color") {
    val theme = Theme.fromLines(Seq("error.fg: red"))
    val style = theme.get("error")
    assert(style.isDefined)
    assertEquals(style.get.fg, Some(Color.Red))
  }

  test("parse bg color") {
    val theme = Theme.fromLines(Seq("status.bg: blue"))
    val style = theme.get("status")
    assert(style.isDefined)
    assertEquals(style.get.bg, Some(Color.Blue))
  }

  test("parse bold flag") {
    val theme = Theme.fromLines(Seq("header.bold: true"))
    val style = theme.get("header")
    assert(style.isDefined)
    assertEquals(style.get.bold, true)
  }

  test("parse dim flag") {
    val theme = Theme.fromLines(Seq("timestamp.dim: true"))
    val style = theme.get("timestamp")
    assert(style.isDefined)
    assertEquals(style.get.dim, true)
  }

  test("merge multiple attributes for same prefix") {
    val theme = Theme.fromLines(Seq(
      "status.fg: white",
      "status.bg: blue",
      "status.bold: true"
    ))
    val style = theme.get("status")
    assert(style.isDefined)
    assertEquals(style.get.fg, Some(Color.White))
    assertEquals(style.get.bg, Some(Color.Blue))
    assertEquals(style.get.bold, true)
  }

  test("comments and blank lines are ignored") {
    val theme = Theme.fromLines(Seq(
      "# This is a comment",
      "",
      "error.fg: red",
      "  # another comment",
      "  "
    ))
    val style = theme.get("error")
    assert(style.isDefined)
    assertEquals(style.get.fg, Some(Color.Red))
  }

  test("bright colors with hyphen") {
    val theme = Theme.fromLines(Seq("warn.fg: bright-yellow"))
    val style = theme.get("warn")
    assert(style.isDefined)
    assertEquals(style.get.fg, Some(Color.BrightYellow))
  }

  test("hex RGB color") {
    val theme = Theme.fromLines(Seq("custom.fg: #ff8000"))
    val style = theme.get("custom")
    assert(style.isDefined)
    assertEquals(style.get.fg, Some(Color.Rgb(255, 128, 0)))
  }

  test("simple key without dot treated as fg") {
    val theme = Theme.fromLines(Seq("error: red"))
    val style = theme.get("error")
    assert(style.isDefined)
    assertEquals(style.get.fg, Some(Color.Red))
  }

  test("dotted key with unrecognized suffix treated as fg") {
    val theme = Theme.fromLines(Seq("chat.message.self: green"))
    val style = theme.get("chat.message.self")
    assert(style.isDefined)
    assertEquals(style.get.fg, Some(Color.Green))
  }

  test("themed helper uses theme when key exists") {
    given Theme = Theme.fromLines(Seq("error.fg: cyan"))
    val style = themed("error", Style.Default.withFg(Color.Red))
    assertEquals(style.fg, Some(Color.Cyan))
  }

  test("themed helper falls back to default when key missing") {
    given Theme = Theme.Empty
    val fallback = Style.Default.withFg(Color.Red)
    val style = themed("error", fallback)
    assertEquals(style, fallback)
  }

  test("false boolean flags are not applied") {
    val theme = Theme.fromLines(Seq("header.bold: false"))
    // "false" doesn't match parseBool, so no entry is created
    assertEquals(theme.get("header"), None)
  }
