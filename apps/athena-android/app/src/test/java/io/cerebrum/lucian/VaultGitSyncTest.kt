package io.cerebrum.lucian

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class VaultGitSyncTest {
    @Test fun preservesLocalChangesAndDeletions() {
        assertTrue(canReplaceVaultFile(null, "new", null))
        assertTrue(canReplaceVaultFile("old", "new", "old"))
        assertTrue(canReplaceVaultFile("new", "new", "old"))
        assertFalse(canReplaceVaultFile("edited", "new", "old"))
        assertFalse(canReplaceVaultFile(null, "new", "old"))
        assertFalse(canReplaceVaultFile("local", "new", null))
    }
}
