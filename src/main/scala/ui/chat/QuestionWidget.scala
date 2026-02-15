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

  def render(state: ChatState)(using Theme): Widget =
    state.snapshot.pendingQuestion match
      case None => Widget.VSpace(Size.Fixed(0))
      case Some(q) => renderQuestion(q)

  private def renderQuestion(q: QuestionState)(using Theme): Widget =
    val optionsLine = q.options.map { case (key, label) =>
      s"[$key] $label"
    }.mkString("  ")

    vertically(Seq(
      text("── Question ──", headerStyle),
      text(q.question, questionStyle),
      text(optionsLine, keyStyle)
    ), height = Size.Fixed(3))
