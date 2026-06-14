# Macro Authoring Guide

Macros are MAKT's user-defined functions. A macro's body is a single expression,
and its result is whatever that expression materializes to — which may be a
single value or an entire permutation.

## Defining a macro

```makt
def plus_minus(x, y):
    {x + y, x - y}
```

- `def name(params): body`
- The body runs once per combination of materialized arguments.
- The body may reference parameters, global variables, other macros and built-ins.

## How calls expand

When you call a macro:

1. Every argument is materialized into its branches.
2. All **compatible** argument combinations are formed (bonds across arguments
   are respected).
3. The body is evaluated for each combination in a fresh frame, with parameters
   bound to concrete values.
4. Every resulting branch is merged into the output set.

```makt
var one_two = {1, 2}
var three_four = {3, 4}
def plus_minus(x, y): {x + y, x - y}
plus_minus(one_two, three_four)
# 1±3, 1±4, 2±3, 2±4  →  {4, -2, 5, -3, -1, 6}
```

## Mappers

A macro that yields exactly one value per combination is a *mapper*:

```makt
def square(x): x * x
square({1, 2, 3})    # {1, 4, 9}
```

## Extension macros

Prefix with `extend` to enable method-call syntax. `e.f(a)` means `f(e, a)`:

```makt
extend def square(x): x * x
5.square()           # {25}
```

## Returning and chaining permutations

Macros may return permutations, and their results feed into further expressions
or calls — expansion is recursive:

```makt
def pm(x): {x + 1, x - 1}
pm({1, 3, 5})        # {0, 2, 4, 6}
```

Built-ins compose naturally with macros:

```makt
def combinated(str1, str2):
    (str1 + str2).chars().permutations().join("")
combinated("ab", "c")
# {"abc", "acb", "bac", "bca", "cab", "cba"}
```

## Bonds inside macros

- **Body-local permutations are independent per call.** Two separate calls to a
  macro that contains `{…}` produce independent choices:

  ```makt
  def f(): {1, 2}
  f() + f()          # {2, 3, 4} — independent
  ```

- **Globals stay bonded across the macro boundary**, because a global is always
  evaluated in its defining frame:

  ```makt
  var g = {1, 2}
  def f(x): x + g
  g + f(0)           # {2, 4} — the two g's agree
  ```

- **A bonded argument keeps its bond.** Passing a variable as an argument carries
  that variable's choice into the call:

  ```makt
  var a = {1, 2}
  def id(x): x
  a + id(a)          # {2, 4}
  ```

## Defining macros from Kotlin

Supply a macro through a `MaktContext`; the body is MAKT source:

```kotlin
val context = maktContext {
    macro("square", "x", body = "x * x")
    macro("twice", "x", extension = true, body = "x + x")
}
```

## Tips

- Keep bodies as expressions; intermediate naming is done with top-level `var`s.
- Reuse a variable instead of repeating a permutation literal when you want
  occurrences to be bonded.
- Watch combinatorial size: independent permutations multiply. Bonds, shared
  variables and `[]`/aggregation are your tools for keeping trees small.
