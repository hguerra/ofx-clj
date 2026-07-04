# AGENTS.md

## Project Overview

`ofx-clj` is a small Clojure library for parsing OFX documents into plain Clojure data.
The parser is implemented in `src/ofx_clj/core.clj` using `clojure.data.xml`.

## Development Commands

- Run tests with Leiningen: `lein test`
- Run tests with tools.deps: `clojure -M:test -e '(require (quote ofx-clj.test.core) (quote clojure.test)) (clojure.test/run-tests (quote ofx-clj.test.core))'`
- Run coverage: `lein cloverage`

## Test Data

- Public, anonymized OFX fixtures live in `test/fixtures/ofx`.
- Do not move anonymized test fixtures into `resources`; runtime resources should stay minimal for publishing.
- Local original OFX files may exist under `tmp/`. Treat `tmp/` as private data, do not print its contents, and do not commit it.

## Clojure Workflow

- Prefer the project nREPL when available.
- Use the local Clojure skills in `.agents/skills` for interactive evaluation and delimiter repair.
- After editing Clojure code, run at least `lein test`.

## Dependency Policy

- Keep parser dependencies small. The project intentionally uses `clojure.data.xml` instead of OFX4J because only parsing is required.
- Add test-only dependencies under the `:test` alias/profile unless they are needed at runtime.
