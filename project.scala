//> using jvm 21
//> using option "-deprecation"
//> using option "-language:strictEquality"
//> using option "-language:implicitConversions"
//> using test.option "-coverage-out:./coverage/data"
//> using option "-source:3.7"
//> using option "-Xmax-inlines:64"

// LLM and agent
//> using dep "io.github.iltotore::iron:3.2.3"
//> using dep "com.softwaremill.sttp.client3::core:3.11.0"
//> using dep "com.softwaremill.sttp.ai::openai:0.4.5"
//> using dep "com.softwaremill.ox::core:1.0.3"

// Logging
//> using dep "com.outr::scribe-slf4j:3.17.0"

// CLI
//> using dep "com.github.alexarchambault::case-app:2.1.0"

// JSON
//> using dep "com.github.plokhotnyuk.jsoniter-scala::jsoniter-scala-core:2.38.8"
//> using compileOnly.dep "com.github.plokhotnyuk.jsoniter-scala::jsoniter-scala-macros:2.38.2"

// Tests
//> using test.dep "org.scalameta::munit:1.2.2"
//> using test.dep "org.scalameta::munit-scalacheck:1.1.0"
//
