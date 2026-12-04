# 8054 — Projection, Bluetooth, audio routing and card UI (2.46)

Status: SOURCE_ONLY pending CI. No projector operations or installation. Original MainSettings and section ordering retained. APK245 and older kits remain unchanged. No factory calibration, reset, critical service or partition changes.

## Owner issues and implementation

| Issue | Owning implementation | Change and original contract | Verification boundary |
|---|---|---|---|
| Settings shadow | NativeCardTheme.prepareLeanbackPaneHost / panel / RoundedSurface.getOutline | Native elevation from Android DeviceDefault dialog theme (16dp fallback), rounded outline with nonzero opacity; only the outer Leanback host casts a shadow. Nested frame elevation remains zero; 24dp insets and clipping retained. No bitmap/software blur. | UI tests check outline opacity, positive elevation, nested navigation/clipping. Actual GPU shadow appearance needs owner comparison; this is not a screenshot of PackageInstaller. |
| Missing boot keystone | OemAdditionalProjectionPreferences.boot | Original private KeystoneSettingsSecondaryController.setPowerOnAutoKeystone(boolean), property persist.rjpj.autokeystone.poweron, OEM default0. Order199 before movement200. Only changes the future boot option; no immediate correction/reset or reboot. | Exact method body checked; production reflection adapter OFF→ON→OFF, stale state/refusal/reentry tests. Physical action at next boot not tested. |
| Accurate focusing | OemAdditionalProjectionPreferences.accurate | Original FocusSettingsSecondaryController.setAccurateFocus(boolean). Inverted persist.rjpj.tof.autofocus: Accurate ON→0, OFF→1; OEM default1. System RuiAutoFocus4 prerequisite retained. OEM tip explicitly warns of longer focusing. RuiAutoFocus.AiTools/VAF2S selects fast TOF focusing when property1; property0 skips this fast branch. | Inversion/callback/readback tests and exact stock ABI; no claim of universally better sharpness. Other autofocus flags and sensor calibration are unchanged. |
| ARC/eARC discrepancy | ProjectorExtras.installArc, NativeEarcPreference, EarcState | Both controls now in Sound, absent from Sources. ARC retained as before. Independent eARC is sound_earc: Auto0, Off1, not a live-link indicator. Full original EarcFragment order: MtkTvCecAnBase.setEarcEnable → CompatibleApis.setHdmiCecControlEnabled(true) for Auto → save sound_earc. Explicit confirmation if enabling would turn CEC on. Disable eARC does not disable CEC or ARC. | Service state read through CompatibleApis (not only Global CEC flag). Mock order, stale dialog, cancellation, driver refusal, partial failure and actual readback tests. Provider state does not prove a negotiated eARC link. ARC consumer remains unresolved, see below. |
| Nearby Bluetooth | NativeBluetoothDiscovery + NativeBluetoothPage | Category below paired devices. Reuses exact stock BluetoothDevicePairer (HID/A2DP criteria/scanner, bond/PIN/connector), with auto-selection disabled only on this pairer instance. Click starts original pairing/connection sequence. Existing paired rows and stock device editor remain. One Add row restarts inline scan, original Activity fallback retained. No hardcoded device names. | Mock found/lost/dedup/bonding/stale target/cleanup/in-flight pairing tests plus exact ABI. Active Bluetooth and SCAN/CONNECT permissions checked before start: merely opening the page never enables a disabled adapter. OEM AutoPair/reconnect services unchanged. Actual discovered models and connection/PIN need owner testing. |
| Picture mode return distorts rows | NativePictureTransitions via NativeOverlayWindow lifecycle callbacks | Replace stock FadeAndShortSlide only for picture page and exact PictureModeFragment with a 190ms platform Slide targeting the whole fragment root. Root is a transition group. Shared-element transforms cleared; no ChangeBounds or scale animation. Picture entries, provider writes, callback and back stack retained. | Real fragment navigation + profile callback + back-stack test, whole-root target tests, unrelated pages unchanged. Perceived motion on hardware remains untested. |

## ARC and eARC: what is known

The existing ARC control stores `hdmi_arc_control_enabled`. Its native consumer has **not** been established in the inspected exact Settings/TvServices code. A saved1 is not proof of an active ARC return channel. This control is preserved, rather than silently removed or disabled, as requested by the owner. Its backend was not replaced by a guessed MediaTek setter.

The Chinese eARC entry uses a different, proven key and complete callback. `sound_earc=1` means eARC Off even when the ARC flag is1; this alone is not a contradiction. `sound_earc=0` means Auto, not “audio currently uses eARC”. Exact HDMI audio port, receiver link/codec and supported capabilities require a connected receiver and owner observation; the application does not fabricate them.

Enabling eARC may enable HDMI-CEC as in stock. The confirmation states this. A failed native/provider step can leave a partial change: no automatic replay is attempted. UI rereads saved state and reports unconfirmed change. Manual restoration: note original eARC and CEC states, restore eARC in Sound (or original EarcFragment), then restore CEC separately in its original screen, recheck actual audio. Stored state and native link state can diverge on a driver failure; the UI does not claim full hardware rollback.

## Bluetooth lifecycle

Search is limited to the supported device types selected by the stock engine, not a promise to list every BLE advertisement. Bonded devices remain in the original category and use the original connected-state/controller implementation. A nearby row means discovery, not connection. BOND_BONDING rows cannot start a second request. Existing rows are reused by address to avoid focus jumps. Leaving an idle page disposes only its scan; an in-flight pairing survives a system PIN dialog, then disposes on completion or a bounded60s timeout. OEM AutoPair, BluetoothReconnectService, BluetoothDevicesService, HID reconnect and boot receivers are untouched. Original Manifest already contains BLUETOOTH_SCAN, CONNECT, ADVERTISE and PRIVILEGED; no new permissions/appops are granted.

## Verification and release

Pending: bundled AndroidX/JVM suite, source-safety Windows/Linux, OEM regressions, exact8054 compile/build/signature/Manifest/original-DEX comparison. Test-only controller fixtures must not enter production DEX. Hardware status remains BUILT_UNTESTED only after successful CI; no claim of device verification.

## Owner acceptance (manual, after owner installs)

1. Compare rounded shadow on main Settings, nested page and a picker. Check that left edge and moving content stay within card.
2. Projection: record boot-keystone value, toggle once and back. Do not reboot merely for UI testing. Compare Accurate focusing only when convenient; record TOF selection and return it, without changing geometry/calibration.
3. Sound: verify separate ARC/eARC rows and absence in Sources. With no receiver, test only saved-state/UI behavior; do not infer a live link. With a receiver, note original eARC/CEC and audio, test Auto/Off and restore both explicitly.
4. Bluetooth: adapter OFF must stay OFF upon page open. With adapter ON, discover an expendable accessory, pair using the real PIN dialog, check connected state in paired category and original device management. Do not unpair the owner's remote for this test.
5. Picture: open profiles, select one, observe whole-page horizontal return and saved profile; restore initial profile. Other picture controls and existing User-context protections are unchanged.

No automatic install, ADB diagnosis, hardware toggles, service restart or merge is part of this source/CI release.
