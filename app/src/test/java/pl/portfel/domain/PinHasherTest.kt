package pl.portfel.domain

import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import pl.portfel.domain.usecase.PinHasher

class PinHasherTest {
    @Test
    fun `correct pin verifies and wrong pin does not`() {
        val salt = PinHasher.newSalt()
        val hash = PinHasher.hash("4321", salt)
        assertTrue(PinHasher.verify("4321", salt, hash))
        assertFalse(PinHasher.verify("1234", salt, hash))
    }

    @Test
    fun `same pin with different salts gives different hashes`() {
        assertNotEquals(PinHasher.hash("0000", PinHasher.newSalt()), PinHasher.hash("0000", PinHasher.newSalt()))
    }

    @Test
    fun `hash does not contain plain pin`() {
        assertFalse(PinHasher.hash("987654", PinHasher.newSalt()).contains("987654"))
    }
}
