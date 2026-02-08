package com.frater260.nblesses

/** Menu selection input component.
  *
  * Presents a list of options with shortcut characters. Handles arrow-key
  * navigation, Enter to confirm selection, Escape to cancel, and direct
  * character-key selection.
  *
  * This component is **not** a widget — it manages selection state that UI
  * widgets can read for display via `selectedIndex` and `options`.
  *
  * {{{
  *   val menu = SelectionMenu(Seq(
  *     ('s', "Save",   () => save()),
  *     ('q', "Quit",   () => quit()),
  *     ('h', "Help",   () => showHelp())
  *   ))
  *   menu.onCancel(() => closeMenu())
  *   eventLoop.push(menu.handler)
  * }}}
  */
class SelectionMenu(
    val options: Seq[(Char, String, () => Unit)],
    autoPop: Boolean = true
):

  // ── Mutable state ──

  private var selected: Int = 0
  private var cancelCallback: Option[() => Unit] = None

  // ── Public read-only API ──

  /** Index of the currently highlighted option. */
  def selectedIndex: Int = selected

  /** The currently highlighted option tuple. */
  def selectedOption: (Char, String, () => Unit) = options(selected)

  // ── Configuration ──

  /** Register a callback invoked when the user presses Escape. */
  def onCancel(callback: () => Unit): Unit =
    cancelCallback = Some(callback)

  // ── InputHandler ──

  /** The `InputHandler` to push onto the `EventLoop` stack. */
  val handler: InputHandler = new InputHandler:

    override def handleKey(key: Key): HandlerResult =
      key match
        // ── Navigation ──
        case Key.Up =>
          if selected > 0 then selected -= 1
          HandlerResult.Consumed

        case Key.Down =>
          if selected < options.length - 1 then selected += 1
          HandlerResult.Consumed

        // ── Confirm selection ──
        case Key.Enter =>
          val (_, _, action) = options(selected)
          action()
          if autoPop then HandlerResult.ConsumedAndPop
          else HandlerResult.Consumed

        // ── Cancel ──
        case Key.Escape =>
          cancelCallback.foreach(cb => cb())
          if autoPop then HandlerResult.ConsumedAndPop
          else HandlerResult.Consumed

        // ── Direct shortcut key ──
        case Key.Char(c) =>
          options.indexWhere(_._1 == c) match
            case -1 =>
              // Consume non-Ctrl characters to prevent accidental triggers
              HandlerResult.Consumed
            case idx =>
              selected = idx
              val (_, _, action) = options(idx)
              action()
              if autoPop then HandlerResult.ConsumedAndPop
              else HandlerResult.Consumed

        // ── Pass Ctrl combinations through ──
        case Key.Ctrl(_) => HandlerResult.PassThrough

        // ── Consume everything else (prevent leak-through) ──
        case _ => HandlerResult.Consumed
