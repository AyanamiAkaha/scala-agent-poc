package com.frater260.dbagent

import caseapp._
import scribe._

import com.frater260.dbagent.commands.{ChatCommand, ChatUICommand, OneShotCommand, NBlessesTestCommand}

object DbAgentApp extends CommandsEntryPoint {
  val progName = "db-agent"
  val commands = Seq(ChatCommand, ChatUICommand, OneShotCommand, NBlessesTestCommand)
  override val enableCompletionsCommand = true
  override val enableCompleteCommand = true
}
