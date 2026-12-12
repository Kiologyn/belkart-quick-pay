package com.kiologyn.quickpay

import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.util.TypedValue
import android.view.View
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView

/** Настройки: служба нажатия на карту и угол экрана блокировки. */
class SettingsActivity : Activity() {
    private lateinit var serviceStatus: TextView
    private lateinit var cornerStatus: TextView
    private lateinit var cornerButtons: View

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val pad = dp(20)
        val column = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(pad, pad, pad, pad)
        }

        column.addView(header("Нажатие на карту"))
        serviceStatus = text("")
        column.addView(serviceStatus)
        column.addView(button("Открыть специальные возможности") {
            startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
        })

        column.addView(header("Экран блокировки"))
        cornerStatus = text("")
        column.addView(cornerStatus)
        cornerButtons = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            addView(button("Слева") { setCorner("left") }, weight())
            addView(button("Справа") { setCorner("right") }, weight())
            addView(button("Убрать") { setCorner(null) }, weight())
        }
        column.addView(cornerButtons)

        column.addView(header("Xiaomi"))
        column.addView(
            text(
                "Чтобы ярлык возвращался после перезагрузки, включите приложению " +
                    "«Автозапуск» в его настройках.",
            ),
        )
        column.addView(button("Настройки приложения") {
            startActivity(
                Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS)
                    .setData(Uri.fromParts("package", packageName, null)),
            )
        })

        column.addView(header("Проверка"))
        column.addView(button("Оплатить картой") {
            startActivity(Intent(this, PayActivity::class.java))
        })

        setContentView(ScrollView(this).apply { addView(column) })
    }

    override fun onResume() {
        super.onResume()
        LockScreenShortcut.sync(this, restore = false)
        refresh()
    }

    private fun setCorner(corner: String?) {
        LockScreenShortcut.setCorner(this, corner)
        refresh()
    }

    private fun refresh() {
        serviceStatus.text = if (CardClickService.isEnabled(this)) {
            "Включено: после ярлыка «Оплата» карта нажимается сама, остаётся приложить палец."
        } else {
            "Выключено. Включите «${getString(R.string.service_label)}» в специальных " +
                "возможностях (раздел «Скачанные приложения»), иначе на карту придётся " +
                "нажимать самому."
        }
        val canWrite = LockScreenShortcut.canWrite(this)
        cornerButtons.visibility = if (canWrite) View.VISIBLE else View.GONE
        cornerStatus.text = when {
            !LockScreenShortcut.supported(this) -> "На этом телефоне нет ярлыков экрана блокировки HyperOS."
            !canWrite ->
                "Нужно разрешение, которое выдаётся только с компьютера:\n" +
                    "adb shell pm grant $packageName android.permission.WRITE_SECURE_SETTINGS"
            else -> when (LockScreenShortcut.corner(this)) {
                "left" -> "Ярлык стоит в левом нижнем углу."
                "right" -> "Ярлык стоит в правом нижнем углу."
                else -> "Ярлыка на экране блокировки нет."
            }
        }
    }

    private fun dp(value: Int) = TypedValue.applyDimension(
        TypedValue.COMPLEX_UNIT_DIP, value.toFloat(), resources.displayMetrics,
    ).toInt()

    private fun weight() = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)

    private fun header(value: String) = TextView(this).apply {
        text = value
        setTextSize(TypedValue.COMPLEX_UNIT_SP, 20f)
        setPadding(0, dp(20), 0, dp(6))
    }

    private fun text(value: String) = TextView(this).apply {
        text = value
        setTextSize(TypedValue.COMPLEX_UNIT_SP, 15f)
        setTextIsSelectable(true)
        setPadding(0, 0, 0, dp(8))
    }

    private fun button(label: String, onClick: () -> Unit) = Button(this).apply {
        text = label
        isAllCaps = false
        setOnClickListener { onClick() }
    }
}
