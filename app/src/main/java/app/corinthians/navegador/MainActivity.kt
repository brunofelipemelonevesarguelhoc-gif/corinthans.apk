package app.corinthians.navegador

import android.app.Activity
import android.app.AlertDialog
import android.app.DownloadManager
import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Bundle
import android.os.Environment
import android.os.Message
import android.text.InputType
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputMethodManager
import android.webkit.CookieManager
import android.webkit.URLUtil
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.TextView
import android.widget.Toast
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayInputStream
import java.net.URLEncoder
import java.util.concurrent.atomic.AtomicInteger

class MainActivity : Activity() {

    companion object {
        const val INICIO_URL = "file:///android_asset/inicio.html"
        const val URL_PESQUISA = "https://www.google.com/search?q="
        const val URL_OUTLOOK = "https://outlook.live.com/mail/"

        // Identificador parecido com o do Chrome (melhor compatibilidade com os sites)
        const val USER_AGENT =
            "Mozilla/5.0 (Linux; Android 14; Pixel 8) AppleWebKit/537.36 " +
                "(KHTML, like Gecko) Chrome/124.0.0.0 Mobile Safari/537.36"

        // Bloqueador de anúncios: dá para adicionar mais domínios nesta lista
        val DOMINIOS_BLOQUEADOS = listOf(
            "doubleclick.net", "googlesyndication.com", "googleadservices.com",
            "google-analytics.com", "googletagmanager.com", "googletagservices.com",
            "adservice.google.com", "adnxs.com", "taboola.com", "outbrain.com",
            "criteo.com", "criteo.net", "rubiconproject.com", "pubmatic.com",
            "openx.net", "amazon-adsystem.com", "scorecardresearch.com",
            "adsrvr.org", "moatads.com", "advertising.com", "ads.yahoo.com",
            "popads.net", "propellerads.com", "adform.net", "smartadserver.com",
            "casalemedia.com", "yieldmo.com", "teads.tv", "2mdn.net", "zedo.com",
            "adcolony.com", "mgid.com", "revcontent.com", "exoclick.com"
        )
        val TRECHOS_BLOQUEADOS = listOf("/pagead/", "/adserver", "/doubleclick/")

        // Tradutor de página: nome mostrado e código do idioma
        val IDIOMAS = listOf(
            "Português" to "pt", "English" to "en", "Español" to "es",
            "Français" to "fr", "Deutsch" to "de", "Italiano" to "it",
            "日本語" to "ja", "中文" to "zh-CN"
        )
    }

    private val abas = mutableListOf<WebView>()
    private var atual = 0
    private val webView: WebView get() = abas[atual]   // a aba que está aparecendo
    private lateinit var areaWeb: FrameLayout
    private lateinit var botaoAbas: TextView
    private lateinit var barra: EditText
    private lateinit var contador: TextView
    private lateinit var progresso: ProgressBar
    private lateinit var prefs: SharedPreferences
    private val bloqueados = AtomicInteger(0)

    private fun dp(valor: Int) = (valor * resources.displayMetrics.density).toInt()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        prefs = getSharedPreferences("corinthians", Context.MODE_PRIVATE)
        window.statusBarColor = Color.BLACK
        window.navigationBarColor = Color.BLACK

