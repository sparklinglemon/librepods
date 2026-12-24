# Connection feedback on Android

Open **App Settings → Connection feedback**. System notification is the default on a fresh install. Upgrades and old backups retain Popups unless every saved device had both windows disabled, in which case feedback starts Off. Selecting Popups restores each device’s individual switches. The overlay permission link appears only in this mode when needed.

| Mode | On a new media audio connection | On lid opening, ear insertion or handoff |
| --- | --- | --- |
| System notification | One dismissible connection alert | No custom window |
| Live Update (Android 16+) | Request a promoted battery monitor until disconnect or Unpin | No custom window |
| Popups | Existing per-device behavior | Existing island and proximity card settings |
| Off | No confirmation | No custom window |

Nearby tap-to-connect requests, the foreground service, device status, listening controls and errors remain independent. Closing either popup preference does not revoke OS permissions. You can revoke “Display over other apps” in Android settings when testing System notification or Off.

## Implementation

The service listens for live A2DP profile transitions for recognized Apple devices. Reading the device list on startup never generates a confirmation. Each device can alert once until disconnect. A new alert replaces the previous one. Disconnecting its owner, stopping the service, disabling Bluetooth or changing feedback mode cancels it.

The Connection alerts channel requests high importance, no vibration and no sound by default. Android decides how prominently to display the notification. The standard alert’s 15-second dismissal timeout extends with accessibility settings. The title uses the device name with an AirPods fallback. Battery readings must be valid and at most one minute old. The brief alert uses one snapshot. Live Update refreshes as readings arrive and suggests the lower earbud percentage for the status bar. A dismissed monitor stays off until the next connection. The private lock-screen version says “Headphones connected”. Tap the notification to open LibrePods.

## ColorOS 17 validation

[Android’s Live Updates guidance](https://developer.android.com/develop/ui/views/notifications/live-update) recommends a standard notification for a completed event. System notification follows this guidance. The separate, opt-in Live Update mode requests promotion for active battery monitoring. Android may keep this as an ordinary ongoing notification. [OPPO’s ColorOS 17 overview](https://www.oppo.com/en/coloros17/) does not guarantee a Live Alert for this notification. The following checks require hardware.

1. Record phone, firmware, region, notification settings and any Live Alerts switch for LibrePods. Turn off overlay access and allow notifications.
2. Select Live Update, open the native Live Update settings link and allow promotion if available. With another app open, connect the paired AirPods for media. Record whether Android shows a capsule, banner, shade entry or nothing. Inspect the ongoing battery status and note any duplicate Bluetooth system notification. Try Unpin and confirm the next battery change does not bring the alert back. Repeat with Live Alerts disabled and compare with System notification. Compare with stock Android and a known working Live Update such as active navigation.
3. With TalkBack or Switch Access, confirm there is no custom window, dimming, focus loss or touch interception. Check large text, extended timeout, lock screen privacy, tap to open and swipe to dismiss.
4. Try the lid alone, ear insertion, one bud, ear detection off, a failed takeover and restarting LibrePods while connected. Confirm no extra connection alerts. Disconnect during the timeout, reconnect and verify one fresh notification.
5. Block the notification channel and then the app’s notifications. Check the settings link, Do Not Disturb and the absence of popup fallback. Switch modes while each window is open. Confirm Off suppresses both and Popups still respects each switch.

## Device list regression check

With paired AirPods and Bluetooth on, open LibrePods from a cold start several times. Leave the screen untouched until the service binds. Saved devices should appear without opening Settings. With a connected pair, check automatic navigation, then go Back and confirm the list is populated. Repeat after onboarding and after restarting the service with the list open.
