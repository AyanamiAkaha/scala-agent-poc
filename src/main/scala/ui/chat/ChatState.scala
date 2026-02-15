package com.frater260.dbagent.ui.chat

import com.frater260.dbagent.commands.resolveModelName
import com.frater260.nblesses.{ScrollbackBuffer, Line, Span, Style}
import java.util.concurrent.atomic.AtomicReference
import scala.concurrent.Promise

case class ChatStateSnapshot(
    chatBuffer: ScrollbackBuffer = ScrollbackBuffer.Empty,
    dbUri: String = "postgresql://localhost/db",
    modelName: String = resolveModelName,
    isConnected: Boolean = false,
    pendingQuestion: Option[QuestionState] = None,
    inputHeight: Int = 1
)

class ChatState(initial: ChatStateSnapshot = ChatStateSnapshot()):
  private val state = AtomicReference(initial)

  def snapshot: ChatStateSnapshot = state.get()

  def update(f: ChatStateSnapshot => ChatStateSnapshot): Unit =
    var current = state.get()
    while !state.compareAndSet(current, f(current)) do
      current = state.get()

  def appendLine(line: Line): Unit = update(s => 
    s.copy(chatBuffer = s.chatBuffer.append(line))
  )

  def appendToChat(text: String): Unit = update(s => 
    s.copy(chatBuffer = s.chatBuffer.append(text))
  )

  def setConnected(connected: Boolean): Unit = update(_.copy(isConnected = connected))

  def setModelName(name: String): Unit = update(_.copy(modelName = name))

  def setPendingQuestion(q: Option[QuestionState]): Unit = update(_.copy(pendingQuestion = q))

  def setInputHeight(h: Int): Unit = update(_.copy(inputHeight = math.max(1, math.min(5, h))))

  def clearPendingQuestion(): Unit = setPendingQuestion(None)

  def answerQuestion(answer: String): Boolean =
    val snap = snapshot
    snap.pendingQuestion match
      case Some(q) =>
        q.responsePromise.success(answer)
        clearPendingQuestion()
        true
      case None => false
