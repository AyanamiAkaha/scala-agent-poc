package com.frater260.dbagent.commands

import caseapp._
import ox._

import com.frater260.dbagent.tools._
import com.frater260.dbagent.ui.chat._
import com.frater260.nblesses._
import sttp.ai.core.agent._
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
    LoggingSetup.setupFileLogging()
    
    given Theme = Theme.fromLines(Seq(
      "chat.user.fg: bright-white",
      "chat.agent.fg: green",
      "chat.agent.dim.fg: bright-black",
      "chat.system.fg: yellow"
    ))
    
    val messageQueue = ConcurrentLinkedQueue[String]()
    val modelName = resolveModelName
    
    val state = ChatState(ChatStateSnapshot(
      chatBuffer = ScrollbackBuffer(Vector(
        Line("Welcome to db-agent chat UI.", ChatTheme.systemStyle),
        Line("Type a message and press Enter to send. Press Ctrl+C to exit.", ChatTheme.systemStyle)
      )),
      isConnected = false,
      modelName = modelName
    ))

    val input = TextInput(autoClear = true, autoPop = false)
    val inputView = ConstrainedTextInputView(input, promptLength = 2)
    
    input.onSubmit { text =>
      if text.nonEmpty then
        state.appendLine(formatUserMessage(text))
        messageQueue.add(text)
    }

    configureAgent(Seq(interactiveQuestionTool(state))) match
      case Left(err) =>
        state.appendLine(formatSystemMessage(s"Failed to configure agent: $err"))
      case Right(agent) =>
        state.setConnected(true)
        state.appendLine(formatSystemMessage(s"Agent connected (model: $modelName)"))
        
        fork {
          runAgentLoop(agent, state, messageQueue)
        }
        
        runUILoop(state, input, inputView)
  }

  private def runAgentLoop(agent: Agent[Identity], state: ChatState, messageQueue: ConcurrentLinkedQueue[String])(using Theme): Unit =
    val backend = DefaultSyncBackend()
    
    while !Thread.currentThread().isInterrupted do
      val msg = messageQueue.poll()
      if msg != null then
        try
          val response = agent.run(msg)(backend)
          for toolCall <- response.toolCalls do
            state.appendLine(formatAgentThought(s"[${toolCall.toolName}] ${toolCall.input}"))
          state.appendLine(formatAgentMessage(response.finalAnswer))
        catch
          case e: Exception =>
            state.appendLine(formatSystemMessage(s"Error: ${e.getClass.getSimpleName}: ${e.getMessage}"))
      else
        Thread.sleep(50)

  private def runUILoop(state: ChatState, input: TextInput, inputView: ConstrainedTextInputView)(using Theme): Unit =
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

  private def createChatHandler(state: ChatState, input: TextInput)(using Theme): InputHandler = new InputHandler:
    override def handleKey(key: Key): HandlerResult =
      state.snapshot.pendingQuestion match
        case Some(q) => handleQuestionKey(q, state, key)
        case None => handleChatKey(state, input, key)

    private def handleQuestionKey(q: QuestionState, state: ChatState, key: Key): HandlerResult =
      key match
        case Key.Up =>
          q.moveSelection(-1)
          HandlerResult.Consumed
        case Key.Down =>
          q.moveSelection(1)
          HandlerResult.Consumed
        case Key.Enter =>
          val answer = q.options(q.selectedIndex)._2
          state.answerQuestion(answer)
          state.appendLine(formatUserMessage(s"[Selected: $answer]"))
          HandlerResult.Consumed
        case Key.Char(c) if q.optionKeys.contains(c.toLower) =>
          val idx = q.optionKeys.indexOf(c.toLower)
          if idx < q.options.length then
            val answer = q.options(idx)._2
            state.answerQuestion(answer)
            state.appendLine(formatUserMessage(s"[Selected: $answer]"))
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

  private def formatUserMessage(text: String)(using Theme): Line =
    val time = LocalTime.now().format(timeFmt)
    Line(Seq(
      Span(s"$time ", Style.Default),
      Span("<User>", ChatTheme.userStyle),
      Span(s" $text", ChatTheme.userStyle)
    ))

  private def formatAgentMessage(text: String)(using Theme): Line =
    val time = LocalTime.now().format(timeFmt)
    Line(Seq(
      Span(s"$time ", Style.Default),
      Span("<Agent>", ChatTheme.agentStyle),
      Span(s" $text", ChatTheme.agentStyle)
    ))

  private def formatAgentThought(text: String)(using Theme): Line =
    val time = LocalTime.now().format(timeFmt)
    Line(Seq(
      Span(s"$time ", Style.Default),
      Span(s"* $text", ChatTheme.agentDimStyle)
    ))

  private def formatSystemMessage(text: String)(using Theme): Line =
    val time = LocalTime.now().format(timeFmt)
    Line(Seq(
      Span(s"$time ", Style.Default),
      Span(s"* $text", ChatTheme.systemStyle)
    ))
