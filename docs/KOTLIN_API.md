# Kotlin API & Usage

The public API lives in the `dev.makt` package.

## Running a program

```kotlin
import dev.makt.makt

val result = makt("var x = {1, 2, 3}\nx + 1")
println(result)            // {2, 3, 4}
println(result.size)       // 3
println(2L in result)      // true
for (value in result) { /* Long, Double, String, Boolean or List */ }
```

`makt(source, context = MaktContext.EMPTY): MaterializedSet` parses and evaluates
`source`. It throws:

- `LexException` — invalid token
- `ParseException` — invalid syntax
- `EvalException` — runtime error (undefined name, type mismatch, division by
  zero, arity mismatch, recursion limit)

All extend the sealed `MaktException`.

## MaterializedSet

The result is a set of plain Kotlin values:

| MAKT value | Kotlin type |
|---|---|
| integer | `Long` |
| decimal | `Double` |
| string | `String` |
| boolean | `Boolean` |
| list | `List<…>` of the above |

```kotlin
val r = makt("{1, 2, 3}")
r.values                       // Set<Any?>
r.size                         // 3
r.isEmpty()                    // false
3L in r                        // true
r == materializedSet(1, 2, 3)  // true
```

`materializedSet(vararg)` builds an expected set for comparisons (in tests, for
example). Numeric literals are canonicalized, so `materializedSet(1, 2, 3)`
(written with `Int`s) compares equal to a result containing `Long`s.

## Contexts

A `MaktContext` supplies variables and macros from Kotlin. Entries are visible to
the script as if declared in it; a script may override them by name.

```kotlin
import dev.makt.*

val context = maktContext {
    // Primitive from a raw Kotlin value
    variable("greeting", "hello")

    // A permutation or list value
    variable("day", permutation(listOf("mon", "tue", "wed")))
    variable("nums", list(1, 2, 3))

    // A macro whose body is MAKT source
    macro("square", "x", body = "x * x")

    // An extension macro, callable as method syntax in the script
    macro("twice", "x", extension = true, body = "x + x")
}

makt("greeting + ' world'", context)   // {"hello world"}
makt("'Today is ' + day", context)     // {"Today is mon", …}
makt("square({1, 2, 3})", context)     // {1, 4, 9}
makt("5.twice()", context)             // {10}
```

### Building MaktValues

| Helper | Produces |
|---|---|
| `permutation(vararg)` / `permutation(List)` | `{ … }` |
| `list(vararg)` / `list(List)` | `[ … ]` |
| `variable(name, anyValue)` | wraps a primitive or `List` automatically |

Nested values are supported: `permutation(list(1, 2), list(3, 4))` is `{[1,2],[3,4]}`.

## Reusing contexts

A `MaktContext` is immutable and can be reused across many `makt(...)` calls,
which is convenient when running many small programs against a shared environment.
