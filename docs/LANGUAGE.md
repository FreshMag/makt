# MAKT Language Specification

This document specifies the syntax and evaluation semantics of MAKT as
implemented by this library.

## 1. Programs

A program is a sequence of **declarations** followed by an optional trailing
**result expression**:

```
program     := (declaration | NEWLINE)* expression? NEWLINE*
declaration := varDecl | macroDecl
```

The value of a program is the [materialization](#4-materialization) of its
result expression, deduplicated into a set. A program with no result expression
is an error.

Newlines separate statements. A newline is ignored (treated as a line
continuation) when it follows an operator, `=`, `:`, `,`, `.` or an opening
bracket, or when the next line begins with `.`, `+` or `/`. Newlines inside
`()`, `[]` or `{}` are always ignored. Line comments start with `#`.

## 2. Lexical grammar

| Token | Description |
|---|---|
| Integer | `0`, `42` → 64-bit signed |
| Decimal | `1.5`, `3.0` → 64-bit float |
| String | `'single'` or `"double"`, escapes `\\ \' \" \n \t \r` |
| Identifier | letter or `_`, then letters/digits/`_` |
| Keywords | `var`, `def`, `extend` |
| Symbols | `{ } [ ] ( ) , : . = + - * /` |

A `.` directly between digits is a decimal point; otherwise it is member access
(`3.square()` calls `square`).

## 3. Expressions

Precedence, loosest to tightest:

1. **Additive** — `a + b`, `a - b`
2. **Multiplicative** — `a * b`, `a / b`
3. **Unary** — `*a` (spread), `-a` (negate)
4. **Postfix** — `a.method(args)`, `a[]`
5. **Primary** — literals, identifiers, `name(args)`, `(expr)`, `[…]`, `{…}`

### Literals and collections

| Form | Meaning |
|---|---|
| `42`, `1.5`, `'hi'`, `"hi"` | primitive values |
| `[a, b, c]` | a single **list** value |
| `{a, b, c}` | a **permutation** — alternative values |

### Operators

| Operator | Operands | Result |
|---|---|---|
| `+` | number, number | numeric addition |
| `+` | string and any | string concatenation (using display form) |
| `+` | list, list | element-wise concatenation |
| `+` | list, value / value, list | append / prepend the value |
| `- * /` | number, number | arithmetic (`/` truncates two integers) |
| `-x` | number | negation |
| `*x` | list | spread to a permutation (one alternative per element) |
| `x[]` | any | collect all alternatives of `x` into one list |

Integer/integer arithmetic stays integer; if either operand is a decimal the
result is a decimal. Division by zero is an error.

## 4. Materialization

Every expression materializes to a set of concrete **branches**. A primitive or
list literal has one branch; a permutation `{a, b, c}` has one branch per
element; binary operators take the product of their operands' branches.

```makt
{1, 2} + {3, 4}    # 4, 5, 5, 6  → {4, 5, 6}
```

The final result removes duplicate values, so it behaves as a mathematical set
with no guaranteed ordering.

## 5. Bonds

Each permutation-producing construct introduces a **bond**: a point of choice
identified by the AST node that created it together with the activation frame it
was evaluated in. A branch records the index it chose for every bond it passed
through. Two branches may only be combined if they agree on every shared bond.

Because a variable's defining expression is evaluated in its own frame, all
references to that variable share its bonds — so repeated references collapse:

```makt
var x = {1, 2, 3}
x + x        # {2, 4, 6}, never {2, 3, 4, 5, 6}
```

Independently written permutation literals have distinct bonds and expand fully:

```makt
{1, 2} + {1, 2}    # {2, 3, 4}
```

Bonds are what make MAKT tractable: they prune the product space wherever the
same source of variation is reused.

## 6. Variables

```
varDecl := 'var' IDENTIFIER '=' expression
```

A variable names an expression. Referencing it re-evaluates that expression in
its defining frame; the language is dynamically typed, so a variable's "type" is
whatever its expression materializes to.

## 7. Macros

```
macroDecl := 'extend'? 'def' IDENTIFIER '(' params? ')' ':' expression
params    := IDENTIFIER (',' IDENTIFIER)*
```

The body is a single expression whose materialization is the macro's result.
Calling a macro:

1. Materializes each argument.
2. Forms every **compatible** combination of materialized arguments (bonds are
   respected across arguments).
3. Evaluates the body once per combination in a fresh activation frame, binding
   parameters to the concrete argument values.
4. Merges every branch into the result.

```makt
var one_two = {1, 2}
var three_four = {3, 4}
def plus_minus(x, y): {x + y, x - y}
plus_minus(one_two, three_four)
# {4, -2, 5, -3, -1, 6}
```

A **mapper** is simply a macro whose body produces exactly one value
(`def square(x): x * x`).

Because each call uses a fresh frame, permutation literals inside a body are
independent across calls, while a global variable referenced in a body stays
bonded with its uses outside the macro.

### Extension macros

`extend def f(x): …` may be called with method syntax. `e.f(a)` is sugar for
`f(e, a)`. (In this implementation method syntax also works for ordinary macros
and built-ins.)

## 8. Built-in operations

| Call | Receiver | Result |
|---|---|---|
| `list.permutations()` | list | permutation of every ordering (each a list) |
| `string.chars()` | string | list of single-character strings |
| `list.join(sep)` | list | string of elements joined by `sep` |
| `coll.size()` | list or string | element/character count |
| `coll.reverse()` | list or string | reversed copy |

Built-ins distribute over a permutation receiver and preserve its bonds; calls
may be chained and nested:

```makt
def combinated(str1, str2):
    (str1 + str2).chars().permutations().join("")
combinated("ab", "c")
# {"abc", "acb", "bac", "bca", "cab", "cba"}
```

## 9. Result semantics

- Results are sets — duplicates removed, order unspecified.
- Equality is by materialized value.
- An empty permutation `{}` materializes to the empty set; combining anything
  with it yields the empty set.
- An empty list `[]` is a single value.
