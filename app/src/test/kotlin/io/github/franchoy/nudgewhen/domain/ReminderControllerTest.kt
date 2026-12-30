package io.github.franchoy.nudgewhen.domain

import io.github.franchoy.nudgewhen.ReminderAccess
import io.github.franchoy.nudgewhen.ReminderActionResult
import io.github.franchoy.nudgewhen.ReminderMutation
import io.github.franchoy.nudgewhen.ReminderOwnerSlot
import io.github.franchoy.nudgewhen.ReminderPresentation
import io.github.franchoy.nudgewhen.ReminderSession
import io.github.franchoy.nudgewhen.data.FileReminderStore
import org.junit.Assert.assertArrayEquals
import java.io.File
import java.nio.file.Files
import java.time.LocalDate
import io.github.franchoy.nudgewhen.data.NioReminderFileIo
import io.github.franchoy.nudgewhen.data.ReminderFileIo
import io.github.franchoy.nudgewhen.data.ReminderStageChannel
import java.nio.file.Path
import java.nio.file.attribute.PosixFilePermission
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertThrows
import org.junit.Test
import java.time.LocalDateTime

class ReminderControllerTest {

    private class FakeReminderStore(
        initial: List<Reminder> = emptyList(),
    ) : ReminderStore {
        var saveCallCount: Int = 0
            private set
        var savedSnapshots: List<List<Reminder>> = emptyList()
            private set
        var saveCallback: ((List<Reminder>) -> Unit)? = null
        var saveException: Exception? = null

        private var loaded: List<Reminder> = initial.toList()

        override fun load(): List<Reminder> = loaded.toList()

        override fun save(reminders: List<Reminder>) {
            saveCallCount += 1
            val snapshot = reminders.toList()
            saveCallback?.invoke(snapshot)
            saveException?.let { throw it }
            savedSnapshots = savedSnapshots + listOf(snapshot)
            loaded = snapshot
        }
    }

    @Test
    fun C_01_constructor_exposes_store_load_order() {
        val initial = listOf(
            Reminder("id-3", "third"),
            Reminder("id-1", "first"),
            Reminder("id-2", "second"),
        )
        val store = FakeReminderStore(initial)
        val controller = ReminderController(store) { "unused" }
        assertEquals(initial, controller.reminders)
    }

    @Test
    fun C_02_valid_create_trims_text_before_creating_and_saving() {
        val store = FakeReminderStore()
        val controller = ReminderController(store) { "id-1" }
        controller.create("  hello  ")
        assertEquals(1, controller.reminders.size)
        assertEquals("hello", controller.reminders[0].text)
        assertEquals(false, controller.reminders[0].done)
        assertEquals(1, store.savedSnapshots.size)
        assertEquals("hello", store.savedSnapshots[0][0].text)
        assertEquals(false, store.savedSnapshots[0][0].done)
    }

    @Test
    fun C_03_valid_create_appends_to_end() {
        val store = FakeReminderStore(
            listOf(
                Reminder("a", "first"),
                Reminder("b", "second"),
            ),
        )
        val controller = ReminderController(store) { "c" }
        controller.create("third")
        val reminders = controller.reminders
        assertEquals(3, reminders.size)
        assertEquals("a", reminders[0].id)
        assertEquals("b", reminders[1].id)
        assertEquals("c", reminders[2].id)
    }

    @Test
    fun C_04_valid_create_invokes_idGenerator_exactly_once() {
        val store = FakeReminderStore()
        var calls = 0
        val controller = ReminderController(store) {
            calls += 1
            "id-$calls"
        }
        controller.create("hello")
        assertEquals(1, calls)
    }

    @Test
    fun C_05_empty_string_create_is_no_op() {
        val store = FakeReminderStore()
        val controller = ReminderController(store) { "id-1" }
        controller.create("")
        assertEquals(0, controller.reminders.size)
        assertEquals(0, store.saveCallCount)
    }

    @Test
    fun C_06_whitespace_only_create_is_no_op() {
        val store = FakeReminderStore()
        val controller = ReminderController(store) { "id-1" }
        controller.create("   ")
        assertEquals(0, controller.reminders.size)
        assertEquals(0, store.saveCallCount)
    }

    @Test
    fun C_07_empty_whitespace_create_does_not_invoke_idGenerator() {
        val store = FakeReminderStore()
        var calls = 0
        val controller = ReminderController(store) {
            calls += 1
            "id-$calls"
        }
        controller.create("")
        controller.create("   ")
        assertEquals(0, calls)
    }

    @Test
    fun C_08_empty_whitespace_create_does_not_save() {
        val store = FakeReminderStore()
        val controller = ReminderController(store) { "id-1" }
        controller.create("")
        controller.create("\t\n\r ")
        assertEquals(0, store.saveCallCount)
    }

    @Test
    fun C_09_generated_empty_ID_rejected_with_IllegalArgumentException() {
        val store = FakeReminderStore()
        val controller = ReminderController(store) { "" }
        assertThrows(IllegalArgumentException::class.java) {
            controller.create("hello")
        }
    }

    @Test
    fun C_10_generated_ID_containing_TAB_rejected() {
        val store = FakeReminderStore()
        val controller = ReminderController(store) { "id\tbad" }
        assertThrows(IllegalArgumentException::class.java) {
            controller.create("hello")
        }
    }

    @Test
    fun C_11_generated_ID_containing_CR_rejected() {
        val store = FakeReminderStore()
        val controller = ReminderController(store) { "id\rbad" }
        assertThrows(IllegalArgumentException::class.java) {
            controller.create("hello")
        }
    }

    @Test
    fun C_12_generated_ID_containing_LF_rejected() {
        val store = FakeReminderStore()
        val controller = ReminderController(store) { "id\nbad" }
        assertThrows(IllegalArgumentException::class.java) {
            controller.create("hello")
        }
    }

    @Test
    fun C_13_duplicate_generated_ID_rejected() {
        val store = FakeReminderStore(listOf(Reminder("dup", "existing")))
        val controller = ReminderController(store) { "dup" }
        assertThrows(IllegalArgumentException::class.java) {
            controller.create("hello")
        }
    }

    @Test
    fun C_14_invalid_or_duplicate_ID_does_not_save() {
        // A. invalid generated ID
        val storeA = FakeReminderStore()
        val controllerA = ReminderController(storeA) { "" }
        assertThrows(IllegalArgumentException::class.java) {
            controllerA.create("hello")
        }
        assertEquals(0, storeA.saveCallCount)

        // B. duplicate generated ID
        val storeB = FakeReminderStore(listOf(Reminder("dup", "existing")))
        val controllerB = ReminderController(storeB) { "dup" }
        assertThrows(IllegalArgumentException::class.java) {
            controllerB.create("hello")
        }
        assertEquals(0, storeB.saveCallCount)
    }

    @Test
    fun C_15_invalid_or_duplicate_ID_preserves_state() {
        // A. invalid generated ID
        val initialA = listOf(Reminder("a", "first"))
        val storeA = FakeReminderStore(initialA)
        val controllerA = ReminderController(storeA) { "" }
        assertThrows(IllegalArgumentException::class.java) {
            controllerA.create("hello")
        }
        assertEquals(initialA, controllerA.reminders)

        // B. duplicate generated ID
        val initialB = listOf(Reminder("dup", "existing"))
        val storeB = FakeReminderStore(initialB)
        val controllerB = ReminderController(storeB) { "dup" }
        assertThrows(IllegalArgumentException::class.java) {
            controllerB.create("hello")
        }
        assertEquals(initialB, controllerB.reminders)
    }

    @Test
    fun C_16_unknown_remove_is_no_op() {
        val initial = listOf(Reminder("a", "first"))
        val store = FakeReminderStore(initial)
        val controller = ReminderController(store) { "x" }
        controller.remove("nonexistent")
        assertEquals(initial, controller.reminders)
    }

    @Test
    fun C_17_unknown_remove_does_not_save() {
        val initial = listOf(Reminder("a", "first"))
        val store = FakeReminderStore(initial)
        val controller = ReminderController(store) { "x" }
        controller.remove("nonexistent")
        assertEquals(0, store.saveCallCount)
    }

    @Test
    fun C_18_known_remove_removes_the_matching_reminder() {
        val initial = listOf(
            Reminder("a", "first"),
            Reminder("b", "second", done = true),
            Reminder("c", "third"),
        )
        val store = FakeReminderStore(initial)
        val controller = ReminderController(store) { "x" }
        controller.remove("b")
        val reminders = controller.reminders
        assertEquals(2, reminders.size)
        assertEquals(false, reminders.any { it.id == "b" })
    }

    @Test
    fun C_19_known_remove_preserves_remaining_order() {
        val initial = listOf(
            Reminder("a", "first"),
            Reminder("b", "second"),
            Reminder("c", "third"),
            Reminder("d", "fourth"),
        )
        val store = FakeReminderStore(initial)
        val controller = ReminderController(store) { "x" }
        controller.remove("b")
        val reminders = controller.reminders
        assertEquals(listOf("a", "c", "d"), reminders.map { it.id })
    }

    @Test
    fun C_20_successful_create_saves_candidate_before_exposing_new_state() {
        val store = FakeReminderStore()
        val controller = ReminderController(store) { "new-id" }
        var stateDuringSave: List<Reminder>? = null
        store.saveCallback = { _ ->
            stateDuringSave = controller.reminders.toList()
        }
        controller.create("hello")
        assertNotNull(stateDuringSave)
        assertEquals(emptyList<Reminder>(), stateDuringSave)
        assertEquals(1, controller.reminders.size)
        assertEquals("new-id", controller.reminders[0].id)
    }

    @Test
    fun C_21_successful_remove_saves_candidate_before_exposing_new_state() {
        val initial = listOf(
            Reminder("a", "first"),
            Reminder("b", "second"),
        )
        val store = FakeReminderStore(initial)
        val controller = ReminderController(store) { "x" }
        var stateDuringSave: List<Reminder>? = null
        store.saveCallback = { _ ->
            stateDuringSave = controller.reminders.toList()
        }
        controller.remove("a")
        assertNotNull(stateDuringSave)
        assertEquals(2, stateDuringSave!!.size)
        assertEquals(1, controller.reminders.size)
        assertEquals("b", controller.reminders[0].id)
    }

    @Test
    fun C_22_create_save_failure_propagates() {
        val store = FakeReminderStore()
        val controller = ReminderController(store) { "new-id" }
        val original = IllegalStateException("save failure")
        store.saveException = original
        val thrown = assertThrows(IllegalStateException::class.java) {
            controller.create("hello")
        }
        assertSame(original, thrown)
    }

    @Test
    fun C_23_create_save_failure_preserves_previous_state() {
        val initial = listOf(Reminder("a", "first"))
        val store = FakeReminderStore(initial)
        val controller = ReminderController(store) { "new-id" }
        store.saveException = IllegalStateException("save failure")
        assertThrows(IllegalStateException::class.java) {
            controller.create("hello")
        }
        assertEquals(initial, controller.reminders)
    }

