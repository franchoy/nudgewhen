package io.github.franchoy.nudgewhen.data

import io.github.franchoy.nudgewhen.domain.Reminder
import io.github.franchoy.nudgewhen.domain.ReminderController
import io.github.franchoy.nudgewhen.domain.ReminderStore
import org.junit.After
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.io.File
import java.nio.file.Files
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.time.format.ResolverStyle
import java.util.Base64

class FileReminderStoreTest {

    private lateinit var tempDir: File

    @Before
    fun setUp() {
        tempDir = Files.createTempDirectory("nwr-store-").toFile()
    }

    @After
    fun tearDown() {
        deleteRecursively(tempDir)
    }

    private fun deleteRecursively(file: File) {
        if (!file.exists()) return
        if (file.isDirectory) {
            file.listFiles()?.forEach { deleteRecursively(it) }
        }
        file.delete()
    }

    private fun target(): File = File(tempDir, "reminders.nwr")

    private fun newStore(): FileReminderStore = FileReminderStore(target())

    // ----------------------------------------------------------------
    // Missing file / header-only / round-trip
    // ----------------------------------------------------------------

    @Test
    fun P3_01_missing_file_load_returns_empty_list() {
        assertFalse(target().exists())
        assertEquals(emptyList<Reminder>(), newStore().load())
    }

    @Test
    fun P3_02_NWR1_header_only_file_load_returns_empty_list() {
        val file = target()
        file.writeText("NWR1")
        assertEquals(emptyList<Reminder>(), newStore().load())
    }

    @Test
    fun P3_02b_NWR2_header_only_file_load_returns_empty_list() {
        val file = target()
        file.writeText("NWR2")
        assertEquals(emptyList<Reminder>(), newStore().load())
    }

    @Test
    fun P3_03_save_empty_list_writes_exact_NWR3_header_without_trailing_LF() {
        val store = newStore()
        store.save(emptyList())
        val bytes = target().readBytes()
        assertArrayEquals("NWR3".toByteArray(Charsets.UTF_8), bytes)
        val text = target().readText(Charsets.UTF_8)
        assertEquals("NWR3", text)
        assertFalse(text.endsWith("\n"))
    }

    @Test
    fun P3_04_one_reminder_writes_NWR3_LF_wire_format_with_padding_done_zero_absent_time_and_round_trips() {
        val store = newStore()
        val reminder = Reminder("id-1", "Hello")
        store.save(listOf(reminder))

        val text = target().readText(Charsets.UTF_8)
        assertEquals("NWR3\nid-1\tSGVsbG8=\t0\t-", text)

        val firstRecord = text.substringAfter('\n')
        val tabs = firstRecord.count { it == '\t' }
        assertEquals(3, tabs)
        val fields = firstRecord.split("\t")
        assertEquals(4, fields.size)
        assertEquals("id-1", fields[0])
        val encodedSegment = fields[1]
        assertTrue("expected Base64URL padding", encodedSegment.contains('='))
        val doneSegment = fields[2]
        assertEquals("0", doneSegment)
        val timeSegment = fields[3]
        assertEquals("-", timeSegment)

        assertEquals(listOf(reminder), newStore().load())
    }

    @Test
    fun P3_05_multiple_reminders_round_trip_in_exact_input_order_with_default_done_false() {
        val store = newStore()
        val reminders = listOf(
            Reminder("a", "first"),
            Reminder("b", "second"),
            Reminder("c", "third"),
            Reminder("d", "fourth"),
        )
        store.save(reminders)
        assertEquals(reminders, newStore().load())
    }

    @Test
    fun P3_06_id_with_ordinary_spaces_round_trips_unchanged_and_is_not_trimmed() {
        val store = newStore()
        val reminder = Reminder("  spaced id  ", "content")
        store.save(listOf(reminder))
        assertEquals(listOf(reminder), newStore().load())
    }

    @Test
    fun P3_07_arbitrary_unicode_reminder_text_round_trips_exactly() {
        val store = newStore()
        val unicodeText = "Héllo 👋 世界 — Ω∞"
        val reminder = Reminder("u-1", unicodeText)
        store.save(listOf(reminder))
        assertEquals(listOf(reminder), newStore().load())
    }

    @Test
    fun P3_08_reminder_text_with_TAB_CR_LF_round_trips_exactly_via_Base64URL_in_NWR3() {
        val store = newStore()
        val trickyText = "line1\tcol\nline2\rcol2"
        val reminder = Reminder("tricky", trickyText)
        store.save(listOf(reminder))

        val text = target().readText(Charsets.UTF_8)
        val lines = text.split("\n")
        assertEquals(2, lines.size)
        assertEquals("NWR3", lines[0])
        val record = lines[1]
        assertEquals(3, record.count { it == '\t' })
        val firstTab = record.indexOf('\t')
        val secondTab = record.indexOf('\t', firstTab + 1)
        val thirdTab = record.indexOf('\t', secondTab + 1)
        assertTrue(secondTab > firstTab)
        assertTrue(thirdTab > secondTab)
        val encoded = record.substring(firstTab + 1, secondTab)
        val doneLiteral = record.substring(secondTab + 1, thirdTab)
        val timeLiteral = record.substring(thirdTab + 1)
        assertEquals("0", doneLiteral)
        assertEquals("-", timeLiteral)
        assertNotEquals('=', encoded[0])
        assertFalse("TAB must not appear in encoded form", encoded.contains('\t'))
        assertFalse("CR must not appear in encoded form", encoded.contains('\r'))
        assertFalse("LF must not appear in encoded form", encoded.contains('\n'))

        assertEquals(listOf(reminder), newStore().load())
    }

    @Test
    fun P3_09_new_instance_restores_previously_saved_list() {
        val storeA = newStore()
        val reminders = listOf(
            Reminder("alpha", "one"),
            Reminder("beta", "two"),
        )
        storeA.save(reminders)

        val storeB = newStore()
        assertEquals(reminders, storeB.load())
    }

    @Test
    fun P3_10_real_controller_with_real_store_remove_persists_remaining_in_order() {
        val storeA = newStore()
        val idSequence = ArrayList<String>()
        var counter = 0
        val controllerA = ReminderController(
            storeA,
            idGenerator = {
                counter += 1
                val id = "gen-$counter"
                idSequence.add(id)
                id
            },
        )
        controllerA.create("first")
        controllerA.create("second")
        controllerA.create("third")
        val removedId = idSequence[1]
        controllerA.remove(removedId)

        val storeB = newStore()
        val controllerB = ReminderController(storeB) { "unused" }
        val remaining = controllerB.reminders
        assertEquals(listOf(idSequence[0], idSequence[2]), remaining.map { it.id })
        assertEquals(listOf("first", "third"), remaining.map { it.text })
    }

    // ----------------------------------------------------------------
    // Load-time error cases (NWR1 path)
    // ----------------------------------------------------------------

    @Test
    fun P3_11_existing_empty_file_rejected_with_IllegalStateException() {
        val file = target()
        file.writeBytes(ByteArray(0))
        assertThrows(IllegalStateException::class.java) { newStore().load() }
    }

    @Test
    fun P3_12_wrong_header_rejected_with_IllegalStateException() {
        val file = target()
        file.writeText("WRONG\nid-1\tSGVsbG8=\t0")
        assertThrows(IllegalStateException::class.java) { newStore().load() }
    }

    @Test
    fun P3_12b_unsupported_header_NWR4_rejected_with_IllegalStateException() {
        val file = target()
        file.writeText("NWR4\nid-1\tSGVsbG8=\t0\t-")
        assertThrows(IllegalStateException::class.java) { newStore().load() }
    }

    @Test
    fun P3_13_blank_reminder_record_rejected_with_IllegalStateException() {
        val file = target()
        file.parentFile?.mkdirs()
        file.writeBytes(
            ("NWR1\nid-1\tSGVsbG8=\n\nid-2\tV29ybGQ=").toByteArray(Charsets.UTF_8),
        )
        assertThrows(IllegalStateException::class.java) { newStore().load() }
    }

    @Test
    fun P3_14_record_without_TAB_rejected_with_IllegalStateException() {
        val file = target()
        file.writeText("NWR1\nnot-a-record")
        assertThrows(IllegalStateException::class.java) { newStore().load() }
    }

    @Test
    fun P3_15_multiple_TAB_separators_attempted_TAB_id_rejected_with_IllegalStateException() {
        val file = target()
        file.writeText("NWR1\nbad\tid\thidden")
        assertThrows(IllegalStateException::class.java) { newStore().load() }
    }

    @Test
    fun P3_16_empty_loaded_id_rejected_with_IllegalStateException() {
        val file = target()
        file.writeText("NWR1\n\tSGVsbG8=")
        assertThrows(IllegalStateException::class.java) { newStore().load() }
    }

    @Test
    fun P3_17_loaded_id_containing_CR_rejected_with_IllegalStateException() {
        val file = target()
        val bytes = "NWR1\nbad\rid\tSGVsbG8=".toByteArray(Charsets.UTF_8)
        file.writeBytes(bytes)
        assertThrows(IllegalStateException::class.java) { newStore().load() }
    }

    @Test
    fun P3_18_raw_LF_attempted_id_rejected_as_malformed_multiline_record() {
        val file = target()
        file.writeText("NWR1\nbad\nid\tSGVsbG8=")
        assertThrows(IllegalStateException::class.java) { newStore().load() }
    }

    @Test
    fun P3_19_invalid_Base64URL_rejected_with_IllegalStateException() {
        val file = target()
        file.writeText("NWR1\nid-1\t!!!notbase64!!!")
        assertThrows(IllegalStateException::class.java) { newStore().load() }
    }

    @Test
    fun P3_20_Base64URL_decoding_to_invalid_UTF8_rejected_with_IllegalStateException() {
        val file = target()
        file.writeText("NWR1\nid-1\t_w==")
        assertThrows(IllegalStateException::class.java) { newStore().load() }
    }

    @Test
    fun P3_21_duplicate_loaded_ids_rejected_with_IllegalStateException() {
        val file = target()
        file.writeText("NWR1\nsame\taGVsbG8=\nsame\tZ29vZGJ5ZQ==")
        assertThrows(IllegalStateException::class.java) { newStore().load() }
    }

    @Test
    fun P3_22_valid_followed_by_malformed_rejects_complete_load_no_partial_result() {
        val file = target()
        file.writeText("NWR1\nvalid-id\tSGVsbG8=\nnot-a-record")
        val store = newStore()
        assertThrows(IllegalStateException::class.java) { store.load() }
    }

    @Test
    fun P3_23_trailing_LF_blank_final_record_rejected_with_IllegalStateException() {
        val file = target()
        file.writeText("NWR1\nid-1\tSGVsbG8=\n")
        assertThrows(IllegalStateException::class.java) { newStore().load() }
    }

    // ----------------------------------------------------------------
    // Save-time validation
    // ----------------------------------------------------------------

    @Test
    fun P3_24_save_rejects_empty_id_with_IllegalArgumentException() {
        val store = newStore()
        assertThrows(IllegalArgumentException::class.java) {
            store.save(listOf(Reminder("", "text")))
        }
    }

    @Test
    fun P3_25_save_rejects_TAB_containing_id_with_IllegalArgumentException() {
        val store = newStore()
        assertThrows(IllegalArgumentException::class.java) {
            store.save(listOf(Reminder("a\tb", "text")))
        }
    }

    @Test
    fun P3_26_save_rejects_CR_containing_id_with_IllegalArgumentException() {
        val store = newStore()
        assertThrows(IllegalArgumentException::class.java) {
            store.save(listOf(Reminder("a\rb", "text")))
        }
    }

    @Test
    fun P3_27_save_rejects_LF_containing_id_with_IllegalArgumentException() {
        val store = newStore()
        assertThrows(IllegalArgumentException::class.java) {
            store.save(listOf(Reminder("a\nb", "text")))
        }
    }

    @Test
    fun P3_28_save_rejects_duplicate_ids_with_IllegalArgumentException() {
        val store = newStore()
        assertThrows(IllegalArgumentException::class.java) {
            store.save(
                listOf(
                    Reminder("dup", "first"),
                    Reminder("dup", "second"),
                ),
            )
        }
    }

    @Test
    fun P3_29_save_validates_complete_list_before_writing_invalid_later_id_preserves_existing_file() {
        val store = newStore()
        val valid = listOf(
            Reminder("a", "alpha"),
            Reminder("b", "beta"),
        )
        store.save(valid)

        val beforeBytes = target().readBytes()
        val beforeText = target().readText(Charsets.UTF_8)

        val invalid = listOf(
            Reminder("a", "alpha"),
            Reminder("bad\tid", "bogus"),
        )
        assertThrows(IllegalArgumentException::class.java) {
            store.save(invalid)
        }

        val afterBytes = target().readBytes()
        assertArrayEquals(beforeBytes, afterBytes)
        assertEquals(beforeText, target().readText(Charsets.UTF_8))
    }

    // ----------------------------------------------------------------
    // Edit semantics with default done = false
    // ----------------------------------------------------------------

    @Test
    fun P3E_01_edit_persists_changed_text_across_reload() {
        val store = newStore()
        store.save(listOf(Reminder("edit-1", "original")))
        val controller = ReminderController(store) { "unused" }

        assertTrue(controller.edit("edit-1", "changed"))

        val reloaded = newStore().load()
        assertEquals(1, reloaded.size)
        assertEquals("edit-1", reloaded[0].id)
        assertEquals("changed", reloaded[0].text)
    }

    @Test
    fun P3E_02_edit_preserves_reminder_id_after_reload() {
        val store = newStore()
        store.save(
            listOf(
                Reminder("a", "first"),
                Reminder("b", "second"),
                Reminder("c", "third"),
            ),
        )
        val controller = ReminderController(store) { "unused" }

        assertTrue(controller.edit("b", "edited-second"))

        val reloaded = newStore().load()
        assertEquals(listOf("a", "b", "c"), reloaded.map { it.id })
        val edited = reloaded.first { it.text == "edited-second" }
        assertEquals("b", edited.id)
    }

    @Test
    fun P3E_03_edit_preserves_reminder_index_after_reload() {
        val store = newStore()
        store.save(
            listOf(
                Reminder("a", "first"),
                Reminder("b", "second"),
                Reminder("c", "third"),
            ),
        )
        val controller = ReminderController(store) { "unused" }

        assertTrue(controller.edit("b", "edited-second"))

        val reloaded = newStore().load()
        assertEquals(3, reloaded.size)
        assertEquals(1, reloaded.indexOfFirst { it.id == "b" })
    }

    @Test
    fun P3E_04_edit_leaves_neighbors_order_and_unrelated_content_unchanged() {
        val store = newStore()
        store.save(
            listOf(
                Reminder("a", "first"),
                Reminder("b", "second"),
                Reminder("c", "third"),
                Reminder("d", "fourth"),
            ),
        )
        val controller = ReminderController(store) { "unused" }

        assertTrue(controller.edit("b", "edited-second"))

        val reloaded = newStore().load()
        assertEquals(
            listOf(
                Reminder("a", "first"),
                Reminder("b", "edited-second"),
                Reminder("c", "third"),
                Reminder("d", "fourth"),
            ),
            reloaded,
        )
    }

    @Test
    fun P3E_05_new_controller_with_new_store_restores_edited_text() {
        val storeA = newStore()
        storeA.save(listOf(Reminder("restore-id", "before")))
        val controllerA = ReminderController(storeA) { "unused" }

        assertTrue(controllerA.edit("restore-id", "after"))

        val storeB = newStore()
        val controllerB = ReminderController(storeB) { "unused" }
        assertEquals(
            listOf(Reminder("restore-id", "after")),
            controllerB.reminders,
        )
    }

    // ----------------------------------------------------------------
    // Revised: NWR1 load → save → NWR3 lazy migration
    // ----------------------------------------------------------------

    @Test
    fun P3E_06_NWR1_load_edit_save_migrates_file_to_NWR3_and_reloads_with_default_done_false() {
        val file = target()
        file.writeText("NWR1\nfirst-id\tZmlyc3Q=\nsecond-id\tc2Vjb25k")

        val store = newStore()
        val controller = ReminderController(store) { "unused" }
        assertEquals(
            listOf(
                Reminder("first-id", "first"),
                Reminder("second-id", "second"),
            ),
            controller.reminders,
        )

        assertTrue(controller.edit("first-id", "edited-first"))

        val text = target().readText(Charsets.UTF_8)
        assertEquals("NWR3", text.substringBefore('\n'))
        val lines = text.split("\n")
        assertEquals(3, lines.size)
        assertFalse(text.endsWith("\n"))

        val reloaded = newStore().load()
        assertEquals(
            listOf(
                Reminder("first-id", "edited-first"),
                Reminder("second-id", "second"),
            ),
            reloaded,
        )
    }

    @Test
    fun P3E_07_NWR1_first_save_migrates_header_to_NWR3() {
        val file = target()
        file.writeText("NWR1\nheader-id\tYmVmb3Jl")

        val store = newStore()
        val controller = ReminderController(store) { "unused" }

        assertTrue(controller.edit("header-id", "after"))

        val text = target().readText(Charsets.UTF_8)
        assertEquals("NWR3", text.substringBefore('\n'))
    }

