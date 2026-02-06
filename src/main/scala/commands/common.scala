package com.frater260.dbagent.commands

import caseapp._

case class SharedOptions(
  @HelpMessage("Verbosity level. Can be specified multiple times.")
  @ExtraName("v")
  @Group("Help")
  verbose: Int @@ Counter = Tag.of(0)
)