    @Test
    fun C_24_remove_save_failure_propagates() {
        val initial = listOf(Reminder("a", "first"))
        val store = FakeReminderStore(initial)
        val controller = ReminderController(store) { "x" }
        val original = IllegalStateException("save failure")
        store.saveException = original
        val thrown = assertThrows(IllegalStateException::class.java) {
            controller.remove("a")
        }
        assertSame(original, thrown)
    }

    @Test
    fun C_25_remove_save_failure_preserves_previous_state() {
        val initial = listOf(Reminder("a", "first"))
        val store = FakeReminderStore(initial)
        val controller = ReminderController(store) { "x" }
        store.saveException = IllegalStateException("save failure")
        assertThrows(IllegalStateException::class.java) {
            controller.remove("a")
        }
        assertEquals(initial, controller.reminders)
    }

    @Test
    fun E_01_changed_valid_edit_returns_true() {
        val initial = listOf(Reminder("a", "old text"))
        val store = FakeReminderStore(initial)
        val controller = ReminderController(store) { "x" }
        val result = controller.edit("a", "new text")
        assertEquals(true, result)
    }

    @Test
    fun E_02_changed_edit_changes_only_target_text() {
        val initial = listOf(
            Reminder("a", "first"),
            Reminder("b", "second", done = false),
            Reminder("c", "third"),
        )
        val store = FakeReminderStore(initial)
        val controller = ReminderController(store) { "x" }
        controller.edit("b", "second-edited")
        val reminders = controller.reminders
        assertEquals("first", reminders[0].text)
        assertEquals("second-edited", reminders[1].text)
        assertEquals("third", reminders[2].text)
        assertEquals(false, reminders[1].done)
    }

    @Test
    fun E_03_changed_edit_preserves_target_id() {
        val initial = listOf(
            Reminder("a", "first"),
            Reminder("b", "second"),
        )
        val store = FakeReminderStore(initial)
        val controller = ReminderController(store) { "x" }
        val beforeId = controller.reminders[1].id
        controller.edit("b", "second-edited")
        val reminders = controller.reminders
        assertEquals(beforeId, reminders[1].id)
        assertEquals("b", reminders[1].id)
    }

    @Test
    fun E_04_changed_edit_preserves_target_index() {
        val initial = listOf(
            Reminder("a", "first"),
            Reminder("b", "second"),
            Reminder("c", "third"),
        )
        val store = FakeReminderStore(initial)
        val controller = ReminderController(store) { "x" }
        controller.edit("b", "second-edited")
        val reminders = controller.reminders
        assertEquals("a", reminders[0].id)
        assertEquals("b", reminders[1].id)
        assertEquals("c", reminders[2].id)
    }

    @Test
    fun E_05_changed_edit_preserves_neighbors_and_order() {
        val initial = listOf(
            Reminder("a", "first"),
            Reminder("b", "second"),
            Reminder("c", "third"),
            Reminder("d", "fourth"),
        )
        val store = FakeReminderStore(initial)
        val controller = ReminderController(store) { "x" }
        controller.edit("b", "second-edited")
        val reminders = controller.reminders
        assertEquals(listOf("a", "b", "c", "d"), reminders.map { it.id })
        assertEquals("first", reminders[0].text)
        assertEquals("second-edited", reminders[1].text)
        assertEquals("third", reminders[2].text)
        assertEquals("fourth", reminders[3].text)
    }

    @Test
    fun E_06_changed_edit_trims_input() {
        val initial = listOf(Reminder("a", "old text"))
        val store = FakeReminderStore(initial)
        val controller = ReminderController(store) { "x" }
        controller.edit("a", "   new text   ")
        val reminders = controller.reminders
        assertEquals("new text", reminders[0].text)
        assertEquals(1, store.savedSnapshots.size)
        assertEquals("new text", store.savedSnapshots[0][0].text)
    }

    @Test
    fun E_07_empty_edit_returns_false_no_save() {
        val initial = listOf(Reminder("a", "existing"))
        val store = FakeReminderStore(initial)
        val controller = ReminderController(store) { "x" }
        val result = controller.edit("a", "")
        assertEquals(false, result)
        assertEquals(0, store.saveCallCount)
        assertEquals(initial, controller.reminders)
    }

    @Test
    fun E_08_whitespace_only_edit_returns_false_no_save() {
        val initial = listOf(Reminder("a", "existing"))
        val store = FakeReminderStore(initial)
        val controller = ReminderController(store) { "x" }
        val result = controller.edit("a", " \t\n ")
        assertEquals(false, result)
        assertEquals(0, store.saveCallCount)
        assertEquals(initial, controller.reminders)
    }

    @Test
    fun E_09_missing_id_edit_returns_false_no_save() {
        val initial = listOf(Reminder("a", "existing"))
        val store = FakeReminderStore(initial)
        val controller = ReminderController(store) { "x" }
        val result = controller.edit("nonexistent", "new text")
        assertEquals(false, result)
        assertEquals(0, store.saveCallCount)
        assertEquals(initial, controller.reminders)
    }

    @Test
    fun E_10_exact_identical_edit_returns_true_no_save() {
        val initial = listOf(Reminder("a", "hello"))
        val store = FakeReminderStore(initial)
        val controller = ReminderController(store) { "x" }
        val result = controller.edit("a", "hello")
        assertEquals(true, result)
        assertEquals(0, store.saveCallCount)
        assertEquals(initial, controller.reminders)
    }

    @Test
    fun E_11_normalized_identical_edit_returns_true_no_save() {
        val initial = listOf(Reminder("a", "hello"))
        val store = FakeReminderStore(initial)
        val controller = ReminderController(store) { "x" }
        val result = controller.edit("a", "  hello  ")
        assertEquals(true, result)
        assertEquals(0, store.saveCallCount)
        assertEquals(initial, controller.reminders)
    }

    @Test
    fun E_12_changed_edit_saves_exactly_once_with_complete_candidate() {
        val initial = listOf(
            Reminder("a", "first"),
            Reminder("b", "second"),
            Reminder("c", "third"),
        )
        val store = FakeReminderStore(initial)
        val controller = ReminderController(store) { "x" }
        controller.edit("b", "second-edited")
        val expected = listOf(
            Reminder("a", "first"),
            Reminder("b", "second-edited"),
            Reminder("c", "third"),
        )
        assertEquals(1, store.saveCallCount)
        assertEquals(1, store.savedSnapshots.size)
        assertEquals(expected, store.savedSnapshots[0])
    }

    @Test
    fun E_13_edit_does_not_invoke_idGenerator() {
        val initial = listOf(Reminder("a", "existing"))
        val store = FakeReminderStore(initial)
        var calls = 0
        val controller = ReminderController(store) {
            calls += 1
            "new-id-$calls"
        }
        // changed valid edit
        controller.edit("a", "changed")
        // missing id
        controller.edit("nonexistent", "anything")
        // invalid blank edit
        controller.edit("a", "   ")
        // identical edit
        controller.edit("a", "changed")
        assertEquals(0, calls)
    }

    @Test
    fun E_14_old_state_observable_during_save() {
        val initial = listOf(
            Reminder("a", "first"),
            Reminder("b", "second"),
            Reminder("c", "third"),
        )
        val store = FakeReminderStore(initial)
        val controller = ReminderController(store) { "x" }
        var stateDuringSave: List<Reminder>? = null
        store.saveCallback = { _ ->
            stateDuringSave = controller.reminders.toList()
        }
        controller.edit("b", "second-edited")
        assertNotNull(stateDuringSave)
        assertEquals(initial, stateDuringSave!!)
        val reminders = controller.reminders
        assertEquals("second-edited", reminders[1].text)
    }

    @Test
    fun E_15_edit_save_failure_propagates() {
        val initial = listOf(Reminder("a", "existing"))
        val store = FakeReminderStore(initial)
        val controller = ReminderController(store) { "x" }
        val original = IllegalStateException("save failure")
        store.saveException = original
        val thrown = assertThrows(IllegalStateException::class.java) {
            controller.edit("a", "new text")
        }
        assertSame(original, thrown)
    }

    @Test
    fun E_16_edit_save_failure_preserves_state() {
        val initial = listOf(Reminder("a", "existing"))
        val store = FakeReminderStore(initial)
        val controller = ReminderController(store) { "x" }
        store.saveException = IllegalStateException("save failure")
        assertThrows(IllegalStateException::class.java) {
            controller.edit("a", "new text")
        }
        assertEquals(initial, controller.reminders)
    }

    @Test
    fun E_17_unicode_edit_text_supported() {
        val initial = listOf(Reminder("a", "old text"))
        val store = FakeReminderStore(initial)
        val controller = ReminderController(store) { "x" }
        val unicodeText = "caf\u00E9 \uD83D\uDE0A \u4E2D\u6587"
        val result = controller.edit("a", unicodeText)
        assertEquals(true, result)
        assertEquals(unicodeText, controller.reminders[0].text)
        assertEquals(1, store.savedSnapshots.size)
        assertEquals(unicodeText, store.savedSnapshots[0][0].text)
    }

    @Test
    fun D_01_setDone_false_to_true_changes_target_only() {
        val initial = listOf(
            Reminder("a", "first"),
            Reminder("b", "second"),
            Reminder("c", "third"),
        )
        val store = FakeReminderStore(initial)
        val controller = ReminderController(store) { "x" }
        val result = controller.setDone("b", true)
        assertEquals(true, result)
        val reminders = controller.reminders
        assertEquals(true, reminders[1].done)
        assertEquals("b", reminders[1].id)
        assertEquals("second", reminders[1].text)
        assertEquals("first", reminders[0].text)
        assertEquals("third", reminders[2].text)
        val expected = listOf(
            Reminder("a", "first", done = false),
            Reminder("b", "second", done = true),
            Reminder("c", "third", done = false),
        )
        assertEquals(expected, reminders)
        assertEquals(1, store.saveCallCount)
        assertEquals(1, store.savedSnapshots.size)
        assertEquals(expected, store.savedSnapshots[0])
    }

    @Test
    fun D_02_setDone_true_to_false_changes_target_only() {
        val initial = listOf(Reminder("a", "existing", done = true))
        val store = FakeReminderStore(initial)
        val controller = ReminderController(store) { "x" }
        val result = controller.setDone("a", false)
        assertEquals(true, result)
        assertEquals(false, controller.reminders[0].done)
    }

    @Test
    fun D_03_setDone_same_state_returns_true_no_save() {
        val initial = listOf(Reminder("a", "existing", done = false))
        val store = FakeReminderStore(initial)
        val controller = ReminderController(store) { "x" }
        val result = controller.setDone("a", false)
        assertEquals(true, result)
        assertEquals(0, store.saveCallCount)
        assertEquals(0, store.savedSnapshots.size)
        assertEquals(initial, controller.reminders)
    }

    @Test
    fun D_04_setDone_missing_id_returns_false_no_save() {
        val initial = listOf(Reminder("a", "existing"))
        val store = FakeReminderStore(initial)
        val controller = ReminderController(store) { "x" }
        val result = controller.setDone("nonexistent", true)
        assertEquals(false, result)
        assertEquals(0, store.saveCallCount)
        assertEquals(0, store.savedSnapshots.size)
        assertEquals(initial, controller.reminders)
    }

