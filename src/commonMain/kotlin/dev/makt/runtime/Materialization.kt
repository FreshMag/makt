package dev.makt.runtime

/**
 * Identifies a single point of choice in the permutation tree.
 *
 * A bond key pairs the AST node that introduced the choice ([nodeId]) with the
 * activation [frame] it was evaluated in. Two materializations that both fix the
 * same [BondKey] are *bonded*: they may only be combined if they chose the same
 * branch. Distinct macro activations get distinct frames, so a permutation
 * literal inside a macro body is independent across calls, while a global
 * variable (always evaluated in its defining frame) stays bonded everywhere it
 * is referenced within one expression.
 */
data class BondKey(val nodeId: Int, val frame: Int)

/**
 * One concrete branch of a permutation tree: a fully materialized [value]
 * together with the [choices] that produced it.
 */
data class Materialization(
    val value: Value,
    val choices: Map<BondKey, Int>,
) {
    /** True when [other] agrees with this one on every shared bond. */
    fun compatibleWith(other: Materialization): Boolean {
        // Iterate the smaller map for efficiency.
        val (small, large) = if (choices.size <= other.choices.size) choices to other.choices else other.choices to choices
        for ((key, branch) in small) {
            val otherBranch = large[key] ?: continue
            if (otherBranch != branch) return false
        }
        return true
    }

    /** Merges the choices of two *already compatible* materializations. */
    fun mergeChoices(other: Materialization): Map<BondKey, Int> =
        if (choices.isEmpty()) other.choices
        else if (other.choices.isEmpty()) choices
        else choices + other.choices
}

/** True when two raw choice maps agree on every shared bond. */
fun Map<BondKey, Int>.isCompatibleWith(other: Map<BondKey, Int>): Boolean {
    val (small, large) = if (size <= other.size) this to other else other to this
    for ((key, branch) in small) {
        val otherBranch = large[key] ?: continue
        if (otherBranch != branch) return false
    }
    return true
}

/** Merges two raw choice maps (callers must ensure they are compatible). */
fun Map<BondKey, Int>.mergedWith(other: Map<BondKey, Int>): Map<BondKey, Int> =
    if (isEmpty()) other else if (other.isEmpty()) this else this + other

/**
 * Combines two lists of materializations as a bonded cartesian product:
 * every compatible pair is fed to [combine], incompatible pairs are dropped.
 */
inline fun combineMaterializations(
    left: List<Materialization>,
    right: List<Materialization>,
    combine: (Value, Value) -> Value,
): List<Materialization> {
    val result = ArrayList<Materialization>(left.size * right.size)
    for (l in left) {
        for (r in right) {
            if (l.compatibleWith(r)) {
                result += Materialization(combine(l.value, r.value), l.mergeChoices(r))
            }
        }
    }
    return result
}
