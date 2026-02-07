package com.frater260.nblesses

/** The `ui` string interpolator captures static text and dynamic expressions
  * (thunks) and produces an `HStack` of `Text` and `Binding` nodes.
  *
  * Usage:
  * {{{
  *   import com.frater260.nblesses.UiInterpolator.*
  *
  *   val label = ui"Hello, ${name.get}! You have ${count.get} items."
  * }}}
  *
  * Each interpolated expression becomes a `Widget.Binding` with a stable id
  * derived from its position in the interpolated string. Static parts become
  * `Widget.Text` nodes. The whole thing is wrapped in an `HStack`.
  */
object UiInterpolator:

  /** Implicit conversion to add the `ui` interpolator to `StringContext`. */
  extension (sc: StringContext)
    /** Build a widget from an interpolated string.
      *
      * Every `${}` hole is captured as a `() => String` thunk (by-name) via
      * the macro-expanded helper.
      */
    def ui(args: (() => String)*): Widget =
      val parts = sc.parts.iterator
      val bindings = args.iterator
      val children = scala.collection.mutable.ArrayBuffer.empty[Widget]
      var bindingIndex = 0

      // Interleave static text and binding nodes
      while parts.hasNext do
        val text = parts.next()
        if text.nonEmpty then children += Widget.Text(text)
        if bindings.hasNext then
          val thunk = bindings.next()
          val id = s"ui_binding_$bindingIndex"
          children += Widget.Binding(id, thunk)
          bindingIndex += 1

      children.size match
        case 0 => Widget.Text("")
        case 1 => children.head
        case _ => Widget.HStack(children.toSeq)
