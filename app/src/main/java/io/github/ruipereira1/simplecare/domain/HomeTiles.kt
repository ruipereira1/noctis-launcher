package io.github.ruipereira1.simplecare.domain

/** Aplicação instalada que pode ser aberta a partir de um launcher. */
data class InstalledApp(val packageName: String, val label: String, val isGame: Boolean)

enum class AppCategory { APP, GAME }

/** Autorização dada pela família. Uma aplicação ausente desta lista está oculta. */
data class AuthorizedApp(val packageName: String, val category: AppCategory, val position: Int)

sealed interface HomeTile {
    data object Phone : HomeTile
    data object Contacts : HomeTile
    data object Games : HomeTile
    data class App(val app: InstalledApp) : HomeTile
}

object HomeTiles {
    /**
     * Telefone e Contactos são fixos: nenhuma configuração pode retirar o acesso a chamadas.
     * Aplicações autorizadas mas desinstaladas não aparecem, e voltam se forem reinstaladas.
     */
    fun home(authorized: List<AuthorizedApp>, installed: List<InstalledApp>): List<HomeTile> = buildList {
        add(HomeTile.Phone)
        add(HomeTile.Contacts)
        select(AppCategory.APP, authorized, installed).forEach { add(HomeTile.App(it)) }
        if (games(authorized, installed).isNotEmpty()) add(HomeTile.Games)
    }

    fun games(authorized: List<AuthorizedApp>, installed: List<InstalledApp>): List<InstalledApp> =
        select(AppCategory.GAME, authorized, installed)

    fun select(
        category: AppCategory,
        authorized: List<AuthorizedApp>,
        installed: List<InstalledApp>,
    ): List<InstalledApp> {
        val byPackage = installed.associateBy { it.packageName }
        return authorized
            .filter { it.category == category }
            .sortedBy { it.position }
            .mapNotNull { byPackage[it.packageName] }
    }
}

/** Troca um elemento com o vizinho. Devolve a mesma ordem se o movimento sair da lista. */
fun <T> List<T>.moved(index: Int, offset: Int): List<T> {
    val target = index + offset
    if (index !in indices || target !in indices) return this
    return toMutableList().apply { add(target, removeAt(index)) }
}
