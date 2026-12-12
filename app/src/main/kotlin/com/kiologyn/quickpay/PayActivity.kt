package com.kiologyn.quickpay

import android.app.Activity
import android.app.KeyguardManager
import android.content.Intent
import android.os.Bundle
import android.widget.Toast

/**
 * Ярлык «Оплата»: открывает Belkart Pay и просит [CardClickService] нажать
 * на карту. Belkart Pay включает оплату только после нажатия на карту и
 * отпечатка в своём запросе, поэтому сам ярлык ничего не обходит: он лишь
 * избавляет от поиска приложения и нажатия на карту.
 */
class PayActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val launch = packageManager.getLaunchIntentForPackage(Belkart.PACKAGE)
        if (launch == null) {
            Toast.makeText(this, R.string.no_belkart, Toast.LENGTH_LONG).show()
            finish()
            return
        }
        val keyguard = getSystemService(KeyguardManager::class.java)
        if (keyguard?.isKeyguardLocked != true) {
            open(launch)
            return
        }
        // С экрана блокировки HyperOS открывает ярлык поверх него
        // (showWhenLocked); Belkart Pay так не умеет, поэтому сначала
        // разблокировка: отпечаток или код телефона.
        keyguard.requestDismissKeyguard(
            this,
            object : KeyguardManager.KeyguardDismissCallback() {
                override fun onDismissSucceeded() = open(launch)
                override fun onDismissCancelled() = finish()
                override fun onDismissError() = finish()
            },
        )
    }

    private fun open(launch: Intent) {
        if (!CardClickService.isEnabled(this)) {
            // Без службы приложение всё равно откроется, но на карту придётся нажать самому.
            Toast.makeText(this, R.string.enable_service, Toast.LENGTH_LONG).show()
            startActivity(Intent(this, SettingsActivity::class.java))
        } else {
            CardClickService.request()
        }
        startActivity(launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        finish()
        overridePendingTransition(0, 0)
    }
}

/** Что известно о Belkart Pay 00.01.12: пакет и id элементов главного экрана. */
object Belkart {
    const val PACKAGE = "com.belkartpay.belkartpay"

    /** Картинка карты в списке «Мои карты»; нажатие вызывает запрос отпечатка. */
    const val CARD_ID = "$PACKAGE:id/cardBackground"

    /** Вкладка «Карты» в нижнем меню. */
    const val CARDS_TAB_ID = "$PACKAGE:id/homeFragment"
}
