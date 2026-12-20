package io.github.ruipereira1.noctis

import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.util.Calendar

/** Ditados portugueses: um por dia. */
object Ditados {
    private val lista = listOf(
        "Devagar se vai ao longe.",
        "Grão a grão enche a galinha o papo.",
        "Quem espera sempre alcança.",
        "Água mole em pedra dura, tanto bate até que fura.",
        "Nem tudo o que reluz é ouro.",
        "Depois da tempestade vem a bonança.",
        "Mais vale tarde do que nunca.",
        "Quem não arrisca não petisca.",
        "A pressa é inimiga da perfeição.",
        "Quem corre por gosto não cansa.",
        "Roma e Pavia não se fizeram num dia.",
        "O saber não ocupa lugar.",
        "Para bom entendedor, meia palavra basta.",
        "Quem vê caras não vê corações.",
        "Há males que vêm por bem.",
        "Uma andorinha não faz a primavera.",
        "Quem canta seus males espanta.",
        "No meio é que está a virtude.",
        "Mais vale prevenir do que remediar.",
        "Tristezas não pagam dívidas.",
        "Quem tudo quer tudo perde.",
        "Em casa de ferreiro, espeto de pau.",
        "De pequenino se torce o pepino.",
        "Querer é poder.",
        "Não há bela sem senão.",
        "Antes só do que mal acompanhado.",
        "Pela boca morre o peixe.",
        "Quem conta um conto acrescenta um ponto.",
        "Cão que ladra não morde.",
        "Amigos, amigos, negócios à parte.",
        "Diz-me com quem andas, dir-te-ei quem és.",
        "O que não tem remédio, remediado está.",
        "Mais vale um pássaro na mão do que dois a voar.",
        "Não deixes para amanhã o que podes fazer hoje.",
        "Quem semeia ventos colhe tempestades.",
        "A cavalo dado não se olha o dente.",
        "Gaivotas em terra, tempestade no mar.",
        "Ano novo, vida nova.",
    )

    fun hoje(): String {
        val c = Calendar.getInstance()
        return lista[(c.get(Calendar.YEAR) * 366 + c.get(Calendar.DAY_OF_YEAR)) % lista.size]
    }
}

object Saudacao {
    fun agora(nome: String): String {
        val base = when (Calendar.getInstance().get(Calendar.HOUR_OF_DAY)) {
            in 6..11 -> "Bom dia"
            in 12..19 -> "Boa tarde"
            else -> "Boa noite"
        }
        return if (nome.isBlank()) base else "$base, $nome"
    }
}

/** Preço do bitcoin em euros, do mempool.space (sem conta nem chave). Só é usado se o ligares. */
object Bitcoin {
    fun precoEur(): Long? {
        var c: HttpURLConnection? = null
        return try {
            c = URL("https://mempool.space/api/v1/prices").openConnection() as HttpURLConnection
            c.connectTimeout = 8000
            c.readTimeout = 8000
            c.inputStream.bufferedReader().use { JSONObject(it.readText()).getLong("EUR") }
        } catch (_: Exception) {
            null
        } finally {
            c?.disconnect()
        }
    }
}
