# Belkart Quick Pay

A one-tap shortcut to pay with Belkart Pay on Android. Tap it (on the home screen or in a corner of
the HyperOS lock screen), and Belkart Pay opens and taps your card by itself, so its fingerprint
prompt is already waiting. Touch the sensor, and the card is ready to hold to the terminal.

It doesn't bypass anything: Belkart Pay still asks for your fingerprint, exactly as when you tap the
card yourself. The shortcut only saves you finding the app and tapping the card.

Not affiliated with Belkart or the Belkart Pay app.

## Install

Build the APK (or take it from a release) and install it on the phone. Then:

1. **Turn on the card tap.** Settings → Accessibility → Downloaded apps → "Оплата: нажатие на карту".
   Without it, Belkart Pay still opens, but you tap the card yourself.
2. **Lock screen corner (Xiaomi / HyperOS).** The lock screen editor only offers Xiaomi's own list, so
   the shortcut needs a permission that only a computer can grant:

   ```
   adb shell pm grant com.kiologyn.quickpay android.permission.WRITE_SECURE_SETTINGS
   ```

   Then long-press the "Оплата" icon → "Оплата: настройки" and pick the left or right corner.
3. **Autostart (Xiaomi).** HyperOS clears unknown lock screen shortcuts at every boot. Turn on
   Autostart in the app's system settings so the app can put its shortcut back.

## What it does

- **One tap to the fingerprint prompt.** Opens Belkart Pay and taps the card in the middle of the "My
  cards" carousel (the default card comes first). If Belkart Pay was left on another tab, it switches to
  "Cards" first.
- **Lock screen corner.** Puts its icon in the left or right corner of the HyperOS lock screen and
  restores it after a reboot.
- **Looks only at Belkart Pay, only briefly.** The accessibility service reads Belkart Pay's windows and
  nothing else, and only for 20 seconds after you tap the shortcut.

## Requirements

- Android 10 or newer.
- Belkart Pay (tested with 00.01.12). A Belkart Pay update that renames its screens can break the tap.
- The lock screen corner needs Xiaomi HyperOS (MIUI) and adb once.
