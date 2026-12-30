package io.github.franchoy.nudgewhen

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import io.github.franchoy.nudgewhen.data.FileReminderStore
import io.github.franchoy.nudgewhen.domain.Reminder
import io.github.franchoy.nudgewhen.domain.ReminderController
import io.github.franchoy.nudgewhen.ui.ReminderScreen
import io.github.franchoy.nudgewhen.ui.ReminderTimeUi
import io.github.franchoy.nudgewhen.ui.theme.NudgeWhenTheme
import java.io.File
import java.time.LocalDate
import java.time.LocalDateTime
import java.util.Collections
import java.util.UUID

internal enum class ReminderAccess {
    READY,
    STARTUP_ERROR,
    OWNER_TARGET_ERROR,
    RECOVERY_REQUIRED,
}

/** A read-only view, never an input to a persistence operation. */
internal data class ReminderPresentation(
    val access: ReminderAccess,
    val reminders: List<Reminder>,
    val ordinaryFailure: Boolean = false,
) {
    val writable: Boolean get() = access == ReminderAccess.READY
    val stale: Boolean get() = access == ReminderAccess.RECOVERY_REQUIRED || access == ReminderAccess.OWNER_TARGET_ERROR
    val notice: String?
        get() = when (access) {
            ReminderAccess.STARTUP_ERROR ->
                "Reminders could not be loaded. Changes are disabled. Resolve the storage problem and restart the app process."
            ReminderAccess.OWNER_TARGET_ERROR ->
                "The reminder storage target is unavailable or changed in this process. Showing the last published snapshot, which may be stale. Changes are disabled. Resolve the storage problem and restart the app process."
            ReminderAccess.RECOVERY_REQUIRED ->
                "Persistence recovery requires a full app-process restart. The save outcome or resource state is uncertain. Showing the last published snapshot, which may be stale. Changes are disabled."
            ReminderAccess.READY -> if (ordinaryFailure) "The change could not be saved." else null
        }
}

/** Only these explicit actions reach the existing authoritative controller. */
internal sealed interface ReminderMutation {
    data class Create(val text: String) : ReminderMutation
    data class Edit(val id: String, val text: String) : ReminderMutation
    data class Remove(val id: String) : ReminderMutation
    data class SetDone(val id: String, val done: Boolean) : ReminderMutation
    data class ConfirmTime(val id: String, val date: LocalDate?, val hour: Int, val minute: Int) : ReminderMutation
    data class ClearTime(val id: String) : ReminderMutation
}

internal enum class ReminderActionResult {
    CHANGED,
    ACCEPTED_NO_CHANGE,
    REJECTED,
    MISSING_DATE,
    INVALID_TIME,
    ORDINARY_FAILURE,
    BLOCKED;

    val accepted: Boolean get() = this == CHANGED || this == ACCEPTED_NO_CHANGE
    val clearCreateDraft: Boolean get() = this == CHANGED
}

/**
 * Plain Kotlin session policy. Controller access is private; an application view
 * cannot save a stale list, replace the controller, or clear its recovery fence.
 * All operations are confined to the thread that opened the session (the UI
 * thread in production). A failed initial strict load is sticky in this session.
 */
internal class ReminderSession private constructor(private val controller: ReminderController?) {
    private val thread = Thread.currentThread()
    private var ordinaryFailure = false
    private var dispatching = false
    private var targetRefused = false

    private fun checkThread() = check(Thread.currentThread() === thread) { "Reminder owner thread mismatch" }

    fun presentation(): ReminderPresentation {
        checkThread()
        val access = when {
            controller == null -> ReminderAccess.STARTUP_ERROR
            controller.recoveryRequired -> ReminderAccess.RECOVERY_REQUIRED
            targetRefused -> ReminderAccess.OWNER_TARGET_ERROR
            else -> ReminderAccess.READY
        }
        val snapshot = Collections.unmodifiableList(ArrayList(controller?.reminders ?: emptyList()))
        return ReminderPresentation(access, snapshot, access == ReminderAccess.READY && ordinaryFailure)
    }

    fun writableNow(): Boolean {
        checkThread()
        return controller?.recoveryRequired == false && !targetRefused && !dispatching
    }

    /** A later target conflict disables all clients without replacing this session. */
    fun refuseTarget() {
        checkThread()
        targetRefused = true
    }

