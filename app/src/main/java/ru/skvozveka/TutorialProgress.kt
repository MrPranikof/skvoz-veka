package ru.skvozveka

/** Explicit bits stay stable when tutorial steps are reordered or extended. */
enum class TutorialStep(val bit: Int) {
    ATTACK(1), UPGRADE(2), CITY(4), BOSS(8), RETRY(16)
}

data class TutorialProgress(val seen: Int = 0, val skipped: Boolean = false) {
    fun needs(step: TutorialStep) = !skipped && seen and step.bit == 0
    fun shown(step: TutorialStep) = copy(seen = seen or step.bit)
}
