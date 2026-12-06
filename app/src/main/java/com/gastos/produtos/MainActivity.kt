package com.gastos.produtos

import android.app.Activity
import android.app.AlertDialog
import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Bundle
import android.text.InputType
import android.view.Gravity
import android.view.ViewGroup
import android.widget.ArrayAdapter
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.Spinner
import android.widget.TextView
import android.widget.Toast
import androidx.core.content.FileProvider
import org.json.JSONArray
import org.json.JSONObject
import java.text.NumberFormat
import java.util.Locale

class MainActivity : Activity() {

    private val produtos = mutableListOf<Produto>()
    private val contas = mutableListOf<ContaFixa>()
    private val ptBR = Locale("pt", "BR")
    private val moeda: NumberFormat = NumberFormat.getCurrencyInstance(ptBR)

    private val verde = Color.parseColor("#1B8A5A")
    private val escuro = Color.parseColor("#1F2A24")
    private val cinza = Color.parseColor("#6B7A72")
    private val fundoTela = Color.parseColor("#F2F5F3")
    private val match = ViewGroup.LayoutParams.MATCH_PARENT
    private val wrap = ViewGroup.LayoutParams.WRAP_CONTENT

    private lateinit var tvDia: TextView
    private lateinit var tvSemana: TextView
    private lateinit var tvMes: TextView
    private lateinit var tvAno: TextView
    private lateinit var lista: LinearLayout
    private lateinit var vazio: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        carregar()
        montarTela()
        atualizar()
    }

    // ---------- helpers ----------

    private fun dp(v: Int): Int = (v * resources.displayMetrics.density).toInt()

    private fun fundo(cor: Int, raio: Int): GradientDrawable {
        val g = GradientDrawable()
        g.setColor(cor)
        g.cornerRadius = dp(raio).toFloat()
        return g
    }

    private fun num(d: Double): String {
        if (d == Math.floor(d) && Math.abs(d) < 1e12) return d.toLong().toString()
        return String.format(ptBR, "%.3f", d).trimEnd('0').trimEnd(',')
    }

    private fun lerNumero(s: String): Double? = s.trim().replace(',', '.').toDoubleOrNull()

    private fun textoDuracao(dias: Double): String = when {
        dias < 1.0 -> "menos de 1 dia"
        dias < 60.0 -> "${Math.round(dias)} dias"
        else -> String.format(ptBR, "%.1f meses", dias / Calc.DIAS_MES)
    }

    // ---------- tela ----------

    private fun coluna(rotulo: String): Pair<LinearLayout, TextView> {
        val valor = TextView(this)
        valor.textSize = 18f
        valor.typeface = Typeface.DEFAULT_BOLD
        valor.setTextColor(escuro)
        valor.gravity = Gravity.CENTER

        val r = TextView(this)
        r.text = rotulo
        r.textSize = 12f
        r.setTextColor(cinza)
        r.gravity = Gravity.CENTER

        val c = LinearLayout(this)
        c.orientation = LinearLayout.VERTICAL
        c.gravity = Gravity.CENTER
        c.addView(valor)
        c.addView(r)
        return Pair(c, valor)
    }

    private fun botao(texto: String, cor: Int, corTexto: Int): Button {
        val b = Button(this)
        b.text = texto
        b.isAllCaps = false
        b.setTextColor(corTexto)
        b.background = fundo(cor, 28)
        return b
    }

    private fun montarTela() {
        val raiz = LinearLayout(this)
        raiz.orientation = LinearLayout.VERTICAL
        raiz.setBackgroundColor(fundoTela)

        val titulo = TextView(this)
        titulo.text = "Gastos por uso"
        titulo.textSize = 22f
        titulo.typeface = Typeface.DEFAULT_BOLD
        titulo.setTextColor(Color.WHITE)
        titulo.setBackgroundColor(verde)
        titulo.setPadding(dp(20), dp(16), dp(20), dp(16))
        raiz.addView(titulo, LinearLayout.LayoutParams(match, wrap))

        // cartão de totais
        val cartao = LinearLayout(this)
        cartao.orientation = LinearLayout.VERTICAL
        cartao.background = fundo(Color.WHITE, 16)
        cartao.setPadding(dp(8), dp(16), dp(8), dp(12))

        val linha = LinearLayout(this)
        linha.orientation = LinearLayout.HORIZONTAL
        val (cDia, vDia) = coluna("por dia")
        val (cSem, vSem) = coluna("por semana")
        val (cMes, vMes) = coluna("por mês")
        tvDia = vDia
        tvSemana = vSem
        tvMes = vMes
        linha.addView(cDia, LinearLayout.LayoutParams(0, wrap, 1f))
        linha.addView(cSem, LinearLayout.LayoutParams(0, wrap, 1f))
        linha.addView(cMes, LinearLayout.LayoutParams(0, wrap, 1f))
        cartao.addView(linha, LinearLayout.LayoutParams(match, wrap))

        tvAno = TextView(this)
        tvAno.textSize = 13f
        tvAno.setTextColor(cinza)
        tvAno.gravity = Gravity.CENTER
        tvAno.setPadding(0, dp(10), 0, 0)
        cartao.addView(tvAno, LinearLayout.LayoutParams(match, wrap))

        val lpCartao = LinearLayout.LayoutParams(match, wrap)
        lpCartao.setMargins(dp(16), dp(16), dp(16), dp(8))
        raiz.addView(cartao, lpCartao)

        // lista
        val scroll = ScrollView(this)
        lista = LinearLayout(this)
        lista.orientation = LinearLayout.VERTICAL
        lista.setPadding(dp(16), dp(4), dp(16), dp(8))
        scroll.addView(lista, ViewGroup.LayoutParams(match, wrap))
        raiz.addView(scroll, LinearLayout.LayoutParams(match, 0, 1f))

        vazio = TextView(this)
        vazio.text = "Nada cadastrado ainda.\n\nAdicione contas fixas mensais (aluguel, luz, internet...) e produtos de uso periódico (preço da embalagem, quanto usa por vez e por período). O app soma tudo em gasto diário, semanal e mensal."
        vazio.textSize = 15f
        vazio.setTextColor(cinza)
        vazio.gravity = Gravity.CENTER
        vazio.setPadding(dp(24), dp(40), dp(24), dp(40))

        // botões
        val barra = LinearLayout(this)
        barra.orientation = LinearLayout.VERTICAL
        barra.setPadding(dp(16), dp(4), dp(16), dp(12))

        val linhaBotoes = LinearLayout(this)
        linhaBotoes.orientation = LinearLayout.HORIZONTAL

        val bConta = botao("+ Conta fixa", verde, Color.WHITE)
        bConta.setOnClickListener { abrirDialogoConta(null) }
        linhaBotoes.addView(bConta, LinearLayout.LayoutParams(0, wrap, 1f))

        val bAdd = botao("+ Produto", verde, Color.WHITE)
        bAdd.setOnClickListener { abrirDialogo(null) }
        val lpAdd = LinearLayout.LayoutParams(0, wrap, 1f)
        lpAdd.leftMargin = dp(8)
        linhaBotoes.addView(bAdd, lpAdd)

        barra.addView(linhaBotoes, LinearLayout.LayoutParams(match, wrap))

        val linhaBotoes2 = LinearLayout(this)
        linhaBotoes2.orientation = LinearLayout.HORIZONTAL

        val bPdf = botao("Relatório PDF", Color.parseColor("#DDE7E1"), escuro)
        bPdf.setOnClickListener { gerarPdf() }
        linhaBotoes2.addView(bPdf, LinearLayout.LayoutParams(0, wrap, 1f))

        val bShare = botao("Resumo em texto", Color.parseColor("#DDE7E1"), escuro)
        bShare.setOnClickListener { compartilhar() }
        val lpShare = LinearLayout.LayoutParams(0, wrap, 1f)
        lpShare.leftMargin = dp(8)
        linhaBotoes2.addView(bShare, lpShare)

        val lpLinha2 = LinearLayout.LayoutParams(match, wrap)
        lpLinha2.topMargin = dp(6)
        barra.addView(linhaBotoes2, lpLinha2)

        raiz.addView(barra, LinearLayout.LayoutParams(match, wrap))
        setContentView(raiz)
    }

    private fun atualizar() {
        val totalDia = totalDia()
        val mesProdutos = produtos.sumOf { Calc.custoMes(it) }
        val mesContas = contas.sumOf { it.valor }
        tvDia.text = moeda.format(totalDia)
        tvSemana.text = moeda.format(totalDia * Calc.DIAS_SEMANA)
        tvMes.text = moeda.format(totalDia * Calc.DIAS_MES)
        tvAno.text = "Ano: " + moeda.format(totalDia * Calc.DIAS_ANO) +
            "\nContas fixas: " + moeda.format(mesContas) + "/mês  •  Produtos: " + moeda.format(mesProdutos) + "/mês"

        lista.removeAllViews()
        if (produtos.isEmpty() && contas.isEmpty()) {
            lista.addView(vazio)
            return
        }
        if (contas.isNotEmpty()) {
            lista.addView(secao("Contas fixas mensais"))
            for (c in contas.sortedByDescending { it.valor }) {
                lista.addView(cartaoConta(c, totalDia))
            }
        }
        if (produtos.isNotEmpty()) {
            lista.addView(secao("Produtos de uso periódico"))
            for (p in produtos.sortedByDescending { Calc.custoDia(it) }) {
                lista.addView(cartaoProduto(p, totalDia))
            }
        }
    }

    private fun totalDia(): Double =
        produtos.sumOf { Calc.custoDia(it) } + contas.sumOf { Calc.custoDiaConta(it) }

    private fun secao(texto: String): TextView {
        val t = TextView(this)
        t.text = texto
        t.textSize = 14f
        t.typeface = Typeface.DEFAULT_BOLD
        t.setTextColor(verde)
        t.setPadding(dp(4), dp(12), 0, dp(2))
        return t
    }

    private fun cartaoConta(c: ContaFixa, totalDia: Double): LinearLayout {
        val card = LinearLayout(this)
        card.orientation = LinearLayout.VERTICAL
        card.background = fundo(Color.WHITE, 14)
        card.setPadding(dp(16), dp(12), dp(16), dp(12))

        val topo = LinearLayout(this)
        topo.orientation = LinearLayout.HORIZONTAL
        val nome = TextView(this)
        nome.text = c.nome
        nome.textSize = 16f
        nome.typeface = Typeface.DEFAULT_BOLD
        nome.setTextColor(escuro)
        topo.addView(nome, LinearLayout.LayoutParams(0, wrap, 1f))
        val mes = TextView(this)
        mes.text = moeda.format(c.valor) + "/mês"
        mes.textSize = 15f
        mes.typeface = Typeface.DEFAULT_BOLD
        mes.setTextColor(verde)
        topo.addView(mes, LinearLayout.LayoutParams(wrap, wrap))
        card.addView(topo, LinearLayout.LayoutParams(match, wrap))

        val sb = StringBuilder()
        sb.append(moeda.format(Calc.custoDiaConta(c))).append("/dia  ·  ")
            .append(moeda.format(Calc.custoSemanaConta(c))).append("/semana")
        if (totalDia > 0) {
            val pct = Calc.custoDiaConta(c) / totalDia * 100.0
            sb.append("  ·  ").append(String.format(ptBR, "%.0f%%", pct)).append(" do total")
        }
        val det = TextView(this)
        det.text = sb.toString()
        det.textSize = 12f
        det.setTextColor(cinza)
        det.setPadding(0, dp(4), 0, 0)
        card.addView(det)

        card.setOnClickListener { abrirDialogoConta(c) }
        val lp = LinearLayout.LayoutParams(match, wrap)
        lp.topMargin = dp(8)
        card.layoutParams = lp
        return card
    }

    private fun abrirDialogoConta(existente: ContaFixa?) {
        val caixa = LinearLayout(this)
        caixa.orientation = LinearLayout.VERTICAL
        caixa.setPadding(dp(20), dp(8), dp(20), dp(8))

        val t1 = TextView(this)
        t1.text = "Nome da conta"
        t1.textSize = 13f
        t1.setTextColor(cinza)
        t1.setPadding(0, dp(12), 0, 0)
        caixa.addView(t1)
        val eNome = EditText(this)
        eNome.hint = "Ex.: Aluguel, Luz, Internet"
        eNome.setText(existente?.nome ?: "")
        eNome.setSingleLine(true)
        eNome.inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_CAP_SENTENCES
        caixa.addView(eNome)

        val t2 = TextView(this)
        t2.text = "Valor por mês (R$)"
        t2.textSize = 13f
        t2.setTextColor(cinza)
        t2.setPadding(0, dp(12), 0, 0)
        caixa.addView(t2)
        val eValor = EditText(this)
        eValor.hint = "Ex.: 800"
        eValor.setText(existente?.let { num(it.valor) } ?: "")
        eValor.setSingleLine(true)
        eValor.inputType = InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_FLAG_DECIMAL
        caixa.addView(eValor)

        val b = AlertDialog.Builder(this)
        b.setTitle(if (existente == null) "Nova conta fixa" else "Editar conta fixa")
        b.setView(caixa)
        b.setPositiveButton("Salvar", null)
        b.setNegativeButton("Cancelar", null)
        if (existente != null) {
            b.setNeutralButton("Excluir") { _, _ ->
                AlertDialog.Builder(this)
                    .setTitle("Excluir conta")
                    .setMessage("Excluir \"" + existente.nome + "\"?")
                    .setPositiveButton("Excluir") { _, _ ->
                        contas.remove(existente)
                        salvar()
                        atualizar()
                    }
                    .setNegativeButton("Cancelar", null)
                    .show()
            }
        }
        val dialogo = b.create()
        dialogo.show()

        dialogo.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener {
            val nome = eNome.text.toString().trim()
            val valor = lerNumero(eValor.text.toString())
            if (nome.isEmpty() || valor == null || valor < 0) {
                Toast.makeText(this, "Informe o nome e o valor mensal.", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }
            if (existente == null) {
                contas.add(ContaFixa(System.currentTimeMillis(), nome, valor))
            } else {
                existente.nome = nome
                existente.valor = valor
            }
            salvar()
            atualizar()
            dialogo.dismiss()
        }
    }

    private fun cartaoProduto(p: Produto, totalDia: Double): LinearLayout {
        val c = LinearLayout(this)
        c.orientation = LinearLayout.VERTICAL
        c.background = fundo(Color.WHITE, 14)
        c.setPadding(dp(16), dp(12), dp(16), dp(12))

        val topo = LinearLayout(this)
        topo.orientation = LinearLayout.HORIZONTAL

        val nome = TextView(this)
        nome.text = p.nome
        nome.textSize = 16f
        nome.typeface = Typeface.DEFAULT_BOLD
        nome.setTextColor(escuro)
        topo.addView(nome, LinearLayout.LayoutParams(0, wrap, 1f))

        val mes = TextView(this)
        mes.text = moeda.format(Calc.custoMes(p)) + "/mês"
        mes.textSize = 15f
        mes.typeface = Typeface.DEFAULT_BOLD
        mes.setTextColor(verde)
        topo.addView(mes, LinearLayout.LayoutParams(wrap, wrap))
        c.addView(topo, LinearLayout.LayoutParams(match, wrap))

        val valores = TextView(this)
        valores.text = moeda.format(Calc.custoDia(p)) + "/dia  ·  " + moeda.format(Calc.custoSemana(p)) + "/semana"
        valores.textSize = 13f
        valores.setTextColor(escuro)
        valores.setPadding(0, dp(4), 0, 0)
        c.addView(valores)

        val un = if (p.unidade.isBlank()) "" else " " + p.unidade
        val sb = StringBuilder()
        sb.append("Usa ").append(num(p.qtdPorUso)).append(un)
        sb.append(", ").append(num(p.usos)).append("x ").append(Calc.NOMES_PERIODO[p.periodo])
        val dura = Calc.diasQueDura(p)
        sb.append("\nEmbalagem: ").append(moeda.format(p.preco)).append(" (").append(num(p.qtdEmbalagem)).append(un).append(")")
        if (dura != null) sb.append(" dura ").append(textoDuracao(dura))
        if (totalDia > 0) {
            val pct = Calc.custoDia(p) / totalDia * 100.0
            sb.append("\n").append(String.format(ptBR, "%.0f%%", pct)).append(" do total")
        }
        val detalhe = TextView(this)
        detalhe.text = sb.toString()
        detalhe.textSize = 12f
        detalhe.setTextColor(cinza)
        detalhe.setPadding(0, dp(4), 0, 0)
        c.addView(detalhe)

        c.setOnClickListener { abrirDialogo(p) }

        val lp = LinearLayout.LayoutParams(match, wrap)
        lp.topMargin = dp(8)
        c.layoutParams = lp
        return c
    }

    // ---------- cadastro / edição ----------

    private fun abrirDialogo(existente: Produto?) {
        val caixa = LinearLayout(this)
        caixa.orientation = LinearLayout.VERTICAL
        caixa.setPadding(dp(20), dp(8), dp(20), dp(8))

        fun campo(rotulo: String, dica: String, valor: String, numerico: Boolean): EditText {
            val t = TextView(this)
            t.text = rotulo
            t.textSize = 13f
            t.setTextColor(cinza)
            t.setPadding(0, dp(12), 0, 0)
            caixa.addView(t)

            val e = EditText(this)
            e.hint = dica
            e.setText(valor)
            e.setSingleLine(true)
            e.inputType = if (numerico) {
                InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_FLAG_DECIMAL
            } else {
                InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_CAP_SENTENCES
            }
            caixa.addView(e)
            return e
        }

        val eNome = campo("Nome do produto", "Ex.: Arroz", existente?.nome ?: "", false)
        val eUnidade = campo("Unidade de medida", "Ex.: g, ml, un, kg, L", existente?.unidade ?: "", false)
        eUnidade.inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS
        val ePreco = campo("Preço pago pela embalagem (R$)", "Ex.: 25,90", existente?.let { num(it.preco) } ?: "", true)
        val eEmb = campo("Quantidade que vem na embalagem", "Ex.: 5000", existente?.let { num(it.qtdEmbalagem) } ?: "", true)
        val eUso = campo("Quantidade usada a cada vez", "Ex.: 200", existente?.let { num(it.qtdPorUso) } ?: "", true)
        val eUsos = campo("Quantas vezes usa", "Ex.: 1", existente?.let { num(it.usos) } ?: "", true)

        val spinner = Spinner(this)
        spinner.adapter = ArrayAdapter(this, android.R.layout.simple_spinner_dropdown_item, Calc.NOMES_PERIODO)
        spinner.setSelection(existente?.periodo ?: 0)
        caixa.addView(spinner)

        val dica = TextView(this)
        dica.text = "Use a mesma unidade na embalagem e no uso (ex.: tudo em gramas)."
        dica.textSize = 12f
        dica.setTextColor(cinza)
        dica.setPadding(0, dp(12), 0, 0)
        caixa.addView(dica)

        val rolagem = ScrollView(this)
        rolagem.addView(caixa)

        val b = AlertDialog.Builder(this)
        b.setTitle(if (existente == null) "Novo produto" else "Editar produto")
        b.setView(rolagem)
        b.setPositiveButton("Salvar", null)
        b.setNegativeButton("Cancelar", null)
        if (existente != null) {
            b.setNeutralButton("Excluir") { _, _ -> confirmarExclusao(existente) }
        }
        val dialogo = b.create()
        dialogo.show()

        dialogo.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener {
            val nome = eNome.text.toString().trim()
            val preco = lerNumero(ePreco.text.toString())
            val emb = lerNumero(eEmb.text.toString())
            val uso = lerNumero(eUso.text.toString())
            val usos = lerNumero(eUsos.text.toString())

            val erro = when {
                nome.isEmpty() -> "Informe o nome do produto."
                preco == null || preco < 0 -> "Informe o preço da embalagem."
                emb == null || emb <= 0 -> "A quantidade da embalagem deve ser maior que zero."
                uso == null || uso < 0 -> "Informe quanto usa a cada vez."
                usos == null || usos < 0 -> "Informe quantas vezes usa."
                else -> null
            }
            if (erro != null || preco == null || emb == null || uso == null || usos == null) {
                Toast.makeText(this, erro ?: "Dados inválidos.", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }

            val unidade = eUnidade.text.toString().trim()
            val periodo = spinner.selectedItemPosition
            if (existente == null) {
                produtos.add(Produto(System.currentTimeMillis(), nome, unidade, preco, emb, uso, usos, periodo))
            } else {
                existente.nome = nome
                existente.unidade = unidade
                existente.preco = preco
                existente.qtdEmbalagem = emb
                existente.qtdPorUso = uso
                existente.usos = usos
                existente.periodo = periodo
            }
            salvar()
            atualizar()
            dialogo.dismiss()
        }
    }

    private fun confirmarExclusao(p: Produto) {
        AlertDialog.Builder(this)
            .setTitle("Excluir produto")
            .setMessage("Excluir \"" + p.nome + "\"?")
            .setPositiveButton("Excluir") { _, _ ->
                produtos.remove(p)
                salvar()
                atualizar()
            }
            .setNegativeButton("Cancelar", null)
            .show()
    }

    // ---------- compartilhar ----------

    private fun compartilhar() {
        if (produtos.isEmpty() && contas.isEmpty()) {
            Toast.makeText(this, "Adicione contas ou produtos primeiro.", Toast.LENGTH_SHORT).show()
            return
        }
        val totalDia = totalDia()
        val sb = StringBuilder()
        sb.append("Resumo de gastos\n\n")
        if (contas.isNotEmpty()) {
            sb.append("Contas fixas:\n")
            for (c in contas.sortedByDescending { it.valor }) {
                sb.append("• ").append(c.nome).append(": ").append(moeda.format(c.valor)).append("/mês\n")
            }
            sb.append("\nProdutos:\n")
        }
        for (p in produtos.sortedByDescending { Calc.custoDia(it) }) {
            sb.append("• ").append(p.nome).append(": ")
                .append(moeda.format(Calc.custoDia(p))).append("/dia, ")
                .append(moeda.format(Calc.custoSemana(p))).append("/semana, ")
                .append(moeda.format(Calc.custoMes(p))).append("/mês\n")
        }
        sb.append("\nTOTAL\n")
        sb.append("Dia: ").append(moeda.format(totalDia)).append("\n")
        sb.append("Semana: ").append(moeda.format(totalDia * Calc.DIAS_SEMANA)).append("\n")
        sb.append("Mês: ").append(moeda.format(totalDia * Calc.DIAS_MES)).append("\n")
        sb.append("Ano: ").append(moeda.format(totalDia * Calc.DIAS_ANO))

        val i = Intent(Intent.ACTION_SEND)
        i.type = "text/plain"
        i.putExtra(Intent.EXTRA_TEXT, sb.toString())
        startActivity(Intent.createChooser(i, "Compartilhar resumo"))
    }

    // ---------- relatório em PDF ----------

    private fun gerarPdf() {
        if (produtos.isEmpty() && contas.isEmpty()) {
            Toast.makeText(this, "Adicione contas ou produtos primeiro.", Toast.LENGTH_SHORT).show()
            return
        }
        val uri: Uri = try {
            val arquivo = PdfRelatorio(produtos, contas).gerar(this)
            FileProvider.getUriForFile(this, "com.gastos.produtos.fileprovider", arquivo)
        } catch (e: Exception) {
            Toast.makeText(this, "Não foi possível gerar o PDF.", Toast.LENGTH_LONG).show()
            return
        }
        AlertDialog.Builder(this)
            .setTitle("Relatório pronto")
            .setMessage("O que você quer fazer com o PDF?")
            .setPositiveButton("Abrir") { _, _ -> abrirPdf(uri) }
            .setNeutralButton("Enviar") { _, _ -> enviarPdf(uri) }
            .setNegativeButton("Fechar", null)
            .show()
    }

    private fun abrirPdf(uri: Uri) {
        val i = Intent(Intent.ACTION_VIEW)
        i.setDataAndType(uri, "application/pdf")
        i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        try {
            startActivity(i)
        } catch (e: ActivityNotFoundException) {
            Toast.makeText(this, "Nenhum app de PDF encontrado. Use \"Enviar\".", Toast.LENGTH_LONG).show()
        }
    }

    private fun enviarPdf(uri: Uri) {
        val i = Intent(Intent.ACTION_SEND)
        i.type = "application/pdf"
        i.putExtra(Intent.EXTRA_STREAM, uri)
        i.putExtra(Intent.EXTRA_SUBJECT, "Relatório de Gastos")
        i.clipData = ClipData.newRawUri("Relatório", uri)
        i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        startActivity(Intent.createChooser(i, "Enviar relatório"))
    }

    // ---------- armazenamento ----------

    private fun salvar() {
        val arr = JSONArray()
        for (p in produtos) {
            val o = JSONObject()
            o.put("id", p.id)
            o.put("nome", p.nome)
            o.put("unidade", p.unidade)
            o.put("preco", p.preco)
            o.put("qtdEmb", p.qtdEmbalagem)
            o.put("qtdUso", p.qtdPorUso)
            o.put("usos", p.usos)
            o.put("periodo", p.periodo)
            arr.put(o)
        }
        val arrContas = JSONArray()
        for (c in contas) {
            val o = JSONObject()
            o.put("id", c.id)
            o.put("nome", c.nome)
            o.put("valor", c.valor)
            arrContas.put(o)
        }
        getSharedPreferences("dados", Context.MODE_PRIVATE)
            .edit()
            .putString("produtos", arr.toString())
            .putString("contas", arrContas.toString())
            .apply()
    }

    private fun carregarContas(s: String?) {
        if (s == null) return
        try {
            val arr = JSONArray(s)
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                contas.add(ContaFixa(o.getLong("id"), o.getString("nome"), o.getDouble("valor")))
            }
        } catch (e: Exception) {
            contas.clear()
        }
    }

    private fun carregar() {
        val prefs = getSharedPreferences("dados", Context.MODE_PRIVATE)
        carregarContas(prefs.getString("contas", null))
        val s = prefs.getString("produtos", null) ?: return
        try {
            val arr = JSONArray(s)
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                produtos.add(
                    Produto(
                        o.getLong("id"),
                        o.getString("nome"),
                        o.optString("unidade", ""),
                        o.getDouble("preco"),
                        o.getDouble("qtdEmb"),
                        o.getDouble("qtdUso"),
                        o.getDouble("usos"),
                        o.getInt("periodo")
                    )
                )
            }
        } catch (e: Exception) {
            produtos.clear()
        }
    }
}
