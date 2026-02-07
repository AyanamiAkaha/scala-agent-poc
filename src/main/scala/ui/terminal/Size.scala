package com.frater260.nblesses

/** Sizing model for widgets in a layout.
  *
  * - `Fixed(n)`: exactly `n` cells (rows or columns).
  * - `Full`: take all remaining space after fixed allocations.
  * - `Flexible(weight)`: share remaining space proportionally by weight.
  */
enum Size derives CanEqual:
  case Fixed(cells: Int)
  case Full
  case Flexible(weight: Int = 1)
