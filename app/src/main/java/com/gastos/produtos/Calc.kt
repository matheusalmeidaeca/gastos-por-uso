package com.gastos.produtos

/**
 * Um produto consumido de forma periódica.
 *
 * Exemplo: arroz, pacote de R$ 25,00 com 5000 g; usa 200 g, 1 vez por dia.
 */
data class Produto(
    val id: Long,
    var nome: String,
    var unidade: String,
    var preco: Double,        // preço pago pela embalagem
    var qtdEmbalagem: Double, // quanto vem na embalagem (na mesma unidade)
    var qtdPorUso: Double,    // quanto usa cada vez
    var usos: Double,         // quantas vezes usa dentro do período
    var periodo: Int          // 0 = dia, 1 = semana, 2 = mês, 3 = ano
)

/** Conta fixa que se repete todo mês (aluguel, luz, internet...). */
data class ContaFixa(
    val id: Long,
    var nome: String,
    var valor: Double // valor mensal
)

object Calc {
    const val DIAS_SEMANA = 7.0
    const val DIAS_MES = 365.0 / 12.0
    const val DIAS_ANO = 365.0

    val NOMES_PERIODO = arrayOf("por dia", "por semana", "por mês", "por ano")
    private val DIAS_DO_PERIODO = doubleArrayOf(1.0, DIAS_SEMANA, DIAS_MES, DIAS_ANO)

    /** Preço de 1 unidade (1 g, 1 ml, 1 un...) do produto. */
    fun custoPorUnidade(p: Produto): Double =
        if (p.qtdEmbalagem > 0) p.preco / p.qtdEmbalagem else 0.0

    /** Quanto o produto consome por dia, na unidade dele. */
    fun consumoDiario(p: Produto): Double =
        (p.usos / DIAS_DO_PERIODO[p.periodo]) * p.qtdPorUso

    fun custoDia(p: Produto): Double = consumoDiario(p) * custoPorUnidade(p)

    fun custoDiaConta(c: ContaFixa): Double = c.valor / DIAS_MES
    fun custoSemanaConta(c: ContaFixa): Double = custoDiaConta(c) * DIAS_SEMANA
    fun custoSemana(p: Produto): Double = custoDia(p) * DIAS_SEMANA
    fun custoMes(p: Produto): Double = custoDia(p) * DIAS_MES
    fun custoAno(p: Produto): Double = custoDia(p) * DIAS_ANO

    /** Quantos dias uma embalagem dura. Null se não consome nada. */
    fun diasQueDura(p: Produto): Double? {
        val c = consumoDiario(p)
        return if (c > 0 && p.qtdEmbalagem > 0) p.qtdEmbalagem / c else null
    }
}
