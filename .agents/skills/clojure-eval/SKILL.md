---
name: clojure-eval
description: Evaluate Clojure code via nREPL using clj-nrepl-eval. Use when you need to test code, check compilation, verify function behavior, run tests, or interact with a running REPL session.
---

# Clojure REPL Evaluation

## When to Use This Skill

- Verify that edited Clojure files compile and load
- Test function behavior interactively
- Run tests (PREFERRED over lein test)
- Debug code by evaluating expressions
- Explore namespaces and APIs

## Instructions

### 0. Discover and Select nREPL Server

**If the user already provided a port** (e.g., `nrepl://127.0.0.1:60437` or "porta 60437"), use it directly — skip discovery and AskUserQuestion. Reuse this port for the entire session.

**Otherwise**, run from the service directory (e.g., `services/hoothoot`):

```bash
clj-nrepl-eval --discover-ports
```

Then use **AskUserQuestion**:

- **If ports found:** prompt user to select port
  - question: "Which nREPL port would you like to use?"
  - header: "nREPL Port"
  - options: each discovered port with type/status

- **If no ports found:** prompt user to start a REPL
  - question: "No nREPL servers found. How would you like to start one?"
  - header: "Start nREPL"
  - options: "Leiningen" / "deps.edn"

IMPORTANT: If starting a REPL, do NOT supply a port. Wait for the nREPL output.

### 1. Evaluate Clojure Code

Prefer heredoc via stdin to avoid shell escaping:

```bash
clj-nrepl-eval -p <PORT> <<'EOF'
(+ 1 2 3)
EOF
```

### 2. Reload Namespaces

Use the `dev` namespace as the primary REPL workflow in this repository. It
wraps `clj-reload` and the app lifecycle in one place.

Initialize once per REPL session:

```bash
clj-nrepl-eval -p <PORT> <<'EOF'
(require 'dev)
(in-ns 'dev)
(init!)
EOF
```

Start the app server when the flow needs running HTTP endpoints:

```bash
clj-nrepl-eval -p <PORT> <<'EOF'
(require 'dev)
(in-ns 'dev)
(start!)
EOF
```

Reload changed files and their dependents:

```bash
clj-nrepl-eval -p <PORT> <<'EOF'
(require 'dev)
(in-ns 'dev)
(reload!)
EOF
```

Stop the app server when you are done:

```bash
clj-nrepl-eval -p <PORT> <<'EOF'
(require 'dev)
(in-ns 'dev)
(stop!)
EOF
```

### 3. Run Tests via REPL (PREFERRED over lein test)

`clj-nrepl-eval` reuses the existing REPL session — much faster than `lein test`
which starts a new JVM every time.

```bash
# Reload all changed namespaces and run ALL tests
clj-nrepl-eval -p <PORT> <<'EOF'
(require 'dev)
(in-ns 'dev)
(reload!)
(require 'clojure.test)
(clojure.test/run-all-tests #"my\.project\..*")
EOF

# Reload changed namespaces and run its tests
clj-nrepl-eval -p <PORT> <<'EOF'
(require 'dev)
(in-ns 'dev)
(reload!)
(require 'clojure.test)
(clojure.test/run-tests 'my.namespace-test)
EOF

# Reload changed namespaces and run a single test
clj-nrepl-eval -p <PORT> <<'EOF'
(require 'dev)
(in-ns 'dev)
(reload!)
(require 'clojure.test)
(clojure.test/test-var #'my.namespace-test/my-test)
EOF
```

### 3.1 TDD Workflow (Red-Green-Refactor)

Prefer this workflow when implementing Clojure features:

**Step 1 — Write test first (Red)**

Write the test file with `match?` and `"GIVEN..., SHOULD..."` description, then run it:

```bash
clj-nrepl-eval -p <PORT> <<'EOF'
(require 'dev)
(in-ns 'dev)
(reload!)
(require 'clojure.test)
(clojure.test/run-tests 'my.namespace-test)
EOF
```

Confirm the test **fails** (expected behavior not yet implemented).

**Step 2 — Implement (Green)**

Write the minimum implementation to make the test pass, then run again:

```bash
clj-nrepl-eval -p <PORT> <<'EOF'
(require 'dev)
(in-ns 'dev)
(reload!)
(require 'clojure.test)
(clojure.test/run-tests 'my.namespace-test)
EOF
```

Confirm the test **passes**.

**Step 3 — Refactor**

Improve the implementation if needed (extract functions, simplify). After each change:

```bash
clj-nrepl-eval -p <PORT> <<'EOF'
(require 'dev)
(in-ns 'dev)
(reload!)
(require 'clojure.test)
(clojure.test/run-tests 'my.namespace-test)
EOF
```

Confirm tests still pass.

**Step 4 — Run all project tests**

```bash
clj-nrepl-eval -p <PORT> <<'EOF'
(require 'dev)
(in-ns 'dev)
(reload!)
(require 'clojure.test)
(clojure.test/run-all-tests #"my\.project\..*")
EOF
```

### 4. Code Exploration via REPL

```bash
clj-nrepl-eval -p <PORT> "(doc function-name)"
clj-nrepl-eval -p <PORT> "(find-doc \"search-term\")"
clj-nrepl-eval -p <PORT> "(apropos \"pattern\")"
clj-nrepl-eval -p <PORT> "(dir namespace)"
clj-nrepl-eval -p <PORT> "(source function-name)"
```

### 5. Debugging with `hashp/#p`

Prefer `#p` for lightweight debugging. It prints the form and value, then returns
the original result.

```bash
clj-nrepl-eval -p <PORT> <<'EOF'
((requiring-resolve 'hashp.install/install!))
(map inc (reverse #p (range 10)))
EOF
```

You can also use it directly in code while debugging:

```clojure
(defn mean [xs]
  (/ (double #p (reduce + xs))
     #p (count xs)))
```

Advanced debugging helpers from other REPL toolchains are not standardized in
this repository and should not be documented as the default workflow.

### 6. Session Management

```bash
clj-nrepl-eval --connected-ports          # List previous sessions
clj-nrepl-eval -p <PORT> --reset-session  # Reset session state
clj-nrepl-eval -p <PORT> --timeout 5000 "(long-running-fn)"
```

## Available Options

- `-p, --port PORT` — nREPL port (required for eval)
- `-H, --host HOST` — nREPL host (default: 127.0.0.1)
- `-t, --timeout MS` — Timeout (default: 120000ms = 2min)
- `-r, --reset-session` — Reset persistent nREPL session
- `-c, --connected-ports` — List previous sessions
- `-d, --discover-ports` — Discover nREPL servers in current directory

## Important Notes

- **Sessions persist:** state maintained across invocations
- **Use `dev` as the REPL entrypoint:** `init!` configures reload, `start!` starts the app, `reload!` applies changes, `stop!` shuts the app down
- **`init!` does not start the app by itself:** call `start!` when you need the HTTP server running
- **Automatic delimiter repair** before evaluation
- **Prefer heredoc** (`<<'EOF'`) over inline strings for multi-line code
- **Default timeout:** 2 minutes — increase for long-running operations

## Typical Workflow

1. `clj-nrepl-eval --discover-ports` (from service dir)
2. AskUserQuestion to select port
3. `(require 'dev)`, `(in-ns 'dev)`, `(init!)` once for the session
4. `(start!)` when you need the app server
5. Edit files, then `(reload!)`
6. Run tests or evaluate forms
7. Debug with `#p` if needed
8. `(stop!)` when the workflow is done
