package io.github.ruipereira1.noctis

import android.annotation.SuppressLint
import android.app.Activity
import android.app.AlertDialog
import android.app.WallpaperManager
import android.app.role.RoleManager
import android.content.ActivityNotFoundException
import android.content.BroadcastReceiver
import android.content.Context
import android.content.IntentFilter
import android.content.Intent
import android.content.pm.LauncherApps
import android.content.pm.PackageManager
import android.graphics.Color
import android.graphics.Rect
import android.graphics.Typeface
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.GradientDrawable
import android.Manifest
import android.os.BatteryManager
import android.provider.ContactsContract
import android.view.HapticFeedbackConstants
import android.graphics.drawable.Drawable
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.os.UserHandle
import android.provider.AlarmClock
import android.provider.Settings
import android.text.Editable
import android.text.SpannableString
import android.text.Spanned
import android.text.style.ForegroundColorSpan
import android.text.TextUtils
import android.text.TextWatcher
import android.util.TypedValue
import android.view.GestureDetector
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.view.WindowInsets
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputMethodManager
import android.widget.AbsListView
import android.widget.BaseAdapter
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ListView
import android.widget.PopupMenu
import android.widget.TextClock
import android.widget.TextView
import android.widget.Toast
import java.text.NumberFormat
import java.util.Locale
import java.util.concurrent.Executors
import kotlin.math.abs

class MainActivity : Activity() {

    private lateinit var prefs: Prefs
    private lateinit var repo: AppRepo
    private lateinit var root: View
    private lateinit var home: LinearLayout
    private lateinit var greeting: TextView
    private lateinit var clock: TextClock
    private lateinit var ornament: ImageView
    private lateinit var btc: TextView
    private lateinit var battery: TextView
    private lateinit var proverb: TextView
    private lateinit var card: LinearLayout
    private lateinit var dock: LinearLayout
    private lateinit var date: TextClock
    private lateinit var hint: TextView
    private lateinit var favBox: LinearLayout
    private lateinit var drawer: LinearLayout
    private lateinit var search: EditText
    private lateinit var list: ListView
    private lateinit var alphabet: LinearLayout
    private lateinit var recentsBox: LinearLayout
    private lateinit var recentsRow: LinearLayout
    private var rows: List<Row> = emptyList()

    /** Linha da lista: uma letra (separador) ou uma app. */
    private sealed class Row {
        class Letter(val letter: String) : Row()
        class Item(val app: App) : Row()
    }
    private val adapter = Adapter()

    private val io = Executors.newSingleThreadExecutor()
    private val main = Handler(Looper.getMainLooper())

    private var apps: List<App> = emptyList()
    private var byKey: Map<String, App> = emptyMap()
    private var shown: List<App> = emptyList()

    private lateinit var homeGestures: GestureDetector
    private lateinit var listGestures: GestureDetector
    private var drawerOpen = false
    private var downOnItem = false
    private var gestureFired = false
    private var downX = 0f
    private var downY = 0f

    private val callback = object : LauncherApps.Callback() {
        override fun onPackageRemoved(packageName: String, user: UserHandle) = changed(packageName)
        override fun onPackageAdded(packageName: String, user: UserHandle) = changed(packageName)
        override fun onPackageChanged(packageName: String, user: UserHandle) = changed(packageName)
        override fun onPackagesAvailable(packageNames: Array<out String>, user: UserHandle, replacing: Boolean) = reload()
        override fun onPackagesUnavailable(packageNames: Array<out String>, user: UserHandle, replacing: Boolean) = reload()
    }

    // ---------------------------------------------------------------- ciclo de vida

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        prefs = Prefs(this)
        repo = AppRepo(this)
        setContentView(R.layout.activity_main)
        root = findViewById(R.id.root)
        home = findViewById(R.id.home)
        greeting = findViewById(R.id.greeting)
        clock = findViewById(R.id.clock)
        ornament = findViewById(R.id.ornament)
        btc = findViewById(R.id.btc)
        battery = findViewById(R.id.battery)
        proverb = findViewById(R.id.proverb)
        card = findViewById(R.id.card)
        dock = findViewById(R.id.dock)
        date = findViewById(R.id.date)
        hint = findViewById(R.id.hint)
        favBox = findViewById(R.id.favs)
        drawer = findViewById(R.id.drawer)
        search = findViewById(R.id.search)
        list = findViewById(R.id.list)
        alphabet = findViewById(R.id.alphabet)

        edgeToEdge()
        setupHome()
        setupDrawer()
        getSystemService(LauncherApps::class.java).registerCallback(callback, main)
        reload()
        handleAction(intent)

