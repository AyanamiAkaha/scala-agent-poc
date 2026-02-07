package com.frater260.nblesses

import java.time.LocalTime
import java.time.format.DateTimeFormatter

/** A rendered cell — the unit of the frame buffer. */
case class Cell(char: Char, style: Style = Style.Default) derives CanEqual

/** A complete rendered frame — a 2D grid of `Cell`s. */
case class Frame(
    cells: Vector[Vector[Cell]],
    width: Int,
    height: Int
) derives CanEqual:
  def get(col: Int, row: Int): Cell =
    if row >= 0 && row < height && col >= 0 && col < width then cells(row)(col)
    else Cell(' ')

object Frame:
  def empty(width: Int, height: Int): Frame =
    val row = Vector.fill(width)(Cell(' '))
    Frame(Vector.fill(height)(row), width, height)

/** Immutable snapshot of all scrollback buffers and their scroll positions.
  * The renderer needs this to resolve `ScrollPane` widgets.
  */
case class BufferState(
    buffers: Map[String, ScrollbackBuffer] = Map.empty,
    scrollPositions: Map[String, ScrollPosition] = Map.empty
) derives CanEqual:
  def getBuffer(id: String): ScrollbackBuffer =
    buffers.getOrElse(id, ScrollbackBuffer.Empty)

  def getScrollPos(id: String): ScrollPosition =
    scrollPositions.getOrElse(id, ScrollPosition.FollowTail)

  def withBuffer(id: String, buf: ScrollbackBuffer): BufferState =
    copy(buffers = buffers.updated(id, buf))

  def withScrollPos(id: String, pos: ScrollPosition): BufferState =
    copy(scrollPositions = scrollPositions.updated(id, pos))

/** Stateless renderer.
  *
  * Takes an immutable widget tree, buffer state, and previous frame;
  * produces a new frame and emits only the diff to the terminal backend.
  */
