package com.frater260.dbagent.tools

import sttp.ai.core.agent.AgentTool
import sttp.ai.core.json.SnakePickle
import sttp.tapir.Schema

case class HelloInput(
  name: String,
) derives SnakePickle.ReadWriter, Schema

val helloTool = AgentTool.fromFunction(
  "sayHello",
  "Say hello to the user"
) { (input: HelloInput) =>
  s"Hello ${input.name}"
}
