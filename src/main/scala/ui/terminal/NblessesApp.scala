package com.frater260.nblesses

/** Convenience re-exports.
  *
  * {{{
  *   import com.frater260.nblesses.*
  * }}}
  *
  * brings `Size`, `Style`, `Color`, `Widget`, `ScrollbackBuffer`,
  * `Dsl`, `UiInterpolator`, `Renderer`, `TerminalBackend`, and friends
  * into scope.
  */

// All public types are already in the `com.frater260.nblesses` package, so a
// single wildcard import is sufficient. This file serves as documentation of
// the public API surface.

/** Simple application harness for running a full-screen TUI.
  *
  * Usage:
  * {{{
  *   NblessesApp.run { (renderer, backend) =>
  *     // build widget tree, render loop, handle input ...
  *   }
  * }}}
  */
object NblessesApp:

  /** Run `body` inside an alternate-screen session with raw mode.
    *
    * The backend is set up and torn down automatically.
    */
  def run(body: (Renderer, TerminalBackend) => Unit): Unit =
    val backend = AnsiBackend()
    val renderer = Renderer(backend)
    try
      backend.enterRawMode()
      backend.hideCursor()
      body(renderer, backend)
    finally
      backend.showCursor()
      backend.leaveRawMode()
