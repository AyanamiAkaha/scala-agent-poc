
# nblesses Input Layer – PRD

## Overview

This document extends the nblesses UI toolkit with an **input handling layer**. The input layer is **completely separate from the UI/widget system** — it manages terminal input events and provides reusable input handling components, while the UI layer remains purely declarative and stateless.

---

## Core Principles

1. **Separation of Concerns**: Input handling is decoupled from UI rendering. Input components maintain mutable state and handle key events. UI widgets read that state for display.

2. **Handler Stack Architecture**: Input handlers are organized in a stack. Events propagate from top to bottom until consumed.

3. **Component-Based**: Common input patterns (text entry, menu selection) are provided as reusable components with both input handling logic and optional UI rendering helpers.

---

## EventLoop

The EventLoop is the central component managing terminal input.

**Responsibilities:**
- Run input thread using Ox channels for communication
- Maintain a stack of InputHandlers
- Read keys from terminal backend
- Propagate key events through the handler stack (top to bottom)
- Stop propagation when a handler consumes an event
- Optionally handle unhandled keys

**API:**
- `push(handler: InputHandler)` - Add handler to top of stack
- `pop()` - Remove top handler from stack
- `onUnhandledKey(callback: Key => Unit)` - Optional callback for keys no handler consumed (should log warning, discourage usage)
- `start()` - Begin input processing
- `stop()` - Shutdown event loop

**Threading Guarantee:**
Handlers are called on the same thread they were registered from. Internal threading/channels are implementation details hidden from the user.

---

## InputHandler

The interface for all input handling components.

**Contract:**
- `handleKey(key: Key): HandlerResult`
- Returns result indicating whether key was consumed and what action to take

**HandlerResult:**
- `Consumed` - Event processed, stop propagation
- `PassThrough` - Event not handled, continue to next handler
- `ConsumedAndPop` - Event processed, and handler requests removal from stack

---

## Input Components

### TextInput

Handles text entry with editing capabilities.

**State:**
- Text buffer (supports multi-line via newlines)
- Cursor position

**Configuration:**
- `autoPop: Boolean = false` - Whether to auto-remove from stack on submit
- `autoClear: Boolean = true` - Whether to clear buffer on submit

**Behavior:**
- Consumes: printable characters, backspace, delete, arrow keys, home, end
- Enter: Fire submit callback, optionally clear buffer, optionally pop
- Shift+Enter: Insert newline, continue editing
- Passes through: Ctrl combinations, Alt combinations, PageUp/PageDown, function keys

**API:**
- `contents: String` - Current buffer contents
- `cursorPos: Int` - Current cursor position
- `clear(): Unit` - Clear buffer and reset cursor
- `onSubmit(callback: String => Unit)` - Register callback for Enter key
- `handler: InputHandler` - The handler to push to EventLoop

### SelectionMenu

Handles menu/option selection.

**State:**
- List of options (char key, display label, handler function)
- Currently selected index

**Configuration:**
- `autoPop: Boolean = true` - Whether to auto-remove from stack after selection

**Behavior:**
- Arrow Up/Down: Change selected option
- Enter: Trigger selected option's handler
- Escape: Trigger cancel callback
- Char key (matching option): Directly trigger that option's handler
- Consumes all non-Ctrl characters to prevent accidentally triggering other handlers
- Passes through: Ctrl combinations

**API:**
- `options: Seq[(Char, String, () => Unit)]` - The menu options
- `selectedIndex: Int` - Currently selected option index
- `selectedOption: (Char, String, () => Unit)` - Currently selected option
- `onCancel(callback: () => Unit)` - Register callback for Escape key
- `handler: InputHandler` - The handler to push to EventLoop

---

## UI Integration

Input components are **not** UI widgets. They are paired with the UI layer through:

1. **Direct state reading**: UI widgets use bindings to read input component state
2. **Optional convenience helpers**: Pre-built widget constructors that wire up common patterns

### Direct State Reading

```scala
// Read TextInput state
text(() => myTextInput.contents)

// Read SelectionMenu state
vertically(
  myMenu.options.zipWithIndex.map { case ((key, label, _), idx) =>
    val isSelected = idx == myMenu.selectedIndex
    text(s"[$key] $label", if isSelected then highlightStyle else normalStyle)
  }
)
```

### Optional Convenience Helpers

Provided in `InputWidgets` object (or similar):

**TextInput rendering:**
Helper to render prompt + buffer contents + cursor indicator

**SelectionMenu rendering:**
Helper to render option list with highlight on selected item

These are **normal widget constructors** — they just save boilerplate for common patterns. No magic, no special handling.

---

## Key Types

The `Key` enum represents all terminal input:

- `Char(c: Char)` - Printable characters
- `Up`, `Down`, `Left`, `Right` - Arrow keys
- `Enter`, `Escape`, `Backspace`, `Delete`, `Tab`
- `PageUp`, `PageDown`, `Home`, `End`
- `Ctrl(c: Char)` - Ctrl+character combinations
- `Alt(c: Char)` - Alt+character combinations
- Function keys and other special keys as needed

---

## Usage Pattern

**Application manages:**
- When to push/pop handlers
- Input component lifecycle
- Wiring input component state to UI rendering
- Wiring input callbacks to application logic

**Example flow:**

1. App creates TextInput component
2. App registers onSubmit callback
3. App pushes TextInput.handler to EventLoop
4. App includes widget reading TextInput.contents in UI tree
5. User types, TextInput updates internal state
6. UI re-renders showing updated contents
7. User presses Enter
8. TextInput fires submit callback
9. App processes input, updates state
10. TextInput optionally pops itself if autoPop=true

---

## Design Decisions

### Handler Stack vs Single Handler
Stack allows composable input handling. Temporary modes (menus, dialogs) can be pushed on top without replacing base handlers.

### Auto-pop via HandlerResult vs Manual
Components signal their desire to pop via return value. EventLoop handles the actual removal. This avoids circular dependencies while allowing component lifecycle control.

### Mutable Input Components
Input components use internal mutable state for pragmatic reasons (cursor position, buffer contents updated every keypress). This is acceptable because:
- They're separate from the immutable UI AST
- Mutation is encapsulated within component
- External API exposes read-only state

### One Callback per Component
TextInput supports one onSubmit, SelectionMenu options have one handler each. Caller can implement their own propagation if needed. Simpler than multi-listener pattern.

### Unhandled Key Callback
Provided for completeness but discouraged. Proper pattern is to register a base handler that consumes everything the app cares about. If used, should log warning.

### No Complex Menus
SelectionMenu is a simple inline component for selection from a list. It does NOT support:
- Popup/overlay behavior
- Nested menus
- Dynamic menu generation
This aligns with the library's principle of no overlaying UI elements.

---

## PoC Scope

For initial implementation:
1. EventLoop with handler stack
2. TextInput component (single and multi-line support)
3. SelectionMenu component
4. Basic Key enum
5. Optional InputWidgets helpers for common rendering patterns

Out of scope for PoC:
- Advanced text editing (undo/redo, selection, copy/paste)
- Mouse input
- Complex key combination parsing
- Input validation/masking