    @Test
    fun D_05_setDone_never_invokes_idGenerator() {
        val initial = listOf(
            Reminder("a", "first", done = false),
            Reminder("b", "second", done = true),
        )
        val store = FakeReminderStore(initial)
        var idCalls = 0
        val controller = ReminderController(store) {
            idCalls += 1
            "unused-$idCalls"
        }
        controller.setDone("a", true)          // changed-state
        controller.setDone("b", false)         // changed-state
        controller.setDone("a", true)          // same-state
        controller.setDone("nonexistent", true) // missing-id
        assertEquals(0, idCalls)
    }

    @Test
    fun D_06_setDone_old_state_observable_during_save() {
        val initial = listOf(
            Reminder("a", "first"),
            Reminder("b", "second"),
            Reminder("c", "third"),
        )
        val store = FakeReminderStore(initial)
        val controller = ReminderController(store) { "x" }
        var stateDuringSave: List<Reminder>? = null
        store.saveCallback = { _ ->
            stateDuringSave = controller.reminders.toList()
        }
        val result = controller.setDone("b", true)
        assertEquals(true, result)
        assertNotNull(stateDuringSave)
        assertEquals(initial, stateDuringSave!!)
        assertEquals(true, controller.reminders[1].done)
    }

    @Test
    fun D_07_setDone_save_failure_propagates_and_preserves_state() {
        val initial = listOf(Reminder("a", "existing"))
        val store = FakeReminderStore(initial)
        val controller = ReminderController(store) { "x" }
        val original = IllegalStateException("save failure")
        store.saveException = original
        val thrown = assertThrows(IllegalStateException::class.java) {
            controller.setDone("a", true)
        }
        assertSame(original, thrown)
        assertEquals(initial, controller.reminders)
    }

    @Test
    fun D_08_edit_then_setDone_preserves_edited_text_and_done_state() {
        val initial = listOf(Reminder("a", "old text"))
        val store = FakeReminderStore(initial)
        val controller = ReminderController(store) { "x" }
        val editResult = controller.edit("a", "new text")
        assertEquals(true, editResult)
        val setDoneResult = controller.setDone("a", true)
        assertEquals(true, setDoneResult)
        assertEquals("new text", controller.reminders[0].text)
        assertEquals(true, controller.reminders[0].done)
    }

    @Test
    fun D_09_setDone_then_edit_preserves_done_state() {
        val initial = listOf(Reminder("a", "old text"))
        val store = FakeReminderStore(initial)
        val controller = ReminderController(store) { "x" }
        val setDoneResult = controller.setDone("a", true)
        assertEquals(true, setDoneResult)
        val editResult = controller.edit("a", "new text")
        assertEquals(true, editResult)
        assertEquals("new text", controller.reminders[0].text)
        assertEquals(true, controller.reminders[0].done)
    }

    @Test
    fun T_01_setTime_sets_a_valid_time_on_the_target_reminder() {
        val initial = listOf(
            Reminder("a", "first"),
            Reminder("b", "second"),
        )
        val store = FakeReminderStore(initial)
        val controller = ReminderController(store) { "x" }
        val time = LocalDateTime.of(2026, 1, 1, 9, 30)
        val result = controller.setTime("b", time)
        assertEquals(true, result)
        assertEquals(time, controller.reminders[1].time)
        assertNull(controller.reminders[0].time)
    }

    @Test
    fun T_02_setTime_replaces_an_existing_time() {
        val initial = listOf(
            Reminder("a", "first", time = LocalDateTime.of(2026, 1, 1, 9, 30)),
        )
        val store = FakeReminderStore(initial)
        val controller = ReminderController(store) { "x" }
        val replacement = LocalDateTime.of(2026, 6, 15, 18, 45)
        val result = controller.setTime("a", replacement)
        assertEquals(true, result)
        assertEquals(replacement, controller.reminders[0].time)
        assertEquals(1, store.saveCallCount)
    }

    @Test
    fun T_03_setTime_clears_a_non_null_time() {
        val initial = listOf(
            Reminder("a", "first", time = LocalDateTime.of(2026, 1, 1, 9, 30)),
        )
        val store = FakeReminderStore(initial)
        val controller = ReminderController(store) { "x" }
        val result = controller.setTime("a", null)
        assertEquals(true, result)
        assertNull(controller.reminders[0].time)
        assertEquals(1, store.saveCallCount)
    }

    @Test
    fun T_04_setTime_clearing_an_already_null_time_returns_true_without_saving() {
        val initial = listOf(Reminder("a", "first"))
        val store = FakeReminderStore(initial)
        val controller = ReminderController(store) { "x" }
        val result = controller.setTime("a", null)
        assertEquals(true, result)
        assertEquals(0, store.saveCallCount)
        assertEquals(0, store.savedSnapshots.size)
        assertEquals(initial, controller.reminders)
    }

    @Test
    fun T_05_setTime_unchanged_valid_time_returns_true_without_saving() {
        val initial = listOf(
            Reminder("a", "first", time = LocalDateTime.of(2026, 1, 1, 9, 30)),
        )
        val store = FakeReminderStore(initial)
        val controller = ReminderController(store) { "x" }
        val result = controller.setTime("a", LocalDateTime.of(2026, 1, 1, 9, 30))
        assertEquals(true, result)
        assertEquals(0, store.saveCallCount)
        assertEquals(0, store.savedSnapshots.size)
        assertEquals(initial, controller.reminders)
    }

    @Test
    fun T_06_setTime_missing_id_returns_false_without_saving() {
        val initial = listOf(Reminder("a", "first"))
        val store = FakeReminderStore(initial)
        val controller = ReminderController(store) { "x" }
        val result = controller.setTime("nonexistent", LocalDateTime.of(2026, 1, 1, 9, 30))
        assertEquals(false, result)
        assertEquals(0, store.saveCallCount)
        assertEquals(0, store.savedSnapshots.size)
        assertEquals(initial, controller.reminders)
    }

    @Test
    fun T_07_setTime_missing_id_with_invalid_time_returns_false_without_validation() {
        val initial = listOf(Reminder("a", "first"))
        val store = FakeReminderStore(initial)
        val controller = ReminderController(store) { "x" }
        val result = controller.setTime("nonexistent", LocalDateTime.of(2026, 1, 1, 9, 30, 30))
        assertEquals(false, result)
        assertEquals(0, store.saveCallCount)
        assertEquals(0, store.savedSnapshots.size)
        assertEquals(initial, controller.reminders)
    }

    @Test
    fun T_08_setTime_invalid_non_null_time_throws_IllegalArgumentException() {
        val initial = listOf(Reminder("a", "first"))
        val store = FakeReminderStore(initial)
        val controller = ReminderController(store) { "x" }
        assertThrows(IllegalArgumentException::class.java) {
            controller.setTime("a", LocalDateTime.of(2026, 1, 1, 9, 30, 30))
        }
        assertEquals(0, store.saveCallCount)
        assertEquals(initial, controller.reminders)
    }

    @Test
    fun T_09_setTime_rejects_a_non_zero_second() {
        val initial = listOf(Reminder("a", "first"))
        val store = FakeReminderStore(initial)
        val controller = ReminderController(store) { "x" }
        assertThrows(IllegalArgumentException::class.java) {
            controller.setTime("a", LocalDateTime.of(2026, 1, 1, 9, 30, 1))
        }
        assertEquals(0, store.saveCallCount)
        assertEquals(initial, controller.reminders)
    }

    @Test
    fun T_10_setTime_rejects_a_non_zero_nanosecond() {
        val initial = listOf(Reminder("a", "first"))
        val store = FakeReminderStore(initial)
        val controller = ReminderController(store) { "x" }
        assertThrows(IllegalArgumentException::class.java) {
            controller.setTime("a", LocalDateTime.of(2026, 1, 1, 9, 30, 0, 1))
        }
        assertEquals(0, store.saveCallCount)
        assertEquals(initial, controller.reminders)
    }

    @Test
    fun T_11_setTime_rejects_year_zero() {
        val initial = listOf(Reminder("a", "first"))
        val store = FakeReminderStore(initial)
        val controller = ReminderController(store) { "x" }
        assertThrows(IllegalArgumentException::class.java) {
            controller.setTime("a", LocalDateTime.of(0, 1, 1, 0, 0))
        }
        assertEquals(0, store.saveCallCount)
        assertEquals(initial, controller.reminders)
    }

    @Test
    fun T_12_setTime_rejects_year_10000() {
        val initial = listOf(Reminder("a", "first"))
        val store = FakeReminderStore(initial)
        val controller = ReminderController(store) { "x" }
        assertThrows(IllegalArgumentException::class.java) {
            controller.setTime("a", LocalDateTime.of(10000, 1, 1, 0, 0))
        }
        assertEquals(0, store.saveCallCount)
        assertEquals(initial, controller.reminders)
    }

    @Test
    fun T_13_setTime_accepts_year_one_and_year_9999() {
        val store = FakeReminderStore(listOf(Reminder("a", "first")))
        val controller = ReminderController(store) { "x" }
        val yearOne = LocalDateTime.of(1, 1, 1, 0, 0)
        assertEquals(true, controller.setTime("a", yearOne))
        assertEquals(yearOne, controller.reminders[0].time)
        val yearNineThousandNineHundredNinetyNine = LocalDateTime.of(9999, 12, 31, 23, 59)
        assertEquals(true, controller.setTime("a", yearNineThousandNineHundredNinetyNine))
        assertEquals(yearNineThousandNineHundredNinetyNine, controller.reminders[0].time)
        assertEquals(2, store.saveCallCount)
    }

    @Test
    fun T_14_setTime_rejects_an_invalid_supplied_time_equal_to_an_invalid_stored_time() {
        val invalid = LocalDateTime.of(2026, 1, 1, 9, 30, 30)
        val initial = listOf(Reminder("a", "first", time = invalid))
        val store = FakeReminderStore(initial)
        val controller = ReminderController(store) { "x" }
        assertThrows(IllegalArgumentException::class.java) {
            controller.setTime("a", invalid)
        }
        assertEquals(0, store.saveCallCount)
        assertEquals(initial, controller.reminders)
    }

    @Test
    fun T_15_setTime_effective_change_saves_exactly_once_with_the_complete_candidate() {
        val initial = listOf(
            Reminder("a", "first"),
            Reminder("b", "second"),
            Reminder("c", "third"),
        )
        val store = FakeReminderStore(initial)
        val controller = ReminderController(store) { "x" }
        val time = LocalDateTime.of(2026, 1, 1, 9, 30)
        controller.setTime("b", time)
        val expected = listOf(
            Reminder("a", "first"),
            Reminder("b", "second", time = time),
            Reminder("c", "third"),
        )
        assertEquals(1, store.saveCallCount)
        assertEquals(1, store.savedSnapshots.size)
        assertEquals(expected, store.savedSnapshots[0])
        assertEquals(expected, controller.reminders)
    }

