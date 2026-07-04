---
name: clojure-paren-repair
description: Repair unbalanced delimiters (parentheses, brackets, braces) in Clojure files using clj-paren-repair. Use after editing Clojure files when delimiter errors occur.
---

# Clojure Parenthesis Repair

## When to Use This Skill

- After editing Clojure files that have unbalanced delimiters
- When compilation fails due to mismatched parentheses, brackets, or braces
- When linting reports delimiter errors
- As a post-edit validation step

## IMPORTANT

Do NOT try to manually repair parenthesis errors. Always use `clj-paren-repair`.
If the tool doesn't fix the issue, report to the user that they need to fix it manually.

## Instructions

### 1. Run on specific files

```bash
clj-paren-repair path/to/file1.clj path/to/file2.clj
```

### 2. Run on a single file

```bash
clj-paren-repair path/to/file.clj
```

### 3. Verify the fix

After running, verify the file compiles:

```bash
clj-nrepl-eval -p <PORT> "(require 'my.namespace :reload)"
```

## Notes

- The tool automatically formats files with cljfmt when it processes them
- Safe to run on files that are already balanced — it will only format
- Processes files in-place
