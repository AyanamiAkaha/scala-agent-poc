package com.frater260.dbagent.commands

import caseapp._
import scribe._

import sttp.ai.core.agent._
import sttp.ai.openai.OpenAI
import sttp.ai.openai.agent.OpenAIAgent
import sttp.client4.DefaultSyncBackend
import sttp.shared.Identity

case class SharedOptions(
  @HelpMessage("Verbosity level. Can be specified multiple times.")
  @ExtraName("v")
  @Group("Help")
  verbose: Int @@ Counter = Tag.of(0)
)

private def setupLogger(logLevelEnv: Option[String], verbosity: Int): Unit = {
  val levels = Vector("fatal", "error", "warn", "info", "debug", "trace") 
  val baseLogLevel = logLevelEnv.getOrElse("info")
  val idx = if levels.contains(baseLogLevel) then levels.indexOf(baseLogLevel) else levels.indexOf("info")
  val adjustedLogLevel = levels(math.min(levels.size - 1, math.max(0, idx + verbosity)))
  val logLevel = Some(scribe.Level(adjustedLogLevel))
  scribe.info(s"Log level set to ${logLevel}")
  scribe.Logger.root
    .clearHandlers()
    .clearModifiers()
    .withHandler(minimumLevel = logLevel)
    .replace()
}

val DefaultModel = "gpt-5.2"
val DefaultMaxIterations = 20
val DefaultSystemPrompt = """
You are a helpful assistant for managing databases.
This is a test playground for interactive tools.

You work in iterations - the iterations are only for you. **user only sees your last iteration**, so you have to provide your answer there. Use earlier ones for your thought process.
You don't need to iterate until max iterations, you should finish when you have the answer.

When you answer without calling `finish` tool it creates an iteration.
Use iterations as your thought process: analyze user requests, call tools if needed, gather context, organize facts, etc.
Iterate only when needed - some requests are simple and may require no or only a few iterations.
When you think you have the final answer, provide a clear and consciese response, and call `finish` tool.

User request is provided below:
"""

def resolveModelName: String = sys.env.getOrElse("OPENAI_MODEL", DefaultModel)

def configureAgent(tools: Seq[AgentTool[?]]): Either[String, Agent[Identity]] =
  AgentConfig(
    maxIterations = DefaultMaxIterations,
    systemPrompt = Some(DefaultSystemPrompt),
    userTools = tools
  ).map(config => OpenAIAgent.synchronous(OpenAI.fromEnv, resolveModelName, config))

def bootstrap(options: SharedOptions, tools: Seq[AgentTool[?]]): Either[String, Agent[Identity]] = {
  setupLogger(sys.env.get("LOG_LEVEL"), options.verbose.value)
  configureAgent(tools)
}
