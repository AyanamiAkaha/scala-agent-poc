package com.frater260.nblesses

/** Text entry input component with editing capabilities.
  *
  * Maintains a mutable text buffer and cursor position. Handles printable
  * characters, backspace, delete, arrow keys, home, end, and enter (submit).
  * Ctrl+J inserts a newline (multi-line mode).
  *
  * This component is **not** a widget — it manages input state that UI
  * widgets can read for display via `contents` and `cursorPos`.
  *
  * {{{
  *   val input = TextInput()
  *   input.onSubmit(text => println(s"Submitted: $text"))
  *   eventLoop.push(input.handler)
  *
  *   // In UI tree, read state:
  *   binding("input", () => input.contents)
  * }}}
  */
class TextInput(
    autoPop: Boolean = false,
    autoClear: Boolean = true
):

  // ── Mutable state ──

  private val buffer: StringBuilder = StringBuilder()
  private var cursor: Int = 0
  private var submitCallback: Option[String => Unit] = None

  // ── Public read-only API ──

  /** Current buffer contents. */
  def contents: String = buffer.toString

  /** Current cursor position (0-indexed character offset). */
  def cursorPos: Int = cursor

  /** Text before the cursor. */
  def beforeCursor: String = buffer.substring(0, cursor)

  /** Text after the cursor. */
  def afterCursor: String = buffer.substring(cursor)

  // ── Configuration ──

  /** Register a callback invoked when the user presses Enter. */
  def onSubmit(callback: String => Unit): Unit =
    submitCallback = Some(callback)

  /** Clear the buffer and reset the cursor to position 0. */
  def clear(): Unit =
    buffer.clear()
    cursor = 0

  private def deleteWordBackward(): Unit =
    if cursor == 0 then return
    val before = buffer.substring(0, cursor)
    val after = buffer.substring(cursor)
    val newBefore = before.replaceFirst("\\w+\\W*$", "")
    buffer.clear()
    buffer.append(newBefore + after)
    cursor = newBefore.length

  // ── InputHandler ──

  /** The `InputHandler` to push onto the `EventLoop` stack. */
  val handler: InputHandler = new InputHandler:

    override def handleKey(key: Key): HandlerResult =
      key match
        // ── Submit ──
        case Key.Enter =>
          val text = buffer.toString
          if autoClear then clear()
          submitCallback.foreach(cb => cb(text))
          if autoPop then HandlerResult.ConsumedAndPop
          else HandlerResult.Consumed

        // ── Insert newline (Ctrl+J) ──
        case Key.Ctrl('J') =>
          buffer.insert(cursor, '\n')
          cursor += 1
          HandlerResult.Consumed
        
        // ── Delete word backward (Ctrl+W) ──
        case Key.Ctrl('W') =>
          deleteWordBackward()
          HandlerResult.Consumed

        // ── Backspace ──
        case Key.Backspace =>
          if cursor > 0 then
            cursor -= 1
            buffer.deleteCharAt(cursor)
          HandlerResult.Consumed

        // ── Delete ──
        case Key.Delete =>
          if cursor < buffer.length then
            buffer.deleteCharAt(cursor)
          HandlerResult.Consumed

        // ── Cursor movement ──
        case Key.Left =>
          if cursor > 0 then cursor -= 1
          HandlerResult.Consumed

        case Key.Right =>
          if cursor < buffer.length then cursor += 1
          HandlerResult.Consumed

        case Key.Home =>
          cursor = 0
          HandlerResult.Consumed
        
        case Key.Ctrl('A') =>
          cursor = 0
          HandlerResult.Consumed

        case Key.End =>
          cursor = buffer.length
          HandlerResult.Consumed
        
        case Key.Ctrl('E') =>
          cursor = buffer.length
          HandlerResult.Consumed

        // ── Printable characters ──
        case Key.Char(c) =>
          buffer.insert(cursor, c)
          cursor += 1
          HandlerResult.Consumed

        // ── Everything else passes through ──
        case _ =>
          HandlerResult.PassThrough
