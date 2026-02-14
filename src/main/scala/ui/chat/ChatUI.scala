package com.frater260.dbagent.ui.chat

import com.frater260.nblesses._
import com.frater260.nblesses.Dsl._

object ChatUI:
  private val headerStyle: Style = Style.Default
    .withBg(Color.Blue)
    .withFg(Color.White)
    .withBold
  
  private val statusStyle: Style = Style.Default
  private val connectedStyle: Style = Style.Default.withFg(Color.Green)
  private val disconnectedStyle: Style = Style.Default.withFg(Color.Red)
  private val promptStyle: Style = Style.Default.withFg(Color.Green)

  def buildLayout(state: ChatState, input: TextInput, inputView: ConstrainedTextInputView): Widget =
    val snap = state.snapshot
    
    vertically(Seq(
      headerWidget(snap),
      scrollPane("chat", height = Size.Full),
      statusBarWidget(snap),
      inputWidget(input, inputView, snap.inputHeight)
    ), height = Size.Full)

  private def headerWidget(snap: ChatStateSnapshot): Widget =
    Widget.Text(snap.dbUri, headerStyle)

  private def statusBarWidget(snap: ChatStateSnapshot): Widget =
    val connText = if snap.isConnected then "[connected]" else "[not connected]"
    val connStyle = if snap.isConnected then connectedStyle else disconnectedStyle
    
    horizontally(Seq(
      text(snap.modelName, statusStyle),
      text(" ", statusStyle),
      text(connText, connStyle),
      flexibleSpace(),
      clock("HH:mm:ss", statusStyle)
    ))

  private def inputWidget(input: TextInput, view: ConstrainedTextInputView, maxLines: Int): Widget =
    horizontally(Seq(
      text("> ", promptStyle),
      text(() => input.contents)
    ))
