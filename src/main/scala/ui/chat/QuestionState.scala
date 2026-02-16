package com.frater260.dbagent.ui.chat

import scala.concurrent.Promise

class QuestionState(
    val question: String,
    val options: Vector[(Char, String)],
    val responsePromise: Promise[String]
):
  def optionKeys: String = options.map(_._1).mkString

  private var _selectedIndex: Int = 0
  def selectedIndex: Int = _selectedIndex

  def moveSelection(delta: Int): Unit =
    _selectedIndex = math.max(0, math.min(options.length - 1, _selectedIndex + delta))

object QuestionState:
  def apply(question: String, options: Vector[(Char, String)]): QuestionState =
    new QuestionState(question, options, Promise[String]())