    @Test
    fun P3E_08_record_grammar_is_NWR3_three_TABs_with_done_literal_and_absent_time_after_save() {
        val file = target()
        file.writeText("NWR1\ngrammar-a\tYWxwaGE=\ngrammar-b\tYmV0YQ==")

        val store = newStore()
        val controller = ReminderController(store) { "unused" }

        assertTrue(controller.edit("grammar-a", "alpha-edited"))

        val text = target().readText(Charsets.UTF_8)
        val lines = text.split("\n")
        assertEquals("NWR3", lines[0])
        assertEquals(3, lines.size)
        assertFalse(text.endsWith("\n"))

        val expectedById = mapOf(
            "grammar-a" to "alpha-edited",
            "grammar-b" to "beta",
        )

        for (i in 1..2) {
            val record = lines[i]
            assertEquals(3, record.count { it == '\t' })
            val firstTab = record.indexOf('\t')
            val secondTab = record.indexOf('\t', firstTab + 1)
            val thirdTab = record.indexOf('\t', secondTab + 1)
            assertTrue(secondTab > firstTab)
            assertTrue(thirdTab > secondTab)
            val id = record.substring(0, firstTab)
            val encoded = record.substring(firstTab + 1, secondTab)
            val doneLiteral = record.substring(secondTab + 1, thirdTab)
            val timeLiteral = record.substring(thirdTab + 1)
            assertEquals("0", doneLiteral)
            assertEquals("-", timeLiteral)
            assertTrue("unexpected id: $id", expectedById.containsKey(id))
            assertFalse("TAB must not appear in encoded form", encoded.contains('\t'))
            assertFalse("CR must not appear in encoded form", encoded.contains('\r'))
            assertFalse("LF must not appear in encoded form", encoded.contains('\n'))
            val decodedBytes = Base64.getUrlDecoder().decode(encoded)
            val decodedText = decodedBytes.toString(Charsets.UTF_8)
            assertEquals(expectedById[id], decodedText)
        }
    }

    @Test
    fun P3E_10_NWR1_edit_save_migrates_to_NWR3_records_with_done_literal_zero_and_absent_time() {
        val file = target()
        file.writeText("NWR1\nmig-id1\tZmlyc3Q=\nmig-id2\tc2Vjb25k")

        val store = newStore()
        val controller = ReminderController(store) { "unused" }
        assertEquals(
            listOf(
                Reminder("mig-id1", "first"),
                Reminder("mig-id2", "second"),
            ),
            controller.reminders,
        )

        assertTrue(controller.edit("mig-id1", "edited-first"))

        val text = target().readText(Charsets.UTF_8)
        val lines = text.split("\n")
        assertEquals("NWR3", lines[0])
        assertEquals(3, lines.size)
        assertFalse(text.endsWith("\n"))

        for (i in 1..2) {
            val record = lines[i]
            assertEquals(3, record.count { it == '\t' })
            val firstTab = record.indexOf('\t')
            val secondTab = record.indexOf('\t', firstTab + 1)
            val thirdTab = record.indexOf('\t', secondTab + 1)
            assertTrue(firstTab > 0)
            assertTrue(secondTab > firstTab)
            assertTrue(thirdTab > secondTab)
            val encoded = record.substring(firstTab + 1, secondTab)
            val doneLiteral = record.substring(secondTab + 1, thirdTab)
            val timeLiteral = record.substring(thirdTab + 1)
            assertEquals("0", doneLiteral)
            assertEquals("-", timeLiteral)
            assertFalse(encoded.contains('\t'))
            assertFalse(encoded.contains('\r'))
            assertFalse(encoded.contains('\n'))
            // Must decode as valid Base64URL + UTF-8
            Base64.getUrlDecoder().decode(encoded)
        }

        val reloaded = newStore().load()
        assertEquals(
            listOf(
                Reminder("mig-id1", "edited-first"),
                Reminder("mig-id2", "second"),
            ),
            reloaded,
        )
    }

    @Test
    fun P3E_09_unicode_edited_text_round_trips_exactly() {
        val store = newStore()
        store.save(listOf(Reminder("unicode-edit", "before")))
        val controller = ReminderController(store) { "unused" }
        val unicodeText = "Héllo 👋 世界 — Ω∞ café 🌟"

        assertTrue(controller.edit("unicode-edit", unicodeText))

        val reloaded = newStore().load()
        assertEquals(1, reloaded.size)
        assertEquals("unicode-edit", reloaded[0].id)
        assertEquals(unicodeText, reloaded[0].text)
    }

    // ----------------------------------------------------------------
    // NWR2/NWR3 done-field round-trip and parser rejection
    // ----------------------------------------------------------------

    @Test
    fun P3NWR2_01_NWR3_write_emits_true_done_record_with_absent_time() {
        val store = newStore()
        val reminder = Reminder("id-1", "Hello", done = true)
        store.save(listOf(reminder))

        val text = target().readText(Charsets.UTF_8)
        assertEquals("NWR3\nid-1\tSGVsbG8=\t1\t-", text)

        assertEquals(listOf(reminder), newStore().load())
    }

    @Test
    fun P3NWR2_02_mixed_false_true_NWR3_write_round_trip_preserves_exact_input_order() {
        val store = newStore()
        val reminders = listOf(
            Reminder("a", "Hello", done = false),
            Reminder("b", "World", done = true),
            Reminder("c", "first", done = false),
            Reminder("d", "second", done = true),
        )
        store.save(reminders)

        val text = target().readText(Charsets.UTF_8)
        assertEquals(
            "NWR3\na\tSGVsbG8=\t0\t-\nb\tV29ybGQ=\t1\t-\nc\tZmlyc3Q=\t0\t-\nd\tc2Vjb25k\t1\t-",
            text,
        )

        val reloaded = newStore().load()
        assertEquals(reminders, reloaded)
    }

    @Test
    fun P3NWR2_03_legacy_NWR1_load_assigns_done_false_to_every_reminder() {
        val file = target()
        file.writeText("NWR1\nfirst-id\tZmlyc3Q=\nsecond-id\tc2Vjb25k")

        val loaded = newStore().load()
        assertEquals(
            listOf(
                Reminder("first-id", "first", done = false),
                Reminder("second-id", "second", done = false),
            ),
            loaded,
        )
    }

    @Test
    fun P3NWR2_04_NWR1_load_only_does_not_rewrite_file_bytes() {
        val file = target()
        file.writeText("NWR1\nfirst-id\tZmlyc3Q=\nsecond-id\tc2Vjb25k")
        val beforeBytes = file.readBytes()

        val loaded = newStore().load()
        assertEquals(2, loaded.size)

        val afterBytes = file.readBytes()
        assertArrayEquals(beforeBytes, afterBytes)
        assertEquals("NWR1", file.readText(Charsets.UTF_8).substringBefore('\n'))
    }

    @Test
    fun P3NWR2_05_NWR1_setDone_false_to_true_migrates_to_NWR3_with_done_true_on_reload() {
        val file = target()
        file.writeText("NWR1\nx\tWQ==\ny\tWQ==")

        val store = newStore()
        val controller = ReminderController(store) { "unused" }
        assertEquals(
            listOf(
                Reminder("x", "Y", done = false),
                Reminder("y", "Y", done = false),
            ),
            controller.reminders,
        )

        assertTrue(controller.setDone("x", true))

        val text = target().readText(Charsets.UTF_8)
        assertEquals("NWR3", text.substringBefore('\n'))

        val storeB = newStore()
        val controllerB = ReminderController(storeB) { "unused" }
        val reloaded = controllerB.reminders
        assertEquals(2, reloaded.size)
        assertEquals(0, reloaded.indexOfFirst { it.id == "x" })
        assertEquals(1, reloaded.indexOfFirst { it.id == "y" })
        assertEquals("Y", reloaded[0].text)
        assertEquals("Y", reloaded[1].text)
        assertEquals(
            listOf(
                Reminder("x", "Y", done = true),
                Reminder("y", "Y", done = false),
            ),
            reloaded,
        )
    }

    @Test
    fun P3NWR2_06_persisted_NWR2_true_to_false_round_trip_real_controller_reload() {
        val file = target()
        file.writeText("NWR2\na\tSGVsbG8=\t1\nb\tV29ybGQ=\t0")

        val reminders = listOf(
            Reminder("a", "Hello", done = true),
            Reminder("b", "World", done = false),
        )

        val controller = ReminderController(newStore()) { "unused" }
        val loaded = controller.reminders
        assertEquals(reminders, loaded)

        assertTrue(controller.setDone("a", false))

        val reloadedController = ReminderController(newStore()) { "unused" }
        assertEquals(
            listOf(
                Reminder("a", "Hello", done = false),
                Reminder("b", "World", done = false),
            ),
            reloadedController.reminders,
        )
    }

    @Test
    fun P3NWR2_07_edit_persisted_NWR2_done_true_changes_text_but_done_remains_true() {
        val file = target()
        file.writeText("NWR2\nedit-true\tYmVmb3Jl\t1")

        val controller = ReminderController(newStore()) { "unused" }
        assertEquals(
            listOf(Reminder("edit-true", "before", done = true)),
            controller.reminders,
        )

        assertTrue(controller.edit("edit-true", "after"))

        val reloadedController = ReminderController(newStore()) { "unused" }
        assertEquals(
            listOf(Reminder("edit-true", "after", done = true)),
            reloadedController.reminders,
        )
    }

    @Test
    fun P3NWR2_08_NWR1_changed_edit_migrates_file_to_NWR3_with_correct_records() {
        val file = target()
        file.writeText("NWR1\nmig-id1\tZmlyc3Q=\nmig-id2\tc2Vjb25k")

        val store = newStore()
        val controller = ReminderController(store) { "unused" }
        assertTrue(controller.edit("mig-id1", "edited-first"))

        val text = target().readText(Charsets.UTF_8)
        assertEquals("NWR3", text.substringBefore('\n'))
        assertEquals(
            "NWR3\nmig-id1\tZWRpdGVkLWZpcnN0\t0\t-\nmig-id2\tc2Vjb25k\t0\t-",
            text,
        )

        val reloadedController = ReminderController(newStore()) { "unused" }
        assertEquals(
            listOf(
                Reminder("mig-id1", "edited-first"),
                Reminder("mig-id2", "second"),
            ),
            reloadedController.reminders,
        )
    }

    @Test
    fun P3NWR2_09_NWR1_create_migrates_file_to_NWR3_with_normal_idGenerator_use() {
        val file = target()
        file.writeText("NWR1\nexisting-id\tZXhpc3Rpbmc=")

        val store = newStore()
        val generatedIds = ArrayList<String>()
        var counter = 0
        val controller = ReminderController(
            store,
            idGenerator = {
                counter += 1
                val id = "gen-$counter"
                generatedIds.add(id)
                id
            },
        )

        controller.create("new-text")

        val text = target().readText(Charsets.UTF_8)
        assertEquals("NWR3", text.substringBefore('\n'))
        assertEquals(3, text.split("\n").size)
        assertFalse(text.endsWith("\n"))

        val reloadedController = ReminderController(newStore()) { "unused" }
        assertEquals(2, reloadedController.reminders.size)
        assertEquals("existing-id", reloadedController.reminders[0].id)
        assertEquals("existing", reloadedController.reminders[0].text)
        assertEquals(generatedIds[0], reloadedController.reminders[1].id)
        assertEquals("new-text", reloadedController.reminders[1].text)
    }

    @Test
    fun P3NWR2_10_NWR1_remove_migrates_file_to_NWR3() {
        val file = target()
        file.writeText("NWR1\nkeep-id\tZmlyc3Q=\nremove-id\tc2Vjb25k\nextra-id\tdGhpcmQ=")

        val store = newStore()
        val controller = ReminderController(store) { "unused" }
        controller.remove("remove-id")

        val text = target().readText(Charsets.UTF_8)
        assertEquals("NWR3", text.substringBefore('\n'))
        assertEquals(
            "NWR3\nkeep-id\tZmlyc3Q=\t0\t-\nextra-id\tdGhpcmQ=\t0\t-",
            text,
        )

        val reloadedController = ReminderController(newStore()) { "unused" }
        assertEquals(
            listOf(
                Reminder("keep-id", "first"),
                Reminder("extra-id", "third"),
            ),
            reloadedController.reminders,
        )
    }

    @Test
    fun P3NWR2_11_NWR1_same_state_setDone_returns_true_and_does_not_change_file_bytes() {
        val file = target()
        file.writeText("NWR1\nx\tWQ==")
        val beforeBytes = file.readBytes()

        val controller = ReminderController(newStore()) { "unused" }
        assertEquals(
            listOf(Reminder("x", "Y", done = false)),
            controller.reminders,
        )

        assertTrue(controller.setDone("x", false))

        val afterBytes = file.readBytes()
        assertArrayEquals(beforeBytes, afterBytes)
        assertEquals("NWR1", file.readText(Charsets.UTF_8).substringBefore('\n'))
    }

    @Test
    fun P3NWR2_12_NWR1_normalized_identical_edit_returns_true_and_does_not_change_file_bytes() {
        val file = target()
        file.writeText("NWR1\nx\tWQ==")
        val beforeBytes = file.readBytes()

        val controller = ReminderController(newStore()) { "unused" }
        assertEquals(
            listOf(Reminder("x", "Y", done = false)),
            controller.reminders,
        )

        assertTrue(controller.edit("x", "Y"))

        val afterBytes = file.readBytes()
        assertArrayEquals(beforeBytes, afterBytes)
        assertEquals("NWR1", file.readText(Charsets.UTF_8).substringBefore('\n'))
    }

    // ----------------------------------------------------------------
    // NWR2 parser rejections
    // ----------------------------------------------------------------

    @Test
    fun P3NWR2_REJECTS_a_invalid_done_literal_rejected_with_IllegalStateException() {
        val file = target()
        file.writeText("NWR2\nid-1\tSGVsbG8=\tX")
        assertThrows(IllegalStateException::class.java) { newStore().load() }
    }

    @Test
    fun P3NWR2_REJECTS_b_missing_done_field_rejected_with_IllegalStateException() {
        val file = target()
        file.writeText("NWR2\nid-1\tSGVsbG8=")
        assertThrows(IllegalStateException::class.java) { newStore().load() }
    }

    @Test
    fun P3NWR2_REJECTS_c_extra_field_extra_TAB_rejected_with_IllegalStateException() {
        val file = target()
        file.writeText("NWR2\nid-1\tSGVsbG8=\t1\textra")
        assertThrows(IllegalStateException::class.java) { newStore().load() }
    }

    @Test
    fun P3NWR2_REJECTS_d_invalid_Base64URL_rejected_with_IllegalStateException() {
        val file = target()
        file.writeText("NWR2\nid-1\t!!!notbase64!!!\t1")
        assertThrows(IllegalStateException::class.java) { newStore().load() }
    }

    @Test
    fun P3NWR2_REJECTS_e_decoded_invalid_UTF8_rejected_with_IllegalStateException() {
        val file = target()
        file.writeText("NWR2\nid-1\t_w==\t1")
        assertThrows(IllegalStateException::class.java) { newStore().load() }
    }

    @Test
    fun P3NWR2_REJECTS_f_duplicate_ids_rejected_with_IllegalStateException() {
        val file = target()
        file.writeText("NWR2\nsame\taGVsbG8=\t1\nsame\tZ29vZGJ5ZQ==\t0")
        assertThrows(IllegalStateException::class.java) { newStore().load() }
    }

    @Test
    fun P3NWR2_REJECTS_g_blank_record_rejected_with_IllegalStateException() {
        val file = target()
        file.writeText("NWR2\nid-1\tSGVsbG8=\t1\n\nid-2\tV29ybGQ=\t0")
        assertThrows(IllegalStateException::class.java) { newStore().load() }
    }

    @Test
    fun P3NWR2_REJECTS_h_trailing_LF_rejected_with_IllegalStateException() {
        val file = target()
        file.writeText("NWR2\nid-1\tSGVsbG8=\t1\n")
        assertThrows(IllegalStateException::class.java) { newStore().load() }
    }

    // ----------------------------------------------------------------
    // NWR3 initial proof
    // ----------------------------------------------------------------

    @Test
    fun P3NWR3_A01_NWR3_header_only_file_loads_empty_list() {
        val file = target()
        file.writeText("NWR3")
        assertEquals(emptyList<Reminder>(), newStore().load())
    }

    @Test
    fun P3NWR3_A02_explicit_NWR3_fixture_loads_present_and_absent_times_with_both_done_states() {
        val file = target()
        file.writeText(
            "NWR3\nt-1\tSGVsbG8=\t1\t2024-01-02T03:04\nt-2\tV29ybGQ=\t0\t-",
        )

        val loaded = newStore().load()
        assertEquals(2, loaded.size)
        assertEquals("t-1", loaded[0].id)
        assertEquals("Hello", loaded[0].text)
        assertTrue(loaded[0].done)
        assertEquals(java.time.LocalDateTime.of(2024, 1, 2, 3, 4), loaded[0].time)
        assertEquals("t-2", loaded[1].id)
        assertEquals("World", loaded[1].text)
        assertFalse(loaded[1].done)
        assertEquals(null, loaded[1].time)
    }

    @Test
    fun P3NWR3_A03_explicit_NWR2_fixture_loads_stored_done_values_with_null_time_without_rewriting_bytes() {
        val file = target()
        file.writeText("NWR2\nn-1\tSGVsbG8=\t1\nn-2\tV29ybGQ=\t0")
        val beforeBytes = file.readBytes()

        val loaded = newStore().load()
        assertEquals(2, loaded.size)
        assertEquals("n-1", loaded[0].id)
        assertTrue(loaded[0].done)
        assertEquals(null, loaded[0].time)
        assertEquals("n-2", loaded[1].id)
        assertFalse(loaded[1].done)
        assertEquals(null, loaded[1].time)

        assertArrayEquals(beforeBytes, file.readBytes())
        assertEquals("NWR2", file.readText(Charsets.UTF_8).substringBefore('\n'))
    }

