package com.frater260.dbagent.commands

import caseapp._
import ox._
import scribe._

import com.frater260.dbagent.tools._
import com.frater260.dbagent.ui.chat._
import com.frater260.nblesses._
import sttp.ai.core.agent._
import sttp.ai.openai.OpenAI
import sttp.ai.openai.agent.OpenAIAgent
import sttp.client4.DefaultSyncBackend
import sttp.shared.Identity
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.concurrent.ConcurrentLinkedQueue

case class ChatUICmdOptions(
    @Recurse shared: SharedOptions,
)

object ChatUICmdOptions:
  given Parser[ChatUICmdOptions] = Parser.derive
  given Help[ChatUICmdOptions] = Help.derive

object ChatUICommand extends Command[ChatUICmdOptions]:
  override def names = List(List("chat-ui"))

  private val timeFmt = DateTimeFormatter.ofPattern("HH:mm:ss")

  def run(options: ChatUICmdOptions, args: RemainingArgs): Unit = supervised {
    val messageQueue = ConcurrentLinkedQueue[String]()
    val modelName = sys.env.getOrElse("OPENAI_MODEL", "gpt-4o-mini")
    
    val state = ChatState(ChatStateSnapshot(
      chatBuffer = ScrollbackBuffer("Welcome to db-agent chat UI.", "Type a message and press Enter to send. Press Ctrl+C to exit."),
      isConnected = false,
      modelName = modelName
    ))

    val input = TextInput(autoClear = true, autoPop = false)
    val inputView = ConstrainedTextInputView(input, promptLength = 2)
    
    input.onSubmit { text =>
      if text.nonEmpty then
        state.appendToChat(formatMessage("User", text))
        messageQueue.add(text)
    }

    val agentResult = configureChatAgent(state, modelName)
    
    agentResult match
      case Left(err) =>
        state.appendToChat(formatSystem(s"Failed to configure agent: $err"))
      case Right(agent) =>
        state.setConnected(true)
        state.appendToChat(formatSystem(s"Agent connected (model: $modelName)"))
        
        fork {
          runAgentLoop(agent, state, messageQueue)
        }
        
        runUILoop(state, input, inputView)
  }

  private def runAgentLoop(agent: Agent[Identity], state: ChatState, messageQueue: ConcurrentLinkedQueue[String]): Unit =
    val backend = DefaultSyncBackend()
    
    while !Thread.currentThread().isInterrupted do
      val msg = messageQueue.poll()
      if msg != null then
        state.appendToChat(formatSystem(s"Processing: $msg"))
        try
          val response = agent.run(msg)(backend)
          state.appendToChat(formatMessage("Agent", response.finalAnswer))
        catch
          case e: Exception =>
            state.appendToChat(formatSystem(s"Error: ${e.getClass.getSimpleName}: ${e.getMessage}"))
      else
        Thread.sleep(50)

  private def configureChatAgent(state: ChatState, modelName: String): Either[String, Agent[Identity]] =
    try
      AgentConfig(
        maxIterations = 10,
        systemPrompt = Some(
          """You are a helpful assistant for managing databases. 
            |This is a test playground for interactive tools.
            |You can ask questions using the askQuestion tool to interact with the user.""".stripMargin
        ),
        userTools = Seq(interactiveQuestionTool(state))
      ).map(config => OpenAIAgent.synchronous(OpenAI.fromEnv, modelName, config))
    catch
      case e: Exception => Left(s"${e.getClass.getSimpleName}: ${e.getMessage}")

  private def runUILoop(state: ChatState, input: TextInput, inputView: ConstrainedTextInputView): Unit =
    NblessesApp.run { (renderer, backend) =>
      val eventLoop = EventLoop(backend)
      val chatHandler = createChatHandler(state, input)
      eventLoop.push(chatHandler)
      eventLoop.start()

      try
        while !Thread.currentThread().isInterrupted do
          eventLoop.processEvents()
          updateInputHeight(state, input)
          
          val layout = ChatUI.buildLayout(state, input, inputView)
          val bufferState = BufferState()
            .withBuffer("chat", state.snapshot.chatBuffer)
          
          renderer.render(layout, bufferState, forceRedraw = false)
          Thread.sleep(16)
      catch
        case _: InterruptedException => ()
      finally
        eventLoop.stop()
    }

  private def createChatHandler(state: ChatState, input: TextInput): InputHandler = new InputHandler:
    override def handleKey(key: Key): HandlerResult =
      state.snapshot.pendingQuestion match
        case Some(q) => handleQuestionKey(q, state, key)
        case None => handleChatKey(state, input, key)

    private def handleQuestionKey(q: QuestionState, state: ChatState, key: Key): HandlerResult =
      key match
        case Key.Char(c) if q.optionKeys.contains(c.toLower) =>
          val idx = q.optionKeys.indexOf(c.toLower)
          if idx < q.options.length then
            val answer = q.options(idx)._2
            state.answerQuestion(answer)
            state.appendToChat(formatMessage("User", s"[Selected: $answer]"))
          HandlerResult.Consumed
        case _ => HandlerResult.PassThrough

    private def handleChatKey(state: ChatState, input: TextInput, key: Key): HandlerResult =
      key match
        case Key.Ctrl('C') =>
          Thread.currentThread().interrupt()
          HandlerResult.Consumed
        case _ =>
          input.handler.handleKey(key)

  private def updateInputHeight(state: ChatState, input: TextInput): Unit =
    val content = input.contents
    val newlines = content.count(_ == '\n')
    val lineCount = newlines + 1
    val contentLength = content.replace("\n", "").length
    val effectiveLines = math.max(lineCount, (contentLength / 78) + 1)
    state.setInputHeight(math.max(1, math.min(5, effectiveLines)))

  private def formatMessage(sender: String, text: String): String =
    val time = LocalTime.now().format(timeFmt)
    s"$time <$sender> $text"

  private def formatSystem(text: String): String =
    val time = LocalTime.now().format(timeFmt)
    s"$time * $text"