class Renderer(backend: TerminalBackend):

  /** Previous binding values for diffing. */
  private var prevBindings: Map[String, String] = Map.empty

  /** Previous frame for cell-level diffing. */
  private var prevFrame: Option[Frame] = None

  /** Render the widget tree to the terminal.
    *
    * @param root        the immutable widget AST
    * @param bufferState scrollback buffers and scroll positions
    * @param forceRedraw if true, skip diffing and redraw everything
    */
  def render(root: Widget, bufferState: BufferState, forceRedraw: Boolean = false): Unit =
    val (cols, rows) = backend.size
    val frame = Frame.empty(cols, rows)

    // Evaluate all bindings and collect new values
    val newBindings = scala.collection.mutable.Map.empty[String, String]

    // Render the widget tree into a mutable grid
    val grid = Array.fill(rows)(Array.fill(cols)(Cell(' ')))
    renderWidget(root, grid, Region(0, 0, cols, rows), bufferState, newBindings)

    // Build the new immutable frame
    val newFrame = Frame(
      grid.map(_.toVector).toVector,
      cols,
      rows
    )

    // Diff against previous frame and emit changes
    prevFrame match
      case Some(prev) if !forceRedraw =>
        diffAndEmit(prev, newFrame, cols, rows)
      case _ =>
        fullEmit(newFrame, cols, rows)

    backend.flush()

    // Store state for next frame
    prevBindings = newBindings.toMap
    prevFrame = Some(newFrame)

  /** Check if any binding value has changed since last render. */
  def hasBindingChanges(root: Widget): Boolean =
    val current = evaluateBindings(root)
    current.exists { case (id, value) =>
      prevBindings.get(id) match
        case Some(prev) => !(prev == value)
        case None        => true
    }

  /** Evaluate all bindings in the tree without rendering. */
  private def evaluateBindings(widget: Widget): Map[String, String] =
    val result = scala.collection.mutable.Map.empty[String, String]
    collectBindings(widget, result)
    result.toMap

  private def collectBindings(
      widget: Widget,
      out: scala.collection.mutable.Map[String, String]
  ): Unit =
    widget match
      case Widget.Binding(id, thunk, _) =>
        out(id) = thunk()
      case Widget.HStack(children, _) =>
        children.foreach(collectBindings(_, out))
      case Widget.VStack(children, _) =>
        children.foreach(collectBindings(_, out))
      case Widget.Window(_, child, _, _) =>
        collectBindings(child, out)
      case _ => ()

  // ── Layout helpers ──

  /** A rectangular region on screen. */
  private case class Region(col: Int, row: Int, width: Int, height: Int)

  /** Render a widget into the mutable grid within the given region. */
  private def renderWidget(
      widget: Widget,
      grid: Array[Array[Cell]],
      region: Region,
      bufferState: BufferState,
      bindings: scala.collection.mutable.Map[String, String]
  ): Unit =
    if region.width <= 0 || region.height <= 0 then return

    widget match
      case Widget.Text(content, style) =>
        writeText(grid, region, content, style)

      case Widget.Binding(id, thunk, style) =>
        val value = thunk()
        bindings(id) = value
        writeText(grid, region, value, style)

      case Widget.HStack(children, _) =>
        layoutHorizontal(children, grid, region, bufferState, bindings)

      case Widget.VStack(children, _) =>
        layoutVertical(children, grid, region, bufferState, bindings)

      case Widget.ScrollPane(bufferId, _, _, style) =>
        val buffer = bufferState.getBuffer(bufferId)
        val scrollPos = bufferState.getScrollPos(bufferId)
        // Resolve FollowTail sentinel to actual viewport height
        val resolvedPos = scrollPos match
          case ScrollPosition.FromEnd(Int.MaxValue) =>
            ScrollPosition.FromEnd(region.height)
          case other => other
        val visibleLines = buffer.getDisplayLines(
          viewportWidth = region.width,
          scrollPosition = resolvedPos,
          maxDisplayLines = region.height,
          wrapBehavior = WrapBehavior.Wrap // default wrap for scroll panes
        )
        for (line, rowIdx) <- visibleLines.zipWithIndex if rowIdx < region.height do
          var col = region.col
          for span <- line.spans do
            for ch <- span.text if col < region.col + region.width do
              if region.row + rowIdx < grid.length && col < grid(0).length then
                grid(region.row + rowIdx)(col) = Cell(ch, span.style)
              col += 1

      case Widget.Window(title, child, _, _) =>
        // Draw border
        drawBorder(grid, region, title)
        // Render child inside the border
        val inner = Region(
          region.col + 1,
          region.row + 1,
          math.max(0, region.width - 2),
          math.max(0, region.height - 2)
        )
        renderWidget(child, grid, inner, bufferState, bindings)

      case Widget.FlexibleSpace() =>
        () // Just takes up space — filled with blanks by default

      case Widget.HSpace(_) =>
        () // Blank horizontal gap — default grid cells are already spaces

      case Widget.VSpace(_) =>
        () // Blank vertical gap — default grid cells are already spaces

      case Widget.Clock(format, style) =>
        val time = LocalTime.now().format(DateTimeFormatter.ofPattern(format))
        writeText(grid, region, time, style)

  /** Write text into the grid, truncating at region boundary. */
  private def writeText(
      grid: Array[Array[Cell]],
      region: Region,
      text: String,
      style: Style
  ): Unit =
    var col = region.col
    for ch <- text do
      if col < region.col + region.width && region.row < grid.length && col < grid(0).length then
        grid(region.row)(col) = Cell(ch, style)
      col += 1

  /** Draw a single-line border around a region with an optional title. */
  private def drawBorder(
      grid: Array[Array[Cell]],
      region: Region,
      title: String
  ): Unit =
    val r = region.row
    val c = region.col
    val w = region.width
    val h = region.height
    val maxRow = grid.length
    val maxCol = if grid.nonEmpty then grid(0).length else 0

    def set(row: Int, col: Int, ch: Char): Unit =
      if row >= 0 && row < maxRow && col >= 0 && col < maxCol then
        grid(row)(col) = Cell(ch)

    // Corners
    set(r, c, '┌')
    set(r, c + w - 1, '┐')
    set(r + h - 1, c, '└')
    set(r + h - 1, c + w - 1, '┘')

    // Top and bottom edges
    for i <- 1 until w - 1 do
      set(r, c + i, '─')
      set(r + h - 1, c + i, '─')

    // Left and right edges
    for i <- 1 until h - 1 do
      set(r + i, c, '│')
      set(r + i, c + w - 1, '│')

    // Title
    if title.nonEmpty then
      val t = s" $title "
      for (ch, i) <- t.zipWithIndex do
        if i + 2 < w - 1 then set(r, c + 1 + i, ch)

  // ── Horizontal layout ──

  private def layoutHorizontal(
      children: Seq[Widget],
      grid: Array[Array[Cell]],
      region: Region,
      bufferState: BufferState,
      bindings: scala.collection.mutable.Map[String, String]
  ): Unit =
    val sizes = resolveHorizontalSizes(children, region.width)
    var col = region.col
    for (child, childWidth) <- children.zip(sizes) do
      if childWidth > 0 then
        renderWidget(
          child,
          grid,
          Region(col, region.row, childWidth, region.height),
          bufferState,
          bindings
        )
        col += childWidth

  private def resolveHorizontalSizes(children: Seq[Widget], totalWidth: Int): Seq[Int] =
    val widths = children.map(widgetWidth)
    val fixedTotal = widths.collect { case Left(n) => n }.sum
    val flexCount = widths.count(_.isRight)
    val remaining = math.max(0, totalWidth - fixedTotal)
    val flexWeight = widths.collect { case Right(w) => w }.sum
    widths.map {
      case Left(n)  => n
      case Right(w) =>
        if flexWeight > 0 then (remaining.toDouble * w / flexWeight).toInt
        else 0
    }

  /** Returns Left(fixed-width) or Right(flex-weight). */
  private def widgetWidth(w: Widget): Either[Int, Int] = w match
    case Widget.Text(content, _)      => Left(content.length)
    case Widget.Binding(_, thunk, _)  => Left(thunk().length) // estimate
    case Widget.Clock(fmt, _)         => Left(fmt.length)
    case Widget.FlexibleSpace()       => Right(1)
    case Widget.HSpace(Size.Fixed(n))     => Left(n)
    case Widget.HSpace(Size.Flexible(w))  => Right(w)
    case Widget.HSpace(Size.Full)         => Right(1)
    case Widget.VSpace(_)                 => Right(1)
    case Widget.HStack(_, Size.Fixed(n))  => Left(n)
    case Widget.HStack(_, Size.Flexible(w)) => Right(w)
    case Widget.HStack(_, Size.Full)  => Right(1)
    case Widget.VStack(_, _)          => Right(1)
    case Widget.ScrollPane(_, Size.Fixed(n), _, _) => Left(n)
    case Widget.ScrollPane(_, _, _, _)             => Right(1)
    case Widget.Window(_, _, Size.Fixed(n), _) => Left(n)
    case Widget.Window(_, _, _, _)             => Right(1)

  // ── Vertical layout ──

  private def layoutVertical(
      children: Seq[Widget],
      grid: Array[Array[Cell]],
      region: Region,
      bufferState: BufferState,
      bindings: scala.collection.mutable.Map[String, String]
  ): Unit =
    val sizes = resolveVerticalSizes(children, region.height)
    var row = region.row
    for (child, childHeight) <- children.zip(sizes) do
      if childHeight > 0 then
        renderWidget(
          child,
          grid,
          Region(region.col, row, region.width, childHeight),
          bufferState,
          bindings
        )
        row += childHeight

  private def resolveVerticalSizes(children: Seq[Widget], totalHeight: Int): Seq[Int] =
    val heights = children.map(widgetHeight)
    val fixedTotal = heights.collect { case Left(n) => n }.sum
    val remaining = math.max(0, totalHeight - fixedTotal)
    val flexWeight = heights.collect { case Right(w) => w }.sum
    heights.map {
      case Left(n)  => n
      case Right(w) =>
        if flexWeight > 0 then (remaining.toDouble * w / flexWeight).toInt
        else 0
    }

  private def widgetHeight(w: Widget): Either[Int, Int] = w match
    case Widget.Text(_, _)            => Left(1)
    case Widget.Binding(_, _, _)      => Left(1)
    case Widget.Clock(_, _)           => Left(1)
    case Widget.FlexibleSpace()       => Right(1)
    case Widget.HSpace(_)              => Left(1)
    case Widget.VSpace(Size.Fixed(n))     => Left(n)
    case Widget.VSpace(Size.Flexible(w))  => Right(w)
    case Widget.VSpace(Size.Full)         => Right(1)
    case Widget.HStack(_, _)          => Left(1)
    case Widget.VStack(_, Size.Fixed(n))      => Left(n)
    case Widget.VStack(_, Size.Flexible(w))   => Right(w)
    case Widget.VStack(_, Size.Full)          => Right(1)
    case Widget.ScrollPane(_, _, Size.Fixed(n), _) => Left(n)
    case Widget.ScrollPane(_, _, Size.Flexible(w), _) => Right(w)
    case Widget.ScrollPane(_, _, _, _)                => Right(1)
    case Widget.Window(_, _, _, Size.Fixed(n)) => Left(n)
    case Widget.Window(_, _, _, Size.Flexible(w)) => Right(w)
    case Widget.Window(_, _, _, _)             => Right(1)

  // ── Diffing ──

  /** Emit only cells that differ from the previous frame. */
  private def diffAndEmit(prev: Frame, next: Frame, cols: Int, rows: Int): Unit =
    for row <- 0 until rows do
      var col = 0
      while col < cols do
        val nextCell = next.get(col, row)
        val prevCell = prev.get(col, row)
        if !(nextCell == prevCell) then
          // Find contiguous run of changed cells
          val start = col
          val run = scala.collection.mutable.ArrayBuffer.empty[Cell]
          while col < cols && !(next.get(col, row) == prev.get(col, row)) do
            run += next.get(col, row)
            col += 1
          // Emit the run
          backend.moveTo(start, row)
          emitCells(run.toSeq)
        else
          col += 1

  /** Emit the entire frame. */
  private def fullEmit(frame: Frame, cols: Int, rows: Int): Unit =
    for row <- 0 until rows do
      backend.moveTo(0, row)
      emitCells(frame.cells(row))

  /** Emit a sequence of cells, batching same-style runs. */
  private def emitCells(cells: Seq[Cell]): Unit =
    if cells.isEmpty then return
    var currentStyle = cells.head.style
    val buf = StringBuilder()
    for cell <- cells do
      if cell.style == currentStyle then
        buf.append(cell.char)
      else
        backend.print(buf.toString(), currentStyle)
        buf.clear()
        currentStyle = cell.style
        buf.append(cell.char)
    if buf.nonEmpty then
      backend.print(buf.toString(), currentStyle)