    @Test
    fun P3NWR3_A04_NWR2_setTime_null_noop_preserves_original_file_bytes_and_header() {
        val file = target()
        file.writeText("NWR2\nn-1\tSGVsbG8=\t1\nn-2\tV29ybGQ=\t0")
        val beforeBytes = file.readBytes()

        val controller = ReminderController(newStore()) { "unused" }
        assertEquals(2, controller.reminders.size)

        assertTrue(controller.setTime("n-1", null))

        assertArrayEquals(beforeBytes, file.readBytes())
        assertEquals("NWR2", file.readText(Charsets.UTF_8).substringBefore('\n'))
    }

    @Test
    fun P3NWR3_A05_NWR1_setTime_null_noop_preserves_original_file_bytes_and_header() {
        val file = target()
        file.writeText("NWR1\nn-1\tSGVsbG8=\nn-2\tV29ybGQ=")
        val beforeBytes = file.readBytes()

        val controller = ReminderController(newStore()) { "unused" }
        assertEquals(2, controller.reminders.size)

        assertTrue(controller.setTime("n-1", null))

        assertArrayEquals(beforeBytes, file.readBytes())
        assertEquals("NWR1", file.readText(Charsets.UTF_8).substringBefore('\n'))
    }

    @Test
    fun P3NWR3_A06_effective_setTime_on_legacy_NWR2_migrates_to_NWR3_preserving_other_fields_and_order() {
        val file = target()
        file.writeText("NWR2\ns-1\tSGVsbG8=\t1\ns-2\tV29ybGQ=\t0")

        val controller = ReminderController(newStore()) { "unused" }
        assertTrue(controller.setTime("s-1", java.time.LocalDateTime.of(2024, 3, 4, 5, 6)))

        val text = file.readText(Charsets.UTF_8)
        assertEquals("NWR3", text.substringBefore('\n'))
        assertEquals(
            "NWR3\ns-1\tSGVsbG8=\t1\t2024-03-04T05:06\ns-2\tV29ybGQ=\t0\t-",
            text,
        )
        assertFalse(text.endsWith("\n"))

        val reloaded = newStore().load()
        assertEquals(2, reloaded.size)
        assertEquals("s-1", reloaded[0].id)
        assertEquals("Hello", reloaded[0].text)
        assertTrue(reloaded[0].done)
        assertEquals(java.time.LocalDateTime.of(2024, 3, 4, 5, 6), reloaded[0].time)
        assertEquals("s-2", reloaded[1].id)
        assertEquals("World", reloaded[1].text)
        assertFalse(reloaded[1].done)
        assertEquals(null, reloaded[1].time)
    }

    @Test
    fun P3NWR3_A07_malformed_NWR3_records_rejected_with_IllegalStateException() {
        val file = target()

        // Missing time-field TAB separator.
        file.writeText("NWR3\nm-1\tSGVsbG8=\t0")
        assertThrows(IllegalStateException::class.java) { newStore().load() }

        // Extra TAB separator.
        file.writeText("NWR3\nm-1\tSGVsbG8=\t0\t-\textra")
        assertThrows(IllegalStateException::class.java) { newStore().load() }

        // Impossible calendar date.
        file.writeText("NWR3\nm-1\tSGVsbG8=\t0\t2024-02-30T10:00")
        assertThrows(IllegalStateException::class.java) { newStore().load() }

        // Non-zero seconds.
        file.writeText("NWR3\nm-1\tSGVsbG8=\t0\t2024-01-01T10:00:30")
        assertThrows(IllegalStateException::class.java) { newStore().load() }

        // UTC offset instead of a local wall-clock time.
        file.writeText("NWR3\nm-1\tSGVsbG8=\t0\t2024-01-01T10:00+01:00")
        assertThrows(IllegalStateException::class.java) { newStore().load() }

        // Unsigned five-digit year: rejected during strict parsing, before
        // reaching the canonical re-serialization comparison.
        file.writeText("NWR3\nm-1\tSGVsbG8=\t0\t02024-01-01T10:00")
        assertThrows(IllegalStateException::class.java) { newStore().load() }
    }

    @Test
    fun P3NWR3_A08_save_with_invalid_later_time_raises_IllegalArgumentException_and_preserves_previous_bytes() {
        val store = newStore()
        store.save(
            listOf(
                Reminder("s-1", "Hello"),
                Reminder("s-2", "World"),
            ),
        )
        val beforeBytes = target().readBytes()
        val beforeText = target().readText(Charsets.UTF_8)

        assertThrows(IllegalArgumentException::class.java) {
            store.save(
                listOf(
                    Reminder("s-1", "Hello"),
                    Reminder(
                        "s-2",
                        "World",
                        time = java.time.LocalDateTime.of(2024, 1, 1, 10, 0, 30),
                    ),
                ),
            )
        }

        assertArrayEquals(beforeBytes, target().readBytes())
        assertEquals(beforeText, target().readText(Charsets.UTF_8))

        assertThrows(IllegalArgumentException::class.java) {
            store.save(
                listOf(
                    Reminder("s-1", "Hello"),
                    Reminder(
                        "s-2",
                        "World",
                        time = java.time.LocalDateTime.of(0, 1, 1, 10, 0),
                    ),
                ),
            )
        }

        assertArrayEquals(beforeBytes, target().readBytes())
        assertEquals(beforeText, target().readText(Charsets.UTF_8))
    }

    // ----------------------------------------------------------------
    // Build B: deterministic NWR3 persistence proof
    // ----------------------------------------------------------------

    @Test
    fun P3NWR3_B01_present_time_writes_exact_canonical_NWR3_bytes() {
        val reminder = Reminder("id-1", "Hello", time = LocalDateTime.of(2024, 1, 31, 8, 30))
        newStore().save(listOf(reminder))
        val expected = "NWR3\nid-1\tSGVsbG8=\t0\t2024-01-31T08:30"
        assertArrayEquals(expected.toByteArray(Charsets.UTF_8), target().readBytes())
        assertEquals(listOf(reminder), newStore().load())
    }

    @Test
    fun P3NWR3_B02_mixed_times_and_done_states_round_trip_in_original_order() {
        val reminders = listOf(
            Reminder("a", "Hello", done = false, time = LocalDateTime.of(2024, 1, 2, 3, 4)),
            Reminder("b", "World", done = true, time = null),
            Reminder("c", "first", done = true, time = LocalDateTime.of(2024, 12, 31, 23, 59)),
            Reminder("d", "second", done = false, time = null),
        )
        newStore().save(reminders)
        val expected = "NWR3\na\tSGVsbG8=\t0\t2024-01-02T03:04\n" +
            "b\tV29ybGQ=\t1\t-\n" +
            "c\tZmlyc3Q=\t1\t2024-12-31T23:59\n" +
            "d\tc2Vjb25k\t0\t-"
        assertArrayEquals(expected.toByteArray(Charsets.UTF_8), target().readBytes())
        val loaded = newStore().load()
        assertEquals(reminders, loaded)
        assertEquals(listOf("a", "b", "c", "d"), loaded.map { it.id })
    }

    @Test
    fun P3NWR3_B03_repeated_identical_save_is_byte_identical() {
        val reminders = listOf(
            Reminder("a", "Hello", time = LocalDateTime.of(2024, 1, 2, 3, 4)),
            Reminder("b", "World", done = true),
        )
        newStore().save(reminders)
        val original = target().readBytes()
        newStore().save(reminders)
        assertArrayEquals(original, target().readBytes())
        assertEquals(reminders, newStore().load())
    }

    @Test
    fun P3NWR3_B04_set_change_clear_time_survive_controller_restarts() {
        newStore().save(listOf(Reminder("t-1", "Hello")))
        val first = LocalDateTime.of(2024, 1, 31, 8, 30)
        val second = LocalDateTime.of(2025, 2, 1, 9, 15)

        assertTrue(ReminderController(newStore()) { "unused" }.setTime("t-1", first))
        assertEquals(
            listOf(Reminder("t-1", "Hello", time = first)),
            ReminderController(newStore()) { "unused" }.reminders,
        )
        assertEquals("NWR3\nt-1\tSGVsbG8=\t0\t2024-01-31T08:30", target().readText(Charsets.UTF_8))

        assertTrue(ReminderController(newStore()) { "unused" }.setTime("t-1", second))
        assertEquals(
            listOf(Reminder("t-1", "Hello", time = second)),
            ReminderController(newStore()) { "unused" }.reminders,
        )
        assertEquals("NWR3\nt-1\tSGVsbG8=\t0\t2025-02-01T09:15", target().readText(Charsets.UTF_8))

        assertTrue(ReminderController(newStore()) { "unused" }.setTime("t-1", null))
        assertEquals(
            listOf(Reminder("t-1", "Hello")),
            ReminderController(newStore()) { "unused" }.reminders,
        )
        assertEquals("NWR3\nt-1\tSGVsbG8=\t0\t-", target().readText(Charsets.UTF_8))
    }

    @Test
    fun P3NWR3_B05_change_time_preserves_all_other_fields_and_neighbor_positions() {
        val first = Reminder("a", "first", done = false, time = LocalDateTime.of(2024, 1, 1, 10, 0))
        val middle = Reminder("b", "second", done = true)
        val last = Reminder("c", "third", done = false, time = LocalDateTime.of(2024, 1, 3, 10, 0))
        newStore().save(listOf(first, middle, last))
        val updatedTime = LocalDateTime.of(2024, 2, 2, 11, 11)
        assertTrue(ReminderController(newStore()) { "unused" }.setTime("b", updatedTime))
        val loaded = ReminderController(newStore()) { "unused" }.reminders
        assertEquals(listOf(first, middle.copy(time = updatedTime), last), loaded)
        assertEquals(listOf("a", "b", "c"), loaded.map { it.id })
        assertEquals(listOf("first", "second", "third"), loaded.map { it.text })
        assertEquals(listOf(false, true, false), loaded.map { it.done })
        assertEquals(0, loaded.indexOfFirst { it.id == "a" })
        assertEquals(1, loaded.indexOfFirst { it.id == "b" })
        assertEquals(2, loaded.indexOfFirst { it.id == "c" })
    }

    @Test
    fun P3NWR3_B06_unicode_text_with_time_round_trips_and_is_encoded_correctly() {
        val text = "Héllo 👋 世界 — Ω∞"
        val reminder = Reminder("u-1", text, time = LocalDateTime.of(2024, 5, 6, 7, 8))
        newStore().save(listOf(reminder))
        val fields = target().readText(Charsets.UTF_8).substringAfter('\n').split("\t")
        assertEquals(4, fields.size)
        assertEquals("u-1", fields[0])
        assertArrayEquals(text.toByteArray(Charsets.UTF_8), Base64.getUrlDecoder().decode(fields[1]))
        assertEquals("0", fields[2])
        assertEquals("2024-05-06T07:08", fields[3])
        assertEquals(listOf(reminder), newStore().load())
    }

    @Test
    fun P3NWR3_B07_same_non_null_time_is_a_byte_preserving_noop() {
        val time = LocalDateTime.of(2024, 1, 31, 8, 30)
        newStore().save(listOf(Reminder("t-1", "Hello", time = time)))
        val before = target().readBytes()
        assertTrue(ReminderController(newStore()) { "unused" }.setTime("t-1", time))
        assertArrayEquals(before, target().readBytes())
    }

    @Test
    fun P3NWR3_B08_same_done_value_is_a_byte_preserving_NWR3_noop() {
        newStore().save(listOf(Reminder("d-1", "Hello", done = true, time = LocalDateTime.of(2024, 1, 31, 8, 30))))
        val before = target().readBytes()
        assertTrue(ReminderController(newStore()) { "unused" }.setDone("d-1", true))
        assertArrayEquals(before, target().readBytes())
    }

    @Test
    fun P3NWR3_B09_identical_edit_is_a_byte_preserving_NWR3_noop() {
        newStore().save(listOf(Reminder("e-1", "Hello", time = LocalDateTime.of(2024, 1, 31, 8, 30))))
        val before = target().readBytes()
        assertTrue(ReminderController(newStore()) { "unused" }.edit("e-1", "Hello"))
        assertArrayEquals(before, target().readBytes())
    }

    @Test
    fun P3NWR3_B10_effective_NWR1_setTime_migrates_same_file_to_NWR3() {
        val file = target()
        file.writeText("NWR1\nfirst-id\tZmlyc3Q=\nsecond-id\tc2Vjb25k", Charsets.UTF_8)
        val before = file.readBytes()
        val time = LocalDateTime.of(2024, 7, 8, 9, 10)
        assertTrue(ReminderController(newStore()) { "unused" }.setTime("first-id", time))
        val expected = "NWR3\nfirst-id\tZmlyc3Q=\t0\t2024-07-08T09:10\nsecond-id\tc2Vjb25k\t0\t-"
        assertArrayEquals(expected.toByteArray(Charsets.UTF_8), file.readBytes())
        assertFalse("migration must change the original bytes", before.contentEquals(file.readBytes()))
        assertEquals(
            listOf(Reminder("first-id", "first", time = time), Reminder("second-id", "second")),
            newStore().load(),
        )
    }

    @Test
    fun P3NWR3_B11_NWR2_effective_change_migrates_preserving_other_done_values_and_order() {
        val file = target()
        file.writeText("NWR2\na\tSGVsbG8=\t1\nb\tV29ybGQ=\t0\nc\tZmlyc3Q=\t0", Charsets.UTF_8)
        assertTrue(ReminderController(newStore()) { "unused" }.setDone("b", true))
        val expected = "NWR3\na\tSGVsbG8=\t1\t-\nb\tV29ybGQ=\t1\t-\nc\tZmlyc3Q=\t0\t-"
        assertEquals(expected, file.readText(Charsets.UTF_8))
        assertEquals(
            listOf(
                Reminder("a", "Hello", done = true),
                Reminder("b", "World", done = true),
                Reminder("c", "first", done = false),
            ),
            newStore().load(),
        )
    }

    @Test
    fun P3NWR3_B12_all_legacy_noops_preserve_bytes_without_migration() {
        val file = target()
        file.writeText("NWR1\nx\tWQ==", Charsets.UTF_8)
        val nwr1Before = file.readBytes()
        val nwr1 = ReminderController(newStore()) { "unused" }
        assertTrue(nwr1.setTime("x", null))
        assertArrayEquals(nwr1Before, file.readBytes())
        assertTrue(nwr1.setDone("x", false))
        assertArrayEquals(nwr1Before, file.readBytes())
        assertTrue(nwr1.edit("x", "Y"))
        assertArrayEquals(nwr1Before, file.readBytes())
        assertEquals("NWR1", file.readText(Charsets.UTF_8).substringBefore('\n'))

        file.writeText("NWR2\nx\tWQ==\t1", Charsets.UTF_8)
        val nwr2Before = file.readBytes()
        val nwr2 = ReminderController(newStore()) { "unused" }
        assertTrue(nwr2.setTime("x", null))
        assertArrayEquals(nwr2Before, file.readBytes())
        assertTrue(nwr2.setDone("x", true))
        assertArrayEquals(nwr2Before, file.readBytes())
        assertTrue(nwr2.edit("x", "Y"))
        assertArrayEquals(nwr2Before, file.readBytes())
        assertEquals("NWR2", file.readText(Charsets.UTF_8).substringBefore('\n'))
    }

    @Test
    fun P3NWR3_B13_year_0001_loads_and_round_trips_exactly() {
        val expected = "NWR3\nmin-year\tSGVsbG8=\t0\t0001-01-01T00:00"
        target().writeText(expected, Charsets.UTF_8)
        val loaded = newStore().load()
        assertEquals(listOf(Reminder("min-year", "Hello", time = LocalDateTime.of(1, 1, 1, 0, 0))), loaded)
        newStore().save(loaded)
        assertArrayEquals(expected.toByteArray(Charsets.UTF_8), target().readBytes())
        assertEquals(loaded, newStore().load())
    }

    @Test
    fun P3NWR3_B14_year_9999_loads_and_round_trips_exactly() {
        val expected = "NWR3\nmax-year\tV29ybGQ=\t1\t9999-12-31T23:59"
        target().writeText(expected, Charsets.UTF_8)
        val loaded = newStore().load()
        assertEquals(
            listOf(Reminder("max-year", "World", done = true, time = LocalDateTime.of(9999, 12, 31, 23, 59))),
            loaded,
        )
        newStore().save(loaded)
        assertArrayEquals(expected.toByteArray(Charsets.UTF_8), target().readBytes())
        assertEquals(loaded, newStore().load())
    }

    @Test
    fun P3NWR3_B15_valid_leap_day_is_accepted_and_round_trips() {
        val expected = "NWR3\nleap\tSGVsbG8=\t0\t2024-02-29T09:30"
        target().writeText(expected, Charsets.UTF_8)
        val loaded = newStore().load()
        assertEquals(
            listOf(Reminder("leap", "Hello", time = LocalDateTime.of(2024, 2, 29, 9, 30))),
            loaded,
        )
        newStore().save(loaded)
        assertArrayEquals(expected.toByteArray(Charsets.UTF_8), target().readBytes())
    }

    @Test
    fun P3NWR3_B16_malformed_date_spellings_are_rejected() {
        assertInvalidNwr3Time("missing time", "2024-01-01")
        assertInvalidNwr3Time("single-digit month", "2024-1-01T10:00")
        assertInvalidNwr3Time("wrong date-time separator", "2024-01-01 10:00")
        assertInvalidNwr3Time("nonsense", "not-a-date")
        assertInvalidNwr3Time("trailing garbage", "2024-01-01T10:00extra")
        assertInvalidNwr3Time("unsigned over-padded year", "02024-01-01T10:00")
    }

