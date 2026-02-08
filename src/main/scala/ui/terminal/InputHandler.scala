package com.frater260.nblesses

/** Interface for all input handling components.
  *
  * Input handlers are organized in a stack managed by `EventLoop`. Key events
  * propagate from the top of the stack downward until a handler consumes the
  * event.
  */
trait InputHandler:

  /** Process a key event.
    *
    * @return
    *   a `HandlerResult` indicating whether the key was consumed and what
    *   action to take.
    */
  def handleKey(key: Key): HandlerResult

/** Result of handling a key event. Returned by `InputHandler.handleKey`. */
enum HandlerResult derives CanEqual:

  /** The event was consumed — stop propagation to lower handlers. */
  case Consumed

  /** The event was not handled — pass to the next handler in the stack. */
  case PassThrough

  /** The event was consumed, and the handler requests removal from the
    * stack.
    */
  case ConsumedAndPop
