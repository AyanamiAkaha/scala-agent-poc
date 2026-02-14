package com.frater260.dbagent.ui.chat

import scala.concurrent.Promise

case class QuestionState(
    question: String,
    options: Vector[(Char, String)],
    responsePromise: Promise[String]
):
  def optionKeys: String = options.map(_._1).mkString

object QuestionState:
  def apply(question: String, options: Vector[(Char, String)]): QuestionState =
    QuestionState(question, options, Promise[String]())