    @Test
    fun T_16_setTime_old_state_is_observable_during_the_save_callback() {
        val initial = listOf(
            Reminder("a", "first"),
            Reminder("b", "second"),
            Reminder("c", "third"),
        )
        val store = FakeReminderStore(initial)
        val controller = ReminderController(store) { "x" }
        var stateDuringSave: List<Reminder>? = null
        store.saveCallback = { _ ->
            stateDuringSave = controller.reminders.toList()
        }
        val result = controller.setTime("b", LocalDateTime.of(2026, 1, 1, 9, 30))
        assertEquals(true, result)
        assertNotNull(stateDuringSave)
        assertEquals(initial, stateDuringSave!!)
        assertEquals(LocalDateTime.of(2026, 1, 1, 9, 30), controller.reminders[1].time)
    }

    @Test
    fun T_17_setTime_save_failure_propagates_the_same_exception_and_preserves_state() {
        val initial = listOf(Reminder("a", "existing"))
        val store = FakeReminderStore(initial)
        val controller = ReminderController(store) { "x" }
        val original = IllegalStateException("save failure")
        store.saveException = original
        val thrown = assertThrows(IllegalStateException::class.java) {
            controller.setTime("a", LocalDateTime.of(2026, 1, 1, 9, 30))
        }
        assertSame(original, thrown)
        assertEquals(initial, controller.reminders)
    }

    @Test
    fun T_18_setTime_never_invokes_idGenerator() {
        val initial = listOf(Reminder("a", "first"))
        val store = FakeReminderStore(initial)
        var idCalls = 0
        val controller = ReminderController(store) {
            idCalls += 1
            "unused-$idCalls"
        }
        controller.setTime("a", LocalDateTime.of(2026, 1, 1, 9, 30))          // effective change
        controller.setTime("a", LocalDateTime.of(2026, 1, 1, 9, 30))          // unchanged
        controller.setTime("a", null)                                         // effective clear
        controller.setTime("nonexistent", LocalDateTime.of(2026, 1, 1, 9, 30)) // missing id
        assertEquals(0, idCalls)
    }

    @Test
    fun T_19_setTime_preserves_id_text_done_size_index_and_neighbors() {
        val initial = listOf(
            Reminder("a", "first"),
            Reminder("b", "second", done = true),
            Reminder("c", "third"),
            Reminder("d", "fourth"),
        )
        val store = FakeReminderStore(initial)
        val controller = ReminderController(store) { "x" }
        val time = LocalDateTime.of(2026, 1, 1, 9, 30)
        val result = controller.setTime("b", time)
        assertEquals(true, result)
        val reminders = controller.reminders
        assertEquals(4, reminders.size)
        assertEquals(listOf("a", "b", "c", "d"), reminders.map { it.id })
        assertEquals("b", reminders[1].id)
        assertEquals("second", reminders[1].text)
        assertEquals(true, reminders[1].done)
        assertEquals(time, reminders[1].time)
        assertEquals("first", reminders[0].text)
        assertEquals("third", reminders[2].text)
        assertEquals("fourth", reminders[3].text)
        assertNull(reminders[0].time)
        assertNull(reminders[2].time)
        assertNull(reminders[3].time)
    }

    @Test
    fun T_20_setTime_composes_with_create_remove_edit_and_setDone() {
        val initial = listOf(
            Reminder("a", "first", time = LocalDateTime.of(2026, 1, 1, 9, 30)),
        )
        val store = FakeReminderStore(initial)
        val controller = ReminderController(store) { "new-id" }
        val time = LocalDateTime.of(2026, 1, 1, 9, 30)

        // create: a newly created reminder carries no time
        controller.create("second")
        assertEquals(2, controller.reminders.size)
        assertNull(controller.reminders[1].time)

        // edit preserves an existing time
        assertEquals(true, controller.edit("a", "first-edited"))
        assertEquals(time, controller.reminders[0].time)

        // setDone preserves an existing time
        assertEquals(true, controller.setDone("a", true))
        assertEquals(time, controller.reminders[0].time)
        assertEquals(true, controller.reminders[0].done)

        // setTime preserves the text and the done state
        val replacement = LocalDateTime.of(2026, 2, 2, 8, 15)
        assertEquals(true, controller.setTime("a", replacement))
        assertEquals(replacement, controller.reminders[0].time)
        assertEquals("first-edited", controller.reminders[0].text)
        assertEquals(true, controller.reminders[0].done)

        // remove removes the reminder that carried the time
        controller.remove("a")
        assertEquals(1, controller.reminders.size)
        assertEquals("new-id", controller.reminders[0].id)
    }
}
// Phase 2 additions. The preceding accepted test source is preserved byte-for-byte.
class ReliableReminderControllerPhase2Test {
    private companion object {
        val TIME = LocalDateTime.of(2026, 12, 22, 12, 30)
        val OLD = listOf(
            Reminder("a", "First"),
            Reminder("b", "Second", done = true, time = TIME),
        )
        val NEW_TIME = LocalDateTime.of(2027, 1, 2, 3, 4)
    }

    private class ObservingStore : ReminderStore {
        var canonical = OLD
        val attempted = mutableListOf<List<Reminder>>()
        var callback: (List<Reminder>) -> Unit = {}
        var failure: Throwable? = null
        override fun load(): List<Reminder> = canonical.toList()
        override fun save(reminders: List<Reminder>) {
            attempted.add(reminders.toList())
            callback(reminders)
            failure?.let { throw it }
            canonical = reminders.toList()
        }
    }

    private class Session {
        val store = ObservingStore()
        var generated = 0
        var nextId = "new"
        val controller = ReminderController(store) {
            generated += 1
            nextId
        }
    }

    private data class Mutation(
        val name: String,
        val apply: (ReminderController) -> Any?,
        val expected: List<Reminder>,
        val expectedReturn: Any?,
        val ids: Int,
    )

    private fun effective(): List<Mutation> = listOf(
        Mutation("create", { it.create("  Third  ") }, OLD + Reminder("new", "Third"), Unit, 1),
        Mutation("remove", { it.remove("a") }, listOf(OLD[1]), Unit, 0),
        Mutation("edit", { it.edit("a", "  Edited  ") }, listOf(OLD[0].copy(text = "Edited"), OLD[1]), true, 0),
        Mutation("done", { it.setDone("a", true) }, listOf(OLD[0].copy(done = true), OLD[1]), true, 0),
        Mutation("time", { it.setTime("a", NEW_TIME) }, listOf(OLD[0].copy(time = NEW_TIME), OLD[1]), true, 0),
    )

    private fun allEntries(): List<(ReminderController) -> Any?> = effective().map { it.apply } + listOf<(ReminderController) -> Any?>(
        { controller -> controller.create("   ") },
        { controller -> controller.remove("missing") },
        { controller -> controller.edit("missing", "new") },
        { controller -> controller.edit("a", "  ") },
        { controller -> controller.edit("a", " First ") },
        { controller -> controller.setDone("missing", true) },
        { controller -> controller.setDone("a", false) },
        { controller -> controller.setTime("missing", LocalDateTime.of(2026, 1, 1, 1, 1, 1)) },
        { controller -> controller.setTime("a", null) },
        { controller -> controller.setTime("a", LocalDateTime.of(2026, 1, 1, 1, 1, 1)) },
    )

    private fun observeOld(s: Session, mutation: Mutation) {
        s.store.callback = { candidate ->
            assertEquals(mutation.name, OLD, s.controller.reminders)
            assertEquals(mutation.name, OLD, s.store.canonical)
            assertEquals(mutation.name, mutation.expected, candidate)
            assertEquals(mutation.name, false, s.controller.recoveryRequired)
        }
    }

    private fun assertFenced(s: Session) {
        val attempted = s.store.attempted.toList()
        val generated = s.generated
        val published = s.controller.reminders.toList()
        for (entry in allEntries()) {
            assertThrows(IllegalStateException::class.java) { entry(s.controller) }
            assertEquals(attempted, s.store.attempted)
            assertEquals(generated, s.generated)
            assertEquals(published, s.controller.reminders)
            assertEquals(true, s.controller.recoveryRequired)
        }
    }

    @Test
    fun Phase2_C01_all_five_effective_mutations_publish_only_after_save() {
        for (mutation in effective()) {
            val s = Session()
            observeOld(s, mutation)
            assertEquals(mutation.name, mutation.expectedReturn, mutation.apply(s.controller))
            assertEquals(mutation.name, listOf(mutation.expected), s.store.attempted)
            assertEquals(mutation.name, mutation.expected, s.store.canonical)
            assertEquals(mutation.name, mutation.expected, s.controller.reminders)
            assertEquals(mutation.name, mutation.ids, s.generated)
            assertEquals(mutation.name, false, s.controller.recoveryRequired)
        }
    }

    @Test
    fun Phase2_C02_ordinary_failure_preserves_state_identity_and_explicit_retry() {
        for (mutation in effective()) {
            val s = Session()
            observeOld(s, mutation)
            val failure = java.io.IOException("precommit ${mutation.name}")
            s.store.failure = failure
            assertSame(failure, assertThrows(java.io.IOException::class.java) { mutation.apply(s.controller) })
            assertEquals(OLD, s.controller.reminders)
            assertEquals(OLD, s.store.canonical)
            assertEquals(listOf(mutation.expected), s.store.attempted)
            assertEquals(false, s.controller.recoveryRequired)
            assertEquals(mutation.ids, s.generated)
            s.store.failure = null
            assertEquals(mutation.expectedReturn, mutation.apply(s.controller))
            assertEquals(listOf(mutation.expected, mutation.expected), s.store.attempted)
            assertEquals(mutation.expected, s.controller.reminders)
            assertEquals(mutation.expected, s.store.canonical)
            assertEquals(2 * mutation.ids, s.generated)
            assertEquals(false, s.controller.recoveryRequired)
        }
    }

    private fun checkTyped(reason: PersistenceRecoveryReason) {
        for (mutation in effective()) {
            val s = Session()
            observeOld(s, mutation)
            val cause = java.io.IOException("injected $reason")
            val failure = PersistenceRecoveryRequiredException(reason, cause)
            s.store.failure = failure
            assertSame(failure, assertThrows(PersistenceRecoveryRequiredException::class.java) { mutation.apply(s.controller) })
            assertSame(cause, failure.cause)
            assertEquals(reason, failure.reason)
            assertEquals(OLD, s.controller.reminders)
            assertEquals(OLD, s.store.canonical)
            assertEquals(listOf(mutation.expected), s.store.attempted)
            assertEquals(mutation.ids, s.generated)
            assertEquals(true, s.controller.recoveryRequired)
            // Fake store proves controller semantics only. S12/S19 prove real-file outcomes.
            assertFenced(s)
        }
    }

    @Test
    fun Phase2_C03_unknown_move_retains_stale_snapshot_and_rethrows_same_error() {
        checkTyped(PersistenceRecoveryReason.COMMIT_OUTCOME_UNKNOWN)
    }

    @Test
    fun Phase2_C04_uncertain_close_retains_snapshot_and_rethrows_same_error() {
        checkTyped(PersistenceRecoveryReason.PRECOMMIT_RESOURCE_UNCERTAIN)
    }