    @Test
    fun P3NWR3_B17_sign_prefixed_year_proves_canonical_parse_serialize_gate() {
        val formatter = DateTimeFormatter.ofPattern("uuuu-MM-dd'T'HH:mm")
            .withResolverStyle(ResolverStyle.STRICT)
        val literal = "+02024-01-01T10:00"
        val parsed = LocalDateTime.parse(literal, formatter)
        assertEquals(LocalDateTime.of(2024, 1, 1, 10, 0), parsed)
        val canonical = formatter.format(parsed)
        assertEquals("2024-01-01T10:00", canonical)
        assertNotEquals(literal, canonical)
        assertInvalidNwr3Time("parseable but non-canonical year", literal)
    }

    @Test
    fun P3NWR3_B18_empty_missing_and_extra_NWR3_fields_are_rejected() {
        assertInvalidNwr3Wire("empty fourth field", "NWR3\nf-1\tSGVsbG8=\t0\t")
        assertInvalidNwr3Wire("missing time TAB", "NWR3\nf-2\tSGVsbG8=\t0")
        assertInvalidNwr3Wire("missing done TAB", "NWR3\nf-3\tSGVsbG8=")
        assertInvalidNwr3Wire("extra TAB", "NWR3\nf-4\tSGVsbG8=\t0\t-\textra")
    }

    @Test
    fun P3NWR3_B19_invalid_NWR3_done_literals_are_rejected() {
        assertInvalidNwr3Wire("done 2", "NWR3\nd-2\tSGVsbG8=\t2\t-")
        assertInvalidNwr3Wire("done -1", "NWR3\nd-neg\tSGVsbG8=\t-1\t-")
        assertInvalidNwr3Wire("done x", "NWR3\nd-x\tSGVsbG8=\tx\t-")
        assertInvalidNwr3Wire("done true", "NWR3\nd-word\tSGVsbG8=\ttrue\t-")
        assertInvalidNwr3Wire("empty done", "NWR3\td-empty\tSGVsbG8=\t\t-")
    }

    @Test
    fun P3NWR3_B20_invalid_calendar_values_are_rejected() {
        assertInvalidNwr3Time("non-leap February 29", "2023-02-29T10:00")
        assertInvalidNwr3Time("February 30", "2024-02-30T10:00")
        assertInvalidNwr3Time("month 13", "2024-13-01T10:00")
        assertInvalidNwr3Time("hour 24", "2024-01-01T24:00")
        assertInvalidNwr3Time("minute 60", "2024-01-01T10:60")
    }

    @Test
    fun P3NWR3_B21_seconds_fraction_offset_and_zone_suffixes_are_rejected() {
        assertInvalidNwr3Time("seconds", "2024-01-01T10:00:30")
        assertInvalidNwr3Time("fractional seconds", "2024-01-01T10:00:30.500")
        assertInvalidNwr3Time("UTC offset", "2024-01-01T10:00+01:00")
        assertInvalidNwr3Time("Z suffix", "2024-01-01T10:00Z")
        assertInvalidNwr3Time("named zone", "2024-01-01T10:00[Europe/Madrid]")
    }

    @Test
    fun P3NWR3_B22_year_zero_and_above_9999_are_rejected() {
        assertInvalidNwr3Time("year zero", "0000-01-01T10:00")
        assertInvalidNwr3Time("unsigned year 10000", "10000-01-01T10:00")
        assertInvalidNwr3Time("signed year 10000", "+010000-01-01T10:00")
    }

    @Test
    fun P3NWR3_B23_duplicate_ids_blank_records_trailing_LF_and_empty_file_are_rejected() {
        assertInvalidNwr3Wire(
            "duplicate IDs",
            "NWR3\nsame\tSGVsbG8=\t0\t-\nsame\tV29ybGQ=\t1\t-",
        )
        assertInvalidNwr3Wire(
            "blank record",
            "NWR3\nb-1\tSGVsbG8=\t0\t-\n\nb-2\tV29ybGQ=\t1\t-",
        )
        assertInvalidNwr3Wire("trailing LF", "NWR3\nt-1\tSGVsbG8=\t0\t-\n")
        assertInvalidNwr3Wire("empty file", "")
    }

    @Test
    fun P3NWR3_B24_invalid_base64_utf8_and_ids_are_rejected() {
        assertInvalidNwr3Wire("invalid Base64URL", "NWR3\nb64\t!!!notbase64!!!\t0\t-")
        assertInvalidNwr3Wire("invalid decoded UTF-8", "NWR3\nutf8\t_w==\t0\t-")
        assertInvalidNwr3Wire("empty ID", "NWR3\n\tSGVsbG8=\t0\t-")
        assertInvalidNwr3Wire("CR within ID", "NWR3\nbad\rid\tSGVsbG8=\t0\t-")
        assertInvalidNwr3Wire("TAB within apparent ID", "NWR3\nbad\tid\tSGVsbG8=\t0\t-")
    }

    @Test
    fun P3NWR3_B25_malformed_record_in_either_position_rejects_entire_load() {
        assertInvalidNwr3Wire(
            "valid then malformed must not return partial list",
            "NWR3\nvalid\tSGVsbG8=\t0\t-\nnot-a-record",
        )
        assertInvalidNwr3Wire(
            "malformed then valid must not return partial list",
            "NWR3\nnot-a-record\nvalid\tSGVsbG8=\t0\t-",
        )
    }

    @Test
    fun P3NWR3_B26_direct_save_rejects_nonzero_nanoseconds() {
        assertThrows(IllegalArgumentException::class.java) {
            newStore().save(listOf(Reminder("n-1", "Hello", time = LocalDateTime.of(2024, 1, 1, 10, 0, 0, 1))))
        }
    }

    @Test
    fun P3NWR3_B27_direct_save_rejects_year_10000() {
        assertThrows(IllegalArgumentException::class.java) {
            newStore().save(listOf(Reminder("y-1", "Hello", time = LocalDateTime.of(10000, 1, 1, 10, 0))))
        }
    }

    @Test
    fun P3NWR3_B28_invalid_later_reminder_cannot_partially_overwrite_file() {
        val initial = listOf(Reminder("a", "alpha", time = LocalDateTime.of(2024, 1, 1, 10, 0)))
        newStore().save(initial)
        val before = target().readBytes()
        assertThrows(IllegalArgumentException::class.java) {
            newStore().save(
                listOf(
                    Reminder("a", "alpha changed", time = LocalDateTime.of(2024, 1, 1, 10, 0)),
                    Reminder("b", "beta", time = LocalDateTime.of(2024, 1, 1, 10, 0, 0, 1)),
                ),
            )
        }
        assertArrayEquals(before, target().readBytes())
        assertEquals(initial, newStore().load())
    }

    @Test
    fun P3NWR3_B29_rejected_save_preserves_valid_NWR3_bytes_and_reload_values() {
        val initial = listOf(
            Reminder("a", "alpha", time = LocalDateTime.of(2024, 1, 1, 10, 0)),
            Reminder("b", "beta", done = true),
        )
        newStore().save(initial)
        val before = target().readBytes()
        assertThrows(IllegalArgumentException::class.java) {
            newStore().save(
                listOf(
                    initial[0],
                    Reminder("b", "beta", done = true, time = LocalDateTime.of(10000, 1, 1, 10, 0)),
                ),
            )
        }
        assertArrayEquals(before, target().readBytes())
        assertEquals(initial, newStore().load())
    }

    @Test
    fun P3NWR3_B30_rejected_save_does_not_create_absent_file() {
        assertFalse(target().exists())
        assertThrows(IllegalArgumentException::class.java) {
            newStore().save(listOf(Reminder("n-1", "Hello", time = LocalDateTime.of(2024, 1, 1, 10, 0, 0, 1))))
        }
        assertFalse(target().exists())
    }

    @Test
    fun P3NWR3_B31_rejected_save_preserves_original_NWR2_bytes_without_migration() {
        val original = "NWR2\nlegacy-id\tSGVsbG8=\t1"
        target().writeText(original, Charsets.UTF_8)
        val before = target().readBytes()
        assertThrows(IllegalArgumentException::class.java) {
            newStore().save(
                listOf(Reminder("legacy-id", "Hello", done = true, time = LocalDateTime.of(10000, 1, 1, 10, 0))),
            )
        }
        assertArrayEquals(before, target().readBytes())
        assertEquals(original, target().readText(Charsets.UTF_8))
        assertEquals(listOf(Reminder("legacy-id", "Hello", done = true)), newStore().load())
    }

    private fun assertInvalidNwr3Time(reason: String, literal: String) {
        assertInvalidNwr3Wire(reason, "NWR3\ninvalid-time\tSGVsbG8=\t0\t$literal")
    }

    private fun assertInvalidNwr3Wire(reason: String, wire: String) {
        target().writeText(wire, Charsets.UTF_8)
        assertThrows("NWR3 fixture rejected: $reason", IllegalStateException::class.java) {
            newStore().load()
        }
    }

    @Suppress("unused")
    private fun touchAllBranches(
        store: ReminderStore,
    ): List<Reminder> = store.load()
}

// Phase 2 additions. The preceding accepted test source is preserved byte-for-byte.
private typealias P2Path = java.nio.file.Path
private typealias P2Attributes = java.nio.file.attribute.PosixFileAttributes
private typealias P2Permission = java.nio.file.attribute.PosixFilePermission
private typealias P2IoException = java.io.IOException
private typealias P2Recovery = io.github.franchoy.nudgewhen.domain.PersistenceRecoveryRequiredException
private typealias P2Reason = io.github.franchoy.nudgewhen.domain.PersistenceRecoveryReason

class ReliableFileReminderStorePhase2Test {
    private companion object {
        val MODE = setOf(P2Permission.OWNER_READ, P2Permission.OWNER_WRITE)
        val OLD = listOf(
            Reminder("a", "Old", done = true, time = LocalDateTime.of(2026, 1, 2, 3, 4)),
            Reminder("b", "Café\t\r\n"),
        )
        val OLD_BYTES = "NWR3\na\tT2xk\t1\t2026-01-02T03:04\nb\tQ2Fmw6kJDQo=\t0\t-".toByteArray(Charsets.UTF_8)
        val NEW = listOf(
            Reminder("b", "New", done = true),
            Reminder("c", "More", time = LocalDateTime.of(2027, 2, 3, 4, 5)),
        )
        val NEW_BYTES = "NWR3\nb\tTmV3\t1\t-\nc\tTW9yZQ==\t0\t2027-02-03T04:05".toByteArray(Charsets.UTF_8)
    }

    private class TraceIo(
        val parent: P2Path,
        val canonical: P2Path,
        val stage: P2Path,
    ) : ReminderFileIo {
        val trace = mutableListOf<String>()
        val faults = mutableMapOf<String, Throwable>()
        var before: (String) -> Unit = {}
        var afterMove: () -> Unit = {}
        var alterAttributes: (P2Path, P2Attributes) -> P2Attributes = { _, attributes -> attributes }
        var maxWrite = Int.MAX_VALUE
        var zeroAt: Int? = null
        var invalidProgressAt: Int? = null
        var writes = 0
        var moved = false
        var prohibitAfterMove = false

        fun reset() {
            trace.clear()
            faults.clear()
            before = {}
            afterMove = {}
            alterAttributes = { _, attributes -> attributes }
            maxWrite = Int.MAX_VALUE
            zeroAt = null
            invalidProgressAt = null
            writes = 0
            moved = false
            prohibitAfterMove = false
        }

        private fun event(name: String) {
            trace.add(name)
            if (moved && prohibitAfterMove) throw AssertionError("I/O after acknowledged move: $name")
            before(name)
            faults[name]?.let { throw it }
        }

        private fun label(path: P2Path): String = when (path) {
            parent -> "parent"
            canonical -> "canonical"
            stage -> "stage"
            else -> throw AssertionError("Unexpected persistence path: $path")
        }

        override fun resolveParent(path: P2Path): P2Path {
            assertEquals(parent, path)
            event("resolve")
            return NioReminderFileIo.resolveParent(path)
        }

        override fun attributes(path: P2Path): P2Attributes {
            event("attributes:${label(path)}")
            return alterAttributes(path, NioReminderFileIo.attributes(path))
        }

        override fun checkReadable(path: P2Path, directory: Boolean) {
            assertEquals(path == parent, directory)
            event("access:${label(path)}")
            NioReminderFileIo.checkReadable(path, directory)
        }

        override fun read(path: P2Path): ByteArray {
            assertEquals(canonical, path)
            event("read:canonical")
            return NioReminderFileIo.read(path)
        }

        override fun sameFile(first: P2Path, second: P2Path): Boolean {
            assertEquals(stage, first)
            assertEquals(canonical, second)
            event("alias")
            return NioReminderFileIo.sameFile(first, second)
        }

        override fun unlink(path: P2Path) {
            assertEquals(stage, path)
            event("unlink")
            NioReminderFileIo.unlink(path)
        }

        override fun createStage(path: P2Path, permissions: Set<P2Permission>): ReminderStageChannel {
            assertEquals(stage, path)
            assertEquals(MODE, permissions)
            event("create")
            val channel = NioReminderFileIo.createStage(path, permissions)
            return object : ReminderStageChannel {
                override fun write(bytes: java.nio.ByteBuffer): Int {
                    writes += 1
                    event("write:$writes")
                    if (writes == zeroAt) return 0
                    if (writes == invalidProgressAt) return 1 // Invalid: buffer position did not advance.
                    val limit = bytes.limit()
                    if (bytes.remaining() > maxWrite) bytes.limit(bytes.position() + maxWrite)
                    try {
                        return channel.write(bytes)
                    } finally {
                        bytes.limit(limit)
                    }
                }

                override fun force(metadata: Boolean) {
                    assertTrue("force must include metadata", metadata)
                    event("force")
                    channel.force(metadata)
                }

                override fun close() {
                    // Release the real fixture resource before injecting loss of
                    // close acknowledgement; never intentionally leak a descriptor.
                    channel.close()
                    event("close")
                    trace.add("close:acknowledged")
                }
            }
        }

        override fun atomicMove(stage: P2Path, canonical: P2Path) {
            assertEquals(this.stage, stage)
            assertEquals(this.canonical, canonical)
            event("move")
            NioReminderFileIo.atomicMove(stage, canonical)
            moved = true
            afterMove()
        }
    }

    private class Fixture(val oldPresent: Boolean) {
        val parent: P2Path = Files.createTempDirectory("nwr-phase2-").toRealPath()
        val canonical: P2Path = parent.resolve("reminders.nwr")
        val stage: P2Path = parent.resolve("reminders.nwr.nwr-stage")
        val other: P2Path = parent.resolve("reminders.nwr.bak")
        val io = TraceIo(parent, canonical, stage)
        val store = FileReminderStore(canonical.toFile(), io)

        init {
            if (oldPresent) Files.write(canonical, OLD_BYTES)
            Files.write(other, byteArrayOf(12, 34, 56))
        }

        fun exists(path: P2Path): Boolean = Files.exists(path, java.nio.file.LinkOption.NOFOLLOW_LINKS)

        fun makeStage(bytes: ByteArray) {
            Files.createFile(stage, java.nio.file.attribute.PosixFilePermissions.asFileAttribute(MODE))
            Files.write(stage, bytes)
        }

        fun assertOld() {
            if (oldPresent) assertArrayEquals(OLD_BYTES, Files.readAllBytes(canonical))
            else assertFalse(exists(canonical))
            assertArrayEquals(byteArrayOf(12, 34, 56), Files.readAllBytes(other))
            assertEquals(if (oldPresent) OLD else emptyList<Reminder>(), FileReminderStore(canonical.toFile()).load())
        }

        fun assertCommitted(bytes: ByteArray = NEW_BYTES, list: List<Reminder> = NEW) {
            assertArrayEquals(bytes, Files.readAllBytes(canonical))
            assertFalse(exists(stage))
            assertArrayEquals(byteArrayOf(12, 34, 56), Files.readAllBytes(other))
            assertEquals(list, FileReminderStore(canonical.toFile()).load())
        }

        fun dispose() {
            // Test-owned disposable directory only. Default walk does not follow links.
            Files.walk(parent).use { paths ->
                paths.sorted(java.util.Comparator.reverseOrder()).forEach { Files.deleteIfExists(it) }
            }
        }
    }

    private inline fun fixture(oldPresent: Boolean, action: (Fixture) -> Unit) {
        val f = Fixture(oldPresent)
        try {
            action(f)
        } finally {
            f.dispose()
        }
    }

    private inline fun both(action: (Fixture) -> Unit) {
        fixture(false, action)
        fixture(true, action)
    }

    private fun TraceIo.count(event: String): Int = trace.count { it == event }

    private fun assertNoPublication(f: Fixture, closes: Int? = null) {
        assertEquals(0, f.io.count("move"))
        closes?.let { assertEquals(it, f.io.count("close")) }
        f.assertOld()
    }

    private fun assertCleanupAfterAcknowledgedClose(f: Fixture, expectUnlink: Boolean = true) {
        val trace = f.io.trace
        val inspections = trace.indices.filter { trace[it] == "attributes:stage" }
        val close = trace.indexOf("close")
        val acknowledged = trace.indexOf("close:acknowledged")
        assertEquals(1, f.io.count("create"))
        assertEquals(1, f.io.count("close"))
        assertEquals(1, f.io.count("close:acknowledged"))
        assertEquals("initial admission, post-create verification, cleanup reinspection", 3, inspections.size)
        assertTrue(inspections[0] < trace.indexOf("create"))
        assertTrue(trace.indexOf("create") < inspections[1])
        assertTrue(inspections[1] < close)
        assertTrue(close < acknowledged)
        assertTrue("cleanup inspection must follow successful close acknowledgement", acknowledged < inspections[2])
        assertEquals(if (expectUnlink) 1 else 0, f.io.count("unlink"))
        if (expectUnlink) {
            assertTrue("cleanup unlink must follow reinspection", inspections[2] < trace.indexOf("unlink"))
        }
        assertEquals(0, f.io.count("move"))
    }

