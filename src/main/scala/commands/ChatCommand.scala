package com.frater260.dbagent.commands

import caseapp._
import ox._
import scribe._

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
    scribe.error("Not implemented")
  }
}