        val raiz = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.BLACK)
        }

        // ---- botões (ícones desenhados)
        botaoAbas = TextView(this).apply {
            text = "1"
            textSize = 12f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.WHITE)
            gravity = Gravity.CENTER
            background = GradientDrawable().apply {
                setColor(Color.TRANSPARENT)
                setStroke(dp(2), Color.WHITE)
                cornerRadius = dp(5).toFloat()
            }
        }
        val caixaAbas = FrameLayout(this).apply {
            layoutParams = LinearLayout.LayoutParams(0, dp(46), 1f)
            isClickable = true
            setOnClickListener { mostrarAbas() }
            addView(botaoAbas, FrameLayout.LayoutParams(dp(24), dp(24), Gravity.CENTER))
        }

        val linhaBotoes = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        linhaBotoes.addView(botaoIcone(R.drawable.ic_voltar, "Voltar") { if (webView.canGoBack()) webView.goBack() })
        linhaBotoes.addView(botaoIcone(R.drawable.ic_avancar, "Avançar") { if (webView.canGoForward()) webView.goForward() })
        linhaBotoes.addView(botaoIcone(R.drawable.ic_recarregar, "Recarregar") { webView.reload() })
        linhaBotoes.addView(botaoIcone(R.drawable.ic_casa, "Página inicial") { webView.loadUrl(INICIO_URL) })
        linhaBotoes.addView(botaoIcone(R.drawable.ic_estrela, "Favoritar") { favoritarAtual() })
        linhaBotoes.addView(botaoIcone(R.drawable.ic_mais, "Nova aba") { novaAba(INICIO_URL) })
        linhaBotoes.addView(caixaAbas)
        linhaBotoes.addView(botaoIcone(R.drawable.ic_email, "Outlook") { webView.loadUrl(URL_OUTLOOK) })
        linhaBotoes.addView(botaoIcone(R.drawable.ic_download, "Downloads") { abrirDownloads() })
        linhaBotoes.addView(botaoIcone(R.drawable.ic_traduzir, "Traduzir") { menuTraducao() })
        raiz.addView(
            linhaBotoes,
            LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
        )

        // ---- barra de endereço + contador de anúncios bloqueados
        val linhaBarra = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(8), 0, dp(8), dp(6))
        }
        barra = EditText(this).apply {
            hint = "Pesquise ou digite um endereço"
            setHintTextColor(Color.GRAY)
            setTextColor(Color.WHITE)
            textSize = 13f
            isSingleLine = true
            imeOptions = EditorInfo.IME_ACTION_GO
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_URI
            setPadding(dp(12), dp(6), dp(12), dp(6))
            background = GradientDrawable().apply {
                setColor(Color.parseColor("#111111"))
                setStroke(dp(1), Color.WHITE)
                cornerRadius = dp(16).toFloat()
            }
            setOnEditorActionListener { _, _, _ -> ir(); true }
        }
        linhaBarra.addView(barra, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        contador = TextView(this).apply {
            text = "0 bloqueados"
            setTextColor(Color.WHITE)
            textSize = 13f
            setPadding(dp(10), 0, dp(4), 0)
        }
        linhaBarra.addView(contador)
        raiz.addView(
            linhaBarra,
            LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
        )

        // ---- barra de progresso fina
        progresso = ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal).apply {
            max = 100
            visibility = View.GONE
            progressTintList = ColorStateList.valueOf(Color.WHITE)
        }
        raiz.addView(progresso, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(3)))

        // ---- área das abas
        areaWeb = FrameLayout(this)
        raiz.addView(areaWeb, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f))

        setContentView(raiz)
        novaAba(INICIO_URL)
    }

    private fun botaoIcone(recurso: Int, descricao: String, acao: () -> Unit): ImageView =
        ImageView(this).apply {
            setImageResource(recurso)
            contentDescription = descricao
            scaleType = ImageView.ScaleType.CENTER_INSIDE
            setPadding(0, dp(11), 0, dp(11))
            layoutParams = LinearLayout.LayoutParams(0, dp(46), 1f)
            val tv = TypedValue()
            if (theme.resolveAttribute(android.R.attr.selectableItemBackgroundBorderless, tv, true)) {
                setBackgroundResource(tv.resourceId)
            }
            isClickable = true
            setOnClickListener { acao() }
        }

    // ------------------------------------------------------------------
    // Abas
    // ------------------------------------------------------------------
    private fun criarWebView(): WebView {
        val wv = WebView(this)
        configurarWebView(wv)
        abas.add(wv)
        areaWeb.addView(
            wv,
            FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
        )
        selecionarAba(abas.size - 1)
        return wv
    }

    private fun novaAba(url: String) {
        criarWebView().loadUrl(url)
    }

    private fun selecionarAba(indice: Int) {
        atual = indice
        abas.forEachIndexed { i, wv -> wv.visibility = if (i == indice) View.VISIBLE else View.GONE }
        barra.clearFocus()
        atualizarBarra(webView.url)
        progresso.visibility = View.GONE
        botaoAbas.text = abas.size.toString()
    }

    private fun fecharAba(indice: Int) {
        if (abas.size == 1) {
            abas[0].loadUrl(INICIO_URL)   // última aba: volta para a página inicial
            return
        }
        val wv = abas.removeAt(indice)
        areaWeb.removeView(wv)
        wv.destroy()
        val novo = when {
            indice < atual -> atual - 1
            indice == atual -> minOf(indice, abas.size - 1)
            else -> atual
        }
        selecionarAba(novo)
    }

    private fun mostrarAbas() {
        val itens = mutableListOf("+  Nova aba")
        abas.forEachIndexed { i, wv ->
            val titulo = wv.title?.takeIf { it.isNotBlank() } ?: "Nova aba"
            itens.add((if (i == atual) "●  " else "○  ") + titulo.take(40))
        }
        AlertDialog.Builder(this, android.R.style.Theme_Material_Dialog_Alert)
            .setTitle("Abas (${abas.size})")
            .setItems(itens.toTypedArray()) { _, indice ->
                if (indice == 0) novaAba(INICIO_URL) else selecionarAba(indice - 1)
            }
            .setNeutralButton("Fechar aba atual") { _, _ -> fecharAba(atual) }
            .setNegativeButton("Voltar", null)
            .show()
    }

    // ------------------------------------------------------------------
    // WebView: bloqueador de anúncios, downloads e login Google
    // ------------------------------------------------------------------
    private fun configurarWebView(wv: WebView) {
        wv.settings.apply {
            javaScriptEnabled = true
            domStorageEnabled = true
            userAgentString = USER_AGENT
            mediaPlaybackRequiresUserGesture = false
            allowFileAccess = false      // não afeta file:///android_asset (a página inicial)
            allowContentAccess = false
            mixedContentMode = WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
            setSupportZoom(true)
            builtInZoomControls = true
            displayZoomControls = false
            loadWithOverviewMode = true
            setSupportMultipleWindows(true)
            javaScriptCanOpenWindowsAutomatically = true
        }

        // Cookies ficam salvos: a conta Google continua logada
        CookieManager.getInstance().setAcceptCookie(true)
        CookieManager.getInstance().setAcceptThirdPartyCookies(wv, true)

        wv.webViewClient = object : WebViewClient() {

            override fun shouldInterceptRequest(
                view: WebView,
                request: WebResourceRequest
            ): WebResourceResponse? {
                if (deveBloquear(request.url)) {
                    val total = bloqueados.incrementAndGet()
                    runOnUiThread { contador.text = "$total bloqueados" }
                    return WebResourceResponse("text/plain", "utf-8", ByteArrayInputStream(ByteArray(0)))
                }
                return super.shouldInterceptRequest(view, request)
            }

            override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean {
                val url = request.url
                val esquema = url.scheme ?: ""
                if (esquema == "corinthians") {
                    tratarComando(url.toString())
                    return true
                }
                if (esquema == "http" || esquema == "https" || esquema == "about") return false
                if (esquema == "file") return true   // sites não podem abrir arquivos do aparelho
                try {
                    startActivity(Intent(Intent.ACTION_VIEW, url))  // mailto:, tel:, intent: ...
                } catch (e: Exception) {
                    // sem app para abrir: ignora
                }
                return true
            }

            override fun onPageStarted(view: WebView, url: String?, favicon: android.graphics.Bitmap?) {
                if (view === webView) atualizarBarra(url)
            }

            override fun onPageFinished(view: WebView, url: String?) {
                if (view === webView) atualizarBarra(url)
                if (url == INICIO_URL) injetarFavoritos(view)
                CookieManager.getInstance().flush()
            }

            override fun doUpdateVisitedHistory(view: WebView, url: String?, isReload: Boolean) {
                if (view === webView) atualizarBarra(url)
            }
        }

        wv.webChromeClient = object : WebChromeClient() {
            override fun onProgressChanged(view: WebView, novoProgresso: Int) {
                if (view !== webView) return
                progresso.progress = novoProgresso
                progresso.visibility = if (novoProgresso in 1..99) View.VISIBLE else View.GONE
            }

            // Links que abrem "em nova janela" viram uma nova aba
            override fun onCreateWindow(
                view: WebView,
                isDialog: Boolean,
                isUserGesture: Boolean,
                resultMsg: Message
            ): Boolean {
                val nova = criarWebView()
                val transporte = resultMsg.obj as WebView.WebViewTransport
                transporte.webView = nova
                resultMsg.sendToTarget()
                return true
            }

            override fun onCloseWindow(window: WebView) {
                val i = abas.indexOf(window)
                if (i >= 0 && abas.size > 1) fecharAba(i)
            }
        }

        // Downloads: usa o gerenciador do Android (salva na pasta Downloads)
        wv.setDownloadListener { url, userAgent, contentDisposition, mimetype, _ ->
            try {
                val nome = URLUtil.guessFileName(url, contentDisposition, mimetype)
                val pedido = DownloadManager.Request(Uri.parse(url)).apply {
                    setMimeType(mimetype)
                    addRequestHeader("User-Agent", userAgent)
                    CookieManager.getInstance().getCookie(url)?.let { addRequestHeader("Cookie", it) }
                    setTitle(nome)
                    setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
                    setDestinationInExternalPublicDir(Environment.DIRECTORY_DOWNLOADS, nome)
                }
                (getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager).enqueue(pedido)
                Toast.makeText(this, "Baixando $nome", Toast.LENGTH_SHORT).show()
            } catch (e: Exception) {
                Toast.makeText(this, "Não foi possível baixar este arquivo", Toast.LENGTH_SHORT).show()
            }
        }
    }

    private fun deveBloquear(url: Uri): Boolean {
        val host = url.host?.lowercase() ?: return false
        val caminho = url.path?.lowercase() ?: ""
        val porDominio = DOMINIOS_BLOQUEADOS.any { host == it || host.endsWith(".$it") }
        val porTrecho = TRECHOS_BLOQUEADOS.any { caminho.contains(it) }
        return porDominio || porTrecho
    }

    private fun abrirDownloads() {
        try {
            startActivity(Intent(DownloadManager.ACTION_VIEW_DOWNLOADS))
        } catch (e: Exception) {
            Toast.makeText(this, "Abra o app Arquivos > Downloads", Toast.LENGTH_SHORT).show()
        }
    }

    // ------------------------------------------------------------------
    // Tradutor de página (usa o tradutor de sites do Google, sem chave)
    // ------------------------------------------------------------------
    private fun ehTraduzida(url: String?): Boolean =
        Uri.parse(url ?: "").host?.endsWith(".translate.goog") == true

    private fun urlOriginal(url: String): String {
        val uri = Uri.parse(url)
        val host = uri.host ?: return url
        if (!host.endsWith(".translate.goog")) return url
        val base = host.removeSuffix(".translate.goog")
        val hostOriginal = base.replace("--", "\u0000").replace("-", ".").replace("\u0000", "-")
        val construtor = Uri.Builder()
            .scheme("https")
            .authority(hostOriginal)
            .encodedPath(uri.encodedPath ?: "/")
        for (chave in uri.queryParameterNames) {
            if (chave.startsWith("_x_tr_")) continue
            for (valor in uri.getQueryParameters(chave)) {
                construtor.appendQueryParameter(chave, valor)
            }
        }
        uri.encodedFragment?.let { construtor.encodedFragment(it) }
        return construtor.build().toString()
    }

    private fun urlTraduzida(url: String, idioma: String): String {
        val uri = Uri.parse(urlOriginal(url))
        val host = uri.host ?: return url
        val novoHost = host.replace("-", "--").replace(".", "-") + ".translate.goog"
        val caminho = uri.encodedPath.takeUnless { it.isNullOrEmpty() } ?: "/"
        val extra = "_x_tr_sl=auto&_x_tr_tl=$idioma&_x_tr_hl=$idioma&_x_tr_pto=wapp"
        val consultaOriginal = uri.encodedQuery
        val consulta = if (consultaOriginal.isNullOrEmpty()) extra else "$consultaOriginal&$extra"
        val ancora = uri.encodedFragment?.let { "#$it" } ?: ""
        return "https://$novoHost$caminho?$consulta$ancora"
    }

    private fun menuTraducao() {
        val atual = webView.url
        if (atual == null || naInicio() ||
            !(atual.startsWith("http://") || atual.startsWith("https://"))
        ) {
            Toast.makeText(this, "Abra uma página da internet para traduzir", Toast.LENGTH_SHORT).show()
            return
        }
        val traduzida = ehTraduzida(atual)
        val opcoes = mutableListOf<String>()
        if (traduzida) opcoes.add("↩ Voltar ao original")
        IDIOMAS.forEach { opcoes.add("Traduzir para ${it.first}") }

        AlertDialog.Builder(this, android.R.style.Theme_Material_Dialog_Alert)
            .setTitle("Tradutor de página")
            .setItems(opcoes.toTypedArray()) { _, indice ->
                if (traduzida && indice == 0) {
                    webView.loadUrl(urlOriginal(atual))
                } else {
                    val i = if (traduzida) indice - 1 else indice
                    webView.loadUrl(urlTraduzida(atual, IDIOMAS[i].second))
                }
            }
            .show()
    }

    // ------------------------------------------------------------------
    // Barra de endereço
    // ------------------------------------------------------------------
    private fun atualizarBarra(url: String?) {
        if (barra.hasFocus()) return
        barra.setText(if (url == null || url.startsWith(INICIO_URL)) "" else urlOriginal(url))
    }

    private fun ir() {
        val texto = barra.text.toString().trim()
        if (texto.isEmpty()) return
        val url = when {
            texto.startsWith("http://") || texto.startsWith("https://") -> texto
            texto.contains(".") && !texto.contains(" ") -> "https://$texto"
            else -> URL_PESQUISA + URLEncoder.encode(texto, "UTF-8")
        }
        webView.loadUrl(url)
        barra.clearFocus()
        val teclado = getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager
        teclado.hideSoftInputFromWindow(barra.windowToken, 0)
    }

    // ------------------------------------------------------------------
    // Favoritos (salvos no aparelho)
    // ------------------------------------------------------------------
    private fun naInicio(): Boolean = webView.url?.startsWith(INICIO_URL) == true

    private fun lerFavoritos(): JSONArray = try {
        JSONArray(prefs.getString("lista", "[]"))
    } catch (e: Exception) {
        JSONArray()
    }

    private fun salvarFavoritos(lista: JSONArray) {
        prefs.edit().putString("lista", lista.toString()).apply()
    }

    private fun injetarFavoritos(view: WebView) {
        val json = lerFavoritos().toString()
            .replace("\u2028", "\\u2028")
            .replace("\u2029", "\\u2029")
        view.evaluateJavascript("montar($json)", null)
    }

    // Links corinthians://... da página inicial (só valem na própria página inicial)
    private fun tratarComando(texto: String) {
        if (!naInicio()) return
        val comando = texto.removePrefix("corinthians://").trim('/')
        if (comando == "adicionar") {
            dialogoFavorito("", "")
        } else if (comando.startsWith("remover/")) {
            val indice = comando.substringAfter("/").toIntOrNull() ?: return
            val lista = lerFavoritos()
            if (indice in 0 until lista.length()) {
                lista.remove(indice)
                salvarFavoritos(lista)
                webView.loadUrl(INICIO_URL)
            }
        }
    }

    private fun favoritarAtual() {
        if (naInicio()) dialogoFavorito("", "")
        else dialogoFavorito(webView.title ?: "", webView.url ?: "")
    }

    private fun dialogoFavorito(nomeInicial: String, urlInicial: String) {
        val caixa = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(8), dp(20), 0)
        }
        val campoNome = EditText(this).apply {
            hint = "Nome (ex: YouTube)"
            setText(nomeInicial)
            isSingleLine = true
        }
        val campoUrl = EditText(this).apply {
            hint = "Endereço (ex: youtube.com)"
            setText(urlInicial)
            isSingleLine = true
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_URI
        }
        caixa.addView(campoNome)
        caixa.addView(campoUrl)

        AlertDialog.Builder(this, android.R.style.Theme_Material_Dialog_Alert)
            .setTitle("Adicionar favorito")
            .setView(caixa)
            .setPositiveButton("Salvar") { _, _ ->
                var url = campoUrl.text.toString().trim()
                var nome = campoNome.text.toString().trim()
                if (url.isEmpty() || url.contains(" ")) {
                    Toast.makeText(this, "Digite um endereço válido", Toast.LENGTH_SHORT).show()
                    return@setPositiveButton
                }
                if (!url.startsWith("http://") && !url.startsWith("https://")) url = "https://$url"
                if (nome.isEmpty()) nome = Uri.parse(url).host?.removePrefix("www.") ?: url

                val lista = lerFavoritos()
                lista.put(JSONObject().put("nome", nome).put("url", url))
                salvarFavoritos(lista)
                if (naInicio()) webView.loadUrl(INICIO_URL)
            }
            .setNegativeButton("Cancelar", null)
            .show()
    }

    // ------------------------------------------------------------------
    override fun onBackPressed() {
        if (webView.canGoBack()) webView.goBack()
        else if (abas.size > 1) fecharAba(atual)
        else super.onBackPressed()
    }

    override fun onPause() {
        CookieManager.getInstance().flush()
        super.onPause()
    }
}
