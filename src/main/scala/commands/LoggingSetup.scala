package com.frater260.dbagent.commands

import scribe._
import java.io.File

object LoggingSetup:
  def setupFileLogging(logFile: File = new File("db-agent.log")): Unit =
    scribe.Logger.root
      .clearHandlers()
      .clearModifiers()
      .replace()