    @Test
    fun Phase2_C05_fence_refuses_every_entry_including_normally_noop_or_invalid_inputs() {
        for (reason in PersistenceRecoveryReason.values()) {
            val s = Session()
            val failure = PersistenceRecoveryRequiredException(reason, java.io.IOException("uncertain"))
            s.store.failure = failure
            assertSame(failure, assertThrows(PersistenceRecoveryRequiredException::class.java) { s.controller.remove("a") })
            s.store.failure = null
            s.nextId = "" // A fenced call must not even generate/validate this id.
            assertFenced(s)
            assertEquals(0, s.generated)
            assertEquals(1, s.store.attempted.size)
            assertEquals(OLD, s.controller.reminders)
        }
    }

    @Test
    fun Phase2_C06_healthy_noops_retain_exact_return_semantics() {
        val s = Session()
        val c = s.controller
        c.create("")
        c.create(" \t\n ")
        c.remove("missing")
        assertEquals(false, c.edit("missing", "new"))
        assertEquals(false, c.edit("a", "  "))
        assertEquals(true, c.edit("a", " First "))
        assertEquals(false, c.setDone("missing", true))
        assertEquals(true, c.setDone("a", false))
        assertEquals(false, c.setTime("missing", LocalDateTime.of(2026, 1, 1, 1, 1, 1)))
        assertEquals(true, c.setTime("a", null))
        assertEquals(true, c.setTime("b", TIME))
        assertEquals(0, s.generated)
        assertEquals(emptyList<List<Reminder>>(), s.store.attempted)
        assertEquals(OLD, c.reminders)
        assertEquals(false, c.recoveryRequired)
    }

    @Test
    fun Phase2_C07_validation_order_and_generated_id_contract() {
        val s = Session()
        val invalid = LocalDateTime.of(2026, 1, 1, 1, 1, 1)
        assertEquals(false, s.controller.setTime("missing", invalid))
        assertThrows(IllegalArgumentException::class.java) { s.controller.setTime("a", invalid) }
        assertThrows(IllegalArgumentException::class.java) { s.controller.setTime("a", LocalDateTime.of(10000, 1, 1, 1, 1)) }
        assertEquals(0, s.generated)
        for (id in listOf("", "a\tb", "a\rb", "a\nb", "a")) {
            s.nextId = id
            assertThrows(IllegalArgumentException::class.java) { s.controller.create("valid text") }
            assertEquals(0, s.store.attempted.size)
            assertEquals(OLD, s.controller.reminders)
        }
        assertEquals(5, s.generated)
        assertEquals(false, s.controller.recoveryRequired)
        s.nextId = "new"
        s.controller.create("Third")
        assertEquals(6, s.generated)
        assertEquals(listOf(OLD + Reminder("new", "Third")), s.store.attempted)
        assertEquals(OLD + Reminder("new", "Third"), s.controller.reminders)
    }

    @Test
    fun Phase2_C08_reentrant_mutation_refused_while_old_state_is_readable() {
        for (mutation in effective()) {
            val s = Session()
            s.store.callback = { candidate ->
                assertEquals(OLD, s.controller.reminders)
                assertEquals(mutation.expected, candidate)
                val generated = s.generated
                for (entry in allEntries()) {
                    assertThrows(IllegalStateException::class.java) { entry(s.controller) }
                    assertEquals(1, s.store.attempted.size)
                    assertEquals(generated, s.generated)
                    assertEquals(OLD, s.controller.reminders)
                    assertEquals(false, s.controller.recoveryRequired)
                }
            }
            assertEquals(mutation.expectedReturn, mutation.apply(s.controller))
            assertEquals(listOf(mutation.expected), s.store.attempted)
            assertEquals(mutation.expected, s.controller.reminders)
            assertEquals(mutation.ids, s.generated)
            assertEquals(false, s.controller.recoveryRequired)
        }
    }

    @Test
    fun Phase2_C09_fatal_error_is_rethrown_without_publish_and_fences_if_alive() {
        for (mutation in effective()) {
            val s = Session()
            observeOld(s, mutation)
            val fatal = AssertionError("controlled publication error")
            s.store.failure = fatal
            assertSame(fatal, assertThrows(AssertionError::class.java) { mutation.apply(s.controller) })
            assertEquals(OLD, s.controller.reminders)
            assertEquals(listOf(mutation.expected), s.store.attempted)
            assertEquals(true, s.controller.recoveryRequired)
            assertFenced(s)
        }
    }
}

/** Phase 4 host fixtures: production session/slot logic, not Android lifecycle proof. */
class ReminderApplicationSessionPhase4Test {
    private val date = LocalDate.of(2026, 1, 2)
    private val time = LocalDateTime.of(2026, 1, 2, 3, 4)
    private val old = listOf(Reminder("a", "First", false, time), Reminder("b", "Second"))
    private val oldWire = "NWR3\na\tRmlyc3Q=\t0\t2026-01-02T03:04\nb\tU2Vjb25k\t0\t-"
    private val newWire = "NWR3\na\tQ2hhbmdlZA==\t1\t2026-01-02T03:04"

    private class RecordingStore(initial: List<Reminder>) : ReminderStore {
        var canonical = initial.toList()
        var loads = 0
        var attempts = 0
        var loadFailure: Exception? = null
        var saveFailure: Throwable? = null
        override fun load(): List<Reminder> {
            loads += 1
            loadFailure?.let { throw it }
            return canonical.toList()
        }
        override fun save(reminders: List<Reminder>) {
            attempts += 1
            saveFailure?.let { throw it }
            canonical = reminders.toList()
        }
    }

    private class CountingStore(private val delegate: ReminderStore) : ReminderStore {
        var loads = 0
        var saves = 0
        override fun load(): List<Reminder> {
            loads += 1
            return delegate.load()
        }
        override fun save(reminders: List<Reminder>) {
            saves += 1
            delegate.save(reminders)
        }
    }

    private inner class Fixture {
        val store = RecordingStore(old)
        var generated = 0
        var opens = 0
        val slot = ReminderOwnerSlot { _: File? ->
            opens += 1
            ReminderSession.open { ReminderController(store) { "new-${++generated}" } }
        }
        val target = File("phase4-fixture/reminders-v1.txt").absoluteFile
        val session = slot.acquire(target)
    }

    private fun withFile(block: (File) -> Unit) {
        val dir = Files.createTempDirectory("nudgewhen-phase4-").toFile()
        try {
            block(File(dir, "reminders-v1.txt"))
        } finally {
            // The only cleanup here is the test's own disposable directory.
            dir.deleteRecursively()
        }
    }

    private fun stage(file: File) = File(file.parentFile, "${file.name}.nwr-stage")
    private fun realSession(file: File, id: () -> String = { "unused" }): ReminderSession =
        ReminderSession.open { ReminderController(FileReminderStore(file), id) }

    private fun assertWire(file: File, expected: String) {
        assertArrayEquals(expected.toByteArray(Charsets.UTF_8), file.readBytes())
    }

    private fun assertReady(view: ReminderPresentation, expected: List<Reminder>) {
        assertEquals(ReminderAccess.READY, view.access)
        assertEquals(true, view.writable)
        assertEquals(false, view.stale)
        assertEquals(expected, view.reminders)
    }

    private fun assertStartupError(session: ReminderSession) {
        val view = session.presentation()
        assertEquals(ReminderAccess.STARTUP_ERROR, view.access)
        assertEquals(false, view.writable)
        assertEquals(false, view.stale)
        assertEquals(emptyList<Reminder>(), view.reminders)
        assertNotNull(view.notice)
        for (action in refusalActions()) assertEquals(ReminderActionResult.BLOCKED, session.dispatch(action))
    }

    private fun assertRecovery(session: ReminderSession) {
        val view = session.presentation()
        assertEquals(ReminderAccess.RECOVERY_REQUIRED, view.access)
        assertEquals(false, view.writable)
        assertEquals(true, view.stale)
        assertEquals(false, view.ordinaryFailure)
        assertEquals(old, view.reminders)
        assertEquals(false, session.writableNow())
    }

    // Both checkbox sites share SetDone; static wiring review distinguishes the
    // two actual callbacks. Each named site gets its own fresh failing session.
    private fun effectiveSites(): List<Pair<String, ReminderMutation>> = listOf(
        "create" to ReminderMutation.Create("Third"),
        "edit" to ReminderMutation.Edit("a", "Changed"),
        "remove" to ReminderMutation.Remove("a"),
        "done-normal" to ReminderMutation.SetDone("a", true),
        "done-edit" to ReminderMutation.SetDone("a", true),
        "time-confirm" to ReminderMutation.ConfirmTime("a", date, 5, 6),
        "time-clear" to ReminderMutation.ClearTime("a"),
    )

    private fun refusalActions(): List<ReminderMutation> = effectiveSites().map { it.second } + listOf(
        ReminderMutation.Create("  "),
        ReminderMutation.Edit("missing", ""),
        ReminderMutation.Edit("a", "First"),
        ReminderMutation.Remove("missing"),
        ReminderMutation.SetDone("a", false),
        ReminderMutation.ConfirmTime("a", date, 3, 4),
        ReminderMutation.ConfirmTime("a", null, 99, 99),
        ReminderMutation.ConfirmTime("a", date, 99, 99),
        ReminderMutation.ClearTime("b"),
    )

    @Test
    fun P4_I01_01_true_absence_is_healthy_empty_and_write_free() = withFile { file ->
        val session = realSession(file)
        assertReady(session.presentation(), emptyList())
        assertEquals(false, file.exists())
        assertEquals(false, stage(file).exists())
    }

    @Test
    fun P4_I01_02_valid_canonical_load_is_exact_and_write_free() = withFile { file ->
        file.writeText(oldWire, Charsets.UTF_8)
        assertReady(realSession(file).presentation(), old)
        assertWire(file, oldWire)
        assertEquals(false, stage(file).exists())
    }

    @Test
    fun P4_I01_03_malformed_canonical_does_not_promote_valid_stage() = withFile { file ->
        file.writeText("invalid", Charsets.UTF_8)
        stage(file).writeText(oldWire, Charsets.UTF_8)
        assertStartupError(realSession(file))
        assertWire(file, "invalid")
        assertWire(stage(file), oldWire)
    }

    @Test
    fun P4_I01_04_unsafe_canonical_type_and_missing_parent_are_not_absence() = withFile { file ->
        assertEquals(true, file.mkdir())
        assertStartupError(realSession(file))
        assertEquals(true, file.isDirectory)
        assertEquals(false, stage(file).exists())
        val missingParent = File(file.parentFile, "missing-parent/reminders-v1.txt")
        assertStartupError(realSession(missingParent))
        assertEquals(false, missingParent.parentFile!!.exists())
    }

    @Test
    fun P4_I01_05_failed_initial_load_is_sticky_without_reopening() {
        val store = RecordingStore(old)
        store.loadFailure = java.io.IOException("controlled load failure")
        var factories = 0
        var generated = 0
        val slot = ReminderOwnerSlot { _: File? ->
            factories += 1
            ReminderSession.open { ReminderController(store) { "id-${++generated}" } }
        }
        val target = File("fixture-startup/reminders-v1.txt").absoluteFile
        val first = slot.acquire(target)
        assertStartupError(first)
        store.loadFailure = null
        assertSame(first, slot.acquire(target))
        assertStartupError(first)
        assertEquals(1, factories)
        assertEquals(1, store.loads)
        assertEquals(0, store.attempts)
        assertEquals(0, generated)
    }

