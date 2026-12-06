package com.gastos.produtos

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import java.io.File
import java.io.FileOutputStream
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** Gera um relatório A4 em PDF, em estilo de documento corporativo. */
class PdfRelatorio(
    private val produtos: List<Produto>,
    private val contas: List<ContaFixa>
) {
    private val ptBR = Locale("pt", "BR")
    private val moeda: NumberFormat = NumberFormat.getCurrencyInstance(ptBR)

    private val larguraPg = 595f
    private val alturaPg = 842f
    private val margem = 40f
    private val limiteInferior = alturaPg - 60f

    private val verde = Color.parseColor("#1B8A5A")
    private val escuro = Color.parseColor("#1F2A24")
    private val cinza = Color.parseColor("#6B7A72")
    private val zebra = Color.parseColor("#F4F7F5")
    private val destaque = Color.parseColor("#E3EEE8")
    private val linhaCor = Color.parseColor("#D5DDD8")

    private val doc = PdfDocument()
    private var pagina: PdfDocument.Page? = null
    private lateinit var canvas: Canvas
    private var y = 0f
    private var numero = 0

    // ---------- util ----------

    private fun tinta(tam: Float, cor: Int, negrito: Boolean = false): Paint {
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        p.textSize = tam
        p.color = cor
        p.typeface = if (negrito) Typeface.DEFAULT_BOLD else Typeface.DEFAULT
        return p
    }

    private fun num(d: Double): String {
        if (d == Math.floor(d) && Math.abs(d) < 1e12) return d.toLong().toString()
        return String.format(ptBR, "%.3f", d).trimEnd('0').trimEnd(',')
    }

    private fun pct(parte: Double, total: Double): String =
        if (total > 0) String.format(ptBR, "%.1f%%", parte / total * 100.0) else "0,0%"

    private fun ajusta(txt: String, p: Paint, max: Float): String {
        if (p.measureText(txt) <= max) return txt
        var s = txt
        while (s.isNotEmpty() && p.measureText(s + "…") > max) s = s.dropLast(1)
        return s + "…"
    }

    private fun celula(txt: String, x: Float, w: Float, base: Float, esquerda: Boolean, p: Paint) {
        val t = ajusta(txt, p, w - 12f)
        if (esquerda) {
            p.textAlign = Paint.Align.LEFT
            canvas.drawText(t, x + 6f, base, p)
        } else {
            p.textAlign = Paint.Align.RIGHT
            canvas.drawText(t, x + w - 6f, base, p)
        }
    }

    // ---------- páginas ----------

    private fun fecharPagina() {
        val pg = pagina ?: return
        val c = pg.canvas
        val l = Paint()
        l.color = linhaCor
        l.strokeWidth = 0.8f
        c.drawLine(margem, alturaPg - 40f, larguraPg - margem, alturaPg - 40f, l)
        c.drawText("Gastos por Uso  •  Relatório de despesas", margem, alturaPg - 25f, tinta(8f, cinza))
        val d = tinta(8f, cinza)
        d.textAlign = Paint.Align.RIGHT
        c.drawText("Página " + numero, larguraPg - margem, alturaPg - 25f, d)
        doc.finishPage(pg)
        pagina = null
    }

    private fun novaPagina(primeira: Boolean) {
        fecharPagina()
        numero++
        val pg = doc.startPage(
            PdfDocument.PageInfo.Builder(larguraPg.toInt(), alturaPg.toInt(), numero).create()
        )
        pagina = pg
        canvas = pg.canvas
        val faixa = Paint()
        faixa.color = verde
        if (primeira) {
            canvas.drawRect(0f, 0f, larguraPg, 110f, faixa)
            canvas.drawText("Relatório de Gastos", margem, 55f, tinta(26f, Color.WHITE, true))
            canvas.drawText("Contas fixas e produtos de uso periódico", margem, 78f, tinta(11f, Color.WHITE))
            val data = tinta(10f, Color.WHITE)
            data.textAlign = Paint.Align.RIGHT
            val agora = SimpleDateFormat("dd/MM/yyyy 'às' HH:mm", ptBR).format(Date())
            canvas.drawText("Gerado em " + agora, larguraPg - margem, 95f, data)
            y = 140f
        } else {
            canvas.drawRect(0f, 0f, larguraPg, 36f, faixa)
            canvas.drawText("Relatório de Gastos", margem, 23f, tinta(11f, Color.WHITE, true))
            y = 64f
        }
    }

    private fun garantir(h: Float) {
        if (y + h > limiteInferior) novaPagina(false)
    }

    // ---------- blocos ----------

    private fun secao(txt: String) {
        garantir(80f)
        canvas.drawText(txt, margem, y + 12f, tinta(13f, verde, true))
        val l = Paint()
        l.color = verde
        l.strokeWidth = 1.2f
        canvas.drawLine(margem, y + 20f, larguraPg - margem, y + 20f, l)
        y += 32f
    }

    private fun kpis(itens: List<Pair<String, String>>) {
        garantir(70f)
        val folga = 10f
        val w = (larguraPg - 2 * margem - folga * (itens.size - 1)) / itens.size
        var x = margem
        for (item in itens) {
            val fundo = Paint()
            fundo.color = zebra
            canvas.drawRoundRect(x, y, x + w, y + 54f, 8f, 8f, fundo)
            val barra = Paint()
            barra.color = verde
            canvas.drawRect(x, y + 10f, x + 3f, y + 44f, barra)
            canvas.drawText(item.first, x + 14f, y + 20f, tinta(8f, cinza))
            canvas.drawText(item.second, x + 14f, y + 40f, tinta(14f, escuro, true))
            x += w + folga
        }
        y += 72f
    }

    private fun cabecalho(cab: List<String>, larg: List<Float>, esq: Int) {
        val f = Paint()
        f.color = escuro
        canvas.drawRect(margem, y, larguraPg - margem, y + 22f, f)
        var x = margem
        for (i in cab.indices) {
            celula(cab[i], x, larg[i], y + 15f, i < esq, tinta(8.5f, Color.WHITE, true))
            x += larg[i]
        }
        y += 22f
    }

    private fun tabela(
        cab: List<String>,
        larg: List<Float>,
        esq: Int,
        linhas: List<List<String>>,
        total: List<String>?
    ) {
        garantir(70f)
        cabecalho(cab, larg, esq)
        val fundo = Paint()
        val traco = Paint()
        traco.color = linhaCor
        traco.strokeWidth = 0.6f
        for ((idx, l) in linhas.withIndex()) {
            if (y + 20f > limiteInferior) {
                novaPagina(false)
                cabecalho(cab, larg, esq)
            }
            if (idx % 2 == 1) {
                fundo.color = zebra
                canvas.drawRect(margem, y, larguraPg - margem, y + 20f, fundo)
            }
            var x = margem
            for (i in l.indices) {
                celula(l[i], x, larg[i], y + 14f, i < esq, tinta(9f, escuro))
                x += larg[i]
            }
            canvas.drawLine(margem, y + 20f, larguraPg - margem, y + 20f, traco)
            y += 20f
        }
        if (total != null) {
            if (y + 22f > limiteInferior) {
                novaPagina(false)
                cabecalho(cab, larg, esq)
            }
            fundo.color = destaque
            canvas.drawRect(margem, y, larguraPg - margem, y + 22f, fundo)
            var x = margem
            for (i in total.indices) {
                celula(total[i], x, larg[i], y + 15f, i < esq, tinta(9f, escuro, true))
                x += larg[i]
            }
            y += 22f
        }
        y += 18f
    }

    // ---------- geração ----------

    fun gerar(ctx: Context): File {
        val diaContas = contas.sumOf { Calc.custoDiaConta(it) }
        val diaProdutos = produtos.sumOf { Calc.custoDia(it) }
        val diaTotal = diaContas + diaProdutos

        fun valores(dia: Double): List<String> = listOf(
            moeda.format(dia),
            moeda.format(dia * Calc.DIAS_SEMANA),
            moeda.format(dia * Calc.DIAS_MES),
            moeda.format(dia * Calc.DIAS_ANO)
        )

        novaPagina(true)

        // resumo executivo
        secao("Resumo executivo")
        kpis(
            listOf(
                Pair("GASTO DIÁRIO", moeda.format(diaTotal)),
                Pair("GASTO SEMANAL", moeda.format(diaTotal * Calc.DIAS_SEMANA)),
                Pair("GASTO MENSAL", moeda.format(diaTotal * Calc.DIAS_MES)),
                Pair("GASTO ANUAL", moeda.format(diaTotal * Calc.DIAS_ANO))
            )
        )
        tabela(
            listOf("Categoria", "Dia", "Semana", "Mês", "Ano"),
            listOf(175f, 85f, 85f, 85f, 85f),
            1,
            listOf(
                listOf("Contas fixas mensais") + valores(diaContas),
                listOf("Produtos de uso periódico") + valores(diaProdutos)
            ),
            listOf("TOTAL GERAL") + valores(diaTotal)
        )

        // contas fixas
        if (contas.isNotEmpty()) {
            secao("Contas fixas mensais")
            val linhas = contas.sortedByDescending { it.valor }.map { c ->
                listOf(
                    c.nome,
                    moeda.format(Calc.custoDiaConta(c)),
                    moeda.format(Calc.custoSemanaConta(c)),
                    moeda.format(c.valor),
                    pct(Calc.custoDiaConta(c), diaTotal)
                )
            }
            tabela(
                listOf("Descrição", "Dia", "Semana", "Mês", "% do total"),
                listOf(215f, 75f, 75f, 80f, 70f),
                1,
                linhas,
                listOf(
                    "Subtotal contas fixas",
                    moeda.format(diaContas),
                    moeda.format(diaContas * Calc.DIAS_SEMANA),
                    moeda.format(diaContas * Calc.DIAS_MES),
                    pct(diaContas, diaTotal)
                )
            )
        }

        // produtos
        if (produtos.isNotEmpty()) {
            secao("Produtos de uso periódico")
            val linhas = produtos.sortedByDescending { Calc.custoDia(it) }.map { p ->
                val un = if (p.unidade.isBlank()) "" else " " + p.unidade
                listOf(
                    p.nome,
                    num(p.qtdPorUso) + un + ", " + num(p.usos) + "x " + Calc.NOMES_PERIODO[p.periodo],
                    moeda.format(Calc.custoDia(p)),
                    moeda.format(Calc.custoSemana(p)),
                    moeda.format(Calc.custoMes(p)),
                    pct(Calc.custoDia(p), diaTotal)
                )
            }
            tabela(
                listOf("Produto", "Consumo", "Dia", "Semana", "Mês", "% total"),
                listOf(150f, 125f, 62f, 62f, 66f, 50f),
                2,
                linhas,
                listOf(
                    "Subtotal produtos",
                    "",
                    moeda.format(diaProdutos),
                    moeda.format(diaProdutos * Calc.DIAS_SEMANA),
                    moeda.format(diaProdutos * Calc.DIAS_MES),
                    pct(diaProdutos, diaTotal)
                )
            )
        }

        // metodologia
        secao("Metodologia")
        val notas = listOf(
            "• Custo por unidade = preço da embalagem ÷ quantidade na embalagem.",
            "• Gasto diário do produto = custo por unidade × quantidade usada por vez × usos por dia.",
            "• Semana = 7 dias; mês = 365 ÷ 12 dias (30,42); ano = 365 dias.",
            "• Contas fixas mensais são divididas por 30,42 para obter o valor diário.",
            "• Valores estimados a partir dos preços e consumos informados no aplicativo."
        )
        for (n in notas) {
            garantir(16f)
            canvas.drawText(n, margem, y + 10f, tinta(9f, cinza))
            y += 14f
        }

        fecharPagina()
        val dir = File(ctx.cacheDir, "pdf")
        dir.mkdirs()
        val arquivo = File(dir, "relatorio-gastos.pdf")
        FileOutputStream(arquivo).use { doc.writeTo(it) }
        doc.close()
        return arquivo
    }
}
