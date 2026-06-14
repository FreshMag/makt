# Architecture

MAKT is a classic three-stage interpreter — **lex → parse → evaluate** — plus a
thin Kotlin API. All code lives in `commonMain`; it is pure Kotlin with no
platform dependencies, so the same engine runs on JVM, JS and native.

```
source ──Lexer──▶ tokens ──Parser──▶ AST ──Evaluator──▶ materializations ──▶ MaterializedSet
```

## Packages

| Package | Responsibility |
|---|---|
| `dev.makt.lexer` | `Token`, `TokenType`, `Lexer` |
| `dev.makt.parser` | `Ast` nodes, `NodeIdGen`, `Parser` |
| `dev.makt.runtime` | `Value`, `Materialization`, `BondKey`, `Evaluator`, `Builtins` |
| `dev.makt` | public API: `makt`, `MaktContext`, `MaktValue`, `MaterializedSet`, exceptions |

## Lexer

`Lexer` scans characters into `Token`s. Whitespace and `#` comments are trivia.
Newlines at bracket-depth 0 become `NEWLINE` tokens; a post-pass
(`dropContinuationNewlines`) removes those that are line continuations (after an
operator/opening token, or before `.`/`+`/`/`). `*` and `-` deliberately remain
statement breaks because they double as unary operators.

## Parser

`Parser` is recursive-descent with precedence climbing. Declarations are
recognized by their leading keyword; the trailing bare expression becomes
`Program.result`. Every node receives a unique id from a shared `NodeIdGen` —
this id is the backbone of bonding, and sharing the generator with the Kotlin API
ensures synthesized nodes never collide with parsed ones.

## Runtime model

A fully concrete result is a `Value` (`IntValue`, `DecimalValue`, `StringValue`,
`BoolValue`, `ListValue`). Permutations are **not** values; they are represented
as the multiplicity of branches an expression yields.

A branch is a `Materialization`:

```kotlin
data class Materialization(val value: Value, val choices: Map<BondKey, Int>)
```

`choices` records, for every bond the branch passed through, which index it took.
A `BondKey` pairs the originating node id with its activation frame.

### Bonding

The evaluator is a non-deterministic computation with *shared choices*:

- A permutation literal `{a, b, c}` emits one branch per element, each tagging the
  literal's `BondKey` with its index.
- Combining sub-expressions (`combineMaterializations`) takes the cartesian
  product but keeps only **compatible** pairs — pairs that agree on every shared
  `BondKey` — and merges their choice maps.
- Variables evaluate their defining expression in the defining frame, so all
  references share the same bond keys → repeated use is bonded.
- Each macro call allocates a fresh frame, so body-local permutations are
  independent per call, while globals (evaluated in frame 0) stay bonded across
  the macro boundary.

This is what reduces `x + x` from a 9-way product to `{2, 4, 6}`.

### Evaluation strategy

`Evaluator.eval` is eager and exhaustive: it returns the full `List<Materialization>`
for each expression. Aggregating operators cross the materialization boundary —
`x[]` collapses all of `x`'s branches into one list value, and `permutations()`
expands one list branch into many. A recursion-depth guard protects against
runaway macro recursion; combinatorial size is inherent to the input and is what
bonds exist to control.

## Public API

`makt(source, context)` wires everything together: it parses the source, lowers
the `MaktContext` (Kotlin-defined variables/macros) into synthetic AST bindings
using the shared `NodeIdGen`, merges them with the script's declarations (script
wins on name clashes), evaluates the result expression, and packages the distinct
values into a `MaterializedSet`. Numbers are canonicalized arithmetically (`Long`
when integral, else `Double`) so results compare consistently across platforms.

## Extensibility

- **New built-ins**: add the name to `Builtins.names` and a branch in
  `Evaluator.callBuiltin`.
- **New operators**: extend `TokenType`, the parser's precedence levels, the
  `Ast`, and `Evaluator.applyBinary` / `evalUnary`.
- **New value types**: add a `Value` subtype and handle it in `applyBinary`,
  `display()` and `MaterializedSet.toKotlin`.
- **New host bindings**: extend `MaktValue` / `MaktContextBuilder`.