    @Test
    fun P4_I02_01_same_target_acquires_one_owner_and_one_load() {
        val f = Fixture()
        assertSame(f.session, f.slot.acquire(f.target))
        assertSame(f.session, f.slot.acquire(f.target))
        assertEquals(1, f.opens)
        assertEquals(1, f.store.loads)
        assertEquals(0, f.store.attempts)
    }

    @Test
    fun P4_I02_02_two_clients_observe_authoritative_projection_not_stale_input() {
        val f = Fixture()
        val first = f.session
        val second = f.slot.acquire(f.target)
        val before = second.presentation()
        var published: ReminderPresentation? = null
        assertEquals(ReminderActionResult.CHANGED, first.dispatchAndPresent(ReminderMutation.Create("Third")) { published = it })
        assertEquals(old + Reminder("new-1", "Third"), published!!.reminders)
        assertEquals(published, second.presentation())
        assertEquals(old, before.reminders)
        assertEquals(1, f.store.loads)
        assertEquals(1, f.store.attempts)
    }

    @Test
    fun P4_I02_03_late_client_action_uses_current_controller_state() {
        val f = Fixture()
        val oldProjection = f.session.presentation()
        val late = { f.slot.acquire(f.target).dispatch(ReminderMutation.SetDone(oldProjection.reminders[0].id, true)) }
        assertEquals(ReminderActionResult.CHANGED, f.session.dispatch(ReminderMutation.Create("Third")))
        assertEquals(ReminderActionResult.CHANGED, late())
        val expected = listOf(old[0].copy(done = true), old[1], Reminder("new-1", "Third"))
        assertEquals(expected, f.store.canonical)
        assertEquals(expected, f.session.presentation().reminders)
        assertEquals(2, f.store.attempts)
        assertEquals(1, f.generated)
    }

    @Test
    fun P4_I02_04_refresh_is_read_only_and_projection_is_not_mutable() {
        val f = Fixture()
        val view = f.session.presentation()
        @Suppress("UNCHECKED_CAST")
        val list = view.reminders as MutableList<Reminder>
        assertThrows(UnsupportedOperationException::class.java) { list.clear() }
        repeat(3) { assertReady(f.session.presentation(), old) }
        assertEquals(1, f.store.loads)
        assertEquals(0, f.store.attempts)
        assertEquals(0, f.generated)
    }

    @Test
    fun P4_I02_05_conflicting_target_refuses_without_factory_or_storage_access() {
        val f = Fixture()
        assertThrows(IllegalStateException::class.java) { f.slot.acquire(File("different/reminders-v1.txt")) }
        assertSame(f.session, f.slot.acquire(f.target))
        assertEquals(1, f.opens)
        assertEquals(1, f.store.loads)
        assertEquals(0, f.store.attempts)
    }

    @Test
    fun P4_I02_06_interrupted_construction_does_not_allow_another_owner() {
        val fatal = AssertionError("controlled fatal initialization")
        var count = 0
        val slot = ReminderOwnerSlot<ReminderSession> { _ ->
            count += 1
            ReminderSession.open { throw fatal }
        }
        val file = File("fixture-fatal/reminders-v1.txt")
        assertSame(fatal, assertThrows(AssertionError::class.java) { slot.acquire(file) })
        assertThrows(IllegalStateException::class.java) { slot.acquire(file) }
        assertEquals(1, count)
    }

    @Test
    fun P4_I03_01_real_normal_actions_preserve_exact_wire_and_fresh_load() = withFile { file ->
        val saved = CountingStore(FileReminderStore(file))
        var ids = 0
        val owner = ReminderSession.open { ReminderController(saved) { if (++ids == 1) "a" else "b" } }
        fun change(action: ReminderMutation, expected: String) {
            assertEquals(ReminderActionResult.CHANGED, owner.dispatch(action))
            assertWire(file, expected)
            assertEquals(false, stage(file).exists())
        }
        change(ReminderMutation.Create(" First "), "NWR3\na\tRmlyc3Q=\t0\t-")
        change(ReminderMutation.Create("Second"), "NWR3\na\tRmlyc3Q=\t0\t-\nb\tU2Vjb25k\t0\t-")
        change(ReminderMutation.Edit("a", "Changed"), "NWR3\na\tQ2hhbmdlZA==\t0\t-\nb\tU2Vjb25k\t0\t-")
        change(ReminderMutation.SetDone("a", true), "NWR3\na\tQ2hhbmdlZA==\t1\t-\nb\tU2Vjb25k\t0\t-")
        change(ReminderMutation.ConfirmTime("a", date, 3, 4), "$newWire\nb\tU2Vjb25k\t0\t-")
        change(ReminderMutation.ConfirmTime("a", date, 5, 6), "NWR3\na\tQ2hhbmdlZA==\t1\t2026-01-02T05:06\nb\tU2Vjb25k\t0\t-")
        change(ReminderMutation.ClearTime("a"), "NWR3\na\tQ2hhbmdlZA==\t1\t-\nb\tU2Vjb25k\t0\t-")
        change(ReminderMutation.ConfirmTime("a", date, 3, 4), "$newWire\nb\tU2Vjb25k\t0\t-")
        change(ReminderMutation.Remove("b"), newWire)
        assertReady(owner.presentation(), listOf(Reminder("a", "Changed", true, time)))
        assertEquals(2, ids)
        assertEquals(1, saved.loads)
        assertEquals(9, saved.saves)
        // Stop using the first owner; a new host session models strict restart
        // loading. This is not a real Android process restart observation.
        assertReady(realSession(file).presentation(), listOf(Reminder("a", "Changed", true, time)))
        assertWire(file, newWire)
    }

    @Test
    fun P4_I03_02_healthy_noops_rejections_and_legacy_bytes_remain_unchanged() = withFile { file ->
        val legacy = "NWR2\na\tRmlyc3Q=\t0"
        file.writeText(legacy, Charsets.UTF_8)
        val store = CountingStore(FileReminderStore(file))
        var ids = 0
        val session = ReminderSession.open { ReminderController(store) { "id-${++ids}" } }
        val noChange = listOf(
            ReminderMutation.Create("  "), ReminderMutation.Remove("missing"),
            ReminderMutation.Edit("a", " First "), ReminderMutation.SetDone("a", false),
            ReminderMutation.ClearTime("a"),
        )
        for (action in noChange) assertEquals(ReminderActionResult.ACCEPTED_NO_CHANGE, session.dispatch(action))
        val rejected = listOf(ReminderMutation.Edit("a", " "), ReminderMutation.Edit("missing", "New"), ReminderMutation.SetDone("missing", true), ReminderMutation.ClearTime("missing"))
        for (action in rejected) assertEquals(ReminderActionResult.REJECTED, session.dispatch(action))
        assertEquals(0, ids)
        assertEquals(0, store.saves)
        assertEquals(1, store.loads)
        assertWire(file, legacy)
        assertEquals(false, stage(file).exists())
    }

    @Test
    fun P4_I03_06_last_removal_publishes_exact_empty_header() = withFile { file ->
        file.writeText(newWire, Charsets.UTF_8)
        val session = realSession(file)
        assertEquals(ReminderActionResult.CHANGED, session.dispatch(ReminderMutation.Remove("a")))
        assertReady(session.presentation(), emptyList())
        assertWire(file, "NWR3")
        assertEquals(false, stage(file).exists())
    }

    @Test
    fun P4_I04_all_seven_sites_ordinary_failure_preserves_state_and_requires_explicit_action() {
        for ((site, action) in effectiveSites()) {
            val f = Fixture()
            f.store.saveFailure = java.io.IOException("controlled precommit failure")
            val result = f.session.dispatch(action)
            assertEquals(site, ReminderActionResult.ORDINARY_FAILURE, result)
            assertEquals(false, result.accepted)
            assertEquals(false, result.clearCreateDraft)
            assertReady(f.session.presentation(), old)
            assertEquals(true, f.session.presentation().ordinaryFailure)
            assertEquals(old, f.store.canonical)
            assertEquals(1, f.store.attempts)
            assertEquals(1, f.store.loads)
            assertEquals(if (site == "create") 1 else 0, f.generated)
            f.store.saveFailure = null
            assertEquals(1, f.store.attempts) // no automatic retry
            assertEquals(ReminderActionResult.CHANGED, f.session.dispatch(action))
            assertEquals(2, f.store.attempts)
            assertEquals(false, f.session.presentation().ordinaryFailure)
        }
    }

    @Test
    fun P4_I05_both_uncertain_reasons_at_all_seven_sites_fence_every_entry() {
        for (reason in PersistenceRecoveryReason.values()) {
            for ((site, action) in effectiveSites()) {
                val f = Fixture()
                f.store.saveFailure = PersistenceRecoveryRequiredException(reason, java.io.IOException("controlled uncertainty"))
                assertEquals("$reason $site", ReminderActionResult.BLOCKED, f.session.dispatch(action))
                assertRecovery(f.session)
                assertEquals(1, f.store.attempts)
                val generated = f.generated
                f.store.saveFailure = null
                for (late in refusalActions()) assertEquals(ReminderActionResult.BLOCKED, f.session.dispatch(late))
                assertRecovery(f.session)
                assertEquals(1, f.store.loads)
                assertEquals(1, f.store.attempts)
                assertEquals(generated, f.generated)
                // The fake leaves old bytes by construction. Do not infer rollback
                // from the typed exception or from the displayed snapshot.
            }
        }
    }

    @Test
    fun P4_I05_15_fatal_save_error_is_rethrown_and_next_projection_is_fenced() {
        val f = Fixture()
        val fatal = AssertionError("controlled fatal save")
        f.store.saveFailure = fatal
        var publications = 0
        assertSame(fatal, assertThrows(AssertionError::class.java) {
            f.session.dispatchAndPresent(ReminderMutation.Remove("a")) { publications += 1 }
        })
        assertEquals(0, publications)
        assertRecovery(f.session)
        assertEquals(1, f.store.attempts)
        assertEquals(ReminderActionResult.BLOCKED, f.session.dispatch(ReminderMutation.Create("new")))
        assertEquals(0, f.generated)
        assertEquals(1, f.store.attempts)
    }

    @Test
    fun P4_I05_16_late_callback_refuses_before_time_validation_or_id_generation() {
        val f = Fixture()
        assertEquals(true, f.session.writableNow())
        val lateTime = { f.session.dispatch(ReminderMutation.ConfirmTime("a", null, 99, 99)) }
        val lateCreate = { f.session.dispatch(ReminderMutation.Create("new")) }
        f.store.saveFailure = PersistenceRecoveryRequiredException(PersistenceRecoveryReason.COMMIT_OUTCOME_UNKNOWN, java.io.IOException("uncertain"))
        assertEquals(ReminderActionResult.BLOCKED, f.session.dispatch(ReminderMutation.Remove("a")))
        f.store.saveFailure = null
        assertEquals(ReminderActionResult.BLOCKED, lateTime())
        assertEquals(ReminderActionResult.BLOCKED, lateCreate())
        assertEquals(0, f.generated)
        assertEquals(1, f.store.attempts)
    }