    fun dispatch(action: ReminderMutation): ReminderActionResult {
        checkThread()
        val current = controller ?: return ReminderActionResult.BLOCKED
        // The real fence is checked before time validation, no-op recognition,
        // ID generation, or any controller call, even for an old enabled callback.
        if (!writableNow()) return ReminderActionResult.BLOCKED
        dispatching = true
        try {
            val time: LocalDateTime? = if (action is ReminderMutation.ConfirmTime) {
                val date = action.date ?: return ReminderActionResult.MISSING_DATE
                try {
                    ReminderTimeUi.buildReminderTime(date, action.hour, action.minute)
                } catch (_: IllegalArgumentException) {
                    return ReminderActionResult.INVALID_TIME
                }
            } else null
            val before = current.reminders
            // The catch spans only the controller operation. Snapshot refresh and
            // UI/draft updates are outside it; no UI failure can imply rollback.
            val accepted = try {
                when (action) {
                    is ReminderMutation.Create -> { current.create(action.text); true }
                    is ReminderMutation.Edit -> current.edit(action.id, action.text)
                    is ReminderMutation.Remove -> { current.remove(action.id); true }
                    is ReminderMutation.SetDone -> current.setDone(action.id, action.done)
                    is ReminderMutation.ConfirmTime -> current.setTime(action.id, time)
                    is ReminderMutation.ClearTime -> current.setTime(action.id, null)
                }
            } catch (_: Exception) {
                if (current.recoveryRequired) return ReminderActionResult.BLOCKED
                ordinaryFailure = true
                return ReminderActionResult.ORDINARY_FAILURE
            }
            // Fatal Errors from the controller propagate unchanged. The domain
            // owns its sticky fence if the process survives an abnormal save.
            ordinaryFailure = false
            return when {
                !accepted -> ReminderActionResult.REJECTED
                current.reminders != before -> ReminderActionResult.CHANGED
                else -> ReminderActionResult.ACCEPTED_NO_CHANGE
            }
        } finally {
            dispatching = false
        }
    }

    /** The same separate presentation boundary is used in production and JVM fixtures. */
    fun dispatchAndPresent(
        action: ReminderMutation,
        publish: (ReminderPresentation) -> Unit,
    ): ReminderActionResult {
        val outcome = dispatch(action)
        publish(presentation())
        return outcome
    }

    companion object {
        fun open(factory: () -> ReminderController): ReminderSession {
            val controller = try {
                factory()
            } catch (_: Exception) {
                null
            }
            return ReminderSession(controller)
        }
    }
}

/**
 * A process-lifetime slot has no reset API. Its first target, including an
 * unavailable target, is claimed before construction. A conflicting request
 * or reentrant/abnormally interrupted construction refuses a second owner.
 * A completed presentation owner may instead receive the sticky target refusal
 * policy and be returned to render its existing non-writable state. Incomplete
 * construction and wrong-thread requests never enter that policy.
 * The target comparison is deliberately conservative; it does not resolve or
 * mutate the filesystem or retain any Activity/Context reference.
 */
internal class ReminderOwnerSlot<T : Any>(
    private val onTargetConflict: ((T) -> Unit)? = null,
    private val factory: (File?) -> T,
) {
    private val thread = Thread.currentThread()
    private var claimed = false
    private var target: File? = null
    private var owner: T? = null

    fun acquire(file: File?): T {
        check(Thread.currentThread() === thread) { "Reminder owner thread mismatch" }
        val requested = file?.absoluteFile
        if (claimed) {
            val existing = checkNotNull(owner) { "Reminder owner construction incomplete" }
            if (target != requested) {
                val refuse = checkNotNull(onTargetConflict) { "Conflicting reminder owner target" }
                refuse(existing)
            }
            return existing
        }
        claimed = true
        target = requested
        val created = factory(requested)
        owner = created
        return created
    }
}

/** One shared Compose projection per process, not per Activity or composition. */
internal class ReminderUiOwner(private val session: ReminderSession) {
    var presentation by mutableStateOf(session.presentation())
        private set

    fun refresh() {
        presentation = session.presentation()
    }

    fun refuseTarget() {
        session.refuseTarget()
        refresh()
    }

    fun writableNow(): Boolean {
        val allowed = session.writableNow()
        if (!allowed) refresh()
        return allowed
    }

    fun currentReminder(id: String): Reminder? = session.presentation().reminders.firstOrNull { it.id == id }

    fun perform(action: ReminderMutation): ReminderActionResult =
        session.dispatchAndPresent(action) { presentation = it }
}

/** Initialized by MainActivity on the existing serialized UI thread. */
private object ProcessReminderOwner {
    private val slot = ReminderOwnerSlot<ReminderUiOwner>(onTargetConflict = ReminderUiOwner::refuseTarget) { file ->
        ReminderUiOwner(ReminderSession.open {
            ReminderController(
                store = FileReminderStore(checkNotNull(file)),
                idGenerator = { UUID.randomUUID().toString() },
            )
        })
    }

    fun acquire(file: File?): ReminderUiOwner = slot.acquire(file)
}

class MainActivity : ComponentActivity() {
    private lateinit var owner: ReminderUiOwner

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Never reinterpret an unavailable filesDir as a relative target.
        val reminderFile = try {
            applicationContext.filesDir?.let { File(it, "reminders-v1.txt") }
        } catch (_: Exception) {
            null
        }
        // A later unavailable/conflicting target retains the same owner and
        // renders its sticky non-writable state instead of constructing a writer.
        owner = ProcessReminderOwner.acquire(reminderFile)

        setContent {
            NudgeWhenTheme {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background,
                ) {
                    ReminderScreen(
                        owner = owner,
                        modifier = Modifier.fillMaxSize(),
                    )
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        // Refresh from the existing controller only. No load or recovery write.
        owner.refresh()
    }
}
