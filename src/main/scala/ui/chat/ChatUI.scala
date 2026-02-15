package com.frater260.dbagent.ui.chat

import com.frater260.nblesses._
import com.frater260.nblesses.Dsl._

object ChatTheme:
  def userStyle(using theme: Theme): Style =
    themed("chat.user", Style.Default.withFg(Color.BrightWhite))
  
  def agentStyle(using theme: Theme): Style =
    themed("chat.agent", Style.Default.withFg(Color.Green))
  
  def agentDimStyle(using theme: Theme): Style =
    themed("chat.agent.dim", Style.Default.withFg(Color.BrightBlack))
  
  def systemStyle(using theme: Theme): Style =
    themed("chat.system", Style.Default.withFg(Color.Yellow))

object ChatUI:
  private def headerStyle(using Theme): Style =
    themed("header", Style.Default.withBg(Color.Blue).withFg(Color.White).withBold)
  
  private def statusStyle(using Theme): Style = Style.Default
  private def connectedStyle(using Theme): Style = themed("status.connected", Style.Default.withFg(Color.Green))
  private def disconnectedStyle(using Theme): Style = themed("status.disconnected", Style.Default.withFg(Color.Red))
  private def promptStyle(using Theme): Style = themed("input.prompt", Style.Default.withFg(Color.Green))

  def buildLayout(state: ChatState, input: TextInput, inputView: ConstrainedTextInputView)(using Theme): Widget =
    val snap = state.snapshot
    
    vertically(Seq(
      headerWidget(snap),
      scrollPane("chat", height = Size.Full),
      QuestionWidget.render(state),
      statusBarWidget(snap),
      inputWidget(input, inputView, snap.inputHeight)
    ), height = Size.Full)

  private def headerWidget(snap: ChatStateSnapshot)(using Theme): Widget =
    Widget.Text(snap.dbUri, headerStyle)

  private def statusBarWidget(snap: ChatStateSnapshot)(using Theme): Widget =
    val connText = if snap.isConnected then "[connected]" else "[not connected]"
    val connStyle = if snap.isConnected then connectedStyle else disconnectedStyle
    
    horizontally(Seq(
      text(snap.modelName, statusStyle),
      text(" ", statusStyle),
      text(connText, connStyle),
      flexibleSpace(),
      clock("HH:mm:ss", statusStyle)
    ))

  private def inputStyle(using Theme): Style = Style.Default
  private def cursorStyle(using Theme): Style = Style.Default.withReverse
  
  private def inputWidget(input: TextInput, view: ConstrainedTextInputView, maxLines: Int)(using Theme): Widget =
    InputWidgets.textInputWidgetStyled(
      prompt = "> ",
      input = input,
      promptStyle = promptStyle,
      inputStyle = inputStyle,
      cursorStyle = cursorStyle
    )
