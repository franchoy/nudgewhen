package io.github.franchoy.nudgewhen.domain

interface ReminderStore {
    fun load(): List<Reminder>
    fun save(reminders: List<Reminder>)
}

/** Exceptional persistence outcomes require abandoning the current writer/session. */
enum class PersistenceRecoveryReason {
    COMMIT_OUTCOME_UNKNOWN,
    PRECOMMIT_RESOURCE_UNCERTAIN,
}

class PersistenceRecoveryRequiredException(
    val reason: PersistenceRecoveryReason,
    cause: Throwable,
) : IllegalStateException("Persistence recovery required: $reason", cause)
