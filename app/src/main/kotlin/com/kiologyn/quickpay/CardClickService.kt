package com.kiologyn.quickpay

import android.accessibilityservice.AccessibilityService
import android.content.ComponentName
import android.content.Context
import android.graphics.Rect
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.provider.Settings
import android.util.Log
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo

/**
 * Нажимает на карту в Belkart Pay, когда его открыл ярлык «Оплата».
 *
 * Работает только [WINDOW_MS] после нажатия на ярлык (время на разблокировку
 * телефона и запуск Belkart Pay) и только с окнами Belkart Pay (packageNames
 * в res/xml/card_click_service.xml). Нажимает один раз; отпечаток в запросе
 * Belkart Pay подтверждает пользователь.
 */
class CardClickService : AccessibilityService() {
    private val handler = Handler(Looper.getMainLooper())
    private var lastTabClick = 0L

    /** С какого момента окно Belkart Pay с картами на экране без перерыва. */
    private var cardsSince = 0L

    private val poll = object : Runnable {
        override fun run() {
            if (!pending()) return
            tryClick()
            handler.postDelayed(this, POLL_MS)
        }
    }

    override fun onServiceConnected() {
        instance = this
        if (pending()) startPolling()
    }

    override fun onDestroy() {
        if (instance === this) instance = null
        handler.removeCallbacks(poll)
        super.onDestroy()
    }

    override fun onInterrupt() = Unit

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (!pending() || event?.packageName != Belkart.PACKAGE) return
        tryClick()
    }

    private fun startPolling() {
        handler.removeCallbacks(poll)
        handler.post(poll)
    }

    private fun tryClick() {
        val root = rootInActiveWindow
        if (root == null || root.packageName != Belkart.PACKAGE) {
            cardsSince = 0L
            return
        }
        val card = root.findAccessibilityNodeInfosByViewId(Belkart.CARD_ID)
            .filter { it.isVisibleToUser && it.isClickable }
            // В карусели видны края соседних карт: нужна та, что в центре.
            .maxByOrNull { node -> Rect().also(node::getBoundsInScreen).width() }
        if (card != null) {
            // Пока Belkart Pay выходит на передний план, его запрос отпечатка
            // закрывается сразу после показа, и приложение просит PIN.
            val now = SystemClock.elapsedRealtime()
            if (cardsSince == 0L) cardsSince = now
            if (now - cardsSince < SETTLE_MS) return
            val clicked = card.performAction(AccessibilityNodeInfo.ACTION_CLICK)
            Log.d(LOG, "card click: $clicked")
            if (clicked) {
                cardsSince = 0L
                requestedAt = 0L
                handler.removeCallbacks(poll)
            }
            return
        }
        cardsSince = 0L
        // Belkart Pay открылся не на «Картах» (например, на «Настройках»).
        val now = SystemClock.elapsedRealtime()
        if (now - lastTabClick < TAB_RETRY_MS) return
        root.findAccessibilityNodeInfosByViewId(Belkart.CARDS_TAB_ID).firstOrNull()?.let {
            lastTabClick = now
            it.performAction(AccessibilityNodeInfo.ACTION_CLICK)
        }
    }

    companion object {
        private const val LOG = "QuickPay"
        private const val WINDOW_MS = 20_000L
        private const val POLL_MS = 250L
        private const val TAB_RETRY_MS = 1_500L
        private const val SETTLE_MS = 700L

        @Volatile private var requestedAt = 0L
        @Volatile private var instance: CardClickService? = null

        private fun pending() =
            requestedAt != 0L && SystemClock.elapsedRealtime() - requestedAt < WINDOW_MS

        /** Нажать на карту, как только Belkart Pay покажет «Мои карты». */
        fun request() {
            Log.d(LOG, "request, service running: ${instance != null}")
            requestedAt = SystemClock.elapsedRealtime()
            instance?.cardsSince = 0L
            instance?.let { service -> service.handler.post { service.startPolling() } }
        }

        fun isEnabled(context: Context): Boolean {
            val me = ComponentName(context, CardClickService::class.java)
            val enabled = Settings.Secure.getString(
                context.contentResolver,
                Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES,
            ) ?: return false
            return enabled.split(':').any { ComponentName.unflattenFromString(it) == me }
        }
    }
}
