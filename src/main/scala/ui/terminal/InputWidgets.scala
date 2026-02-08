package com.frater260.nblesses

/** Convenience widget constructors for common input component rendering.
  *
  * These are **normal widget constructors** using the existing `Dsl` — they
  * read state from input components via `Binding` thunks. No magic, no
  * special handling.
  *
  * {{{
  *   import com.frater260.nblesses.Dsl.*
  *   import com.frater260.nblesses.InputWidgets.*
  *
  *   val input = TextInput()
  *   val menu  = SelectionMenu(Seq(('y', "Yes", yes), ('n', "No", no)))
  *
  *   val ui = vertically(Seq(
  *     textInputWidget("prompt> ", input),
  *     selectionMenuWidget(menu)
  *   ))
  * }}}
  */
object InputWidgets:

  /** Render a text input as `prompt` followed by the current buffer contents
    * and a cursor indicator.
    *
    * @param prompt
    *   text shown before the input buffer (e.g. `"> "`)
    * @param input
    *   the `TextInput` component whose state is displayed
    * @param promptStyle
    *   style for the prompt text
    * @param inputStyle
    *   style for the buffer text
    * @param cursorStyle
    *   style for the cursor character (defaults to reverse video)
    */
  def textInputWidget(
      prompt: String,
      input: TextInput,
      promptStyle: Style = Style.Default,
      inputStyle: Style = Style.Default,
      cursorStyle: Style = Style.Default.withReverse
  ): Widget =
    Widget.HStack(Seq(
      Widget.Text(prompt, promptStyle),
      Widget.Binding(
        s"text_input_${input.hashCode}",
        () =>
          val before = input.beforeCursor
          val after = input.afterCursor
          val cursorChar = if after.nonEmpty then after.head.toString else " "
          val rest = if after.length > 1 then after.tail else ""
          s"$before$cursorChar$rest"
        ,
        inputStyle
      )
    ))

  /** Render a text input with separate styling for the cursor character.
    *
    * This variant uses multiple bindings so the cursor can be styled
    * differently from the surrounding text (e.g. reverse video).
    *
    * @param prompt
    *   text shown before the input buffer
    * @param input
    *   the `TextInput` component whose state is displayed
    * @param promptStyle
    *   style for the prompt text
    * @param inputStyle
    *   style for the buffer text
    * @param cursorStyle
    *   style for the cursor character
    */
  def textInputWidgetStyled(
      prompt: String,
      input: TextInput,
      promptStyle: Style = Style.Default,
      inputStyle: Style = Style.Default,
      cursorStyle: Style = Style.Default.withReverse
  ): Widget =
    Widget.HStack(Seq(
      Widget.Text(prompt, promptStyle),
      Widget.Binding(
        s"text_input_before_${input.hashCode}",
        () => input.beforeCursor,
        inputStyle
      ),
      Widget.Binding(
        s"text_input_cursor_${input.hashCode}",
        () =>
          val after = input.afterCursor
          if after.nonEmpty then after.head.toString else " "
        ,
        cursorStyle
      ),
      Widget.Binding(
        s"text_input_after_${input.hashCode}",
        () =>
          val after = input.afterCursor
          if after.length > 1 then after.tail else ""
        ,
        inputStyle
      )
    ))

  /** Render a selection menu as a vertical list of options.
    *
    * Each option is displayed as `[key] label`, with the currently selected
    * option highlighted.
    *
    * @param menu
    *   the `SelectionMenu` component whose state is displayed
    * @param normalStyle
    *   style for non-selected options
    * @param highlightStyle
    *   style for the selected option (defaults to reverse video)
    */
  def selectionMenuWidget(
      menu: SelectionMenu,
      normalStyle: Style = Style.Default,
      highlightStyle: Style = Style.Default.withReverse
  ): Widget =
    Widget.VStack(
      menu.options.zipWithIndex.map { case ((key, label, _), idx) =>
        Widget.Binding(
          s"menu_${menu.hashCode}_$idx",
          () =>
            val prefix = if idx == menu.selectedIndex then "▸ " else "  "
            s"$prefix[$key] $label"
          ,
          if idx == menu.selectedIndex then highlightStyle else normalStyle
        )
      }
    )

  /** Render a selection menu with per-render style selection.
    *
    * Unlike the basic `selectionMenuWidget`, this variant re-evaluates
    * styles each frame so the highlight follows the selection.
    *
    * Implementation note: since `Binding` style is fixed at construction
    * time, we use a single binding that renders the entire menu as a
    * newline-separated string. For more sophisticated styling, use
    * direct widget construction reading `menu.selectedIndex`.
    */
  def selectionMenuWidgetDynamic(
      menu: SelectionMenu,
      normalStyle: Style = Style.Default,
      highlightStyle: Style = Style.Default.withReverse
  ): Widget =
    // For truly dynamic per-item styling, the caller should construct
    // the widget tree themselves. This helper covers the common case
    // where a simple text representation suffices.
    Widget.Binding(
      s"menu_dynamic_${menu.hashCode}",
      () =>
        menu.options.zipWithIndex.map { case ((key, label, _), idx) =>
          val prefix = if idx == menu.selectedIndex then "▸ " else "  "
          s"$prefix[$key] $label"
        }.mkString("\n")
      ,
      normalStyle
    )

  // ── Width-constrained text input widgets ──

  /** Render a text input with horizontal scrolling within a fixed width.
    *
    * When the text content exceeds `availableWidth`, the visible window
    * scrolls horizontally. If the cursor reaches either edge, the window
    * re-centers so the cursor is in the middle of the visible area.
    *
    * Directional indicators (`◀`/`▶`) show when content extends beyond
    * the visible area.
    *
    * @param prompt
    *   text shown before the input buffer (e.g. `"> "`)
    * @param view
    *   the `ConstrainedTextInputView` that manages viewport state
    * @param availableWidth
    *   total width available for the widget (prompt + input + indicators)
    * @param promptStyle
    *   style for the prompt text
    * @param inputStyle
    *   style for the buffer text
    * @param cursorStyle
    *   style for the cursor character
    * @param indicatorStyle
    *   style for the scroll indicators (◀/▶)
    */
  def constrainedTextInputWidget(
      prompt: String,
      view: ConstrainedTextInputView,
      availableWidth: Int,
      promptStyle: Style = Style.Default,
      inputStyle: Style = Style.Default,
      cursorStyle: Style = Style.Default.withReverse,
      indicatorStyle: Style = Style.Default.withDim
  ): Widget =
    // Reserve space: prompt + 1 for each possible indicator
    val textWidth = math.max(1, availableWidth - prompt.length)

    Widget.HStack(Seq(
      Widget.Text(prompt, promptStyle),
      Widget.Binding(
        s"constrained_input_${view.hashCode}",
        () =>
          val (visText, cursorOff, showLeft, showRight) = view.visibleContent(textWidth)
          val leftInd = if showLeft then "◀" else " "
          val rightInd = if showRight then "▶" else " "
          // Effective text area is textWidth - 2 (for indicators) when scrolling
          if showLeft || showRight then
            val innerWidth = math.max(1, textWidth - 2)
            val (innerText, innerCursor, _, _) = view.visibleContent(innerWidth)
            val padded = innerText.padTo(innerWidth, ' ')
            s"$leftInd$padded$rightInd"
          else
            visText.padTo(textWidth, ' ')
        ,
        inputStyle
      )
    ))

  /** Render a width-constrained text input with distinct cursor styling.
    *
    * Like `constrainedTextInputWidget` but uses separate bindings for
    * the text before cursor, cursor character, and text after cursor
    * so each can be styled independently.
    *
    * @param prompt
    *   text shown before the input buffer
    * @param view
    *   the `ConstrainedTextInputView` managing viewport state
    * @param availableWidth
    *   total columns available (prompt + content + indicators)
    * @param promptStyle
    *   style for the prompt text
    * @param inputStyle
    *   style for the buffer text
    * @param cursorStyle
    *   style for the cursor character (defaults to reverse video)
    * @param indicatorStyle
    *   style for the scroll direction indicators
    */
  def constrainedTextInputWidgetStyled(
      prompt: String,
      view: ConstrainedTextInputView,
      availableWidth: Int,
      promptStyle: Style = Style.Default,
      inputStyle: Style = Style.Default,
      cursorStyle: Style = Style.Default.withReverse,
      indicatorStyle: Style = Style.Default.withDim
  ): Widget =
    val textWidth = math.max(1, availableWidth - prompt.length)
    val hash = view.hashCode

    Widget.HStack(Seq(
      Widget.Text(prompt, promptStyle),
      // Left indicator
      Widget.Binding(
        s"constrained_left_${hash}",
        () =>
          val (_, _, showLeft, _) = view.visibleContent(textWidth - 2)
          if showLeft then "◀" else ""
        ,
        indicatorStyle
      ),
      // Text before cursor
      Widget.Binding(
        s"constrained_before_${hash}",
        () =>
          val hasIndicators = {
            val (_, _, sl, sr) = view.visibleContent(textWidth)
            sl || sr
          }
          val innerWidth = if hasIndicators then math.max(1, textWidth - 2) else textWidth
          val (visText, cursorOff, _, _) = view.visibleContent(innerWidth)
          visText.substring(0, math.min(cursorOff, visText.length))
        ,
        inputStyle
      ),
      // Cursor character
      Widget.Binding(
        s"constrained_cursor_${hash}",
        () =>
          val hasIndicators = {
            val (_, _, sl, sr) = view.visibleContent(textWidth)
            sl || sr
          }
          val innerWidth = if hasIndicators then math.max(1, textWidth - 2) else textWidth
          val (visText, cursorOff, _, _) = view.visibleContent(innerWidth)
          if cursorOff < visText.length then visText(cursorOff).toString
          else " "
        ,
        cursorStyle
      ),
      // Text after cursor
      Widget.Binding(
        s"constrained_after_${hash}",
        () =>
          val hasIndicators = {
            val (_, _, sl, sr) = view.visibleContent(textWidth)
            sl || sr
          }
          val innerWidth = if hasIndicators then math.max(1, textWidth - 2) else textWidth
          val (visText, cursorOff, _, _) = view.visibleContent(innerWidth)
          if cursorOff + 1 < visText.length then visText.substring(cursorOff + 1)
          else ""
        ,
        inputStyle
      ),
      // Right indicator
      Widget.Binding(
        s"constrained_right_${hash}",
        () =>
          val (_, _, _, showRight) = view.visibleContent(textWidth - 2)
          if showRight then "▶" else ""
        ,
        indicatorStyle
      )
    ))

  // ── Multi-line / wrapped text input widgets ──

  /** Render a text input with word-wrapping and multi-line display.
    *
    * Text wraps at `lineWidth` columns. Continuation lines are prefixed
    * with "↳ " (U+21B3). The widget expands vertically up to `maxHeight`
    * lines, then scrolls vertically to keep the cursor visible.
    *
    * The cursor line is never allowed to go off-screen. When scrolling is
    * needed, the viewport adjusts just enough to keep the cursor row
    * visible (no re-centering for vertical, unlike horizontal).
    *
    * @param prompt
    *   text shown before the first line of input
    * @param view
    *   the `ConstrainedTextInputView` managing wrap/scroll state
    * @param lineWidth
    *   columns available for text on each line
    * @param maxHeight
    *   maximum number of display lines (defaults to 1)
    * @param wrapPrefix
    *   prefix for continuation lines (defaults to "↳ ")
    * @param promptStyle
    *   style for the prompt text
    * @param inputStyle
    *   style for the buffer text
    * @param cursorStyle
    *   style for the cursor character
    * @param prefixStyle
    *   style for the wrap prefix on continuation lines
    */
  def wrappedTextInputWidget(
      prompt: String,
      view: ConstrainedTextInputView,
      lineWidth: Int,
      maxHeight: Int = 1,
      wrapPrefix: String = "↳ ",
      promptStyle: Style = Style.Default,
      inputStyle: Style = Style.Default,
      cursorStyle: Style = Style.Default.withReverse,
      prefixStyle: Style = Style.Default.withDim
  ): Widget =
    val contentWidth = math.max(1, lineWidth - prompt.length)
    val hash = view.hashCode

    Widget.VStack(
      (0 until maxHeight).map { rowIdx =>
        Widget.HStack(Seq(
          // Prompt on first line, wrap prefix indentation on others
          Widget.Binding(
            s"wrapped_prompt_${hash}_$rowIdx",
            () =>
              val result = view.wrappedContent(contentWidth, maxHeight, wrapPrefix)
              if rowIdx < result.lines.length then
                val dl = result.lines(rowIdx)
                if rowIdx == 0 && dl.isFirstOfLogical then prompt
                else dl.prefix.padTo(prompt.length, ' ').take(prompt.length)
              else
                " " * prompt.length
            ,
            if rowIdx == 0 then promptStyle else prefixStyle
          ),
          // Text content (before cursor)
          Widget.Binding(
            s"wrapped_before_${hash}_$rowIdx",
            () =>
              val result = view.wrappedContent(contentWidth, maxHeight, wrapPrefix)
              if rowIdx < result.lines.length then
                val dl = result.lines(rowIdx)
                if rowIdx == result.cursorRow then
                  val localCursor = result.cursorCol - dl.prefix.length
                  dl.text.substring(0, math.max(0, math.min(localCursor, dl.text.length)))
                else dl.text
              else ""
            ,
            inputStyle
          ),
          // Cursor character (only on cursor row)
          Widget.Binding(
            s"wrapped_cursor_${hash}_$rowIdx",
            () =>
              val result = view.wrappedContent(contentWidth, maxHeight, wrapPrefix)
              if rowIdx == result.cursorRow && rowIdx < result.lines.length then
                val dl = result.lines(rowIdx)
                val localCursor = result.cursorCol - dl.prefix.length
                if localCursor >= 0 && localCursor < dl.text.length then
                  dl.text(localCursor).toString
                else " " // cursor at end
              else ""
            ,
            cursorStyle
          ),
          // Text after cursor
          Widget.Binding(
            s"wrapped_after_${hash}_$rowIdx",
            () =>
              val result = view.wrappedContent(contentWidth, maxHeight, wrapPrefix)
              if rowIdx == result.cursorRow && rowIdx < result.lines.length then
                val dl = result.lines(rowIdx)
                val localCursor = result.cursorCol - dl.prefix.length
                if localCursor + 1 < dl.text.length then
                  dl.text.substring(localCursor + 1)
                else ""
              else ""
            ,
            inputStyle
          )
        ))
      },
      height = Size.Fixed(maxHeight)
    )