    private fun assertTransaction(f: Fixture, bytes: ByteArray = NEW_BYTES) {
        f.io.before = { event ->
            if (event == "move") {
                f.assertOld()
                assertArrayEquals(bytes, Files.readAllBytes(f.stage))
                assertEquals(MODE, Files.getPosixFilePermissions(f.stage))
                assertEquals(1, f.io.count("force"))
                assertEquals(1, f.io.count("close"))
                assertTrue(f.io.trace.indexOf("force") < f.io.trace.indexOf("close"))
                assertTrue(f.io.trace.indexOf("close") < f.io.trace.indexOf("move"))
            }
        }
    }

    private fun assertOneCommit(f: Fixture, staleUnlinks: Int = 0) {
        assertEquals(1, f.io.count("create"))
        assertTrue(f.io.writes > 0)
        assertEquals(1, f.io.count("force"))
        assertEquals(1, f.io.count("close"))
        assertEquals(1, f.io.count("move"))
        assertEquals(staleUnlinks, f.io.count("unlink"))
        assertEquals("move", f.io.trace.last())
        assertTrue(f.io.trace.indexOf("create") < f.io.trace.indexOf("write:1"))
        assertTrue(f.io.trace.indexOf("write:${f.io.writes}") < f.io.trace.indexOf("force"))
    }

    private fun assertFence(f: Fixture) {
        val trace = f.io.trace.toList()
        assertThrows(IllegalStateException::class.java) { f.store.save(NEW) }
        assertThrows(IllegalStateException::class.java) { f.store.save(listOf(Reminder("", "invalid"))) }
        assertEquals(trace, f.io.trace)
    }

    private fun assertFenceBeforeInputAccess(f: Fixture) {
        var accesses = 0
        val trapped = object : AbstractList<Reminder>() {
            override val size: Int
                get() {
                    accesses += 1
                    throw AssertionError("fenced save accessed candidate size")
                }
            override fun get(index: Int): Reminder {
                accesses += 1
                throw AssertionError("fenced save accessed candidate item")
            }
        }
        val trace = f.io.trace.toList()
        val refusal = assertThrows(IllegalStateException::class.java) { f.store.save(trapped) }
        assertEquals("Persistence recovery requires a fresh process", refusal.message)
        assertEquals(0, accesses)
        assertEquals(trace, f.io.trace)
    }

    private fun assertUnknown(f: Fixture, cause: Throwable) {
        val failure = assertThrows(P2Recovery::class.java) { f.store.save(NEW) }
        assertEquals(P2Reason.COMMIT_OUTCOME_UNKNOWN, failure.reason)
        assertTrue(failure.cause === cause)
        assertEquals(1, f.io.count("move"))
        assertEquals(1, f.io.count("close"))
        assertEquals(0, f.io.count("unlink"))
        assertEquals("move", f.io.trace.last())
        f.assertOld()
        assertArrayEquals(NEW_BYTES, Files.readAllBytes(f.stage))
        assertFence(f)
        f.assertOld()
    }

    @Test
    fun Phase2_S01_first_save() = fixture(false) { f ->
        assertTransaction(f)
        f.store.save(NEW)
        assertOneCommit(f)
        f.assertCommitted()
    }

    @Test
    fun Phase2_S02_atomic_replacement() = fixture(true) { f ->
        assertTransaction(f)
        val oracle = f.io.before
        f.io.before = { event ->
            oracle(event)
            if (event == "force") {
                val trace = f.io.trace.toList()
                assertThrows(IllegalStateException::class.java) { f.store.save(OLD) }
                assertEquals(trace, f.io.trace)
            }
        }
        f.store.save(NEW)
        assertOneCommit(f)
        f.assertCommitted()
    }

    @Test
    fun Phase2_S03_empty_is_a_committed_header_not_absence() = fixture(true) { f ->
        val header = "NWR3".toByteArray(Charsets.UTF_8)
        assertTransaction(f, header)
        f.store.save(emptyList())
        assertOneCommit(f)
        f.assertCommitted(header, emptyList())
        f.io.reset()
        f.io.before = { event ->
            if (event == "move") {
                assertArrayEquals(header, Files.readAllBytes(f.canonical))
                assertArrayEquals(NEW_BYTES, Files.readAllBytes(f.stage))
            }
        }
        f.store.save(NEW)
        assertOneCommit(f)
        f.assertCommitted()
    }

    @Test
    fun Phase2_S04_complete_validation_precedes_all_io() = both { f ->
        val stale = byteArrayOf(1, 2, 3)
        f.makeStage(stale)
        val badCandidates = listOf(
            NEW + Reminder("", "invalid"),
            NEW + NEW.first(),
            NEW + Reminder("z", "invalid", time = LocalDateTime.of(2026, 1, 1, 1, 1, 1)),
        )
        for (candidate in badCandidates) {
            assertThrows(IllegalArgumentException::class.java) { f.store.save(candidate) }
            assertTrue(f.io.trace.isEmpty())
            assertArrayEquals(stale, Files.readAllBytes(f.stage))
            f.assertOld()
        }
    }

    @Test
    fun Phase2_S05_parent_canonical_and_access_failures() {
        both { f ->
            for (event in listOf("resolve", "attributes:parent", "access:parent", "attributes:canonical") +
                if (f.oldPresent) listOf("access:canonical") else emptyList()) {
                f.io.reset()
                val error = java.nio.file.AccessDeniedException(f.canonical.toString())
                f.io.faults[event] = error
                assertTrue(assertThrows(P2IoException::class.java) { f.store.save(NEW) } === error)
                assertTrue(assertThrows(P2IoException::class.java) { f.store.load() } === error)
                assertEquals(0, f.io.count("attributes:stage"))
                assertEquals(0, f.io.count("create"))
                assertEquals(0, f.io.count("unlink"))
                assertNoPublication(f)
            }
            val missingParent = f.parent.resolve("missing")
            val missingTarget = missingParent.resolve("reminders.nwr")
            val store = FileReminderStore(missingTarget.toFile())
            assertThrows(java.nio.file.NoSuchFileException::class.java) { store.load() }
            assertThrows(java.nio.file.NoSuchFileException::class.java) { store.save(NEW) }
            assertFalse(f.exists(missingParent))
        }
        fixture(true) { f ->
            val error = java.nio.file.NoSuchFileException(f.canonical.toString())
            f.io.faults["read:canonical"] = error
            assertTrue(assertThrows(P2IoException::class.java) { f.store.load() } === error)
            assertEquals(0, f.io.count("create"))
            assertEquals(0, f.io.count("attributes:stage"))
            f.assertOld()
        }
    }

    @Test
    fun Phase2_S06_failed_create_without_stage_or_handle() {
        both { f ->
            val error = P2IoException("create refused")
            f.io.faults["create"] = error
            assertTrue(assertThrows(P2IoException::class.java) { f.store.save(NEW) } === error)
            assertEquals(1, f.io.count("create"))
            assertEquals(0, f.io.count("unlink"))
            assertFalse(f.exists(f.stage))
            assertNoPublication(f, 0)
        }
        // Force a real CREATE_NEW collision at the seam (a controlled namespace
        // change outside normal stable custody), not a fake successful creation.
        both { f ->
            val colliding = byteArrayOf(21, 22, 23)
            f.io.before = { event -> if (event == "create") f.makeStage(colliding) }
            assertThrows(java.nio.file.FileAlreadyExistsException::class.java) { f.store.save(NEW) }
            assertEquals(1, f.io.count("create"))
            assertEquals(0, f.io.count("unlink"))
            assertArrayEquals(colliding, Files.readAllBytes(f.stage))
            assertNoPublication(f, 0)
        }
    }

    @Test
    fun Phase2_S07_create_failure_with_orphan_never_guesses_ownership() = both { f ->
        val orphan = byteArrayOf(9, 8, 7)
        val error = P2IoException("create acknowledgement lost")
        f.io.before = { event -> if (event == "create") f.makeStage(orphan) }
        f.io.faults["create"] = error
        assertTrue(assertThrows(P2IoException::class.java) { f.store.save(NEW) } === error)
        assertEquals(0, f.io.count("unlink"))
        assertArrayEquals(orphan, Files.readAllBytes(f.stage))
        assertNoPublication(f, 0)
        // Safe stale unlink failure is a refusal, not permission to create or move.
        f.io.reset()
        val unlinkError = P2IoException("stale unlink refused")
        f.io.faults["unlink"] = unlinkError
        assertTrue(assertThrows(P2IoException::class.java) { f.store.save(NEW) } === unlinkError)
        assertEquals(1, f.io.count("unlink"))
        assertEquals(0, f.io.count("create"))
        assertArrayEquals(orphan, Files.readAllBytes(f.stage))
        assertNoPublication(f, 0)
        // Owner-read-only stale mode is safe to unlink in the owned directory.
        Files.setPosixFilePermissions(f.stage, setOf(P2Permission.OWNER_READ))
        f.io.reset()
        assertTransaction(f)
        f.store.save(NEW)
        assertOneCommit(f, staleUnlinks = 1)
        assertTrue(f.io.trace.indexOf("unlink") < f.io.trace.indexOf("create"))
        f.assertCommitted()
    }

    @Test
    fun Phase2_S08_positive_partial_writes_are_completed() = both { f ->
        f.io.maxWrite = 3
        assertTransaction(f)
        f.store.save(NEW)
        assertTrue(f.io.writes > 1)
        assertTrue(f.io.writes <= NEW_BYTES.size)
        assertOneCommit(f)
        f.assertCommitted()
    }

    @Test
    fun Phase2_S09_write_failure_before_and_after_partial_progress() {
        for (at in listOf(1, 2)) both { f ->
            f.io.maxWrite = 3
            val error = P2IoException("write $at refused")
            f.io.before = { event ->
                if (event == "write:$at") {
                    assertEquals(if (at == 1) 0L else 3L, Files.size(f.stage))
                    f.assertOld()
                }
            }
            f.io.faults["write:$at"] = error
            assertTrue(assertThrows(P2IoException::class.java) { f.store.save(NEW) } === error)
            assertEquals(at, f.io.writes)
            assertEquals(0, f.io.count("force"))
            assertEquals(1, f.io.count("unlink"))
            assertFalse(f.exists(f.stage))
            assertNoPublication(f, 1)
            assertCleanupAfterAcknowledgedClose(f)
        }
    }

    @Test
    fun Phase2_S10_zero_progress_stops_without_spin() {
        for (invalidCount in listOf(false, true)) both { f ->
            if (invalidCount) f.io.invalidProgressAt = 1 else f.io.zeroAt = 1
            assertThrows(P2IoException::class.java) { f.store.save(NEW) }
            assertEquals(1, f.io.writes)
            assertEquals(0, f.io.count("force"))
            assertEquals(1, f.io.count("unlink"))
            assertFalse(f.exists(f.stage))
            assertNoPublication(f, 1)
            assertCleanupAfterAcknowledgedClose(f)
        }
    }

    @Test
    fun Phase2_S11_force_failure_preserves_canonical_even_with_complete_stage() = both { f ->
        val error = P2IoException("force refused")
        f.io.before = { event -> if (event == "force") assertArrayEquals(NEW_BYTES, Files.readAllBytes(f.stage)) }
        f.io.faults["force"] = error
        assertTrue(assertThrows(P2IoException::class.java) { f.store.save(NEW) } === error)
        assertEquals(1, f.io.count("force"))
        assertEquals(1, f.io.count("unlink"))
        assertFalse(f.exists(f.stage))
        assertNoPublication(f, 1)
        assertCleanupAfterAcknowledgedClose(f)
    }

    @Test
    fun Phase2_S12_close_uncertainty_retains_stage_and_fences_store_and_controller() {
        both { f ->
            val error = P2IoException("close acknowledgement lost")
            f.io.faults["close"] = error
            val failure = assertThrows(P2Recovery::class.java) { f.store.save(NEW) }
            assertEquals(P2Reason.PRECOMMIT_RESOURCE_UNCERTAIN, failure.reason)
            assertTrue(failure.cause === error)
            assertEquals(1, f.io.count("force"))
            assertEquals(0, f.io.count("unlink"))
            assertArrayEquals(NEW_BYTES, Files.readAllBytes(f.stage))
            assertNoPublication(f, 1)
            assertFence(f)
        }
        both { f ->
            val old = if (f.oldPresent) OLD else emptyList()
            val controller = ReminderController(f.store) { "c" }
            f.io.reset()
            f.io.faults["close"] = P2IoException("close acknowledgement lost")
            val failure = assertThrows(P2Recovery::class.java) { controller.create("More") }
            assertEquals(P2Reason.PRECOMMIT_RESOURCE_UNCERTAIN, failure.reason)
            assertTrue(controller.recoveryRequired)
            assertEquals(old, controller.reminders)
            val trace = f.io.trace.toList()
            assertThrows(IllegalStateException::class.java) { controller.create("again") }
            assertEquals(trace, f.io.trace)
            assertNoPublication(f, 1)
            assertFence(f)
        }
    }

    @Test
    fun Phase2_S13_primary_write_or_force_and_secondary_close_failure() {
        for (event in listOf("write:1", "force")) fixture(true) { f ->
            val primary = P2IoException("primary $event")
            val secondary = P2IoException("close acknowledgement lost")
            f.io.faults[event] = primary
            f.io.faults["close"] = secondary
            val failure = assertThrows(P2Recovery::class.java) { f.store.save(NEW) }
            assertEquals(P2Reason.PRECOMMIT_RESOURCE_UNCERTAIN, failure.reason)
            assertTrue(failure.cause === primary)
            assertEquals(1, primary.suppressed.size)
            assertTrue(primary.suppressed[0] === secondary)
            assertEquals(0, f.io.count("unlink"))
            assertTrue(f.exists(f.stage))
            assertNoPublication(f, 1)
            assertFence(f)
        }
    }

    @Test
    fun Phase2_S14_cleanup_failure_preserves_primary_and_later_explicit_retry() {
        both { f ->
            val primary = P2IoException("force refused")
            val cleanup = P2IoException("unlink refused")
            f.io.faults["force"] = primary
            f.io.faults["unlink"] = cleanup
            assertTrue(assertThrows(P2IoException::class.java) { f.store.save(NEW) } === primary)
            assertEquals(1, primary.suppressed.size)
            assertTrue(primary.suppressed[0] === cleanup)
            assertEquals(1, f.io.count("unlink"))
            assertArrayEquals(NEW_BYTES, Files.readAllBytes(f.stage))
            assertNoPublication(f, 1)
            assertCleanupAfterAcknowledgedClose(f)
            f.io.reset()
            assertTransaction(f)
            f.store.save(NEW)
            assertOneCommit(f, staleUnlinks = 1)
            f.assertCommitted()
        }
        // Observe unsafe metadata only at cleanup reinspection, not at admission.
        // The real stage remains a regular owner-only file; the seam models an
        // unsafe observation under controlled conditions, not a hostile race.
        for (unsafeKind in listOf("mode", "type", "owner")) both { f ->
            val primary = P2IoException("force refused before unsafe cleanup: $unsafeKind")
            var forceFailed = false
            var unsafeObservations = 0
            f.io.before = { event ->
                if (event == "force") {
                    assertArrayEquals(NEW_BYTES, Files.readAllBytes(f.stage))
                    forceFailed = true
                }
            }
            f.io.faults["force"] = primary
            f.io.alterAttributes = { path, actual ->
                if (path == f.stage && forceFailed) {
                    // Do not hide a cleanup attempted before close acknowledgement.
                    unsafeObservations += 1
                    object : P2Attributes by actual {
                        override fun permissions(): MutableSet<P2Permission> =
                            if (unsafeKind == "mode") (MODE + P2Permission.GROUP_READ).toMutableSet()
                            else actual.permissions()
                        override fun isRegularFile(): Boolean = unsafeKind != "type" && actual.isRegularFile
                        override fun isOther(): Boolean = unsafeKind == "type" || actual.isOther
                        override fun owner(): java.nio.file.attribute.UserPrincipal =
                            if (unsafeKind == "owner") object : java.nio.file.attribute.UserPrincipal {
                                override fun getName(): String = "fixture-unsafe-cleanup-owner"
                            } else actual.owner()
                    }
                } else actual
            }
            assertTrue(assertThrows(P2IoException::class.java) { f.store.save(NEW) } === primary)
            assertEquals(1, unsafeObservations)
            assertEquals(1, primary.suppressed.size)
            assertTrue(primary.suppressed.single() is IllegalStateException)
            assertEquals(if (unsafeKind == "mode") "Unsafe staging permissions" else "Unsafe staging entry",
                primary.suppressed.single().message)
            assertNoPublication(f, 1)
            assertCleanupAfterAcknowledgedClose(f, expectUnlink = false)
            assertArrayEquals(NEW_BYTES, Files.readAllBytes(f.stage))
            assertEquals(MODE, Files.getPosixFilePermissions(f.stage))
        }
    }

    @Test
    fun Phase2_S15_unsupported_or_mismatched_private_stage_mode() {
        both { f ->
            val error = UnsupportedOperationException("private create attributes unsupported")
            f.io.faults["create"] = error
            assertTrue(assertThrows(UnsupportedOperationException::class.java) { f.store.save(NEW) } === error)
            assertFalse(f.exists(f.stage))
            assertEquals(0, f.io.count("unlink"))
            assertNoPublication(f, 0)
        }
        for (mode in listOf(MODE + P2Permission.GROUP_READ, setOf(P2Permission.OWNER_READ))) both { f ->
            f.io.alterAttributes = { path, actual ->
                if (path == f.stage) object : P2Attributes by actual {
                    override fun permissions(): MutableSet<P2Permission> = mode.toMutableSet()
                } else actual
            }
            assertThrows(IllegalStateException::class.java) { f.store.save(NEW) }
            assertEquals(1, f.io.count("create"))
            assertEquals(0, f.io.writes)
            assertEquals(0, f.io.count("force"))
            assertEquals(0, f.io.count("unlink"))
            assertTrue(f.exists(f.stage))
            assertNoPublication(f, 1)
        }
    }

