## **nblesses – Draft PRD**

### **Overview**

`nblesses` is a **Scala-native, type-safe, reactive terminal UI toolkit**. Its core principle is **immutable model + reactive bindings**, inspired by Vue/React, while providing **ncurses-like UX**. Scrollback, window content, and layouts are modeled as **immutable data structures**, and rendering is triggered by changes in reactive bindings.

---

### **Core Concepts**

#### **1. Model / Content**

* **Immutable scrollback buffer**: full lines, wrapped/split as needed.
* **View positions** (scroll offset) captured as part of window state.
* `append` / `replace` operations return a **new buffer/window snapshot**, rather than mutating existing state.
* Supports efficient slicing of visible areas for rendering.

#### **2. Widget / AST**

* Immutable, composable widget tree representing UI structure.
* Widgets include: `TextWidget`, `HStack`, `VStack`, `ScrollPane`, `Window`, `FlexibleSpace`, `Clock`.
* Widgets can capture **reactive bindings** (`() => String`, `Var[T]`) for dynamic content.

#### **3. Bindings / Reactivity**

* Bindings are **closures or reactive cells**, evaluated lazily during rendering.
* Renderer detects changes by comparing evaluated bindings → triggers partial re-render.
* Scroll positions can be modeled functionally: updating scroll returns a **new window snapshot**.

#### **4. Renderer**

* Stateless: takes immutable widget tree + scrollable snapshots.
* Computes minimal diffs between previous and current frame → updates only changed lines/regions.
* Optional backend-specific mutable output buffers, but **core model remains immutable**.

#### **5. Layout / Composition**

* Horizontal and vertical combinators: `horizontally`, `vertically`.
* Size types: `Fixed`, `Full`, `Flexible`.
* Scrollable windows produce **sliced views** from the immutable content buffer.

---

### **API Example**

```scala
val statusWindow = fixedLineWidget(
  width = Size.Full,
  height = Size.Fixed(1),
  contents = horizontally(Seq(
    text(() => s"Current window: ${windowNumber.get}"),
    text(() => s"[${unread.get} / ${total.get}]"),
    flexibleSpace(),
    clock()
  ))
)
```

* Scrollable areas: `ScrollPane(content = scrollbackBuffer, scrollPos = 0)`
* `append` / `replace` returns a new buffer snapshot; AST remains unchanged.
* Renderer only redraws visible slices and updated bindings.

---

### **Architecture Summary**

1. **Immutable Model** – scrollback buffers, window state, scroll positions.
2. **Widget AST** – immutable, composable, reactive bindings.
3. **Renderer** – stateless, diffs AST and produces minimal terminal updates.
4. **API** – type-safe, declarative, reactive UI construction.

---

### **Next Steps**

1. Define **immutable AST + reactive widget hierarchy**.
2. Implement **immutable scrollback buffer** + slicing functions.
3. Implement **renderer skeleton** with diffing.
4. Implement **binding evaluation / change detection**.
5. Build a demo: scrollable main window + reactive status bar.

---

### **Clarifications & Design Decisions**

#### **Reactivity Model**

Bindings are **not mutable variables**. Instead, the `ui` interpolator captures expressions at specific positions in the widget tree. Each `ui` node is identified by its parent widget and position in the interpolated string. On each render:
1. Evaluate all `ui` node thunks and compare against the previous frame.
2. If a value changed, that node is marked dirty and re-rendered.
3. The widget tree itself remains **structurally stable** — it does not change between frames.

This is simpler than a reactive signals library: you're diffing *captured expressions*, not managing subscriptions.

#### **Diffing Strategy**

- **Unit of diffing**: Individual `ui` binding nodes. Static AST regions require no diffing.
- **AST diffing**: For v1, diff the entire AST (it's small and stable). Later, vDOM-style structural diffing (like Vue.js) can optimize sub-tree granularity.
- **Scrollback buffers**: No diffing needed; append/replace operations signal when content changes.

#### **Scrollback Buffer**

- Designed for ~10k lines (typical terminal app, no high-frequency micro-updates).
- Immutable-by-default; computed on-the-fly rather than copied. Given only `append` and `replace` operations, structural sharing overhead is negligible.
- Slicing for viewport rendering is a cheap operation over the immutable buffer.

#### **Layout & Sizing (v1)**

- `Fixed`, `Full`, `Flexible` sizing types are placeholders. Exact semantics and layout algorithm deferred; will be formalized when building the demo.
- Nesting behavior and space distribution (weighted, equal split, priority) will emerge from implementation.

#### **Dynamic Structure (Deferred)**

- **v1 limitation**: Widget tree is built once; only values interpolated via `ui` can change.
- **v2 feature**: vDOM diffing for dynamic lists/conditional structures with keyed nodes.

#### **Backend Abstraction**

- Initial renderer targets ncurses or Crossterm (TBD).
- Model + AST abstraction allows future retargeting (HTML, images, native components) without core library changes.

#### **Implementation Language**

- Scala 3, leveraging native interpolator support to capture and tag expressions.