        if (prefs.firstRun) {
            prefs.firstRun = false
            main.postDelayed({ askWallpaper { askName { if (!isDefaultLauncher()) requestDefault() } } }, 600)
        }
    }

    private var btcAt = 0L

    private val tick = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) = refreshTexts()
    }

    override fun onResume() {
        super.onResume()
        val f = IntentFilter().apply {
            addAction(Intent.ACTION_TIME_TICK)
            addAction(Intent.ACTION_TIME_CHANGED)
            addAction(Intent.ACTION_TIMEZONE_CHANGED)
            addAction(Intent.ACTION_BATTERY_CHANGED)
        }
        if (Build.VERSION.SDK_INT >= 33) registerReceiver(tick, f, Context.RECEIVER_NOT_EXPORTED)
        else registerReceiver(tick, f)
        refreshTexts()
    }

    override fun onPause() {
        try { unregisterReceiver(tick) } catch (_: Exception) {}
        super.onPause()
    }

    /** Saudação, ditado do dia e preço do bitcoin (de 10 em 10 minutos, só se estiver ligado). */
    private fun refreshTexts() {
        greeting.text = Saudacao.agora(prefs.userName)
        proverb.text = Ditados.hoje()
        proverb.visibility = if (prefs.showDitado && !prefs.senior) View.VISIBLE else View.GONE
        card.visibility = if (!prefs.senior && (prefs.showDitado || prefs.showBtc)) View.VISIBLE else View.GONE
        refreshBattery()
        if (!prefs.showBtc || prefs.senior) {
            btc.visibility = View.GONE
            return
        }
        btc.visibility = View.VISIBLE
        if (btc.text.isNullOrEmpty()) btc.text = "₿ …"
        val now = SystemClock.elapsedRealtime()
        if (btcAt != 0L && now - btcAt < 10 * 60_000L) return
        btcAt = now
        if (io.isShutdown) return
        io.execute {
            val eur = Bitcoin.precoEur()
            main.post {
                if (eur != null) btc.text = "₿ " + NumberFormat.getIntegerInstance(Locale("pt", "PT")).format(eur) + " €"
                else if (btc.text.toString() == "₿ …") btcAt = 0L
            }
        }
    }

    private fun askName(then: () -> Unit) {
        val input = EditText(this).apply {
            setText(prefs.userName)
            setSelection(text.length)
            isSingleLine = true
            hint = "O teu nome"
        }
        val wrap = FrameLayout(this).apply {
            setPadding(dp(24), dp(8), dp(24), 0)
            addView(input)
        }
        AlertDialog.Builder(this, DIALOG)
            .setTitle("Como te chamas?")
            .setView(wrap)
            .setPositiveButton("Guardar") { _, _ ->
                prefs.userName = input.text.toString().trim()
                refreshTexts()
            }
            .setNegativeButton("Agora não", null)
            .setOnDismissListener { then() }
            .show()
    }

    override fun onDestroy() {
        getSystemService(LauncherApps::class.java).unregisterCallback(callback)
        io.shutdown()
        super.onDestroy()
    }

    /** Botão "início" carregado com o launcher já aberto: volta ao ecrã principal. */
    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        closeDrawer()
        handleAction(intent)
    }

    /** Ação para aplicar o papel de parede Noctis a partir de fora (usada na demonstração). */
    private fun handleAction(intent: Intent?) {
        if (intent?.action == ACTION_WALLPAPER) applyNoctisWallpaper()
        // Só na versão de testes: abre ecrãs diretamente para a demonstração no emulador.
        val debug = applicationInfo.flags and android.content.pm.ApplicationInfo.FLAG_DEBUGGABLE != 0
        if (!debug || intent == null) return
        when (intent.action) {
            "$packageName.demo.DRAWER" -> {
                openDrawer()
                intent.getStringExtra("q")?.let { search.setText(it); search.setSelection(it.length) }
                intent.getStringExtra("letter")?.let { main.postDelayed({ hideKeyboard(); jumpTo(it) }, 400) }
                if (intent.getBooleanExtra("semTeclado", false)) main.postDelayed({ hideKeyboard() }, 400)
            }
            "$packageName.demo.SETTINGS" -> main.postDelayed({ showSettings() }, 300)
        }
    }

    @Suppress("OVERRIDE_DEPRECATION", "DEPRECATION")
    override fun onBackPressed() {
        if (drawerOpen) closeDrawer()
    }

    // ---------------------------------------------------------------- dados

    private fun changed(pkg: String) {
        repo.forget(pkg)
        reload()
    }

    private fun reload() {
        if (io.isShutdown) return
        io.execute {
            val loaded = repo.load(prefs)
            // Ícones do ecrã inicial, da dock e das mais usadas antes de mostrar: nada aparece sem ícone.
            val first = HashSet(prefs.favourites)
            for (i in 0 until 4) prefs.dockSlot(i)?.let { first += it }
            val dockPkgs = repo.glyphs.filterValues { it in dockDefaults }.keys
            for (a in loaded) {
                if (a.key in first || a.component.packageName in dockPkgs || prefs.launches(a.key) > 0) repo.icon(a)
            }
            main.post {
                apps = loaded
                byKey = loaded.associateBy { it.key }
                renderHome()
                filter()
            }
            // O resto em segundo plano, para a lista abrir já com todos os ícones.
            for (a in loaded) repo.icon(a)
            main.post { adapter.notifyDataSetChanged() }
        }
    }

    // ---------------------------------------------------------------- ecrã inicial

    @Suppress("DEPRECATION")
    private fun edgeToEdge() {
        if (Build.VERSION.SDK_INT >= 30) {
            window.setDecorFitsSystemWindows(false)
        } else {
            root.systemUiVisibility = View.SYSTEM_UI_FLAG_LAYOUT_STABLE or
                View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN or
                View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
        }
        root.setOnApplyWindowInsetsListener { _, ins ->
            val top: Int
            val bottom: Int
            val ime: Int
            if (Build.VERSION.SDK_INT >= 30) {
                val bars = ins.getInsets(WindowInsets.Type.systemBars() or WindowInsets.Type.displayCutout())
                top = bars.top
                bottom = bars.bottom
                ime = ins.getInsets(WindowInsets.Type.ime()).bottom
            } else {
                top = ins.systemWindowInsetTop
                bottom = ins.stableInsetBottom
                ime = ins.systemWindowInsetBottom
            }
            home.setPadding(dp(32), top + dp(56), dp(32), bottom + dp(36))
            drawer.setPadding(0, top + dp(8), 0, maxOf(bottom, ime))
            ins
        }
    }

    private fun setupHome() {
        clock.setOnClickListener { open(Intent(AlarmClock.ACTION_SHOW_ALARMS)) }
        date.setOnClickListener {
            open(Intent.makeMainSelectorActivity(Intent.ACTION_MAIN, Intent.CATEGORY_APP_CALENDAR))
        }
        hint.setOnClickListener { openDrawer() }
        btc.setOnClickListener { open(Intent(Intent.ACTION_VIEW, Uri.parse("https://mempool.space"))) }
        listOf(greeting, clock, date, btc, proverb, hint).forEach { it.setShadowLayer(10f, 0f, 1f, SHADOW) }

        homeGestures = GestureDetector(this, object : GestureDetector.SimpleOnGestureListener() {
            override fun onDown(e: MotionEvent) = true

            override fun onFling(e1: MotionEvent?, e2: MotionEvent, velocityX: Float, velocityY: Float): Boolean {
                val start = e1 ?: return false
                val dy = e2.y - start.y
                val dx = e2.x - start.x
                if (abs(dy) < dp(50) || abs(dy) < abs(dx) || abs(velocityY) < 400) return false
                gestureFired = true
                if (dy < 0) openDrawer() else expandNotifications()
                return true
            }

            override fun onLongPress(e: MotionEvent) {
                if (downOnItem) return
                gestureFired = true
                if (prefs.senior) confirmSettings() else showSettings()
            }

            override fun onDoubleTap(e: MotionEvent): Boolean {
                if (!downOnItem) lockScreen()
                return true
            }
        })
    }

    override fun dispatchTouchEvent(ev: MotionEvent): Boolean {
        if (drawerOpen) return super.dispatchTouchEvent(ev)
        if (ev.actionMasked == MotionEvent.ACTION_DOWN) {
            downOnItem = hitsItem(ev)
            gestureFired = false
            downX = ev.rawX
            downY = ev.rawY
        }
        homeGestures.onTouchEvent(ev)
        // Gestos rápidos com poucos pontos de toque não chegam ao onFling: decide também pela distância.
        if (!gestureFired && ev.actionMasked == MotionEvent.ACTION_UP) {
            val dy = ev.rawY - downY
            val dx = ev.rawX - downX
            if (abs(dy) > dp(120) && abs(dy) > abs(dx) * 1.5f) {
                gestureFired = true
                if (dy < 0) openDrawer() else expandNotifications()
            }
        }
        if (gestureFired) {
            // O gesto foi usado: cancela o toque nas vistas por baixo.
            val cancel = MotionEvent.obtain(ev).apply { action = MotionEvent.ACTION_CANCEL }
            super.dispatchTouchEvent(cancel)
            cancel.recycle()
            return true
        }
        return super.dispatchTouchEvent(ev)
    }

    private fun hitsItem(ev: MotionEvent): Boolean {
        val r = Rect()
        val views = mutableListOf<View>(clock, date, btc)
        for (i in 0 until dock.childCount) views += dock.getChildAt(i)
        for (i in 0 until favBox.childCount) views += favBox.getChildAt(i)
        val x = ev.rawX.toInt()
        val y = ev.rawY.toInt()
        return views.any { it.isShown && it.getGlobalVisibleRect(r) && r.contains(x, y) }
    }

    private fun renderHome() {
        val g = alignGravity()
        val s = scale()
        home.gravity = g
        clock.setTextSize(TypedValue.COMPLEX_UNIT_SP, 76f * s)
        date.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16f * s)
        greeting.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15f * s)
        proverb.gravity = g
        card.gravity = g
        hint.gravity = g
        favBox.gravity = g
        search.gravity = g or Gravity.CENTER_VERTICAL

        favBox.removeAllViews()
        val favs = prefs.favourites.mapNotNull { byKey[it] }
        home.background = if (prefs.senior) ColorDrawable(0x73000000) else getDrawable(R.drawable.home_scrim)
        renderDock()
        if (prefs.senior) {
            renderSenior(favs)
            hint.visibility = View.GONE
            return
        }
        for (app in favs) {
            val tv = row(24f * s).apply {
                text = app.label
                setPadding(dp(2), dp(10), dp(2), dp(10))
                setShadowLayer(10f, 0f, 1f, SHADOW)
                setOnClickListener { v -> launch(app, v) }
                setOnLongClickListener { v -> appMenu(v, app); true }
                val bg = TypedValue()
                if (theme.resolveAttribute(android.R.attr.selectableItemBackground, bg, true)) {
                    setBackgroundResource(bg.resourceId)
                }
            }
            favBox.addView(tv, LinearLayout.LayoutParams(WRAP, WRAP))
            bindIcon(tv, app)
        }
        hint.visibility = if (favs.isEmpty() && apps.isNotEmpty()) View.VISIBLE else View.GONE
    }

    // ---------------------------------------------------------------- modo sénior

    /** Botões grandes, com ícone, contacto de emergência e um botão para todas as apps. */
    private fun renderSenior(favs: List<App>) {
        val sos = prefs.sosNumber
        if (sos.isNotBlank()) {
            val name = prefs.sosName.ifBlank { sos }
            favBox.addView(tile("Ligar · $name", fill = 0xFF2E7D4F.toInt()).apply {
                setOnClickListener { haptic(it); callSos() }
            })
        }
        for (app in favs) {
            val t = tile(app.label).apply {
                setOnClickListener { v -> haptic(v); launch(app, v) }
                setOnLongClickListener { v -> appMenu(v, app); true }
            }
            favBox.addView(t)
            bindIcon(t, app)
        }
        favBox.addView(tile("Todas as apps", outline = true).apply {
            setOnClickListener { haptic(it); openDrawer() }
        })
    }

    private fun tile(label: String, fill: Int = 0x33FFFFFF, outline: Boolean = false): TextView =
        row(26f).apply {
            text = label
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 26f)
            setPadding(dp(20), dp(16), dp(20), dp(16))
            minHeight = dp(68)
            gravity = Gravity.CENTER_VERTICAL or (if (prefs.align == 1) Gravity.CENTER_HORIZONTAL else Gravity.START)
            background = GradientDrawable().apply {
                cornerRadius = dp(18).toFloat()
                if (outline) setStroke(dp(2), 0xCCFFFFFF.toInt()) else setColor(fill)
            }
            layoutParams = LinearLayout.LayoutParams(MATCH, WRAP).apply { topMargin = dp(10) }
        }

    private fun haptic(v: View) {
        v.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
    }

    private fun refreshBattery() {
        if (!prefs.senior) {
            battery.visibility = View.GONE
            return
        }
        val i = registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        val level = i?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
        val scaleMax = i?.getIntExtra(BatteryManager.EXTRA_SCALE, 100) ?: 100
        val status = i?.getIntExtra(BatteryManager.EXTRA_STATUS, -1) ?: -1
        if (level < 0) {
            battery.visibility = View.GONE
            return
        }
        val pct = level * 100 / maxOf(scaleMax, 1)
        val charging = status == BatteryManager.BATTERY_STATUS_CHARGING || status == BatteryManager.BATTERY_STATUS_FULL
        battery.text = "Bateria $pct%" + if (charging) " · a carregar" else if (pct <= 20) " · carregar!" else ""
        battery.setTextColor(if (pct <= 20 && !charging) 0xFFFF8A80.toInt() else Color.WHITE)
        battery.visibility = View.VISIBLE
    }

    private fun confirmSettings() {
        AlertDialog.Builder(this, DIALOG)
            .setMessage("Abrir as definições do ecrã inicial?")
            .setPositiveButton("Abrir") { _, _ -> showSettings() }
            .setNegativeButton("Não", null)
            .show()
    }

    private fun pickSos() {
        try {
            @Suppress("DEPRECATION")
            startActivityForResult(Intent(Intent.ACTION_PICK, ContactsContract.CommonDataKinds.Phone.CONTENT_URI), REQ_CONTACT)
        } catch (_: Exception) {
            toast("Não foi possível abrir os contactos")
        }
    }

    @Deprecated("Deprecated in Java")
    @Suppress("DEPRECATION")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode != REQ_CONTACT || resultCode != RESULT_OK) return
        val uri = data?.data ?: return
        try {
            contentResolver.query(
                uri,
                arrayOf(ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME, ContactsContract.CommonDataKinds.Phone.NUMBER),
                null, null, null,
            )?.use { c ->
                if (c.moveToFirst()) {
                    prefs.sosName = c.getString(0) ?: ""
                    prefs.sosNumber = c.getString(1) ?: ""
                    renderHome()
                    toast("Contacto de emergência: ${prefs.sosName}")
                }
            }
        } catch (_: Exception) {
            toast("Não foi possível ler o contacto")
        }
    }

    private fun callSos() {
        val uri = Uri.fromParts("tel", prefs.sosNumber, null)
        if (checkSelfPermission(Manifest.permission.CALL_PHONE) == PackageManager.PERMISSION_GRANTED) {
            open(Intent(Intent.ACTION_CALL, uri))
        } else {
            requestPermissions(arrayOf(Manifest.permission.CALL_PHONE), REQ_CALL)
        }
    }

    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<out String>, grantResults: IntArray) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode != REQ_CALL) return
        val uri = Uri.fromParts("tel", prefs.sosNumber, null)
        val ok = grantResults.isNotEmpty() && grantResults[0] == PackageManager.PERMISSION_GRANTED
        open(Intent(if (ok) Intent.ACTION_CALL else Intent.ACTION_DIAL, uri))
    }

    // ---------------------------------------------------------------- gaveta de apps

    private fun setupDrawer() {
        setupRecents()
        list.adapter = adapter
        list.setOnItemClickListener { parent, v, pos, _ ->
            (parent.getItemAtPosition(pos) as? Row.Item)?.let { launch(it.app, v) }
        }
        list.setOnItemLongClickListener { parent, v, pos, _ ->
            val item = parent.getItemAtPosition(pos) as? Row.Item ?: return@setOnItemLongClickListener false
            appMenu((v as ViewGroup).getChildAt(0), item.app)
            true
        }
        setupAlphabet()
        search.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {}
            override fun afterTextChanged(s: Editable?) = filter()
        })
        search.setOnEditorActionListener { _, id, _ ->
            if (id == EditorInfo.IME_ACTION_GO && shown.isNotEmpty()) {
                launch(shown[0], null)
                true
            } else {
                false
            }
        }
        listGestures = GestureDetector(this, object : GestureDetector.SimpleOnGestureListener() {
            override fun onFling(e1: MotionEvent?, e2: MotionEvent, velocityX: Float, velocityY: Float): Boolean {
                val start = e1 ?: return false
                if (e2.y - start.y > dp(70) && velocityY > 700 && !list.canScrollVertically(-1)) {
                    closeDrawer()
                    return true
                }
                return false
            }
        })
        var listDownY = 0f
        list.setOnTouchListener { _, ev ->
            listGestures.onTouchEvent(ev)
            when (ev.actionMasked) {
                MotionEvent.ACTION_DOWN -> listDownY = ev.rawY
                MotionEvent.ACTION_UP ->
                    if (drawerOpen && ev.rawY - listDownY > dp(160) && !list.canScrollVertically(-1)) closeDrawer()
            }
            false
        }
        list.setOnScrollListener(object : AbsListView.OnScrollListener {
            override fun onScrollStateChanged(view: AbsListView?, state: Int) {
                if (state != AbsListView.OnScrollListener.SCROLL_STATE_IDLE) hideKeyboard()
            }

            override fun onScroll(view: AbsListView?, first: Int, visible: Int, total: Int) {}
        })
    }

    private fun filter() {
        val q = norm(search.text.toString().trim())
        val hid = prefs.hidden
        val visible = apps.filter { it.key !in hid }
        shown = if (q.isEmpty()) {
            visible
        } else {
            visible.filter { it.sortKey.contains(q) }
                .sortedBy { if (it.sortKey.startsWith(q)) 0 else if (it.sortKey.contains(" $q")) 1 else 2 }
        }
        rows = if (q.isEmpty()) {
            val out = ArrayList<Row>()
            var last = ""
            for (a in shown) {
                val l = letterOf(a)
                if (l != last) {
                    out += Row.Letter(l)
                    last = l
                }
                out += Row.Item(a)
            }
            out
        } else {
            shown.map { Row.Item(it) }
        }
        search.hint = "Pesquisar em ${visible.size} apps"
        renderRecents(q.isEmpty())
        alphabet.visibility = if (q.isEmpty() && !prefs.senior && shown.size > 12) View.VISIBLE else View.GONE
        adapter.notifyDataSetChanged()
        if (drawerOpen && prefs.autoLaunch && q.length >= 2 && shown.size == 1) launch(shown[0], null)
    }

    private fun openDrawer() {
        if (drawerOpen) return
        drawerOpen = true
        search.setText("")
        list.setSelection(0)
        drawer.animate().cancel()
        drawer.alpha = 0f
        drawer.translationY = dp(40).toFloat()
        drawer.visibility = View.VISIBLE
        drawer.animate().alpha(1f).translationY(0f).setDuration(180).start()
        home.animate().alpha(0f).setDuration(140).start()
        search.requestFocus()
        main.postDelayed({ if (drawerOpen) showKeyboard() }, 200)
    }

    private fun closeDrawer(animate: Boolean = true) {
        if (!drawerOpen) return
        drawerOpen = false
        keyboardPending = false
        hideKeyboard()
        search.clearFocus()
        drawer.animate().cancel()
        home.animate().cancel()
        if (!animate) {
            drawer.visibility = View.GONE
            home.alpha = 1f
            return
        }
        home.animate().alpha(1f).setDuration(180).start()
        drawer.animate().alpha(0f).translationY(dp(40).toFloat()).setDuration(160)
            .withEndAction { if (!drawerOpen) drawer.visibility = View.GONE }
            .start()
    }

    private inner class Adapter : BaseAdapter() {
        override fun getCount() = rows.size
        override fun getItem(position: Int): Any = rows[position]
        override fun getItemId(position: Int) = position.toLong()
        override fun getViewTypeCount() = 2
        override fun getItemViewType(position: Int) = if (rows[position] is Row.Letter) 0 else 1
        override fun isEnabled(position: Int) = rows[position] is Row.Item
        override fun areAllItemsEnabled() = false

        override fun getView(position: Int, convertView: View?, parent: ViewGroup?): View {
            val entry = rows[position]
            if (entry is Row.Letter) {
                val tv = convertView as? TextView ?: TextView(this@MainActivity).apply {
                    layoutParams = AbsListView.LayoutParams(MATCH, WRAP)
                    setTextColor(ACCENT)
                    setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
                    typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
                    letterSpacing = 0.15f
                }
                tv.text = entry.letter
                tv.gravity = alignGravity()
                tv.setPadding(dp(32), dp(if (position == 0) 6 else 18), dp(48), dp(2))
                return tv
            }
            val app = (entry as Row.Item).app
            val holder = convertView as? FrameLayout ?: FrameLayout(this@MainActivity).apply {
                layoutParams = AbsListView.LayoutParams(MATCH, WRAP)
                setPadding(dp(32), 0, dp(48), 0)
                addView(row(20f).apply { setPadding(0, dp(11), 0, dp(11)) }, FrameLayout.LayoutParams(WRAP, WRAP))
            }
            val tv = holder.getChildAt(0) as TextView
            tv.text = highlight(app)
            tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, if (prefs.senior) 28f else 20f * scale())
            tv.typeface = Typeface.create(if (prefs.senior) "sans-serif" else "sans-serif-light", Typeface.NORMAL)
            val pv = if (prefs.senior) dp(18) else dp(11)
            if (tv.paddingTop != pv) tv.setPadding(0, pv, 0, pv)
            val lp = tv.layoutParams as FrameLayout.LayoutParams
            if (lp.gravity != alignGravity()) {
                lp.gravity = alignGravity()
                tv.layoutParams = lp
            }
            bindIcon(tv, app, prefs.drawerIcons || prefs.senior, if (prefs.senior) 44 else 30)
            return holder
        }
    }

    private fun letterOf(app: App): String {
        val c = app.sortKey.firstOrNull { !it.isWhitespace() } ?: return "#"
        return if (c.isLetter()) c.uppercaseChar().toString() else "#"
    }

    // ---------------------------------------------------------------- mais usadas

    private fun setupRecents() {
        recentsBox = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(24), dp(14), dp(40), dp(4))
        }
        recentsBox.addView(TextView(this).apply {
            text = "MAIS USADAS"
            setTextColor(ACCENT)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
            letterSpacing = 0.15f
            setPadding(dp(8), 0, 0, dp(10))
        })
        recentsRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        recentsBox.addView(recentsRow, LinearLayout.LayoutParams(MATCH, WRAP))
        recentsBox.addView(View(this).apply { setBackgroundColor(0x1FFFFFFF) },
            LinearLayout.LayoutParams(MATCH, 1).apply { topMargin = dp(14); marginStart = dp(8) })
        // Envolvido num FrameLayout para poder esconder o cabeçalho da lista.
        val wrap = FrameLayout(this)
        wrap.addView(recentsBox)
        list.addHeaderView(wrap, null, false)
    }

    private fun renderRecents(visible: Boolean) {
        val hid = prefs.hidden
        val top = if (!visible || prefs.senior) emptyList() else apps
            .filter { it.key !in hid }
            .map { it to prefs.launches(it.key) }
            .filter { it.second > 0 }
            .sortedByDescending { it.second }
            .take(5)
            .map { it.first }
        recentsBox.visibility = if (top.size >= 2) View.VISIBLE else View.GONE
        recentsRow.removeAllViews()
        for (app in top) {
            val cell = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER_HORIZONTAL
                setPadding(dp(4), dp(6), dp(4), dp(6))
                val bg = TypedValue()
                if (theme.resolveAttribute(android.R.attr.selectableItemBackgroundBorderless, bg, true)) {
                    setBackgroundResource(bg.resourceId)
                }
                setOnClickListener { v -> launch(app, v) }
                setOnLongClickListener { v -> appMenu(v, app); true }
            }
            val icon = ImageView(this).apply { tag = app.key }
            cell.addView(icon, LinearLayout.LayoutParams(dp(46), dp(46)))
            cell.addView(TextView(this).apply {
                text = app.label
                setTextColor(0xD9FFFFFF.toInt())
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
                isSingleLine = true
                ellipsize = TextUtils.TruncateAt.END
                gravity = Gravity.CENTER_HORIZONTAL
                setPadding(0, dp(6), 0, 0)
            }, LinearLayout.LayoutParams(MATCH, WRAP))
            recentsRow.addView(cell, LinearLayout.LayoutParams(0, WRAP, 1f))
            loadIcon(app, dp(46)) { d ->
                // Cópia própria: o mesmo ícone também é usado noutro tamanho na lista.
                if (icon.tag == app.key) icon.setImageDrawable(d.constantState?.newDrawable(resources)?.mutate() ?: d)
            }
        }
    }

    // ---------------------------------------------------------------- barra A–Z

    private val letters = ("#ABCDEFGHIJKLMNOPQRSTUVWXYZ").map { it.toString() }

    @SuppressLint("ClickableViewAccessibility")
    private fun setupAlphabet() {
        for (l in letters) {
            alphabet.addView(TextView(this).apply {
                text = l
                gravity = Gravity.CENTER
                setTextColor(0x8CFFFFFF.toInt())
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 10.5f)
                typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
            }, LinearLayout.LayoutParams(MATCH, WRAP))
        }
        var lastIdx = -1
        alphabet.setOnTouchListener { v, ev ->
            when (ev.actionMasked) {
                MotionEvent.ACTION_DOWN, MotionEvent.ACTION_MOVE -> {
                    hideKeyboard()
                    val h = (v.height - v.paddingTop - v.paddingBottom).coerceAtLeast(1)
                    val idx = ((ev.y - v.paddingTop) / h * letters.size).toInt().coerceIn(0, letters.size - 1)
                    if (idx != lastIdx) {
                        lastIdx = idx
                        jumpTo(letters[idx])
                        for (i in 0 until alphabet.childCount) {
                            (alphabet.getChildAt(i) as TextView).setTextColor(if (i == idx) ACCENT else 0x8CFFFFFF.toInt())
                        }
                        v.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                    }
                    true
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    lastIdx = -1
                    for (i in 0 until alphabet.childCount) (alphabet.getChildAt(i) as TextView).setTextColor(0x8CFFFFFF.toInt())
                    true
                }
                else -> true
            }
        }
    }

    /** Salta para a primeira letra igual ou seguinte à pedida. */
    private fun jumpTo(letter: String) {
        val target = rows.indexOfFirst { it is Row.Letter && it.letter >= letter && !(letter != "#" && it.letter == "#") }
        val pos = if (target >= 0) target else rows.lastIndex
        if (pos >= 0) list.setSelectionFromTop(pos + list.headerViewsCount, 0)
    }

    /** Realça no nome da app as letras que correspondem à pesquisa. */
    private fun highlight(app: App): CharSequence {
        val q = norm(search.text.toString().trim())
        if (q.isEmpty() || app.sortKey.length != app.label.length) return app.label
        val i = app.sortKey.indexOf(q)
        if (i < 0) return app.label
        return SpannableString(app.label).apply {
            setSpan(ForegroundColorSpan(ACCENT), i, i + q.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
        }
    }

    // ---------------------------------------------------------------- apps

    private fun launch(app: App, from: View?) {
        prefs.countLaunch(app.key)
        try {
            repo.launch(app, from)
        } catch (_: Exception) {
            toast("Não foi possível abrir ${app.label}")
        }
        main.postDelayed({ closeDrawer(false) }, 350)
    }

    private fun appMenu(anchor: View, app: App) {
        val favs = prefs.favourites
        val isFav = app.key in favs
        val menu = PopupMenu(this, anchor, Gravity.NO_GRAVITY)
        menu.menu.add(0, 1, 0, if (isFav) "Retirar do ecrã inicial" else "Fixar no ecrã inicial")
        if (isFav) {
            val i = favs.indexOf(app.key)
            if (i > 0) menu.menu.add(0, 2, 1, "Subir")
            if (i < favs.size - 1) menu.menu.add(0, 3, 2, "Descer")
        }
        menu.menu.add(0, 4, 3, "Renomear")
        if (!prefs.senior) {
            // No modo sénior não aparece nada que apague ou esconda apps por engano.
            menu.menu.add(0, 5, 4, "Ocultar")
            menu.menu.add(0, 6, 5, "Informações da app")
            menu.menu.add(0, 7, 6, "Desinstalar")
        }
        menu.setOnMenuItemClickListener { item ->
            when (item.itemId) {
                1 -> {
                    if (isFav) favs.remove(app.key) else favs.add(app.key)
                    prefs.favourites = favs
                    renderHome()
                    if (!isFav) toast("Fixada no ecrã inicial")
                }
                2 -> moveFav(app.key, -1)
                3 -> moveFav(app.key, 1)
                4 -> rename(app)
                5 -> {
                    prefs.hidden = prefs.hidden + app.key
                    prefs.favourites = favs.apply { remove(app.key) }
                    renderHome()
                    filter()
                    toast("Ocultada. Podes mostrá-la nas definições.")
                }
                6 -> try { repo.details(app) } catch (_: Exception) {}
                7 -> open(Intent(Intent.ACTION_DELETE, Uri.fromParts("package", app.component.packageName, null)))
            }
            true
        }
        menu.show()
    }

    private fun moveFav(key: String, d: Int) {
        val f = prefs.favourites
        val i = f.indexOf(key)
        val j = i + d
        if (i < 0 || j < 0 || j >= f.size) return
        f.removeAt(i)
        f.add(j, key)
        prefs.favourites = f
        renderHome()
    }

    private fun rename(app: App) {
        val input = EditText(this).apply {
            setText(app.label)
            setSelection(text.length)
            isSingleLine = true
        }
        val wrap = FrameLayout(this).apply {
            setPadding(dp(24), dp(8), dp(24), 0)
            addView(input)
        }
        AlertDialog.Builder(this, DIALOG)
            .setTitle("Renomear")
            .setView(wrap)
            .setPositiveButton("Guardar") { _, _ ->
                val name = input.text.toString().trim()
                prefs.setName(app.key, if (name.isEmpty() || name == app.original) null else name)
                reload()
            }
            .setNeutralButton("Repor") { _, _ ->
                prefs.setName(app.key, null)
                reload()
            }
            .setNegativeButton("Cancelar", null)
            .show()
    }

    // ---------------------------------------------------------------- definições

    private fun showSettings() {
        val sizes = arrayOf("pequeno", "normal", "grande")
        val aligns = arrayOf("esquerda", "centro", "direita")
        val sosLabel = if (prefs.sosNumber.isBlank()) "—" else prefs.sosName.ifBlank { prefs.sosNumber }
        val items: List<Pair<String, () -> Unit>> = listOf(
            item("Modo sénior: ${yes(prefs.senior)}") {
                prefs.senior = !prefs.senior
                applyLook()
                refreshTexts()
                if (prefs.senior) toast("Modo sénior ligado: tudo maior e mais simples")
                showSettings()
            },
            item("Contacto de emergência: $sosLabel") { if (prefs.sosNumber.isBlank()) pickSos() else sosDialog() },
            item("O teu nome: ${prefs.userName.ifBlank { "—" }}") { askName {} },
            item("Ditado do dia: ${yes(prefs.showDitado)}") { prefs.showDitado = !prefs.showDitado; refreshTexts(); showSettings() },
            item("Preço do bitcoin: ${yes(prefs.showBtc)}") { prefs.showBtc = !prefs.showBtc; btcAt = 0L; refreshTexts(); showSettings() },
            item("Ícones Noctis: ${yes(prefs.themedIcons)}") {
                prefs.themedIcons = !prefs.themedIcons
                repo.clearIcons()
                reload()
                showSettings()
            },
            item("Dock: ${yes(prefs.showDock)}") { prefs.showDock = !prefs.showDock; renderHome(); showSettings() },
            item("Ícones no ecrã inicial: ${yes(prefs.showIcons)}") { prefs.showIcons = !prefs.showIcons; applyLook(); showSettings() },
            item("Ícones na lista de apps: ${yes(prefs.drawerIcons)}") { prefs.drawerIcons = !prefs.drawerIcons; applyLook(); showSettings() },
            item("Alinhamento: ${aligns[prefs.align]}") { prefs.align = (prefs.align + 1) % 3; applyLook(); showSettings() },
            item("Tamanho do texto: ${sizes[prefs.size]}") { prefs.size = (prefs.size + 1) % 3; applyLook(); showSettings() },
            item("Abrir sozinha com 1 resultado: ${yes(prefs.autoLaunch)}") { prefs.autoLaunch = !prefs.autoLaunch; showSettings() },
            item("Apps ocultas") { hiddenDialog() },
            item("Papel de parede Noctis") { applyNoctisWallpaper() },
            item("Escolher outro papel de parede") {
                open(Intent.createChooser(Intent(Intent.ACTION_SET_WALLPAPER), "Papel de parede"))
            },
            item("Bloquear com toque duplo: ${if (LockService.instance != null) "ativo" else "desligado"}") {
                toast("Ativa \"${getString(R.string.lock_label)}\"")
                open(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
            },
            item("Escolher ecrã inicial predefinido") { requestDefault() },
        )
        AlertDialog.Builder(this, DIALOG)
            .setTitle("Noctis")
            .setItems(items.map { it.first }.toTypedArray()) { _, which -> items[which].second() }
            .show()
    }

    private fun item(label: String, action: () -> Unit): Pair<String, () -> Unit> = label to action

    // ---------------------------------------------------------------- dock e papel de parede

    private val dockDefaults = listOf(Glyphs.PHONE, Glyphs.MESSAGES, Glyphs.BROWSER, Glyphs.CAMERA)

    private fun dockApp(i: Int): App? {
        prefs.dockSlot(i)?.let { k -> byKey[k]?.let { return it } }
        val pkg = repo.glyphs.entries.firstOrNull { it.value == dockDefaults[i] }?.key ?: return null
        return apps.firstOrNull { it.component.packageName == pkg }
    }

    private fun renderDock() {
        dock.removeAllViews()
        if (!prefs.showDock || prefs.senior || apps.isEmpty()) {
            dock.visibility = View.GONE
            return
        }
        dock.visibility = View.VISIBLE
        for (i in 0 until 4) {
            val app = dockApp(i)
            if (i > 0) {
                dock.addView(View(this).apply { setBackgroundColor(getColor(R.color.noctis_divider)) },
                    LinearLayout.LayoutParams(dp(1), dp(40)))
            }
            val icon = ImageView(this).apply {
                tag = app?.key
                contentDescription = app?.label ?: "Escolher app"
            }
            val cell = FrameLayout(this).apply {
                val bg = TypedValue()
                if (theme.resolveAttribute(android.R.attr.selectableItemBackgroundBorderless, bg, true)) {
                    setBackgroundResource(bg.resourceId)
                }
                setOnClickListener { v -> if (app != null) { haptic(v); launch(app, v) } else chooseDock(i) }
                setOnLongClickListener { chooseDock(i); true }
                addView(icon, FrameLayout.LayoutParams(dp(46), dp(46), Gravity.CENTER))
            }
            dock.addView(cell, LinearLayout.LayoutParams(0, MATCH, 1f))
            if (app == null) {
                icon.setImageResource(android.R.drawable.ic_input_add)
                icon.setColorFilter(getColor(R.color.noctis_text_secondary))
            } else {
                loadIcon(app, dp(46)) { d ->
                    if (icon.tag == app.key) icon.setImageDrawable(d.constantState?.newDrawable(resources)?.mutate() ?: d)
                }
            }
        }
    }

    private fun chooseDock(i: Int) {
        val list = apps.filter { it.key !in prefs.hidden }
        AlertDialog.Builder(this, DIALOG)
            .setTitle("App para a dock")
            .setItems(list.map { it.label }.toTypedArray()) { _, w ->
                prefs.setDockSlot(i, list[w].key)
                renderDock()
            }
            .setNeutralButton("Repor") { _, _ ->
                prefs.setDockSlot(i, null)
                renderDock()
            }
            .setNegativeButton("Cancelar", null)
            .show()
    }

    private fun askWallpaper(then: () -> Unit) {
        AlertDialog.Builder(this, DIALOG)
            .setTitle("Papel de parede Noctis")
            .setMessage("Usar o papel de parede do Noctis no ecrã inicial?")
            .setPositiveButton("Usar") { _, _ -> applyNoctisWallpaper() }
            .setNegativeButton("Manter o meu", null)
            .setOnDismissListener { then() }
            .show()
    }

    private fun applyNoctisWallpaper() {
        if (io.isShutdown) return
        io.execute {
            val ok = try {
                WallpaperManager.getInstance(this).setResource(R.drawable.noctis_wallpaper, WallpaperManager.FLAG_SYSTEM)
                true
            } catch (_: Exception) {
                false
            }
            main.post { toast(if (ok) "Papel de parede Noctis aplicado" else "Não foi possível mudar o papel de parede") }
        }
    }

    private fun sosDialog() {
        AlertDialog.Builder(this, DIALOG)
            .setTitle("Contacto de emergência")
            .setMessage("${prefs.sosName} · ${prefs.sosNumber}\nNo modo sénior aparece um botão verde para ligar num toque.")
            .setPositiveButton("Mudar") { _, _ -> pickSos() }
            .setNeutralButton("Remover") { _, _ ->
                prefs.sosName = ""
                prefs.sosNumber = ""
                renderHome()
            }
            .setNegativeButton("Fechar", null)
            .show()
    }

    private fun applyLook() {
        renderHome()
        adapter.notifyDataSetChanged()
    }

    private fun hiddenDialog() {
        val hid = apps.filter { it.key in prefs.hidden }
        if (hid.isEmpty()) {
            toast("Não há apps ocultas")
            return
        }
        val keep = BooleanArray(hid.size) { true }
        AlertDialog.Builder(this, DIALOG)
            .setTitle("Apps ocultas")
            .setMultiChoiceItems(hid.map { it.label }.toTypedArray(), keep) { _, i, checked -> keep[i] = checked }
            .setPositiveButton("Guardar") { _, _ ->
                val show = hid.filterIndexed { i, _ -> !keep[i] }.map { it.key }.toSet()
                prefs.hidden = prefs.hidden - show
                filter()
            }
            .setNegativeButton("Cancelar", null)
            .show()
    }

    private fun isDefaultLauncher(): Boolean {
        val i = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
        return packageManager.resolveActivity(i, PackageManager.MATCH_DEFAULT_ONLY)
            ?.activityInfo?.packageName == packageName
    }

    @Suppress("DEPRECATION")
    private fun requestDefault() {
        if (Build.VERSION.SDK_INT >= 29) {
            val rm = getSystemService(RoleManager::class.java)
            if (rm != null && rm.isRoleAvailable(RoleManager.ROLE_HOME) && !rm.isRoleHeld(RoleManager.ROLE_HOME)) {
                try {
                    startActivityForResult(rm.createRequestRoleIntent(RoleManager.ROLE_HOME), 7)
                    return
                } catch (_: Exception) {
                }
            }
        }
        open(Intent(Settings.ACTION_HOME_SETTINGS))
    }

    // ---------------------------------------------------------------- gestos do sistema

    @SuppressLint("WrongConstant")
    private fun expandNotifications() {
        try {
            val sb = getSystemService("statusbar")
            Class.forName("android.app.StatusBarManager").getMethod("expandNotificationsPanel").invoke(sb)
        } catch (_: Throwable) {
        }
    }

    private fun lockScreen() {
        if (prefs.senior) return
        if (LockService.lock()) return
        if (prefs.lockHintShown) return
        prefs.lockHintShown = true
        if (Build.VERSION.SDK_INT < 28) {
            toast("Bloquear com toque duplo precisa de Android 9 ou mais recente")
        } else {
            toast("Para bloquear com toque duplo: toque longo no ecrã → Bloquear com toque duplo")
        }
    }

    // ---------------------------------------------------------------- utilitários

    private fun row(sizeSp: Float): TextView = TextView(this).apply {
        setTextColor(0xFFF2F4F7.toInt())
        setTextSize(TypedValue.COMPLEX_UNIT_SP, sizeSp)
        typeface = Typeface.create("sans-serif-light", Typeface.NORMAL)
        isSingleLine = true
        ellipsize = TextUtils.TruncateAt.END
        compoundDrawablePadding = dp(16)
        gravity = Gravity.CENTER_VERTICAL
    }

    private fun bindIcon(tv: TextView, app: App, show: Boolean = prefs.showIcons || prefs.senior, sizeDp: Int = if (prefs.senior) 44 else 30) {
        tv.tag = app.key
        if (!show) {
            tv.setCompoundDrawablesRelative(null, null, null, null)
            return
        }
        val size = dp(sizeDp)
        val cached = repo.cachedIcon(app.key)
        if (cached != null) {
            setIcon(tv, cached, size)
            return
        }
        setIcon(tv, ColorDrawable(Color.TRANSPARENT), size)
        loadIcon(app, size) { d -> if (tv.tag == app.key) setIcon(tv, d, size) }
    }

    private fun loadIcon(app: App, size: Int, done: (Drawable) -> Unit) {
        repo.cachedIcon(app.key)?.let { return done(it) }
        if (io.isShutdown) return
        io.execute {
            val d = repo.icon(app)
            main.post { done(d) }
        }
    }

    private fun setIcon(tv: TextView, d: Drawable, size: Int) {
        d.setBounds(0, 0, size, size)
        tv.setCompoundDrawablesRelative(d, null, null, null)
    }

    private fun open(intent: Intent) {
        try {
            startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        } catch (_: ActivityNotFoundException) {
            toast("Nenhuma app para isto")
        } catch (_: SecurityException) {
            toast("Sem permissão para abrir")
        }
    }

    private fun imm() = getSystemService(InputMethodManager::class.java)

    private var keyboardPending = false

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus && keyboardPending && drawerOpen) main.postDelayed({ showKeyboard() }, 120)
    }

    private fun showKeyboard() {
        // Sem foco na janela o Android ignora o pedido: tenta outra vez quando o foco chegar.
        keyboardPending = !hasWindowFocus()
        if (keyboardPending) return
        search.requestFocus()
        if (Build.VERSION.SDK_INT >= 30) window.insetsController?.show(WindowInsets.Type.ime())
        imm().showSoftInput(search, InputMethodManager.SHOW_IMPLICIT)
    }

    private fun hideKeyboard() {
        imm().hideSoftInputFromWindow(search.windowToken, 0)
    }

    private fun alignGravity() = when (prefs.align) {
        1 -> Gravity.CENTER_HORIZONTAL
        2 -> Gravity.END
        else -> Gravity.START
    }

    private fun scale() = if (prefs.senior) 1.4f else when (prefs.size) {
        0 -> 0.85f
        2 -> 1.2f
        else -> 1f
    }

    private fun yes(b: Boolean) = if (b) "sim" else "não"
    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()
    private fun toast(s: String) = Toast.makeText(this, s, Toast.LENGTH_SHORT).show()

    companion object {
        private const val MATCH = ViewGroup.LayoutParams.MATCH_PARENT
        private const val WRAP = ViewGroup.LayoutParams.WRAP_CONTENT
        private const val SHADOW = 0x66000000
        private const val REQ_CONTACT = 9
        private const val ACTION_WALLPAPER = "io.github.ruipereira1.noctis.action.WALLPAPER"
        private const val REQ_CALL = 10
        private val ACCENT = Color.rgb(0xF2, 0xA3, 0x5B)
        private val DIALOG = android.R.style.Theme_DeviceDefault_Dialog_Alert
    }
}
