package com.frater260.dbagent.tools

import com.frater260.dbagent.ui.chat.{ChatState, QuestionState}
import sttp.ai.core.agent.AgentTool
import sttp.ai.core.json.SnakePickle
import sttp.tapir.Schema
import scala.concurrent.Await
import scala.concurrent.duration.Duration

case class InteractiveQuestionInput(
    question: String,
    options: Vector[String],
) derives SnakePickle.ReadWriter, Schema

def interactiveQuestionTool(state: ChatState): AgentTool[?] =
  AgentTool.fromFunction(
    "askQuestion",
    "Ask a question to the user and wait for their response"
  ) { (input: InteractiveQuestionInput) =>
    val optionsWithKeys = input.options.zipWithIndex.map { case (opt, idx) =>
      val key = ('a' + idx).toChar
      (key, opt)
    }.takeWhile(_._1 <= 'z')
    
    if optionsWithKeys.isEmpty then
      "Error: No valid options provided"
    else
      val qState = QuestionState(input.question, optionsWithKeys.toVector)
      state.setPendingQuestion(Some(qState))
      
      try
        val answer = Await.result(qState.responsePromise.future, Duration.Inf)
        answer
      catch
        case _: Exception => "Error: Question interrupted"
  }
