package com.frater260.nblesses

/** Terminal text styling attributes. */
case class Style(
    fg: Option[Color] = None,
    bg: Option[Color] = None,
    bold: Boolean = false,
    dim: Boolean = false,
    italic: Boolean = false,
    underline: Boolean = false,
    reverse: Boolean = false
) derives CanEqual:
  def withFg(c: Color): Style = copy(fg = Some(c))
  def withBg(c: Color): Style = copy(bg = Some(c))
  def withBold: Style = copy(bold = true)
  def withDim: Style = copy(dim = true)
  def withItalic: Style = copy(italic = true)
  def withUnderline: Style = copy(underline = true)
  def withReverse: Style = copy(reverse = true)

object Style:
  val Default: Style = Style()

/** Terminal colors. */
enum Color derives CanEqual:
  case Black, Red, Green, Yellow, Blue, Magenta, Cyan, White
  case BrightBlack, BrightRed, BrightGreen, BrightYellow
  case BrightBlue, BrightMagenta, BrightCyan, BrightWhite
  case Rgb(r: Int, g: Int, b: Int)
  case Ansi256(code: Int)
