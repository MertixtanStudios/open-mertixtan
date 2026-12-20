package com.mertixtan.asistan

import android.app.Activity
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.view.View
import android.view.WindowInsets
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.TextView

object Renk {
    val ARKA = Color.parseColor("#02050b")
    val PANEL = Color.parseColor("#0b1220")
    val VURGU = Color.parseColor("#2f8bff")
    val YAZI = Color.parseColor("#e6f0ff")
    val SOLUK = Color.parseColor("#95a9c4")
    val HATA = Color.parseColor("#ff8a8a")
}

fun Activity.dp(v: Int): Int = (v * resources.displayMetrics.density).toInt()

fun Activity.yuvarlak(renk: Int, yaricap: Int = 14, cizgi: Int = 0): GradientDrawable = GradientDrawable().apply {
    setColor(renk)
    cornerRadius = dp(yaricap).toFloat()
    if (cizgi != 0) setStroke(dp(1), cizgi)
}

fun Activity.metin(t: String, boyut: Float = 15f, renk: Int = Renk.YAZI, kalin: Boolean = false): TextView = TextView(this).apply {
    text = t
    textSize = boyut
    setTextColor(renk)
    if (kalin) typeface = Typeface.DEFAULT_BOLD
}

fun Activity.dugme(t: String, vurgulu: Boolean = false, tikla: () -> Unit): Button = Button(this).apply {
    text = t
    isAllCaps = false
    textSize = 14f
    setTextColor(if (vurgulu) Color.WHITE else Renk.YAZI)
    background = yuvarlak(if (vurgulu) Renk.VURGU else Renk.PANEL, 12, Renk.VURGU)
    minHeight = 0
    minimumHeight = dp(44)
    setPadding(dp(14), dp(8), dp(14), dp(8))
    setOnClickListener { tikla() }
}

fun Activity.girdi(ipucu: String, deger: String, sifre: Boolean = false): EditText = EditText(this).apply {
    hint = ipucu
    setText(deger)
    setHintTextColor(Renk.SOLUK)
    setTextColor(Renk.YAZI)
    textSize = 15f
    isSingleLine = true
    background = yuvarlak(Renk.PANEL, 12, Color.parseColor("#1c3358"))
    setPadding(dp(14), dp(10), dp(14), dp(10))
    if (sifre) inputType = android.text.InputType.TYPE_CLASS_TEXT or android.text.InputType.TYPE_TEXT_VARIATION_PASSWORD
}

/** Android 15'te uygulama ekranin kenarina kadar cizilir: durum cubugu, klavye ve gezinme cubugu icin bosluk birak. */
fun View.kenarBoslugu() {
    setOnApplyWindowInsetsListener { v, ins ->
        val l: Int; val t: Int; val r: Int; val b: Int
        if (Build.VERSION.SDK_INT >= 30) {
            val i = ins.getInsets(WindowInsets.Type.systemBars() or WindowInsets.Type.ime())
            l = i.left; t = i.top; r = i.right; b = i.bottom
        } else {
            @Suppress("DEPRECATION") run {
                l = ins.systemWindowInsetLeft; t = ins.systemWindowInsetTop
                r = ins.systemWindowInsetRight; b = ins.systemWindowInsetBottom
            }
        }
        v.setPadding(l, t, r, b)
        ins
    }
}

fun Activity.dikey(): LinearLayout = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
