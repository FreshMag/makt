# MAKT — Make A Konfigurable Tree

MAKT is a small expression language, implemented as a **Kotlin Multiplatform**
library, for generating **permutation trees**: sets of unique values produced by
combining variables, lists, permutations and macros.

Its defining feature is **bonded materialization** — when the same variable
appears more than once in an expression, every occurrence collapses to the same
value, taming the combinatorial explosion that naïve product expansion creates.

```kotlin
import dev.makt.makt

makt("var x = {1, 2, 3}\nx + 1")     // {2, 3, 4}
makt("var x = {1, 2, 3}\nx + x")     // {2, 4, 6}  — bonded, not {2..6}
```

## Contents

- [Quick start](#quick-start)
- [Core ideas](#core-ideas)
- [Kotlin API](#kotlin-api)
- [Documentation](#documentation)
- [Building](#building)

## Quick start

A MAKT program is zero or more declarations (`var`, `def`) followed by a final
expression. The unique set of values that expression materializes to is the
program's result.

```makt
var day_of_week = {
    'monday', 'tuesday', 'wednesday',
    'thursday', 'friday', 'saturday', 'sunday'
}

'Today is ' + day_of_week
```

```text
{
  "Today is monday", "Today is tuesday", "Today is wednesday",
  "Today is thursday", "Today is friday", "Today is saturday", "Today is sunday"
}
```

## Core ideas

| Concept | Syntax | Meaning |
|---|---|---|
| Permutation | `{1, 2, 3}` | Three alternative values |
| List | `[1, 2, 3]` | A single list value |
| Variable | `var x = …` | A named expression |
| Macro | `def f(x): …` | A user function expanded over its arguments |
| Extension macro | `extend def f(x): …` then `e.f()` | Method-call sugar for `f(e)` |
| Spread | `*list` | List → permutation |
| Collect | `perm[]` | Permutation → list |
| Bond | `x + x` | Repeated variables share one value |

**Materialization** is the process of expanding an expression into every concrete
branch of its permutation tree. The final result is a mathematical *set*:
duplicates are removed and order is not guaranteed.

```makt
[1, 2, 3].permutations()   # {[1,2,3], [1,3,2], [2,1,3], [2,3,1], [3,1,2], [3,2,1]}
{1, 2, 3}[]                # [1, 2, 3]
*[1, 2, 3]                 # {1, 2, 3}
```

See [docs/LANGUAGE.md](docs/LANGUAGE.md) for the full specification.

## Kotlin API

The entry point is `makt(source, context)`, returning a `MaterializedSet`.

```kotlin
import dev.makt.makt
import dev.makt.maktContext
import dev.makt.permutation
import dev.makt.materializedSet

val context = maktContext {
    variable("day_of_week", permutation(listOf("monday", "tuesday", "wednesday")))
    macro("square", "x", body = "x * x")
}

val result = makt("'Today is ' + day_of_week", context)

result == materializedSet(
    "Today is monday",
    "Today is tuesday",
    "Today is wednesday",
)   // true
```

`MaterializedSet` exposes results as plain Kotlin values: `Long` for integers,
`Double` for decimals, `String`, `Boolean`, and `List` of those for MAKT lists.

See [docs/KOTLIN_API.md](docs/KOTLIN_API.md) and
[docs/MACROS.md](docs/MACROS.md) for more.

## Documentation

- [Language specification](docs/LANGUAGE.md)
- [Architecture overview](docs/ARCHITECTURE.md)
- [Kotlin API & usage](docs/KOTLIN_API.md)
- [Macro authoring guide](docs/MACROS.md)

## Building

The project uses the Gradle Kotlin DSL and targets JVM, JS and native.

```bash
./gradlew jvmTest        # run the test suite on the JVM
./gradlew jsNodeTest     # run the test suite on Node
./gradlew build          # build all enabled targets
```

> The build requires a JDK (with a compiler) on `JAVA_HOME`. Gradle 9.1+ is
> provisioned by the wrapper and supports JDK 21–25.

## License

See the repository for license details.
