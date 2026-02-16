# CLAUDE.md

This file provides guidance to Claude Code (claude.ai/code) when working with code in this repository.

## Build & Run Commands

This project uses **Scala CLI** (Scala 3.7.0, JVM 21).

```bash
# Compile
scala-cli compile .

# Run the main interactive chat UI
scala-cli run . -- chat-ui

# Run simple chat (tool testing)
scala-cli run . -- chat

# Run all tests
scala-cli test .

# Run a single test suite
scala-cli test . -- --include=*ScrollbackBufferSuite*

# Run tests with coverage
scala-cli test . --coverage
# Coverage output: ./coverage/data
```

WARNING: due to some compiler bug coverage doesn't work correctly in
this stack. It only provides coverage for test files, not for code.

## Environment Variables

- `OPENAI_API_KEY` — API authentication (required)
- `OPENAI_BASE_URL` — Custom API base URL (optional, for proxies/local APIs)
- `OPENAI_MODEL` — Model name (default: `gpt-5.2`)
- `LOG_LEVEL` — Logging level: fatal/error/warn/info/debug/trace (default: `info`)

A `.env` file at the project root holds defaults.

## Architecture

### Overview

db-agent is an interactive terminal-based database agent. It combines an OpenAI-powered LLM agent with a custom terminal UI framework called **nblesses**.

### Entry Point & CLI

`Main.scala` defines `DbAgentApp` (extends case-app `CommandsEntryPoint`) with four subcommands:
- **`chat-ui`** — Main interactive chat interface (the primary command)
- **`chat`** — Simple agent chat for tool testing
- **`oneshot`** — One-shot query mode
- **`nblesses-test`** — UI toolkit testing

### Agent Framework (`commands/common.scala`)

- Uses `sttp-ai` OpenAI integration with `sttp.ai.core.agent.AgentConfig`
- Agent runs synchronously via `OpenAIAgent.synchronous` with configurable tools
- Max 20 iterations per request; agent uses iteration-based reasoning (user only sees final answer)
- Tools are defined in `tools/` — `AgentTool.fromFunction` pattern

### Terminal UI Framework — nblesses (`ui/terminal/`)

A custom immediate-mode terminal UI with these key design choices:

- **Widget AST** (`Widget.scala`): Immutable enum with variants `Text`, `Binding`, `HStack`, `VStack`, `ScrollPane`, `Window`, `FlexibleSpace`, `HSpace`, `VSpace`, `Clock`
- **Binding nodes**: `Widget.Binding(id, thunk, style)` — thunks evaluated each render frame; cell-level diffing triggers partial redraws
- **Layout DSL** (`Dsl.scala`): `horizontally()`, `vertically()`, `text()`, `scrollPane()`, `window()` combinators
- **Stateless renderer** (`Renderer.scala`): Produces `Frame` (2D cell grid), diffs against previous frame, emits minimal ANSI escape sequences
- **ScrollbackBuffer**: Immutable, append-based line buffer with wrap behaviors (`NoWrap`, `Wrap`, `PrefixedWrap`)
- **Event loop** (`EventLoop.scala`): Handler stack pattern; input thread reads raw bytes on daemon thread, dispatches via `processEvents()` on main thread
- **Theming** (`Theme.scala`): Flat key namespace (e.g., `chat.user.fg`), looked up via `themed(key, default)(using Theme)`

Design docs live in `ui/terminal/docs/`.

### Chat UI Orchestration (`commands/ChatUICommand.scala` + `ui/chat/`)

Two concurrent loops running under Ox structured concurrency (`supervised`):
1. **Agent loop** (forked): Polls `ConcurrentLinkedQueue` for messages, runs agent, appends responses to `ChatState`
2. **UI loop** (main thread): 16ms render frames via `EventLoop` + `Renderer`, reads `ChatState` snapshots

`ChatState` wraps atomic `ChatStateSnapshot` — all state access is thread-safe via atomic reference swaps. Interactive tools (like `InteractiveQuestionTool`) integrate UI prompts into agent decisions through `QuestionState`.

### Key Patterns

- **Scala 3 idioms**: enums, `given`/`using` for context (Theme), opaque types, strict equality (`-language:strictEquality`)
- **Immutability throughout**: state snapshots, buffers, frames are all immutable
- **Structured concurrency**: Ox `supervised` + `fork` for lifecycle management
- **Test backend**: `BufferBackend` in tests provides an in-memory terminal for rendering tests

## Project Configuration

Build config is in `project.scala` (Scala CLI directives). Key compiler flags:
- `-language:strictEquality` — no universal equality
- `-language:implicitConversions`
- `-Xmax-inlines:64`
- `-source:3.7`

Test framework: MUnit with ScalaCheck integration.
