package com.frater260.dbagent.commands

import caseapp._
import ox._
import scribe._

import com.frater260.dbagent.tools._
import scala.util.Using
import sttp.client4.DefaultSyncBackend

case class ChatCmdOptions(
  @Recurse shared: SharedOptions,
)
object ChatCmdOptions {
  given Parser[ChatCmdOptions] = Parser.derive
  given Help[ChatCmdOptions] = Help.derive
}
object ChatCommand extends Command[ChatCmdOptions] {
  override def names = List(List("chat"))

  def run(options: ChatCmdOptions, args: RemainingArgs): Unit = supervised {
    configureAgent(Seq(helloTool)).map(agent => {
      Using.Manager { use => {
        val backend = use(DefaultSyncBackend())
        val response = agent.run("Hello, this is a test. Use your hello tool and introduce yourself.")(backend)
        scribe.info(response.toolCalls.map(call => s"Tool call: [${call.iteration}] ${call.toolName}, input: ${call.input}, output: ${call.output}").mkString("\n"))
        scribe.info(s"Agent response: ${response.finalAnswer}")
      }}
    })
  }
}
