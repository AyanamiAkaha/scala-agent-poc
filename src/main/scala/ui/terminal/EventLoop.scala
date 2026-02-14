package com.frater260.nblesses

import ox.channels.*
import ox.discard

import java.util.concurrent.atomic.AtomicBoolean
import scala.collection.mutable.ArrayBuffer

private object NoMoreEvents

/** Central input event loop managing terminal key events.
  *
  * Reads raw keys from the terminal backend on a background thread, sends
  * them through an Ox channel, and dispatches them through a handler stack
  * on the caller's thread via `processEvents()`.
  *
  * The stdin-reading thread is a standalone `Thread` (not an Ox `fork`)
  * because `System.in.read()` is uninterruptible — Ox's supervised scope
  * would hang on shutdown trying to interrupt it. The thread is flagged as
  * a daemon so it won't prevent JVM exit.
  *
  * See: https://ox.softwaremill.com/latest/other/best-practices.html#dealing-with-uninterruptible-stdin
  *
  * **Usage:**
  * {{{
  *   val eventLoop = EventLoop(backend)
  *   eventLoop.push(myHandler)
  *   eventLoop.start()
  *
  *   // In your render loop:
  *   while running do
  *     eventLoop.processEvents()
  *     renderer.render(root, bufferState)
  *     Thread.sleep(16)
  *
  *   eventLoop.stop()
  * }}}
  */
class EventLoop(backend: TerminalBackend):

  // ── Internal state ──

  private val channel: Channel[Key] = Channel.buffered(64)
  private val handlers: ArrayBuffer[InputHandler] = ArrayBuffer.empty
  private val running: AtomicBoolean = AtomicBoolean(false)
  private var unhandledKeyCallback: Option[Key => Unit] = None

  // ── Handler stack ──

  /** Push a handler onto the top of the stack. */
  def push(handler: InputHandler): Unit =
    handlers += handler

  /** Remove and return the top handler from the stack.
    *
    * @return
    *   the removed handler, or `None` if the stack is empty.
    */
  def pop(): Option[InputHandler] =
    if handlers.nonEmpty then Some(handlers.remove(handlers.length - 1))
    else None

  /** Register an optional callback for keys that no handler consumed.
    *
    * Using this is discouraged — prefer registering a base handler that
    * consumes all keys the application cares about.
    */
  def onUnhandledKey(callback: Key => Unit): Unit =
    unhandledKeyCallback = Some(callback)

  // ── Lifecycle ──

  /** Start the background input-reading thread.
    *
    * Spawns a standalone daemon thread (not an Ox fork) that reads keys
    * from the terminal and sends them to the channel. The thread remains
    * blocked on `System.in.read()` until the process exits — this is the
    * accepted tradeoff for uninterruptible stdin on the JVM.
    */
  def start(): Unit =
    if running.compareAndSet(false, true) then
      val readerThread = Thread.ofVirtual()
        .name("nblesses-input-reader")
        .start { () =>
          try
            while running.get() do
              val key = Key.parse(backend)
              if running.get() then
                channel.sendOrClosed(key).discard
          catch
            case _: ox.channels.ChannelClosedException => () // shutdown
        }

  /** Stop the event loop and close the channel. */
  def stop(): Unit =
    if running.compareAndSet(true, false) then
      channel.done()

  // ── Event processing ──

  /** Process all currently buffered key events (non-blocking).
    *
    * Dispatches each key through the handler stack from top to bottom.
    * Stops propagation when a handler returns `Consumed` or
    * `ConsumedAndPop`. If no handler consumes the key, the
    * `onUnhandledKey` callback is invoked (if set).
    *
    * Call this from your main/render loop.
    */
  def processEvents(): Unit =
    var continue = true
    while continue do
      select(channel.receiveClause, Default(NoMoreEvents)) match
        case channel.Received(key) => dispatchKey(key)
        case DefaultResult(_)      => continue = false

  private def dispatchKey(key: Key): Unit =
    // Iterate from top of stack (last element) to bottom (first element)
    var i = handlers.length - 1
    var consumed = false
    while i >= 0 && !consumed do
      val result = handlers(i).handleKey(key)
      result match
        case HandlerResult.Consumed =>
          consumed = true
        case HandlerResult.ConsumedAndPop =>
          handlers.remove(i)
          consumed = true
        case HandlerResult.PassThrough =>
          i -= 1

    if !consumed then
      unhandledKeyCallback.foreach(cb => cb(key))
