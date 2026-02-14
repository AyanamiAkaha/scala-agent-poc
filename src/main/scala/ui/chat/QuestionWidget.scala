package com.frater260.dbagent.ui.chat

import com.frater260.nblesses._
import com.frater260.nblesses.Dsl._

object QuestionWidget:
  private val headerStyle: Style = Style.Default.withBold.withFg(Color.Yellow)
  private val questionStyle: Style = Style.Default
  private val keyStyle: Style = Style.Default.withFg(Color.Cyan)
  private val labelStyle: Style = Style.Default

  def render(state: ChatState): Widget =
    state.snapshot.pendingQuestion match
      case None => Widget.VSpace(Size.Fixed(0))
      case Some(q) => renderQuestion(q)

  private def renderQuestion(q: QuestionState): Widget =
    val optionsLine = q.options.map { case (key, label) =>
      s"[$key] $label"
    }.mkString("  ")

    vertically(Seq(
      text("── Question ──", headerStyle),
      text(q.question, questionStyle),
      text(optionsLine, labelStyle)
    ), height = Size.Fixed(3))
