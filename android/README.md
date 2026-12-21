## Android compatibility

This fork uses the phone's Bluetooth stack directly. The app recognizes Android 17 and newer, Android 16 on OnePlus, Oppo and Realme phones, and Android 16 Pixel builds whose IDs begin with `CP1A`.

The Xposed module and its Bluetooth workaround have been removed. Phones that relied on the workaround may still play audio but fail to connect to LibrePods. This build omits Apple device impersonation, custom transparency adjustments, Loud Sound Reduction controls and hearing aid setup.

## Installation

Download the FOSS release APK from [this fork's releases](https://github.com/sparklinglemon/librepods/releases). Pair your AirPods in Android Bluetooth settings and grant LibrePods Nearby devices access.

## Screenshots

|                                                                                 |                                            |                                                                      |
| ------------------------------------------------------------------------------- | ------------------------------------------ | -------------------------------------------------------------------- |
| ![Settings 1](./imgs/settings-1.png)                                            | ![Settings 2](./imgs/settings-2.png)       | ![Head Tracking and Gestures](./imgs/head-tracking-and-gestures.png) |
| ![Long Press Configuration](./imgs/long-press.png)                              | ![Customizations 1](./imgs/customizations-1.png)                                | ![accessibility](./imgs/accessibility.png) |
| | ![Battery Notification and QS Tile for NC Mode](./imgs/notification-and-qs.png) | ![Widget](./imgs/widget.png)               |


here's a very unprofessional demo video

https://github.com/user-attachments/assets/43911243-0576-4093-8c55-89c1db5ea533

### Troubleshooting

If the app cannot connect, check that Android shows the AirPods as connected to this phone and that LibrePods has Nearby devices permission. Allow notifications if you want connection prompts.

### A few notes

- Due to recent AirPods' firmware upgrades, you must enable `Off listening mode` to switch to `Off`. This is because in this mode, loud sounds are not reduced.

- When renaming your AirPods through the app, you'll need to re-pair them with your phone for the name change to take effect. This is a limitation of how Bluetooth device naming works on Android.
