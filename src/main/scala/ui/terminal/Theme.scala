package com.frater260.nblesses

import scala.io.Source
import scala.util.{Try, Using}

/** A theme maps string keys to `Style` values.
  *
  * Keys use dot-separated namespacing by convention,
  * e.g. `chat.message.self.fg`, `status.bg`.
  */
trait Theme:
  /** Look up a style by key. */
  def get(key: String): Option[Style]

object Theme:

  /** Empty theme — every lookup returns `None`. */
  val Empty: Theme = new Theme:
    def get(key: String): Option[Style] = None

  /** Load a theme from the simple `key: value` file format.
    *
    * Format (one per line, `#` comments, blank lines ignored):
    * {{{
    *   status.bg: blue
    *   status.fg: white
    *   status.bold: true
    *   error.fg: bright-red
    *   timestamp.dim: true
    * }}}
    *
    * Multiple attributes for the same key prefix are merged into a single
    * `Style`. The attribute suffix determines which `Style` field is set:
    *   - `.fg` → foreground color
    *   - `.bg` → background color
    *   - `.bold`, `.dim`, `.italic`, `.underline`, `.reverse` → boolean flags
    *
    * If a key has no recognized attribute suffix, the whole key is treated
    * as a foreground-color-only entry (e.g. `error: red` → `Style(fg = Some(Red))`).
    */
  def load(path: String): Theme =
    Using(Source.fromFile(path)) { src =>
      fromLines(src.getLines().toSeq)
    }.getOrElse(Empty)

  /** Parse theme from lines (useful for testing without files). */
  def fromLines(lines: Seq[String]): Theme =
    val attrs = scala.collection.mutable.Map.empty[String, Style]

    for
      raw <- lines
      line = raw.trim
      if line.nonEmpty && !line.startsWith("#")
    do
      line.split(":", 2) match
        case Array(rawKey, rawValue) =>
          val fullKey = rawKey.trim
          val value = rawValue.trim

          // Determine if the last segment is a style attribute
          val lastDot = fullKey.lastIndexOf('.')
          if lastDot > 0 then
            val prefix = fullKey.substring(0, lastDot)
            val attr = fullKey.substring(lastDot + 1)
            attr match
              case "fg" =>
                parseColor(value).foreach { c =>
                  val cur = attrs.getOrElse(prefix, Style.Default)
                  attrs(prefix) = cur.withFg(c)
                }
              case "bg" =>
                parseColor(value).foreach { c =>
                  val cur = attrs.getOrElse(prefix, Style.Default)
                  attrs(prefix) = cur.withBg(c)
                }
              case "bold" if parseBool(value) =>
                val cur = attrs.getOrElse(prefix, Style.Default)
                attrs(prefix) = cur.withBold
              case "dim" if parseBool(value) =>
                val cur = attrs.getOrElse(prefix, Style.Default)
                attrs(prefix) = cur.withDim
              case "italic" if parseBool(value) =>
                val cur = attrs.getOrElse(prefix, Style.Default)
                attrs(prefix) = cur.withItalic
              case "underline" if parseBool(value) =>
                val cur = attrs.getOrElse(prefix, Style.Default)
                attrs(prefix) = cur.withUnderline
              case "reverse" if parseBool(value) =>
                val cur = attrs.getOrElse(prefix, Style.Default)
                attrs(prefix) = cur.withReverse
              case _ =>
                // Not a recognized attribute suffix — treat fullKey as the key
                parseColor(value).foreach { c =>
                  val cur = attrs.getOrElse(fullKey, Style.Default)
                  attrs(fullKey) = cur.withFg(c)
                }
          else
            // No dot — treat as a simple fg color entry
            parseColor(value).foreach { c =>
              val cur = attrs.getOrElse(fullKey, Style.Default)
              attrs(fullKey) = cur.withFg(c)
            }

        case _ => () // skip malformed lines

    val map = attrs.toMap
    new Theme:
      def get(key: String): Option[Style] = map.get(key)

  /** Parse a color name or value. */
  private def parseColor(s: String): Option[Color] =
    s.toLowerCase.replace("-", "").replace("_", "") match
      case "black"         => Some(Color.Black)
      case "red"           => Some(Color.Red)
      case "green"         => Some(Color.Green)
      case "yellow"        => Some(Color.Yellow)
      case "blue"          => Some(Color.Blue)
      case "magenta"       => Some(Color.Magenta)
      case "cyan"          => Some(Color.Cyan)
      case "white"         => Some(Color.White)
      case "brightblack"   => Some(Color.BrightBlack)
      case "brightred"     => Some(Color.BrightRed)
      case "brightgreen"   => Some(Color.BrightGreen)
      case "brightyellow"  => Some(Color.BrightYellow)
      case "brightblue"    => Some(Color.BrightBlue)
      case "brightmagenta" => Some(Color.BrightMagenta)
      case "brightcyan"    => Some(Color.BrightCyan)
      case "brightwhite"   => Some(Color.BrightWhite)
      case rgb if rgb.startsWith("#") && rgb.length == 7 =>
        Try {
          val r = Integer.parseInt(rgb.substring(1, 3), 16)
          val g = Integer.parseInt(rgb.substring(3, 5), 16)
          val b = Integer.parseInt(rgb.substring(5, 7), 16)
          Color.Rgb(r, g, b)
        }.toOption
      case _ => None

  private def parseBool(s: String): Boolean =
    s.trim.toLowerCase match
      case "true" | "yes" | "1" => true
      case _                    => false

/** Convenience helper to look up a themed style with an explicit default.
  *
  * Usage:
  * {{{
  *   given theme: Theme = Theme.load("mytheme.conf")
  *   text("Error", themed("error", Style.Default.withFg(Color.Red)))
  * }}}
  */
def themed(key: String, default: Style)(using theme: Theme): Style =
  theme.get(key).getOrElse(default)
