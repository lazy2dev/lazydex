package app.lazydex.ui.settings

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CreateBackupStateTest {

    @Test
    fun `default state selects all types and allows creation`() {
        val state = CreateBackupState()
        assertTrue(state.allSelected)
        assertTrue(state.canCreate)
        assertEquals(emptySet<String>(), state.toBackupExportOptions().selectedTypes)
    }

    @Test
    fun `toggleAll false clears types and disables creation`() {
        val state = CreateBackupState().toggleAll(false)
        assertFalse(state.allSelected)
        assertFalse(state.canCreate)
        assertEquals(emptySet<String>(), state.selectedTypes)
    }

    @Test
    fun `unchecking one type exports only remaining subset`() {
        val state = CreateBackupState().toggleType("ANIME", false)
        assertFalse(state.allSelected)
        assertTrue(state.canCreate)
        val options = state.toBackupExportOptions()
        assertFalse("ANIME" in options.selectedTypes)
        assertTrue("NOVEL" in options.selectedTypes)
    }

    @Test
    fun `options propagate to BackupExportOptions`() {
        val state = CreateBackupState(
            includeCovers = false,
            excludeAniList = true,
        )
        val options = state.toBackupExportOptions()
        assertFalse(options.includeCovers)
        assertTrue(options.excludeAniList)
    }

    @Test
    fun `withAvailableTypes adds custom types to selection when allSelected`() {
        val updated = CreateBackupState()
            .withAvailableTypes(DEFAULT_BACKUP_TYPES + "CUSTOM_1234ABCD")
        assertTrue(updated.allSelected)
        assertTrue("CUSTOM_1234ABCD" in updated.selectedTypes)
        assertEquals(emptySet<String>(), updated.toBackupExportOptions().selectedTypes)

        val uncheckedCustom = updated.toggleType("CUSTOM_1234ABCD", false)
        assertFalse(uncheckedCustom.allSelected)
        assertFalse("CUSTOM_1234ABCD" in uncheckedCustom.toBackupExportOptions().selectedTypes)
        assertEquals(uncheckedCustom, uncheckedCustom.withAvailableTypes(DEFAULT_BACKUP_TYPES + "CUSTOM_1234ABCD"))
    }
}
