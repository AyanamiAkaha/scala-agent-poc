package com.frater260.dbagent.commands

import caseapp._
import ox._
import scribe._

import com.frater260.dbagent.tools._
import scala.util.Using
import sttp.client4.DefaultSyncBackend
import com.frater260.nblesses._

object NBlessesTestCommand extends Command[SharedOptions] {
  override def names = List(List("nblesses"))

  def run(options: SharedOptions, args: RemainingArgs): Unit = supervised {
    import com.frater260.nblesses.Dsl.*
    import java.time.LocalTime
    import java.time.format.DateTimeFormatter
    import java.util.concurrent.atomic.AtomicInteger

    // Build a simple UI: scrolling main pane + status bar with dynamic bindings
    val counter = AtomicInteger(0)
    val timeFmt = DateTimeFormatter.ofPattern("HH:mm:ss")

    val statusBar = fixedLineWidget(
      contents = horizontally(Seq(
        text(() => s"Count: ${counter.get()}"),
        flexibleSpace(),
        // Use the Clock widget for a live-updating time display in the status bar
        clock(format = "HH:mm:ss")
      ))
    )

    val layout = vertically(Seq(
      window("Main", scrollPane("main", height = Size.Full)),
      statusBar
    ))

    // Initial buffer
    var buf = ScrollbackBuffer(
      "Welcome to nblesses test.",
      "This demo app appends a line every render. Press Ctrl+C to exit."
    )

    // Run a single full-screen session and perform a render loop inside it.
    NblessesApp.run { (renderer, backend) =>
      try
        while (!Thread.currentThread().isInterrupted) do
          // Append an informational line every second-ish
          // Only append a simple tick counter to the scrollback; the
          // status bar shows the live time via the Clock widget.
          val line = Line(s"tick ${counter.incrementAndGet()}")
          buf = buf.append(line)

          val bs = BufferState().withBuffer("main", buf)

          // Render the UI; not forcing full redraw so diffing can work
          renderer.render(layout, bs, forceRedraw = false)

          Thread.sleep(1000)
      catch
        case _: InterruptedException => // exit cleanly
      finally
        ()
    }
  }
}

