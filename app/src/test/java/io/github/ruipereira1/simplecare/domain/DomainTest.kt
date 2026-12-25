package io.github.ruipereira1.simplecare.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DomainTest {
    private val whatsapp = InstalledApp("com.whatsapp", "WhatsApp", false)
    private val camera = InstalledApp("camera", "Câmara", false)
    private val chess = InstalledApp("chess", "Xadrez", true)
    private val hidden = InstalledApp("bank", "Banco", false)
    private val installed = listOf(whatsapp, camera, chess, hidden)

    @Test
    fun `telefone e contactos aparecem mesmo sem nada autorizado`() {
        assertEquals(listOf(HomeTile.Phone, HomeTile.Contacts), HomeTiles.home(emptyList(), installed))
    }

    @Test
    fun `so aparecem aplicacoes autorizadas e pela ordem da familia`() {
        val authorized = listOf(
            AuthorizedApp("com.whatsapp", AppCategory.APP, 2),
            AuthorizedApp("camera", AppCategory.APP, 1),
            AuthorizedApp("chess", AppCategory.GAME, 0),
        )
        assertEquals(
            listOf(
                HomeTile.Phone, HomeTile.Contacts, HomeTile.App(camera), HomeTile.App(whatsapp), HomeTile.Games,
            ),
            HomeTiles.home(authorized, installed),
        )
        assertEquals(listOf(chess), HomeTiles.games(authorized, installed))
    }

    @Test
    fun `aplicacao desinstalada nao aparece nem cria o botao de jogos`() {
        val authorized = listOf(AuthorizedApp("jogo.antigo", AppCategory.GAME, 0))
        assertEquals(listOf(HomeTile.Phone, HomeTile.Contacts), HomeTiles.home(authorized, installed))
    }

    @Test
    fun `mover respeita os limites da lista`() {
        val list = listOf("a", "b", "c")
        assertEquals(listOf("b", "a", "c"), list.moved(0, 1))
        assertEquals(listOf("a", "c", "b"), list.moved(2, -1))
        assertEquals(list, list.moved(0, -1))
        assertEquals(list, list.moved(2, 1))
        assertEquals(list, list.moved(-1, 1))
    }

    @Test
    fun `recusa PIN obvio ou invalido`() {
        listOf("", "12345", "1234567", "12a456", "111111", "121212", "123456", "987654", "١٢٣٤٥٧")
            .forEach { assertFalse(it, PinRules.isAcceptable(it)) }
        listOf("482915", "007352").forEach { assertTrue(it, PinRules.isAcceptable(it)) }
    }

    @Test
    fun `resumo do PIN valida so o PIN certo e nao o revela`() {
        val stored = SecretHasher.hash("482915")
        assertTrue(SecretHasher.verify("482915", stored))
        assertFalse(SecretHasher.verify("482916", stored))
        assertFalse(SecretHasher.verify("", stored))
        assertFalse(stored.contains("482915"))
        assertNotEquals(stored, SecretHasher.hash("482915"))
    }

    @Test
    fun `resumo corrompido e recusado sem falhar`() {
        listOf("", "x", "a:b:c", "1000:%%%:abc", "0:AAAA:AAAA").forEach { assertFalse(it, SecretHasher.verify("482915", it)) }
    }

    @Test
    fun `espera cresce mas e sempre temporaria`() {
        val now = 1_000_000L
        var lockout = PinLockout()
        repeat(4) { lockout = lockout.failed(now) }
        assertEquals(0, lockout.remainingMillis(now))
        lockout = lockout.failed(now)
        assertEquals(30_000, lockout.remainingMillis(now))
        assertEquals(0, lockout.remainingMillis(now + 30_000))
        repeat(50) { lockout = lockout.failed(now) }
        assertEquals(600_000, lockout.remainingMillis(now))
        assertEquals("relógio recuado", 600_000, lockout.remainingMillis(0))
    }

    @Test
    fun `codigo de recuperacao aceita minusculas e espacos`() {
        val code = RecoveryCode.generate()
        assertTrue(code, Regex("[A-HJKMNP-Z2-9]{4}(-[A-HJKMNP-Z2-9]{4}){2}").matches(code))
        val stored = SecretHasher.hash(RecoveryCode.normalize(code))
        assertTrue(SecretHasher.verify(RecoveryCode.normalize(" " + code.lowercase().replace('-', ' ')), stored))
        assertNotEquals(code, RecoveryCode.generate())
    }

    @Test
    fun `iniciais e pesquisa`() {
        assertEquals("MS", initials("Maria da Silva"))
        assertEquals("Á", initials("álvaro"))
        assertEquals("?", initials("  "))
        assertEquals("camara", "Câmara ".searchable())
    }

    @Test
    fun `numeros de emergencia passam pelo telefone do sistema`() {
        assertTrue(isEmergencyNumber("112"))
        assertTrue(isEmergencyNumber("1 1 2"))
        assertFalse(isEmergencyNumber("912345678"))
    }
}
