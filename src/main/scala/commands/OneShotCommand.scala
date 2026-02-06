package com.frater260.dbagent.commands

import ox._
import scribe._
import caseapp._

case class OneShotCmdOptions(
  @Recurse shared: SharedOptions
)
object OneShotCmdOptions {
  given Parser[OneShotCmdOptions] = Parser.derive
  given Help[OneShotCmdOptions] = Help.derive
}
object OneShotCommand extends Command[OneShotCmdOptions] {
  override def names = List(List("oneshot"))

  def run(options: OneShotCmdOptions, args: RemainingArgs): Unit = supervised {
    scribe.error("Not implemented")
  }
}