    @Test
    fun Phase2_S16_unsupported_atomic_move_fences_without_fallback() = both { f ->
        val error = java.nio.file.AtomicMoveNotSupportedException(f.stage.toString(), f.canonical.toString(), "fixture")
        f.io.faults["move"] = error
        assertUnknown(f, error)
    }

    @Test
    fun Phase2_S17_existing_target_refusal_fences_without_delete_first() = fixture(true) { f ->
        val error = java.nio.file.FileAlreadyExistsException(f.canonical.toString())
        f.io.faults["move"] = error
        assertUnknown(f, error)
    }

    @Test
    fun Phase2_S18_generic_move_errors_fence_even_before_action() {
        for (error in listOf(P2IoException("move refused"), SecurityException("move denied"), UnsupportedOperationException("provider refused"))) {
            both { f ->
                f.io.faults["move"] = error
                assertUnknown(f, error)
            }
        }
    }

    @Test
    fun Phase2_S19_actual_move_then_lost_acknowledgement() {
        both { f ->
            assertTransaction(f)
            val error = P2IoException("move acknowledgement lost")
            f.io.afterMove = { throw error }
            val failure = assertThrows(P2Recovery::class.java) { f.store.save(NEW) }
            assertEquals(P2Reason.COMMIT_OUTCOME_UNKNOWN, failure.reason)
            assertTrue(failure.cause === error)
            assertOneCommit(f)
            f.assertCommitted()
            assertFence(f)
            f.assertCommitted()
        }
        // Real store + controller, not only a typed fake store exception.
        both { f ->
            val old = if (f.oldPresent) OLD else emptyList()
            val expected = old + Reminder("c", "More")
            val bytes = ((if (f.oldPresent) OLD_BYTES.toString(Charsets.UTF_8) else "NWR3") +
                "\nc\tTW9yZQ==\t0\t-").toByteArray(Charsets.UTF_8)
            val controller = ReminderController(f.store) { "c" }
            f.io.reset()
            val error = P2IoException("move acknowledgement lost")
            f.io.afterMove = { throw error }
            val failure = assertThrows(P2Recovery::class.java) { controller.create("More") }
            assertEquals(P2Reason.COMMIT_OUTCOME_UNKNOWN, failure.reason)
            assertTrue(failure.cause === error)
            assertTrue(controller.recoveryRequired)
            assertEquals(old, controller.reminders)
            f.assertCommitted(bytes, expected)
            val trace = f.io.trace.toList()
            assertThrows(IllegalStateException::class.java) { controller.remove("c") }
            assertEquals(trace, f.io.trace)
            assertFence(f)
        }
        // Independently prove controller fencing with an injected pre-action move failure.
        both { f ->
            val controller = ReminderController(f.store) { "c" }
            f.io.reset()
            f.io.faults["move"] = P2IoException("move refused")
            val failure = assertThrows(P2Recovery::class.java) { controller.create("More") }
            assertEquals(P2Reason.COMMIT_OUTCOME_UNKNOWN, failure.reason)
            assertTrue(controller.recoveryRequired)
            assertEquals(if (f.oldPresent) OLD else emptyList<Reminder>(), controller.reminders)
            f.assertOld()
            assertFence(f)
        }
    }

    @Test
    fun Phase2_S20_no_fallible_io_after_normal_move_return() = fixture(true) { f ->
        f.io.prohibitAfterMove = true
        assertTransaction(f)
        f.store.save(NEW)
        assertOneCommit(f)
        f.assertCommitted()
    }

    @Test
    fun Phase2_S21_identical_direct_save_may_replace() = fixture(true) { f ->
        assertTransaction(f, OLD_BYTES)
        f.store.save(OLD)
        assertOneCommit(f)
        f.assertCommitted(OLD_BYTES, OLD)
    }

    @Test
    fun Phase2_S22_sticky_store_fence_precedes_validation_and_path_access() {
        for (event in listOf("close", "move")) both { f ->
            f.io.faults[event] = P2IoException("uncertain $event")
            val failure = assertThrows(P2Recovery::class.java) { f.store.save(NEW) }
            assertEquals(if (event == "close") P2Reason.PRECOMMIT_RESOURCE_UNCERTAIN else P2Reason.COMMIT_OUTCOME_UNKNOWN, failure.reason)
            assertFence(f)
            assertFenceBeforeInputAccess(f)
            val stageBytes = Files.readAllBytes(f.stage)
            // Diagnostic read does not clear a fence.
            assertEquals(if (f.oldPresent) OLD else emptyList<Reminder>(), f.store.load())
            assertFence(f)
            assertFenceBeforeInputAccess(f)
            assertArrayEquals(stageBytes, Files.readAllBytes(f.stage))
            f.assertOld()
        }
    }

    @Test
    fun Phase2_S23_fatal_move_error_propagates_with_armed_fence() = fixture(true) { f ->
        val fatal = AssertionError("controlled fatal move error")
        f.io.faults["move"] = fatal
        assertTrue(assertThrows(AssertionError::class.java) { f.store.save(NEW) } === fatal)
        assertEquals(1, f.io.count("move"))
        assertEquals(0, f.io.count("unlink"))
        assertArrayEquals(NEW_BYTES, Files.readAllBytes(f.stage))
        f.assertOld()
        assertFence(f)
    }

    @Test
    fun Phase2_S24_stage_hardlink_alias_is_never_unlinked() = fixture(true) { f ->
        // Real provider support is required for this observation; do not mock success.
        // The canonical mode is set to 0600 so alias, not broad mode, is the refusal.
        Files.setPosixFilePermissions(f.canonical, MODE)
        Files.createLink(f.stage, f.canonical)
        assertThrows(IllegalStateException::class.java) { f.store.save(NEW) }
        assertEquals(1, f.io.count("alias"))
        assertEquals(0, f.io.count("unlink"))
        assertEquals(0, f.io.count("create"))
        assertTrue(Files.isSameFile(f.stage, f.canonical))
        assertArrayEquals(OLD_BYTES, Files.readAllBytes(f.stage))
        assertNoPublication(f)
    }

    @Test
    fun Phase2_S25_unsafe_stage_entries_are_retained_without_following() {
        for (kind in listOf("symlink", "dangling", "directory", "owner", "mode")) both { f ->
            when (kind) {
                "symlink" -> Files.createSymbolicLink(f.stage, f.other)
                "dangling" -> Files.createSymbolicLink(f.stage, f.parent.resolve("absent"))
                "directory" -> {
                    Files.createDirectory(f.stage)
                    Files.write(f.stage.resolve("sentinel"), byteArrayOf(42))
                }
                "owner" -> {
                    f.makeStage(byteArrayOf(4))
                    f.io.alterAttributes = { path, actual ->
                        if (path == f.stage) object : P2Attributes by actual {
                            override fun owner(): java.nio.file.attribute.UserPrincipal =
                                object : java.nio.file.attribute.UserPrincipal {
                                    override fun getName(): String = "fixture-different-owner"
                                }
                        } else actual
                    }
                }
                "mode" -> {
                    f.makeStage(byteArrayOf(4))
                    Files.setPosixFilePermissions(f.stage, MODE + P2Permission.GROUP_READ)
                }
            }
            assertThrows(IllegalStateException::class.java) { f.store.save(NEW) }
            assertTrue(f.exists(f.stage))
            assertEquals(0, f.io.count("unlink"))
            assertEquals(0, f.io.count("create"))
            assertEquals(0, f.io.count("alias"))
            when (kind) {
                "symlink" -> assertEquals(f.other, Files.readSymbolicLink(f.stage))
                "dangling" -> assertEquals(f.parent.resolve("absent"), Files.readSymbolicLink(f.stage))
                "directory" -> assertArrayEquals(byteArrayOf(42), Files.readAllBytes(f.stage.resolve("sentinel")))
                else -> assertArrayEquals(byteArrayOf(4), Files.readAllBytes(f.stage))
            }
            assertNoPublication(f)
        }
    }

    @Test
    fun Phase2_S26_unsafe_canonical_parent_and_unrelated_paths() {
        for (kind in listOf("symlink", "dangling", "directory", "nonregular", "owner")) fixture(false) { f ->
            when (kind) {
                "symlink" -> Files.createSymbolicLink(f.canonical, f.other)
                "dangling" -> Files.createSymbolicLink(f.canonical, f.parent.resolve("absent"))
                "directory" -> {
                    Files.createDirectory(f.canonical)
                    Files.write(f.canonical.resolve("sentinel"), byteArrayOf(42))
                }
                "nonregular" -> {
                    Files.write(f.canonical, OLD_BYTES)
                    f.io.alterAttributes = { path, actual ->
                        if (path == f.canonical) object : P2Attributes by actual {
                            override fun isRegularFile(): Boolean = false
                            override fun isOther(): Boolean = true
                        } else actual
                    }
                }
                "owner" -> {
                    Files.write(f.canonical, OLD_BYTES)
                    f.io.alterAttributes = { path, actual ->
                        if (path == f.canonical) object : P2Attributes by actual {
                            override fun owner(): java.nio.file.attribute.UserPrincipal =
                                object : java.nio.file.attribute.UserPrincipal {
                                    override fun getName(): String = "fixture-different-owner"
                                }
                        } else actual
                    }
                }
            }
            assertThrows(IllegalStateException::class.java) { f.store.load() }
            assertThrows(IllegalStateException::class.java) { f.store.save(NEW) }
            assertEquals(0, f.io.count("attributes:stage"))
            assertEquals(0, f.io.count("unlink"))
            assertEquals(0, f.io.count("create"))
            assertEquals(0, f.io.count("move"))
            assertTrue(f.exists(f.canonical))
            assertFalse(f.exists(f.stage))
            assertArrayEquals(byteArrayOf(12, 34, 56), Files.readAllBytes(f.other))
            when (kind) {
                "symlink" -> assertEquals(f.other, Files.readSymbolicLink(f.canonical))
                "dangling" -> assertEquals(f.parent.resolve("absent"), Files.readSymbolicLink(f.canonical))
                "directory" -> assertArrayEquals(byteArrayOf(42), Files.readAllBytes(f.canonical.resolve("sentinel")))
                else -> assertArrayEquals(OLD_BYTES, Files.readAllBytes(f.canonical))
            }
        }
        fixture(false) { f ->
            val unsafeParent = f.other.resolve("reminders.nwr")
            val store = FileReminderStore(unsafeParent.toFile())
            // Provider may reject real-path resolution or return a non-directory.
            assertThrows(Exception::class.java) { store.load() }
            assertThrows(Exception::class.java) { store.save(NEW) }
            assertArrayEquals(byteArrayOf(12, 34, 56), Files.readAllBytes(f.other))
            val sibling = f.parent.resolve("another.nwr.nwr-stage")
            val newer = f.parent.resolve("reminders.nwr.new")
            Files.write(sibling, byteArrayOf(3))
            Files.write(newer, byteArrayOf(4))
            f.store.save(NEW)
            f.assertCommitted()
            assertArrayEquals(byteArrayOf(3), Files.readAllBytes(sibling))
            assertArrayEquals(byteArrayOf(4), Files.readAllBytes(newer))
        }
    }

    @Test
    fun Phase2_C06_legacy_noops_do_not_access_any_io_or_staging() {
        for (wire in listOf("NWR1\na\tSGVsbG8=", "NWR2\na\tSGVsbG8=\t1")) fixture(false) { f ->
            val original = wire.toByteArray(Charsets.UTF_8)
            Files.write(f.canonical, original)
            val orphan = byteArrayOf(6, 7, 8)
            f.makeStage(orphan)
            var ids = 0
            val controller = ReminderController(f.store) { ids += 1; "new" }
            val done = wire.startsWith("NWR2")
            assertEquals(listOf(Reminder("a", "Hello", done = done)), controller.reminders)
            assertEquals(0, f.io.count("attributes:stage"))
            f.io.reset()
            controller.create("   ")
            controller.remove("missing")
            assertFalse(controller.edit("missing", "new"))
            assertFalse(controller.edit("a", "  "))
            assertTrue(controller.edit("a", " Hello "))
            assertFalse(controller.setDone("missing", true))
            assertTrue(controller.setDone("a", done))
            assertFalse(controller.setTime("missing", LocalDateTime.of(2026, 1, 1, 1, 1, 1)))
            assertTrue(controller.setTime("a", null))
            assertEquals(0, ids)
            assertTrue(f.io.trace.isEmpty())
            assertArrayEquals(original, Files.readAllBytes(f.canonical))
            assertArrayEquals(orphan, Files.readAllBytes(f.stage))
        }
    }
}

// Phase 3: deterministic recovery fixtures. The entire Phase 2 test body above is unchanged.
class ReliablePersistencePhase3Test {
    private companion object {
        val MODE = setOf(P2Permission.OWNER_READ, P2Permission.OWNER_WRITE)
        val NEW_TIME = LocalDateTime.of(2027, 2, 3, 4, 5)
        val OLD_TIME = LocalDateTime.of(2026, 1, 2, 3, 4)
        val INVALID_TIME = LocalDateTime.of(2027, 2, 3, 4, 5, 1)
        val B = Reminder("b", "Café\t\r\n")
        val MORE = Reminder("c", "More")
        val NEW = listOf(Reminder("b", "New", done = true), MORE.copy(time = NEW_TIME))
        val EDGE = listOf(
            Reminder("min", "Old", time = LocalDateTime.of(1, 1, 1, 0, 0)),
            Reminder("max", "Café\t\r\n", done = true, time = LocalDateTime.of(9999, 12, 31, 23, 59)),
            Reminder("leap", "More", time = LocalDateTime.of(2024, 2, 29, 9, 30)),
        )
        // Literal byte oracles, independent of production serialization.
        val WIRES = mapOf(
            "A_create_EXPECTED" to "NWR3\nc\tTW9yZQ==\t0\t-",
            "E" to "NWR3",
            "EDGE" to "NWR3\nmin\tT2xk\t0\t0001-01-01T00:00\nmax\tQ2Fmw6kJDQo=\t1\t9999-12-31T23:59\nleap\tTW9yZQ==\t0\t2024-02-29T09:30",
            "INVALID_EMPTY" to "",
            "INVALID_HEADER" to "NWR4\na\tT2xk\t0\t-",
            "INVALID_L1" to "NWR1\na\tT2xk\nb\t!",
            "INVALID_L2" to "NWR2\na\tT2xk\t1\nb\tQ2Fmw6kJDQo=\t2",
            "INVALID_L3" to "NWR3\na\tT2xk\t1\t2026-01-02T03:04\nb\tQ2Fmw6kJDQo=\t0\t2025-02-29T00:00",
            "L1" to "NWR1\na\tT2xk\nb\tQ2Fmw6kJDQo=",
            "L1_create_EXPECTED" to "NWR3\na\tT2xk\t0\t-\nb\tQ2Fmw6kJDQo=\t0\t-\nc\tTW9yZQ==\t0\t-",
            "L1_edit_EXPECTED" to "NWR3\na\tTmV3\t0\t-\nb\tQ2Fmw6kJDQo=\t0\t-",
            "L1_remove_EXPECTED" to "NWR3\nb\tQ2Fmw6kJDQo=\t0\t-",
            "L1_setDone_EXPECTED" to "NWR3\na\tT2xk\t1\t-\nb\tQ2Fmw6kJDQo=\t0\t-",
            "L1_setTime_EXPECTED" to "NWR3\na\tT2xk\t0\t2027-02-03T04:05\nb\tQ2Fmw6kJDQo=\t0\t-",
            "L2" to "NWR2\na\tT2xk\t1\nb\tQ2Fmw6kJDQo=\t0",
            "L2_create_EXPECTED" to "NWR3\na\tT2xk\t1\t-\nb\tQ2Fmw6kJDQo=\t0\t-\nc\tTW9yZQ==\t0\t-",
            "L2_edit_EXPECTED" to "NWR3\na\tTmV3\t1\t-\nb\tQ2Fmw6kJDQo=\t0\t-",
            "L2_remove_EXPECTED" to "NWR3\nb\tQ2Fmw6kJDQo=\t0\t-",
            "L2_setDone_EXPECTED" to "NWR3\na\tT2xk\t0\t-\nb\tQ2Fmw6kJDQo=\t0\t-",
            "L2_setTime_EXPECTED" to "NWR3\na\tT2xk\t1\t2027-02-03T04:05\nb\tQ2Fmw6kJDQo=\t0\t-",
            "L3" to "NWR3\na\tT2xk\t1\t2026-01-02T03:04\nb\tQ2Fmw6kJDQo=\t0\t-",
            "L3_create_EXPECTED" to "NWR3\na\tT2xk\t1\t2026-01-02T03:04\nb\tQ2Fmw6kJDQo=\t0\t-\nc\tTW9yZQ==\t0\t-",
            "MALFORMED" to "NWR3\na\tT2xk\t2\t-",
            "N" to "NWR3\nb\tTmV3\t1\t-\nc\tTW9yZQ==\t0\t2027-02-03T04:05",
            "PARTIAL" to "NWR3\nb\tTmV3\t1\t-\nc\tTW9",
        )
    }

    private fun wire(name: String): ByteArray = WIRES.getValue(name).toByteArray(Charsets.UTF_8)