    @Test
    fun P4_I06_same_slot_reacquisition_and_refresh_keep_both_clients_fenced() {
        val f = Fixture()
        val other = f.slot.acquire(f.target)
        f.store.saveFailure = PersistenceRecoveryRequiredException(PersistenceRecoveryReason.PRECOMMIT_RESOURCE_UNCERTAIN, java.io.IOException("close uncertain"))
        var published: ReminderPresentation? = null
        assertEquals(ReminderActionResult.BLOCKED, other.dispatchAndPresent(ReminderMutation.Remove("a")) { published = it })
        assertSame(f.session, f.slot.acquire(f.target))
        assertEquals(published, f.session.presentation())
        assertRecovery(other)
        assertRecovery(f.session)
        f.store.saveFailure = null
        assertEquals(ReminderActionResult.BLOCKED, f.session.dispatch(ReminderMutation.SetDone("a", true)))
        assertEquals(1, f.opens)
        assertEquals(1, f.store.loads)
        assertEquals(1, f.store.attempts)
    }

    @Test
    fun P4_I07_01_new_isolated_owner_reads_only_old_or_new_complete_canonical() {
        for ((wire, expected) in listOf(oldWire to old, newWire to listOf(Reminder("a", "Changed", true, time)))) {
            withFile { file ->
                file.writeText(wire, Charsets.UTF_8)
                val orphan = if (wire == oldWire) newWire else oldWire
                stage(file).writeText(orphan, Charsets.UTF_8)
                assertReady(realSession(file).presentation(), expected)
                assertWire(file, wire)
                assertWire(stage(file), orphan)
            }
        }
    }

    @Test
    fun P4_I07_02_new_isolated_owner_ignores_orphan_on_true_absence() = withFile { file ->
        stage(file).writeText(newWire, Charsets.UTF_8)
        assertReady(realSession(file).presentation(), emptyList())
        assertEquals(false, file.exists())
        assertWire(stage(file), newWire)
    }

    @Test
    fun P4_I07_03_new_isolated_owner_refuses_malformed_canonical_with_valid_stage() = withFile { file ->
        file.writeText("NWR3\nbad", Charsets.UTF_8)
        stage(file).writeText(newWire, Charsets.UTF_8)
        assertStartupError(realSession(file))
        assertWire(file, "NWR3\nbad")
        assertWire(stage(file), newWire)
    }

    @Test
    fun P4_I08_acknowledged_real_save_then_presentation_failure_is_not_rollback() = withFile { file ->
        file.writeText("NWR3\na\tRmlyc3Q=\t1\t2026-01-02T03:04", Charsets.UTF_8)
        val store = CountingStore(FileReminderStore(file))
        val session = ReminderSession.open { ReminderController(store) { "unused" } }
        val failure = IllegalStateException("controlled UI-only failure")
        var publications = 0
        assertSame(failure, assertThrows(IllegalStateException::class.java) {
            session.dispatchAndPresent(ReminderMutation.Edit("a", "Changed")) { view ->
                publications += 1
                assertReady(view, listOf(Reminder("a", "Changed", true, time)))
                throw failure
            }
        })
        assertEquals(1, publications)
        assertEquals(1, store.saves)
        assertEquals(1, store.loads)
        assertReady(session.presentation(), listOf(Reminder("a", "Changed", true, time)))
        assertEquals(false, session.presentation().ordinaryFailure)
        assertWire(file, newWire)
        assertEquals(false, stage(file).exists())
        // No recovery write. The old session is not used after this point.
        assertReady(realSession(file).presentation(), listOf(Reminder("a", "Changed", true, time)))
        assertWire(file, newWire)
    }

    @Test
    fun P4_I04_real_unsafe_stage_refusal_preserves_canonical_and_allows_later_explicit_action() = withFile { file ->
        file.writeText(oldWire, Charsets.UTF_8)
        assertEquals(true, stage(file).mkdir())
        val store = CountingStore(FileReminderStore(file))
        val session = ReminderSession.open { ReminderController(store) { "unused" } }
        assertEquals(ReminderActionResult.ORDINARY_FAILURE, session.dispatch(ReminderMutation.Edit("a", "Changed")))
        assertReady(session.presentation(), old)
        assertWire(file, oldWire)
        assertEquals(true, stage(file).isDirectory)
        assertEquals(1, store.saves)
        // Test fixture removes its own unsafe empty directory; production did not.
        assertEquals(true, stage(file).delete())
        assertEquals(1, store.saves)
        assertEquals(ReminderActionResult.CHANGED, session.dispatch(ReminderMutation.Edit("a", "Changed")))
        assertWire(file, "NWR3\na\tQ2hhbmdlZA==\t0\t2026-01-02T03:04\nb\tU2Vjb25k\t0\t-")
        assertEquals(2, store.saves)
        assertEquals(false, stage(file).exists())
    }

    @Test
    fun P4_I05_I07_real_atomic_move_then_throw_or_refusal_fences_and_fresh_loads_canonical() {
        val candidateWire = "NWR3\na\tQ2hhbmdlZA==\t0\t2026-01-02T03:04\nb\tU2Vjb25k\t0\t-"
        val candidateList = listOf(old[0].copy(text = "Changed"), old[1])
        for (publishBeforeThrow in listOf(false, true)) {
            withFile { file ->
                file.writeText(oldWire, Charsets.UTF_8)
                var moves = 0
                val io = object : ReminderFileIo by NioReminderFileIo {
                    override fun atomicMove(stage: Path, canonical: Path) {
                        moves += 1
                        if (publishBeforeThrow) NioReminderFileIo.atomicMove(stage, canonical)
                        throw java.io.IOException("controlled publication exception")
                    }
                }
                val store = CountingStore(FileReminderStore(file, io))
                val owner = ReminderSession.open { ReminderController(store) { "unused" } }
                assertEquals(ReminderActionResult.BLOCKED, owner.dispatch(ReminderMutation.Edit("a", "Changed")))
                assertRecovery(owner)
                val expectedWire = if (publishBeforeThrow) candidateWire else oldWire
                assertWire(file, expectedWire)
                if (publishBeforeThrow) assertEquals(false, stage(file).exists()) else assertWire(stage(file), candidateWire)
                assertEquals(ReminderActionResult.BLOCKED, owner.dispatch(ReminderMutation.Remove("b")))
                assertEquals(1, store.saves)
                assertEquals(1, moves)
                // The old owner is abandoned here. No recovery write or stage promotion.
                val fresh = realSession(file)
                assertReady(fresh.presentation(), if (publishBeforeThrow) candidateList else old)
                assertWire(file, expectedWire)
                if (publishBeforeThrow) assertEquals(false, stage(file).exists()) else assertWire(stage(file), candidateWire)
            }
        }
    }

    @Test
    fun P4_I05_real_close_uncertainty_fences_without_move_or_stage_cleanup() = withFile { file ->
        file.writeText(oldWire, Charsets.UTF_8)
        var closes = 0
        var moves = 0
        val io = object : ReminderFileIo by NioReminderFileIo {
            override fun createStage(path: Path, permissions: Set<PosixFilePermission>): ReminderStageChannel {
                val channel = NioReminderFileIo.createStage(path, permissions)
                return object : ReminderStageChannel by channel {
                    override fun close() {
                        closes += 1
                        channel.close() // close the disposable handle; then inject uncertain return
                        throw java.io.IOException("controlled close exception")
                    }
                }
            }
            override fun atomicMove(stage: Path, canonical: Path) {
                moves += 1
                throw AssertionError("move is forbidden after uncertain close")
            }
        }
        val store = CountingStore(FileReminderStore(file, io))
        val session = ReminderSession.open { ReminderController(store) { "unused" } }
        assertEquals(ReminderActionResult.BLOCKED, session.dispatch(ReminderMutation.Edit("a", "Changed")))
        assertRecovery(session)
        assertWire(file, oldWire)
        assertWire(stage(file), "NWR3\na\tQ2hhbmdlZA==\t0\t2026-01-02T03:04\nb\tU2Vjb25k\t0\t-")
        assertEquals(1, closes)
        assertEquals(0, moves)
        assertEquals(ReminderActionResult.BLOCKED, session.dispatch(ReminderMutation.ClearTime("a")))
        assertEquals(1, store.saves)
        assertEquals(1, closes)
        assertEquals(0, moves)
    }

    /** Same acquisition policy used by ProcessReminderOwner, with a pure JVM presentation target. */
    private inner class TargetFixture {
        val store = RecordingStore(old)
        var factories = 0
        var generated = 0
        var refusals = 0
        val target = File("phase4-target-fixture/reminders-v1.txt").absoluteFile
        val different = File("phase4-other-target/reminders-v1.txt").absoluteFile
        val slot = ReminderOwnerSlot<ReminderSession>(onTargetConflict = {
            refusals += 1
            it.refuseTarget()
        }) { requested ->
            factories += 1
            ReminderSession.open {
                checkNotNull(requested)
                ReminderController(store) { "id-${++generated}" }
            }
        }
    }

    private fun assertTargetError(session: ReminderSession, expected: List<Reminder>) {
        val view = session.presentation()
        assertEquals(ReminderAccess.OWNER_TARGET_ERROR, view.access)
        assertEquals(false, view.writable)
        assertEquals(true, view.stale)
        assertEquals(false, view.ordinaryFailure)
        assertEquals(expected, view.reminders)
        assertEquals(false, session.writableNow())
        assertEquals(true, view.notice!!.contains("restart the app process"))
        assertEquals(true, view.notice!!.contains("may be stale"))
    }

    private fun assertLateCallbacksBlocked(session: ReminderSession) {
        for (action in refusalActions()) {
            var publication: ReminderPresentation? = null
            assertEquals(ReminderActionResult.BLOCKED, session.dispatchAndPresent(action) { publication = it })
            assertEquals(session.presentation(), publication)
        }
    }

    @Test
    fun P4_R01_01_unavailable_then_available_retains_sticky_startup_error() {
        val f = TargetFixture()
        val first = f.slot.acquire(null)
        assertStartupError(first)
        assertEquals(0, f.store.loads)
        // A later Activity sees an available directory. The old claim is not replaced.
        val second = f.slot.acquire(f.target)
        assertSame(first, second)
        assertStartupError(second)
        assertSame(first, f.slot.acquire(null))
        assertSame(first, f.slot.acquire(f.different))
        assertLateCallbacksBlocked(first)
        assertEquals(1, f.factories)
        assertEquals(2, f.refusals)
        assertEquals(0, f.store.loads)
        assertEquals(0, f.store.attempts)
        assertEquals(0, f.generated)
        assertEquals(old, f.store.canonical)
    }

    @Test
    fun P4_R01_02_healthy_then_unavailable_or_different_target_fences_all_clients() {
        for (unavailable in listOf(true, false)) {
            val f = TargetFixture()
            val first = f.slot.acquire(f.target)
            val second = f.slot.acquire(f.target)
            assertSame(first, second)
            assertEquals(ReminderActionResult.CHANGED, first.dispatch(ReminderMutation.Create("Third")))
            val committed = old + Reminder("id-1", "Third")
            assertReady(second.presentation(), committed)
            val late = { second.dispatch(ReminderMutation.Create("Must not write")) }
            val recreated = f.slot.acquire(if (unavailable) null else f.different)
            assertSame(first, recreated)
            assertTargetError(first, committed)
            assertTargetError(second, committed)
            assertTargetError(recreated, committed)
            assertEquals(ReminderActionResult.BLOCKED, late())
            assertLateCallbacksBlocked(first)
            assertLateCallbacksBlocked(recreated)
            // Returning to the original target does not restore writability.
            assertSame(first, f.slot.acquire(f.target))
            assertTargetError(first, committed)
            assertEquals(1, f.factories)
            assertEquals(1, f.refusals)
            assertEquals(1, f.store.loads)
            assertEquals(1, f.store.attempts)
            assertEquals(1, f.generated)
            assertEquals(committed, f.store.canonical)
        }
    }

