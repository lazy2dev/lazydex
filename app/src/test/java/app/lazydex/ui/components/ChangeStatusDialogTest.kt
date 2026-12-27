package app.lazydex.ui.components

import app.lazydex.domain.model.UserStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ChangeStatusDialogTest {

    @Test
    fun `resolveInitialBatchStatus returns null for empty collection`() {
        assertNull(resolveInitialBatchStatus(emptyList()))
    }

    @Test
    fun `resolveInitialBatchStatus returns status for single item`() {
        assertEquals(UserStatus.COMPLETED, resolveInitialBatchStatus(listOf(UserStatus.COMPLETED)))
    }

    @Test
    fun `resolveInitialBatchStatus returns shared status when all match`() {
        val statuses = listOf(UserStatus.PAUSED, UserStatus.PAUSED, UserStatus.PAUSED)
        assertEquals(UserStatus.PAUSED, resolveInitialBatchStatus(statuses))
    }

    @Test
    fun `resolveInitialBatchStatus returns null for mixed statuses`() {
        val statuses = listOf(UserStatus.CURRENT, UserStatus.PLANNING)
        assertNull(resolveInitialBatchStatus(statuses))
    }
}