    private fun model(name: String): List<Reminder> = when (name) {
        "A", "E" -> emptyList()
        "L1" -> listOf(Reminder("a", "Old"), B)
        "L2" -> listOf(Reminder("a", "Old", done = true), B)
        "L3" -> listOf(Reminder("a", "Old", done = true, time = OLD_TIME), B)
        "N" -> NEW
        "EDGE" -> EDGE
        else -> error("Unknown semantic oracle: $name")
    }

    // All operations are delegated to the accepted real default adapter except at
    // the specifically armed fault boundary. Oracle file reads are separate.
    private class TraceIo(val parent: P2Path, val canonical: P2Path, val stage: P2Path) : ReminderFileIo {
        val events = mutableListOf<String>()
        val faults = mutableMapOf<String, Exception>()
        var before: (String) -> Unit = {}
        var afterMove: () -> Unit = {}
        var alterAttributes: (P2Path, P2Attributes) -> P2Attributes = { _, actual -> actual }
        var maxWrite = Int.MAX_VALUE
        var writeCalls = 0
        var written = 0
        var forced = false
        var closed = false
        var moved = false

        fun reset() {
            events.clear()
            faults.clear()
            before = {}
            afterMove = {}
            alterAttributes = { _, actual -> actual }
            maxWrite = Int.MAX_VALUE
            writeCalls = 0
            written = 0
            forced = false
            closed = false
            moved = false
        }

        private fun event(name: String) {
            assertFalse("I/O after actual move: $name", moved)
            events.add(name)
            before(name)
            faults[name]?.let { throw it }
        }

        private fun label(path: P2Path): String = when (path) {
            parent -> "parent"
            canonical -> "canonical"
            stage -> "stage"
            else -> throw AssertionError("Unexpected persistence path: $path")
        }

        override fun resolveParent(path: P2Path): P2Path {
            assertEquals(parent, path)
            event("resolve")
            return NioReminderFileIo.resolveParent(path)
        }
        override fun attributes(path: P2Path): P2Attributes {
            event("attributes:${label(path)}")
            return alterAttributes(path, NioReminderFileIo.attributes(path))
        }
        override fun checkReadable(path: P2Path, directory: Boolean) {
            assertTrue(path == parent || path == canonical)
            assertEquals(path == parent, directory)
            event("access:${label(path)}")
            NioReminderFileIo.checkReadable(path, directory)
        }
        override fun read(path: P2Path): ByteArray {
            assertEquals(canonical, path)
            event("read:canonical")
            return NioReminderFileIo.read(path)
        }
        override fun sameFile(first: P2Path, second: P2Path): Boolean {
            assertEquals(stage, first)
            assertEquals(canonical, second)
            event("alias")
            return NioReminderFileIo.sameFile(first, second)
        }
        override fun unlink(path: P2Path) {
            assertEquals(stage, path)
            event("unlink")
            NioReminderFileIo.unlink(path)
        }
        override fun createStage(path: P2Path, permissions: Set<P2Permission>): ReminderStageChannel {
            assertEquals(stage, path)
            assertEquals(MODE, permissions)
            event("create")
            val channel = NioReminderFileIo.createStage(path, permissions)
            return object : ReminderStageChannel {
                override fun write(bytes: java.nio.ByteBuffer): Int {
                    writeCalls += 1
                    event("write:$writeCalls")
                    val originalLimit = bytes.limit()
                    if (bytes.remaining() > maxWrite) bytes.limit(bytes.position() + maxWrite)
                    try {
                        val position = bytes.position()
                        val n = channel.write(bytes)
                        assertTrue(n > 0)
                        assertEquals(n, bytes.position() - position)
                        written += n
                        return n
                    } finally {
                        bytes.limit(originalLimit)
                    }
                }
                override fun force(metadata: Boolean) {
                    assertTrue(metadata)
                    event("force")
                    channel.force(metadata)
                    forced = true
                }
                override fun close() {
                    // A fixture never deliberately leaks a real descriptor.
                    channel.close()
                    event("close")
                    closed = true
                }
            }
        }
        override fun atomicMove(stage: P2Path, canonical: P2Path) {
            assertEquals(this.stage, stage)
            assertEquals(this.canonical, canonical)
            event("move")
            NioReminderFileIo.atomicMove(stage, canonical)
            moved = true
            afterMove()
        }
    }

    private data class Metadata(
        val regular: Boolean, val directory: Boolean, val link: Boolean, val other: Boolean,
        val owner: java.nio.file.attribute.UserPrincipal, val group: java.nio.file.attribute.GroupPrincipal,
        val permissions: Set<P2Permission>, val fileKey: Any?, val size: Long,
        val modified: java.nio.file.attribute.FileTime, val accessed: java.nio.file.attribute.FileTime,
        val created: java.nio.file.attribute.FileTime,
    )

    private fun metadata(path: P2Path): Metadata? {
        val a = try {
            Files.readAttributes(path, P2Attributes::class.java, java.nio.file.LinkOption.NOFOLLOW_LINKS)
        } catch (_: java.nio.file.NoSuchFileException) {
            return null
        }
        return Metadata(a.isRegularFile, a.isDirectory, a.isSymbolicLink, a.isOther,
            a.owner(), a.group(), a.permissions().toSet(), a.fileKey(), a.size(),
            a.lastModifiedTime(), a.lastAccessTime(), a.creationTime())
    }

    private inner class Fixture(val parent: P2Path, val old: String) {
        val canonical = parent.resolve("reminders-v1.txt")
        val stage = parent.resolve("reminders-v1.txt.nwr-stage")
        val io = TraceIo(parent, canonical, stage)
        val store = FileReminderStore(canonical.toFile(), io)
        var ids = 0
        fun controller(): ReminderController = ReminderController(store) { ids += 1; "c" }
        fun freshIo() = TraceIo(parent, canonical, stage)
        fun freshStore(observer: TraceIo) = FileReminderStore(canonical.toFile(), observer)

        fun assertRaw(path: P2Path, name: String) {
            if (name == "A" || name == "absent") assertEquals(null, metadata(path))
            else assertArrayEquals(wire(name), Files.readAllBytes(path))
        }
        fun stage(name: String) {
            Files.createFile(stage, java.nio.file.attribute.PosixFilePermissions.asFileAttribute(MODE))
            Files.write(stage, wire(name))
            assertEquals(MODE, Files.getPosixFilePermissions(stage))
        }
        fun newerStage() {
            // Fixed distinct times, independent of timing and filesystem precision at the ms scale.
            Files.setLastModifiedTime(canonical, java.nio.file.attribute.FileTime.fromMillis(1_600_000_000_000L))
            Files.setLastModifiedTime(stage, java.nio.file.attribute.FileTime.fromMillis(1_700_000_000_000L))
            assertTrue(Files.getLastModifiedTime(stage) > Files.getLastModifiedTime(canonical))
        }
    }

    private fun case(id: String, old: String, stage: String = "absent", action: (Fixture) -> Unit) {
        val parent = Files.createTempDirectory("nwr-phase3-").toRealPath()
        try {
            val f = Fixture(parent, old)
            if (old != "A") Files.write(f.canonical, wire(old))
            if (stage != "absent") f.stage(stage)
            action(f)
        } catch (failure: Exception) {
            throw AssertionError("Phase 3 subcase $id", failure)
        } catch (failure: AssertionError) {
            throw AssertionError("Phase 3 subcase $id", failure)
        } finally {
            // Files.walk without FOLLOW_LINKS, confined to this test-owned root.
            Files.walk(parent).use { paths ->
                paths.sorted(java.util.Comparator.reverseOrder<P2Path>()).forEach { Files.delete(it) }
            }
        }
        println("NUDGEWHEN_PHASE3_CASE_PASS $id")
    }

    private fun loadTrace(present: Boolean): List<String> =
        listOf("resolve", "attributes:parent", "access:parent", "attributes:canonical") +
            (if (present) listOf("access:canonical", "read:canonical") else emptyList())

    private fun savePrefix(present: Boolean): List<String> =
        listOf("resolve", "attributes:parent", "access:parent", "attributes:canonical") +
            (if (present) listOf("access:canonical") else emptyList()) + "attributes:stage"

    private fun assertPure(f: Fixture, name: String, observer: TraceIo = f.io, store: FileReminderStore = f.store) {
        assertEquals(model(name), store.load())
        assertEquals(loadTrace(name != "A"), observer.events)
    }
    private fun freshPure(f: Fixture, name: String) {
        val observer = f.freshIo()
        assertPure(f, name, observer, f.freshStore(observer))
    }
    private fun assertStage(f: Fixture, before: Metadata?, name: String) {
        // Metadata comparison MUST precede the oracle's own stage read.
        assertEquals(before, metadata(f.stage))
        f.assertRaw(f.stage, name)
    }

    private fun assertPublication(f: Fixture, expected: String, stale: Boolean = false, actualMove: Boolean = true) {
        val present = f.old != "A"
        val alias = if (present) listOf("alias") else emptyList()
        val expectedTrace = savePrefix(present) +
            (if (stale) alias + "unlink" else emptyList()) +
            listOf("create", "attributes:stage") + alias +
            (1..f.io.writeCalls).map { "write:$it" } + listOf("force", "close", "move")
        assertTrue(f.io.writeCalls > 0)
        assertEquals(wire(expected).size, f.io.written)
        assertTrue(f.io.forced)
        assertTrue(f.io.closed)
        assertEquals(actualMove, f.io.moved)
        assertEquals(expectedTrace, f.io.events)
    }

    private fun armCommitOracle(f: Fixture, expected: String, oldState: () -> Unit = {}) {
        f.io.before = { event ->
            oldState()
            if (event == "move") {
                assertTrue(f.io.forced)
                assertTrue(f.io.closed)
                assertEquals(wire(expected).size, f.io.written)
                assertEquals(MODE, Files.getPosixFilePermissions(f.stage))
                f.assertRaw(f.canonical, f.old)
                f.assertRaw(f.stage, expected)
            }
        }
    }

    private fun assertPublished(f: Fixture, expected: String, values: List<Reminder>) {
        f.assertRaw(f.canonical, expected)
        assertEquals(null, metadata(f.stage))
        val observer = f.freshIo()
        assertEquals(values, f.freshStore(observer).load())
        assertEquals(loadTrace(true), observer.events)
    }

    private fun pureCase(id: String, old: String, stage: String, newer: Boolean = false) = case(id, old, stage) { f ->
        if (newer) f.newerStage()
        val before = metadata(f.stage)
        assertPure(f, old)
        assertStage(f, before, stage)
        f.assertRaw(f.canonical, old)
    }

    private fun invalidCase(id: String, old: String, stage: String, controllerToo: Boolean) = case(id, old, stage) { f ->
        val before = metadata(f.stage)
        assertThrows(IllegalStateException::class.java) { f.store.load() }
        assertEquals(loadTrace(true), f.io.events)
        if (controllerToo) {
            val observer = f.freshIo()
            assertThrows(IllegalStateException::class.java) {
                ReminderController(f.freshStore(observer)) { f.ids += 1; "c" }
            }
            assertEquals(0, f.ids)
            assertEquals(loadTrace(true), observer.events)
        }
        assertStage(f, before, stage)
        f.assertRaw(f.canonical, old)
    }

    private fun readFailureCase(id: String, old: String, boundary: String, kind: String) = case(id, old, "N") { f ->
        val before = metadata(f.stage)
        val failure = when (kind) {
            "denied" -> java.nio.file.AccessDeniedException(f.canonical.toString())
            "missing" -> java.nio.file.NoSuchFileException(f.canonical.toString())
            "io" -> P2IoException("read boundary: $boundary")
            else -> error("Unknown fault kind")
        }
        f.io.faults[boundary] = failure
        assertTrue(assertThrows(P2IoException::class.java) { f.store.load() } === failure)
        val full = loadTrace(true)
        assertTrue(boundary in full)
        assertEquals(full.take(full.indexOf(boundary) + 1), f.io.events)
        freshPure(f, old)
        assertStage(f, before, "N")
        f.assertRaw(f.canonical, old)
    }

    private fun noOpCase(id: String, old: String, stage: String) = case(id, old, stage) { f ->
        val before = metadata(f.stage)
        val c = f.controller()
        assertEquals(model(old), c.reminders)
        assertEquals(loadTrace(true), f.io.events)
        f.io.reset()
        c.create(" \t "); assertTrue(f.io.events.isEmpty())
        c.remove("missing"); assertTrue(f.io.events.isEmpty())
        assertFalse(c.edit("missing", "New")); assertTrue(f.io.events.isEmpty())
        assertFalse(c.edit("a", " \t ")); assertTrue(f.io.events.isEmpty())
        assertTrue(c.edit("a", " Old ")); assertTrue(f.io.events.isEmpty())
        assertFalse(c.setDone("missing", true)); assertTrue(f.io.events.isEmpty())
        assertTrue(c.setDone("a", model(old).first().done)); assertTrue(f.io.events.isEmpty())
        assertFalse(c.setTime("missing", INVALID_TIME)); assertTrue(f.io.events.isEmpty())
        assertTrue(c.setTime("a", null)); assertTrue(f.io.events.isEmpty())
        assertEquals(0, f.ids)
        assertFalse(c.recoveryRequired)
        assertEquals(model(old), c.reminders)
        assertStage(f, before, stage)
        f.assertRaw(f.canonical, old)
    }

    private fun effectiveCase(id: String, old: String, operation: String, expected: String) = case(id, old) { f ->
        val original = model(old)
        val c = f.controller()
        assertEquals(original, c.reminders)
        assertEquals(loadTrace(true), f.io.events)
        f.assertRaw(f.canonical, old)
        assertEquals(null, metadata(f.stage))
        f.io.reset()
        armCommitOracle(f, expected) { assertEquals(original, c.reminders) }
        val values = when (operation) {
            "create" -> { c.create("More"); original + MORE }
            "remove" -> { c.remove("a"); listOf(B) }
            "edit" -> { assertTrue(c.edit("a", "New")); listOf(original.first().copy(text = "New"), B) }
            "setDone" -> { assertTrue(c.setDone("a", !original.first().done)); listOf(original.first().copy(done = !original.first().done), B) }
            "setTime" -> { assertTrue(c.setTime("a", NEW_TIME)); listOf(original.first().copy(time = NEW_TIME), B) }
            else -> error("Unknown effective operation")
        }
        assertPublication(f, expected)
        assertEquals(if (operation == "create") 1 else 0, f.ids)
        assertFalse(c.recoveryRequired)
        assertEquals(values, c.reminders)
        assertPublished(f, expected, values)
    }

    private fun armPrepublicationFault(f: Fixture, kind: String, expected: String): P2IoException {
        val failure = P2IoException("prepublication: $kind")
        when (kind) {
            "partial" -> {
                f.io.maxWrite = 3
                f.io.faults["write:2"] = failure
                f.io.before = { event -> if (event == "write:2") {
                    assertTrue(f.io.written in 1 until wire(expected).size)
                    assertArrayEquals(wire(expected).copyOf(f.io.written), Files.readAllBytes(f.stage))
                    f.assertRaw(f.canonical, f.old)
                } }
            }
            "force" -> {
                f.io.faults["force"] = failure
                f.io.before = { event -> if (event == "force") {
                    assertEquals(wire(expected).size, f.io.written)
                    f.assertRaw(f.stage, expected)
                    f.assertRaw(f.canonical, f.old)
                } }
            }
            else -> error("Unknown prepublication fault")
        }
        return failure
    }

    private fun assertPrepublicationFailure(f: Fixture, kind: String, expected: String) {
        assertFalse(f.io.forced)
        assertTrue(f.io.closed)
        assertFalse(f.io.moved)
        if (kind == "partial") {
            assertEquals(2, f.io.writeCalls)
            assertTrue(f.io.written in 1 until wire(expected).size)
        } else {
            assertTrue(f.io.writeCalls > 0)
            assertEquals(wire(expected).size, f.io.written)
        }
        val alias = if (f.old != "A") listOf("alias") else emptyList()
        val trace = savePrefix(f.old != "A") + listOf("create", "attributes:stage") + alias +
            (1..f.io.writeCalls).map { "write:$it" } +
            (if (kind == "force") listOf("force") else emptyList()) +
            listOf("close", "attributes:stage") + alias + "unlink"
        assertEquals(trace, f.io.events)
        assertEquals(null, metadata(f.stage))
        f.assertRaw(f.canonical, f.old)
        freshPure(f, f.old)
    }

    private fun prepublicationCase(id: String, old: String, kind: String) {
        val invalid = kind == "invalidId" || kind == "invalidTime"
        case(id, old, if (invalid) "N" else "absent") { f ->
            if (invalid) {
                val before = metadata(f.stage)
                val bad = when (kind) {
                    "invalidId" -> Reminder("bad\tid", "More")
                    "invalidTime" -> MORE.copy(time = INVALID_TIME)
                    else -> error("Unknown invalid candidate")
                }
                assertThrows(IllegalArgumentException::class.java) { f.store.save(listOf(NEW.first(), bad)) }
                assertTrue(f.io.events.isEmpty())
                freshPure(f, old)
                assertStage(f, before, "N")
                f.assertRaw(f.canonical, old)
            } else {
                val failure = armPrepublicationFault(f, kind, "N")
                assertTrue(assertThrows(P2IoException::class.java) { f.store.save(NEW) } === failure)
                assertPrepublicationFailure(f, kind, "N")
            }
            // Deliberate later explicit save after independently observing old bytes;
            // no automatic retry. Establish that ordinary failure left no sticky fence.
            f.io.reset()
            armCommitOracle(f, "N")
            f.store.save(NEW)
            assertPublication(f, "N", stale = invalid)
            assertPublished(f, "N", NEW)
        }
    }