    @Test
    fun P4_R01_03_domain_recovery_takes_precedence_after_target_conflict() {
        for (reason in PersistenceRecoveryReason.values()) {
            for (unavailable in listOf(true, false)) {
                val f = TargetFixture()
                val first = f.slot.acquire(f.target)
                val second = f.slot.acquire(f.target)
                f.store.saveFailure = PersistenceRecoveryRequiredException(reason, java.io.IOException("controlled uncertainty"))
                assertEquals(ReminderActionResult.BLOCKED, first.dispatch(ReminderMutation.Edit("a", "Changed")))
                val fenced = first.presentation()
                assertRecovery(first)
                f.store.saveFailure = null
                assertSame(first, f.slot.acquire(if (unavailable) null else f.different))
                assertEquals(fenced, second.presentation())
                assertSame(first, f.slot.acquire(f.target))
                assertRecovery(second)
                assertLateCallbacksBlocked(second)
                assertEquals(1, f.factories)
                assertEquals(1, f.refusals)
                assertEquals(1, f.store.loads)
                assertEquals(1, f.store.attempts)
                assertEquals(0, f.generated)
                assertEquals(old, f.store.canonical)
            }
        }
    }

    @Test
    fun P4_R01_04_failed_load_with_claimed_target_cannot_reopen_after_conflict() {
        val f = TargetFixture()
        f.store.loadFailure = java.io.IOException("controlled startup failure")
        val first = f.slot.acquire(f.target)
        assertStartupError(first)
        f.store.loadFailure = null
        assertSame(first, f.slot.acquire(null))
        assertSame(first, f.slot.acquire(f.different))
        assertSame(first, f.slot.acquire(f.target))
        assertStartupError(first)
        assertLateCallbacksBlocked(first)
        assertEquals(1, f.factories)
        assertEquals(2, f.refusals)
        assertEquals(1, f.store.loads)
        assertEquals(0, f.store.attempts)
        assertEquals(0, f.generated)
    }

    @Test
    fun P4_R01_05_fatal_construction_propagates_even_with_presentation_conflict_policy() {
        val fatal = AssertionError("controlled fatal initialization")
        var factories = 0
        var refusals = 0
        val slot = ReminderOwnerSlot<ReminderSession>(onTargetConflict = { refusals += 1; it.refuseTarget() }) { _ ->
            factories += 1
            ReminderSession.open { throw fatal }
        }
        val target = File("phase4-fatal-target/reminders-v1.txt").absoluteFile
        assertSame(fatal, assertThrows(AssertionError::class.java) { slot.acquire(target) })
        assertThrows(IllegalStateException::class.java) { slot.acquire(target) }
        assertThrows(IllegalStateException::class.java) { slot.acquire(null) }
        assertThrows(IllegalStateException::class.java) { slot.acquire(File("other/reminders-v1.txt")) }
        assertEquals(1, factories)
        assertEquals(0, refusals)
    }

    /** No sleeps or races: completion publishes child assertions/counters to the owner thread. */
    private fun onWrongThread(block: () -> Unit) {
        val task = java.util.concurrent.FutureTask<Unit> { block() }
        val worker = Thread(task, "phase4-wrong-thread-fixture")
        worker.isDaemon = true
        worker.start()
        task.get(5, java.util.concurrent.TimeUnit.SECONDS)
    }

    @Test
    fun P4_R02_01_wrong_thread_acquire_neither_claims_nor_invokes_target_policy() {
        val f = TargetFixture()
        onWrongThread {
            assertThrows(IllegalStateException::class.java) { f.slot.acquire(null) }
            assertThrows(IllegalStateException::class.java) { f.slot.acquire(f.target) }
        }
        assertEquals(0, f.factories)
        assertEquals(0, f.refusals)
        assertEquals(0, f.store.loads)
        val first = f.slot.acquire(f.target)
        onWrongThread {
            assertThrows(IllegalStateException::class.java) { f.slot.acquire(f.target) }
            assertThrows(IllegalStateException::class.java) { f.slot.acquire(null) }
            assertThrows(IllegalStateException::class.java) { f.slot.acquire(f.different) }
        }
        assertSame(first, f.slot.acquire(f.target))
        assertReady(first.presentation(), old)
        assertEquals(1, f.factories)
        assertEquals(0, f.refusals)
        assertEquals(1, f.store.loads)
        assertEquals(0, f.store.attempts)
        assertEquals(0, f.generated)
    }

    @Test
    fun P4_R02_02_wrong_thread_session_read_dispatch_and_refusal_do_not_touch_state() {
        val f = TargetFixture()
        val session = f.slot.acquire(f.target)
        val before = session.presentation()
        var publishes = 0
        onWrongThread {
            assertThrows(IllegalStateException::class.java) { session.presentation() }
            assertThrows(IllegalStateException::class.java) { session.writableNow() }
            assertThrows(IllegalStateException::class.java) { session.refuseTarget() }
            for (action in refusalActions()) {
                assertThrows(IllegalStateException::class.java) { session.dispatch(action) }
                assertThrows(IllegalStateException::class.java) {
                    session.dispatchAndPresent(action) { publishes += 1 }
                }
            }
        }
        assertEquals(0, publishes)
        assertEquals(before, session.presentation())
        assertEquals(1, f.store.loads)
        assertEquals(0, f.store.attempts)
        assertEquals(0, f.generated)
        assertEquals(ReminderActionResult.CHANGED, session.dispatch(ReminderMutation.Create("Third")))
        assertReady(session.presentation(), old + Reminder("id-1", "Third"))
        assertEquals(1, f.store.attempts)
        assertEquals(1, f.generated)
    }

    @Test
    fun P4_R02_03_reentrant_factory_requests_refuse_before_target_policy_or_second_factory() {
        val target = File("phase4-reentrant-target/reminders-v1.txt").absoluteFile
        val store = RecordingStore(old)
        var factories = 0
        var refusals = 0
        var generated = 0
        lateinit var slot: ReminderOwnerSlot<ReminderSession>
        slot = ReminderOwnerSlot(onTargetConflict = { refusals += 1; it.refuseTarget() }) { _ ->
            factories += 1
            assertThrows(IllegalStateException::class.java) { slot.acquire(target) }
            assertThrows(IllegalStateException::class.java) { slot.acquire(null) }
            assertThrows(IllegalStateException::class.java) { slot.acquire(File("other/reminders-v1.txt")) }
            assertEquals(1, factories)
            assertEquals(0, refusals)
            assertEquals(0, store.loads)
            ReminderSession.open { ReminderController(store) { "id-${++generated}" } }
        }
        val session = slot.acquire(target)
        assertSame(session, slot.acquire(target))
        assertReady(session.presentation(), old)
        assertEquals(1, factories)
        assertEquals(0, refusals)
        assertEquals(1, store.loads)
        assertEquals(0, store.attempts)
        assertEquals(0, generated)
    }

    @Test
    fun P4_R02_04_reentrant_dispatch_during_save_has_no_extra_action_and_retains_outer_result() {
        for (failOuter in listOf(false, true)) {
            var generated = 0
            var nested = 0
            lateinit var session: ReminderSession
            val store = object : ReminderStore {
                var loads = 0
                var saves = 0
                var canonical = old
                override fun load(): List<Reminder> { loads += 1; return canonical }
                override fun save(reminders: List<Reminder>) {
                    saves += 1
                    assertEquals(1, saves)
                    assertEquals(old, session.presentation().reminders)
                    assertEquals(false, session.writableNow())
                    for (action in refusalActions()) {
                        assertEquals(ReminderActionResult.BLOCKED, session.dispatch(action))
                        var nestedPublication: ReminderPresentation? = null
                        assertEquals(ReminderActionResult.BLOCKED, session.dispatchAndPresent(action) { nestedPublication = it })
                        assertEquals(old, nestedPublication!!.reminders)
                        nested += 1
                    }
                    assertEquals(1, generated)
                    if (failOuter) throw java.io.IOException("controlled outer precommit failure")
                    canonical = reminders.toList()
                }
            }
            session = ReminderSession.open { ReminderController(store) { "id-${++generated}" } }
            var published: ReminderPresentation? = null
            val result = session.dispatchAndPresent(ReminderMutation.Create("Third")) { published = it }
            val expected = if (failOuter) old else old + Reminder("id-1", "Third")
            assertEquals(if (failOuter) ReminderActionResult.ORDINARY_FAILURE else ReminderActionResult.CHANGED, result)
            assertReady(published!!, expected)
            assertEquals(failOuter, published!!.ordinaryFailure)
            assertEquals(expected, store.canonical)
            assertEquals(refusalActions().size, nested)
            assertEquals(1, store.loads)
            assertEquals(1, store.saves)
            assertEquals(1, generated)
            assertEquals(true, session.writableNow())
        }
    }

    @Test
    fun P4_R01_R02_10_reentrant_target_refusal_does_not_reclassify_acknowledged_outer_save() {
        val target = File("phase4-target-inflight/reminders-v1.txt").absoluteFile
        var factories = 0
        var refusals = 0
        var generated = 0
        lateinit var slot: ReminderOwnerSlot<ReminderSession>
        lateinit var session: ReminderSession
        val store = object : ReminderStore {
            var loads = 0
            var saves = 0
            var canonical = old
            override fun load(): List<Reminder> { loads += 1; return canonical }
            override fun save(reminders: List<Reminder>) {
                saves += 1
                assertEquals(1, saves)
                assertSame(session, slot.acquire(null))
                assertTargetError(session, old)
                assertEquals(ReminderActionResult.BLOCKED, session.dispatch(ReminderMutation.Create("Nested")))
                canonical = reminders.toList()
            }
        }
        slot = ReminderOwnerSlot(onTargetConflict = { refusals += 1; it.refuseTarget() }) { _ ->
            factories += 1
            ReminderSession.open { ReminderController(store) { "id-${++generated}" } }
        }
        session = slot.acquire(target)
        var publication: ReminderPresentation? = null
        assertEquals(ReminderActionResult.CHANGED, session.dispatchAndPresent(ReminderMutation.Create("Third")) { publication = it })
        val committed = old + Reminder("id-1", "Third")
        assertEquals(committed, store.canonical)
        assertEquals(session.presentation(), publication)
        assertTargetError(session, committed)
        assertSame(session, slot.acquire(target))
        assertLateCallbacksBlocked(session)
        assertEquals(1, factories)
        assertEquals(1, refusals)
        assertEquals(1, store.loads)
        assertEquals(1, store.saves)
        assertEquals(1, generated)
    }
}
