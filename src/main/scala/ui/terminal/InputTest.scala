package com.frater260.nblesses

import com.frater260.nblesses.Dsl._
import java.time.LocalTime
import java.time.format.DateTimeFormatter

object InputTest:
  def main(args: Array[String]): Unit =
    val timeFmt = DateTimeFormatter.ofPattern("HH:mm:ss")
    
    var buffer = ScrollbackBuffer("Welcome to input test.", "Type something and press Enter. Ctrl+C to exit.")
    
    val input = TextInput(autoClear = true)
    val inputView = ConstrainedTextInputView(input, promptLength = 2)
    
    input.onSubmit { text =>
      if text.nonEmpty then
        val time = LocalTime.now().format(timeFmt)
        buffer = buffer.append(s"$time> $text")
    }

    val layout = vertically(Seq(
      scrollPane("main", height = Size.Full),
      horizontally(Seq(
        text("> ", Style.Default.withFg(Color.Green)),
        text(() => input.contents)
      ))
    ))

    NblessesApp.run { (renderer, backend) =>
      val eventLoop = EventLoop(backend)
      
      val handler = new InputHandler:
        def handleKey(key: Key): HandlerResult =
          key match
            case Key.Ctrl('C') =>
              Thread.currentThread().interrupt()
              HandlerResult.Consumed
            case _ =>
              input.handler.handleKey(key)
      
      eventLoop.push(handler)
      eventLoop.start()

      try
        while !Thread.currentThread().isInterrupted do
          eventLoop.processEvents()
          
          val bufferState = BufferState().withBuffer("main", buffer)
          renderer.render(layout, bufferState, forceRedraw = false)
          
          Thread.sleep(16)
      catch
        case _: InterruptedException => ()
      finally
        eventLoop.stop()
    }
