package com.frater260.dbagent.ui.chat

import com.frater260.nblesses._
import com.frater260.nblesses.Dsl._

object QuestionWidget:
  private def headerStyle(using Theme): Style =
    themed("question.header", Style.Default.withBold.withFg(Color.Yellow))
  private def questionStyle(using Theme): Style =
    themed("question.text", Style.Default)
  private def keyStyle(using Theme): Style =
    themed("question.key", Style.Default.withFg(Color.Cyan))
  private def selectedStyle(using Theme): Style =
    themed("question.selected", Style.Default.withFg(Color.Cyan).withReverse)
  private def indicatorStyle(using Theme): Style =
    themed("question.indicator", Style.Default.withFg(Color.BrightBlack))

  private val MaxVisible = 5

  def render(state: ChatState)(using Theme): Widget =
    state.snapshot.pendingQuestion match
      case None => Widget.VSpace(Size.Fixed(0))
      case Some(q) => renderQuestion(q)

  private def renderQuestion(q: QuestionState)(using Theme): Widget =
    val total = q.options.length
    val selected = q.selectedIndex

    val (startIdx, visibleCount) =
      if total <= MaxVisible then (0, total)
      else
        val s = math.max(0, math.min(selected - 2, total - MaxVisible))
        (s, MaxVisible)

    val hasAbove = startIdx > 0
    val hasBelow = startIdx + visibleCount < total

    val lines = scala.collection.mutable.ArrayBuffer.empty[Widget]
    lines += text("── Question ──", headerStyle)
    lines += text(q.question, questionStyle)

    if hasAbove then
      lines += text("  ▲", indicatorStyle)

    for i <- startIdx until (startIdx + visibleCount) do
      val (key, label) = q.options(i)
      val isSelected = i == selected
      if isSelected then
        lines += text(s"▸ [$key] $label", selectedStyle)
      else
        lines += text(s"  [$key] $label", keyStyle)

    if hasBelow then
      lines += text("  ▼", indicatorStyle)

    val height = lines.length
    vertically(lines.toSeq, height = Size.Fixed(height))