    private fun assertFenced(f: Fixture, c: ReminderController, stale: List<Reminder>) {
        val trace = f.io.events.toList()
        val ids = f.ids
        assertTrue(c.recoveryRequired)
        assertEquals(stale, c.reminders)
        val attempts: List<() -> Unit> = listOf(
            { c.create("More") }, { c.create(" ") },
            { c.remove("a") }, { c.remove("missing") },
            { c.edit("a", "New"); Unit }, { c.edit("missing", " "); Unit },
            { c.setDone("a", true); Unit }, { c.setDone("missing", false); Unit },
            { c.setTime("a", NEW_TIME); Unit }, { c.setTime("missing", INVALID_TIME); Unit },
            { f.store.save(NEW) }, { f.store.save(listOf(Reminder("bad\tid", "More"))) },
        )
        for (attempt in attempts) {
            val error = assertThrows(IllegalStateException::class.java) { attempt() }
            assertEquals("Persistence recovery requires a fresh process", error.message)
            assertEquals(trace, f.io.events)
            assertEquals(ids, f.ids)
            assertEquals(stale, c.reminders)
            assertTrue(c.recoveryRequired)
        }
    }

    private fun unknownCase(id: String, old: String, kind: String, expected: String) = case(id, old) { f ->
        val c = f.controller()
        val stale = model(old)
        assertEquals(stale, c.reminders)
        assertEquals(loadTrace(old != "A"), f.io.events)
        f.io.reset()
        armCommitOracle(f, expected) { assertEquals(stale, c.reminders) }
        val failure = if (kind == "unsupported") {
            java.nio.file.AtomicMoveNotSupportedException(f.stage.toString(), f.canonical.toString(), "fixture")
        } else P2IoException("fixture $kind")
        val actual = kind == "lostAck"
        when (kind) {
            "lostAck" -> f.io.afterMove = {
                f.assertRaw(f.canonical, expected)
                assertEquals(null, metadata(f.stage))
                assertEquals(stale, c.reminders)
                throw failure
            }
            "unsupported", "io" -> f.io.faults["move"] = failure
            else -> error("Unknown move fault")
        }
        val error = assertThrows(P2Recovery::class.java) { c.create("More") }
        assertEquals(P2Reason.COMMIT_OUTCOME_UNKNOWN, error.reason)
        assertTrue(error.cause === failure)
        assertEquals(1, f.ids)
        assertPublication(f, expected, actualMove = actual)
        f.assertRaw(f.canonical, if (actual) expected else old)
        f.assertRaw(f.stage, if (actual) "absent" else expected)
        assertFenced(f, c, stale)
        f.io.reset() // Trace only; never clear the actual store/controller fence.
        val stageBefore = metadata(f.stage)
        val values = if (actual) stale + MORE else stale
        assertEquals(values, f.store.load())
        assertEquals(loadTrace(actual || old != "A"), f.io.events)
        assertFenced(f, c, stale)
        assertStage(f, stageBefore, if (actual) "absent" else expected)
        // Fresh owner is a JVM fixture, not an actual Android process restart.
        val freshStageBefore = metadata(f.stage)
        val observer = f.freshIo()
        val fresh = ReminderController(f.freshStore(observer)) { throw AssertionError("Unexpected fresh-owner id") }
        assertEquals(values, fresh.reminders)
        assertFalse(fresh.recoveryRequired)
        assertEquals(loadTrace(actual || old != "A"), observer.events)
        f.assertRaw(f.canonical, if (actual) expected else old)
        assertStage(f, freshStageBefore, if (actual) "absent" else expected)
    }

    private fun unrelated(f: Fixture): Map<P2Path, String> = linkedMapOf(
        f.parent.resolve("reminders-v1.txt.bak") to "L1",
        f.parent.resolve("reminders-v1.txt.new") to "L2",
        f.parent.resolve("unrelated.txt") to "L3",
        f.parent.resolve("another.nwr") to "EDGE",
        f.parent.resolve("another.nwr.nwr-stage") to "N",
    ).also { entries -> entries.forEach { (path, name) ->
        Files.createFile(path, java.nio.file.attribute.PosixFilePermissions.asFileAttribute(MODE))
        Files.write(path, wire(name))
    } }

    private fun assertUnrelated(f: Fixture, entries: Map<P2Path, String>, before: Map<P2Path, Metadata?>) {
        // Observe ALL metadata before any oracle content read.
        assertEquals(before, entries.keys.associateWith { metadata(it) })
        entries.forEach { (path, name) -> f.assertRaw(path, name) }
    }

    private fun interruptedCase(id: String, old: String, stage: String) = case(id, old, stage) { f ->
        val entries = unrelated(f)
        val siblingBefore = entries.keys.associateWith { metadata(it) }
        val stageBefore = metadata(f.stage)
        assertPure(f, old)
        assertStage(f, stageBefore, stage)
        f.assertRaw(f.canonical, old)
        f.io.reset()
        armCommitOracle(f, "N")
        f.store.save(NEW)
        assertPublication(f, "N", stale = true)
        assertPublished(f, "N", NEW)
        assertUnrelated(f, entries, siblingBefore)
    }

    private fun unsafeStageCase(id: String, old: String, kind: String) = case(id, old) { f ->
        var extra: P2Path? = null
        val symlink = kind == "symlink" || kind == "dangling"
        when (kind) {
            "symlink", "dangling" -> {
                val target = f.parent.resolve("stage-link-target")
                extra = target
                if (kind == "symlink") Files.write(target, wire("N"))
                Files.createSymbolicLink(f.stage, target.fileName)
            }
            "directory" -> {
                Files.createDirectory(f.stage)
                val child = f.stage.resolve("child")
                extra = child
                Files.write(child, wire("N"))
            }
            "hardlink" -> {
                Files.setPosixFilePermissions(f.canonical, MODE)
                Files.createLink(f.stage, f.canonical)
            }
            else -> {
                f.stage("N")
                if (kind == "broadMode") Files.setPosixFilePermissions(f.stage, MODE + P2Permission.GROUP_READ)
            }
        }
        val stageBefore = checkNotNull(metadata(f.stage))
        val extraBefore = extra?.let { metadata(it) }
        // A canonical read is permitted; a hardlink alias may share the changed atime.
        fun unchangedStageMetadata() {
            val after = checkNotNull(metadata(f.stage))
            assertEquals(stageBefore, if (kind == "hardlink") after.copy(accessed = stageBefore.accessed) else after)
        }
        assertPure(f, old)
        unchangedStageMetadata()
        f.io.reset()
        val failure = when (kind) {
            "unlink" -> P2IoException("stale unlink refused").also { f.io.faults["unlink"] = it }
            "attributes" -> P2IoException("stale attributes unavailable").also { f.io.faults["attributes:stage"] = it }
            "sameFile" -> P2IoException("alias inspection unavailable").also { f.io.faults["alias"] = it }
            else -> null
        }
        if (kind == "nonregular" || kind == "owner") {
            f.io.alterAttributes = { path, actual ->
                if (path == f.stage) object : P2Attributes by actual {
                    override fun isRegularFile(): Boolean = kind != "nonregular" && actual.isRegularFile
                    override fun isOther(): Boolean = kind == "nonregular" || actual.isOther
                    override fun owner(): java.nio.file.attribute.UserPrincipal =
                        if (kind == "owner") object : java.nio.file.attribute.UserPrincipal {
                            override fun getName(): String = "phase3-injected-other-owner"
                        } else actual.owner()
                } else actual
            }
        }
        if (failure != null) {
            assertTrue(assertThrows(P2IoException::class.java) { f.store.save(NEW) } === failure)
        } else {
            val rejected = assertThrows(IllegalStateException::class.java) { f.store.save(NEW) }
            val message = when (kind) {
                "broadMode" -> "Unsafe staging permissions"
                "hardlink" -> "Staging entry aliases the canonical file"
                else -> "Unsafe staging entry"
            }
            assertEquals(message, rejected.message)
        }
        val suffix = when (kind) {
            "unlink" -> (if (old != "A") listOf("alias") else emptyList()) + "unlink"
            "sameFile", "hardlink" -> listOf("alias")
            else -> emptyList()
        }
        assertEquals(savePrefix(old != "A") + suffix, f.io.events)
        assertEquals(0, f.io.writeCalls)
        assertFalse(f.io.forced)
        assertFalse(f.io.closed)
        assertFalse(f.io.moved)
        unchangedStageMetadata()
        freshPure(f, old)
        unchangedStageMetadata()
        extra?.let { assertEquals(extraBefore, metadata(it)) }
        f.assertRaw(f.canonical, old)
        when {
            symlink -> {
                assertEquals(checkNotNull(extra).fileName, Files.readSymbolicLink(f.stage))
                f.assertRaw(checkNotNull(extra), if (kind == "dangling") "A" else "N")
            }
            kind == "directory" -> f.assertRaw(checkNotNull(extra), "N")
            kind == "hardlink" -> {
                assertTrue(Files.isSameFile(f.stage, f.canonical))
                f.assertRaw(f.stage, old)
            }
            else -> f.assertRaw(f.stage, "N")
        }
    }

    private fun codecCase(id: String, old: String) = case(id, old) { f ->
        val values = f.store.load()
        assertEquals(model(old), values)
        assertEquals(loadTrace(true), f.io.events)
        f.assertRaw(f.canonical, old)
        f.io.reset()
        armCommitOracle(f, old)
        f.store.save(values)
        assertPublication(f, old)
        assertPublished(f, old, values)
        // The literal wire fixture, not the serializer, supplies the oracle.
        assertFalse(wire(old).last() == '\n'.code.toByte())
    }

    private fun unrelatedCase(id: String, old: String, stage: String, forceFailure: Boolean) = case(id, old, stage) { f ->
        val entries = unrelated(f)
        val loadBefore = entries.keys.associateWith { metadata(it) }
        val stageBefore = metadata(f.stage)
        assertPure(f, old)
        assertStage(f, stageBefore, stage)
        f.assertRaw(f.canonical, old)
        assertUnrelated(f, entries, loadBefore)
        val before = entries.keys.associateWith { metadata(it) }
        f.io.reset()
        if (forceFailure) {
            val failure = armPrepublicationFault(f, "force", "N")
            assertTrue(assertThrows(P2IoException::class.java) { f.store.save(NEW) } === failure)
            assertPrepublicationFailure(f, "force", "N")
        } else {
            armCommitOracle(f, "N")
            f.store.save(NEW)
            assertPublication(f, "N", stale = stage != "absent")
            assertPublished(f, "N", NEW)
        }
        assertUnrelated(f, entries, before)
    }

    @Test
    fun Phase3_R01_absence_ignores_orphan_stage() {
        pureCase("R01-01", "A", "absent")
        pureCase("R01-02", "A", "PARTIAL")
        pureCase("R01-03", "A", "N")
    }

    @Test
    fun Phase3_R02_canonical_outranks_every_stage() {
        pureCase("R02-01", "L1", "PARTIAL", newer = true)
        pureCase("R02-02", "L1", "MALFORMED", newer = true)
        pureCase("R02-03", "L1", "N", newer = true)
        pureCase("R02-04", "L2", "PARTIAL", newer = true)
        pureCase("R02-05", "L2", "MALFORMED", newer = true)
        pureCase("R02-06", "L2", "N", newer = true)
        pureCase("R02-07", "L3", "PARTIAL", newer = true)
        pureCase("R02-08", "L3", "MALFORMED", newer = true)
        pureCase("R02-09", "L3", "N", newer = true)
        pureCase("R02-10", "E", "PARTIAL", newer = true)
        pureCase("R02-11", "E", "MALFORMED", newer = true)
        pureCase("R02-12", "E", "N", newer = true)
    }

    @Test
    fun Phase3_R03_invalid_canonical_never_promotes_stage() {
        invalidCase("R03-01", "INVALID_L1", "N", controllerToo = true)
        invalidCase("R03-02", "INVALID_L2", "N", controllerToo = true)
        invalidCase("R03-03", "INVALID_L3", "N", controllerToo = true)
        invalidCase("R03-04", "INVALID_HEADER", "N", controllerToo = true)
        invalidCase("R03-05", "INVALID_EMPTY", "N", controllerToo = true)
    }

    @Test
    fun Phase3_R04_read_failures_are_not_absence() {
        readFailureCase("R04-01", "L1", "attributes:canonical", "denied")
        readFailureCase("R04-02", "L1", "attributes:canonical", "io")
        readFailureCase("R04-03", "L1", "access:canonical", "denied")
        readFailureCase("R04-04", "L1", "read:canonical", "io")
        readFailureCase("R04-05", "L1", "read:canonical", "missing")
        readFailureCase("R04-06", "L2", "attributes:canonical", "denied")
        readFailureCase("R04-07", "L2", "attributes:canonical", "io")
        readFailureCase("R04-08", "L2", "access:canonical", "denied")
        readFailureCase("R04-09", "L2", "read:canonical", "io")
        readFailureCase("R04-10", "L2", "read:canonical", "missing")
    }

    @Test
    fun Phase3_R05_legacy_load_and_all_noops_are_pure() {
        noOpCase("R05-01", "L1", "absent")
        noOpCase("R05-02", "L1", "N")
        noOpCase("R05-03", "L2", "absent")
        noOpCase("R05-04", "L2", "N")
    }

    @Test
    fun Phase3_R06_first_effective_operation_migrates_legacy_atomically() {
        effectiveCase("R06-01", "L1", "create", "L1_create_EXPECTED")
        effectiveCase("R06-02", "L1", "remove", "L1_remove_EXPECTED")
        effectiveCase("R06-03", "L1", "edit", "L1_edit_EXPECTED")
        effectiveCase("R06-04", "L1", "setDone", "L1_setDone_EXPECTED")
        effectiveCase("R06-05", "L1", "setTime", "L1_setTime_EXPECTED")
        effectiveCase("R06-06", "L2", "create", "L2_create_EXPECTED")
        effectiveCase("R06-07", "L2", "remove", "L2_remove_EXPECTED")
        effectiveCase("R06-08", "L2", "edit", "L2_edit_EXPECTED")
        effectiveCase("R06-09", "L2", "setDone", "L2_setDone_EXPECTED")
        effectiveCase("R06-10", "L2", "setTime", "L2_setTime_EXPECTED")
    }

    @Test
    fun Phase3_R07_legacy_prepublication_failure_preserves_raw_bytes() {
        prepublicationCase("R07-01", "L1", "invalidId")
        prepublicationCase("R07-02", "L1", "invalidTime")
        prepublicationCase("R07-03", "L1", "partial")
        prepublicationCase("R07-04", "L1", "force")
        prepublicationCase("R07-05", "L2", "invalidId")
        prepublicationCase("R07-06", "L2", "invalidTime")
        prepublicationCase("R07-07", "L2", "partial")
        prepublicationCase("R07-08", "L2", "force")
    }

    @Test
    fun Phase3_R08_legacy_move_refusal_never_falls_back() {
        unknownCase("R08-01", "L1", "unsupported", "L1_create_EXPECTED")
        unknownCase("R08-02", "L1", "io", "L1_create_EXPECTED")
        unknownCase("R08-03", "L2", "unsupported", "L2_create_EXPECTED")
        unknownCase("R08-04", "L2", "io", "L2_create_EXPECTED")
    }

    @Test
    fun Phase3_R09_fresh_owner_recovers_interrupted_staging_only_on_save() {
        interruptedCase("R09-01", "A", "PARTIAL")
        interruptedCase("R09-02", "A", "EDGE")
        interruptedCase("R09-03", "L3", "PARTIAL")
        interruptedCase("R09-04", "L3", "EDGE")
    }

    @Test
    fun Phase3_R10_unsafe_stale_stage_does_not_block_pure_load() {
        unsafeStageCase("R10-01", "L3", "unlink")
        unsafeStageCase("R10-02", "L3", "attributes")
        unsafeStageCase("R10-03", "L3", "symlink")
        unsafeStageCase("R10-04", "L3", "dangling")
        unsafeStageCase("R10-05", "L3", "directory")
        unsafeStageCase("R10-06", "L3", "nonregular")
        unsafeStageCase("R10-07", "L3", "owner")
        unsafeStageCase("R10-08", "L3", "broadMode")
        unsafeStageCase("R10-09", "L3", "hardlink")
        unsafeStageCase("R10-10", "L3", "sameFile")
        unsafeStageCase("R10-11", "A", "unlink")
    }

    @Test
    fun Phase3_R11_actual_move_lost_ack_recovers_exact_new_bytes() {
        unknownCase("R11-01", "A", "lostAck", "A_create_EXPECTED")
        unknownCase("R11-02", "L1", "lostAck", "L1_create_EXPECTED")
        unknownCase("R11-03", "L2", "lostAck", "L2_create_EXPECTED")
        unknownCase("R11-04", "L3", "lostAck", "L3_create_EXPECTED")
    }

    @Test
    fun Phase3_R12_frozen_codec_golden_and_rejection_replay() {
        codecCase("R12-01", "E")
        codecCase("R12-02", "L3")
        codecCase("R12-03", "EDGE")
        invalidCase("R12-04", "INVALID_L1", "absent", controllerToo = false)
        invalidCase("R12-05", "INVALID_L2", "absent", controllerToo = false)
        invalidCase("R12-06", "INVALID_L3", "absent", controllerToo = false)
        invalidCase("R12-07", "INVALID_HEADER", "absent", controllerToo = false)
        invalidCase("R12-08", "INVALID_EMPTY", "absent", controllerToo = false)
    }

    @Test
    fun Phase3_R13_unrelated_siblings_are_never_recovery_authority() {
        unrelatedCase("R13-01", "A", "absent", forceFailure = false)
        unrelatedCase("R13-02", "L3", "PARTIAL", forceFailure = false)
        unrelatedCase("R13-03", "L1", "absent", forceFailure = true)
    }
}
