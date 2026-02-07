package com.frater260.dbagent.tools

import sttp.ai.core.agent.AgentTool
import sttp.ai.core.json.SnakePickle
import sttp.tapir.Schema

case class QuestionInput(
  question: String,
  options: Vector[String],
) derives SnakePickle.ReadWriter, Schema

val questionTool = AgentTool.fromFunction(
  "askQuestion",
  "Ask a question to the user"
) { (input: QuestionInput) =>
  s"Hello ${input.question}"
}

