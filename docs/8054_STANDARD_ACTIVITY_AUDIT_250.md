# Exact 8054: panel and Activity migration, 2.50

## Before implementation

Baseline: 2.49 / source 22b45d7, documentation HEAD 2fbb975. Original APK
SHA-256 f8e0c6fe0f46e7eb8db651c31d85ef8b32a769b37e4dd0f96ed19a64725d74ee.
The original **binary Manifest in that APK** is the authority; the decoded
228 Manifest is an old modified one and must not be used as STOCK.

`tools/audit_8054_entrypoints.py` compares all component attributes and filters,
including permission/exported/launchMode/taskAffinity, and records method-local
class references, Intent calls and extras. String-only leads are explicitly
separate from invocation instructions. A class reference and an Intent call in
the same method are a co-occurrence lead, not an automatic data-flow proof that
this exact class is the call target. The migrated entry methods are inspected
separately and their original instructions are retained by the round-trip gate. Locally retained evidence:
`TVSettings-8054-document-review/standard-250/entrypoints-before.json` (outside Git).
Caller coverage includes original Settings, TvServices, KuSourceRJ, trdservice,
RuiAutoFocus and keystone decompilations. Unknown third-party APK callers and
current PackageManager enabled/default state are outside this static proof.

STOCK has 120 Activity/alias entries. The old MOD adds 14 real section Activities
and a launcher alias. Do not remove any original Activity as supposedly unused.

## Decisions

| Section | Real Activity after migration | Preserved special contract |
|---|---|---|
| Main / System / Bluetooth | `com.android.tv.settings.MainSettings` | Startup verification; Bluetooth has no generic STOCK Activity, only AccessoriesFragment |
| Network | `com.android.tv.settings.connectivity.NetworkActivity` | OEM network alias and original fragment |
| Picture | `com.android.tv.settings.partnercustomizer.picture.PictureActivity` | `hot_key=picture_mode/picture_format` keep original pickers |
| Sound / EQ | `com.android.tv.settings.device.sound.SoundActivity` | sound_style, sound_speaker_status hotkeys and static status reset |
| Inputs | `com.android.tv.settings.system.InputsActivity` | Original Activity hosts native Sources |
| HDMI-CEC | `com.android.tv.settings.partnercustomizer.inputs.InputsActivity` | Remains private; old explicit MOD alias retained |
| Power | `com.android.tv.settings.partnercustomizer.power.PowerActivity` | Receiver/lifecycle and nonempty original extras retained |
| Apps / details | Original AppsActivity / AppManagementActivity | package URI, app extras, special-access permissions unchanged |
| Screensaver | `com.android.tv.settings.device.display.daydream.DaydreamActivity` | OEM Dream behavior unchanged |
| Accounts / Keyboard | Original AccountsActivity / KeyboardActivity | BasicMode extra routes unchanged |
| Projection | `com.android.tv.settings.projector.ProjectionActivity` | Unique functional name; native section, no KuSettings hop |

Original component names and explicit OEM callers remain valid. Previous MOD
Activity names become filterless compatibility aliases, not launch-and-forward
Activities. The old `.mod.SettingsLauncher` is retained only for old shortcuts;
the actual launcher filter belongs to original MainSettings. No duplicate root.

STOCK `SOUND_SETTINGS` opens uicustom.MainActivity: move this standard action to
original SoundActivity. `DATE_SETTINGS` exists on **both** TimerActivity and
DateTimeActivity: remove only the Timer filter action, retain DateTime and all
explicit timer/editor extras. Add missing SETTINGS/WIFI_SETTINGS/BLUETOOTH_SETTINGS
to the audited original targets. All other STOCK actions/data/categories and
special permissions remain, including both original APPLICATION_SETTINGS targets.
The complete machine action table is regenerated from actual APKs in CI.

BluetoothAccessoryActivity is a per-device editor requiring device extras;
AddAccessoryActivity is pairing. Neither is repurposed as the main BT screen.
The default provider maps only audited default root fragments. Hotkey-specific
fragments and nonempty Power extras bypass this mapping. Arbitrary incoming
fragment names are never accepted.

Remote: a directly opened section uses KEYCODE_SETTINGS to return to original MainSettings;
KEYCODE_TV_INPUT opens original system.InputsActivity. The ordinary MainSettings
root leaves both keys to its original superclass/system handler. Original FloatMenuService
special menu/secondary-controller requests remain untouched; they include OEM
geometry/focus lifecycle and must not be mechanically renamed. No framework
button remapping or service removal is performed in this change.

## Panel and performance constraints

One shared panel constant `0xBF000000`; existing palette.surface continues to
define row/control/focus colors. Only the outer panel draws the translucent fill;
fragment roots and inactive Activity content remain transparent/hidden. Dialogs
must not draw the same alpha color on window AND content. No Blur, RenderEffect,
software rendering, new offscreen layer or hardware-acceleration disable.
Existing dimensions/radii, shadow elevation/shape and 190 ms transition duration
stay unchanged. The panel fill alone receives the new alpha value.
Exact STOCK styles were checked: HalfScreenTheme (0x7f11015f) inherits
TvSettingsActivityTheme (0x7f11046f), whose Theme.Settings.Transparent parent
already declares windowIsTranslucent=true and a transparent windowBackground.
The Activity migration therefore does not replace a translucent host with an
opaque manifest theme. Actual secure-video/HDMI composition remains a device test.

Static/UI tests can verify routes, extras, drawing ownership, alpha blending,
control colors and lifecycle. They cannot establish real CPU/GPU/frame time,
secure-video/HDMI composition or 4K HDR playback. Physical comparison against
2.49 remains RUNTIME_TEST_REQUIRED; no device access in this stage.

## Validation and release

Implemented source: `6f25f691fac7b4e681824c97fc784c08e0980d04`.

- [Exact-8054 build 48553504077](https://github.com/MAX-TAC/Projector-Soft/actions/runs/48553504077): SUCCESS.
- [AndroidX 48553504056](https://github.com/MAX-TAC/Projector-Soft/actions/runs/48553504056): 190 tests, 28 XML suites, zero failures/errors/skips; artifact digest and XML totals independently checked.
- All six final checks are successful: exact build, AndroidX, source-safety,
  OEM capability tests, host preflight on Windows and Linux.
- Six local Python test files: 19 tests. The PowerShell collector parses without
  errors and has **not** been run against the projector.
- Original 120 Activity/alias entries remain; original component attributes,
  permissions, exported, launchMode and taskAffinity are preserved. Compatibility
  aliases intentionally inherit their audited original target's task/theme.
- Original Manifest has 96 distinct Activity intent actions. Full before/after
  action tables, filters/data/categories, extras/caller leads and component deltas
  are in the artifact's `report/entrypoints-after.json`; all 13 requested actions
  have actual manifest routes. The resulting Manifest has 99 distinct actions.
  This is static coverage, not a runtime resolver test. Original 114 real
  Activities + 6 aliases become 115 real Activities + 21 aliases: the one new
  real component is ProjectionActivity, and 15 aliases preserve old addresses.
- All original resources and 14 original DEX files are byte-identical to STOCK.
  Classes13 and classes14 retain their entire original class sets; every method,
  opcode/register/call/debug record is compared with the explicitly prepared patch.
- No ModSettingsActivity or any of its 18 legacy wrapper implementations ships in
  the module. The old addresses remain filterless aliases where previously public.
- APK signature v3 verifies with original certificate
  `c8a2e9bccf597c2fb6dc66bee293fc13f2fc47ec77bc6b2b0d52c11f51192ab8`.

[Signed APK artifact 16409931108](https://github.com/MAX-TAC/Projector-Soft/actions/runs/48553504077/artifacts/16409931108)
contains `TvSettingsPlus-8054-2.50-MAINSETTINGS.apk`, versionCode **250**.
The OEM versionName `1.0` is retained; `2.50` identifies the MOD release.
APK SHA-256, independently verified against the downloaded ready-made APK:
`eded044c42fa34c0cc8081f0c052a7529d2fba82e1d3c32d044c9d8138116364`.

Local `standard-250/verify_release.py` passed: APK 46,076,160 bytes,
actual encoded `PANEL_BACKGROUND_ARGB=0xbf000000`, all original component
attributes/resources, fourteen untouched DEX and two unchanged original class
sets checked, no retired wrapper/test/diagnostic implementations shipped.
The ZIP SHA-256 is
`a977e8d1e927d19e2bb9905e0560de62c15a3ef82a71e9e8a490dfd10253e1da`.
Signature metadata filenames change CERT.RSA/SF to PLATFORM.RSA/SF when signing;
this exact two-entry rename is validated separately and the actual APK is not
modified by the verifier. Its v3 certificate is independently read from the APK.

### Issues found and resolved before publication

The new remote-key hook initially also covered the ordinary MainSettings root.
It now leaves that root's system key dispatch unchanged and handles only direct
section entries. The regression test confirms no root interception or extra launch.

Removing the second dialog fill must retain rounded content clipping. Dialog
content now has a transparent rounded outline matching the window radius; it
adds no second colored fill. The test checks both alpha ownership and the radius.

The first exact builds stopped in the verifier: textual label/method formatting,
packed-switch references mistaken for definitions, and the ordering of a debug
line and label at the same instruction address. The checker now compares complete
method/label graphs; the patch emits the original debug record in canonical order.
No changed opcode is ignored. Explicit versus omitted **static boolean false** is
an equivalent DEX default encoding, checked by negative tests for true values,
instance fields and flags; see [AOSP DEX static_values_off](https://source.android.com/docs/core/runtime/dex-format#class-def-item).
Final comparison passes both DEX files. This is not a retail-mode setting change.

### Remaining acceptance and restoration

Status: **BUILT_UNTESTED**. No projector connections, installations, permission,
service, calibration, firmware partition or display-mode operations were performed.
PR #2 remains Draft, with its original audit branch; development is published on
`mod/v41-bt-eq-gamemode`, without retargeting or merging that PR.

After the owner's installation, check ordinary menu opening, all ten existing root
sections, Back/focus, list dialogs, slider return, Bluetooth device fullscreen
editors and direct standard Network/Bluetooth/Sound/Date entries. Check the same
launcher/video/HDMI scenes for background visibility and a single shadow.
Original hotkey-specific Picture/Sound screens, timer extras and external unknown
callers remain compatibility checks; no device result is inferred from JVM tests.

CPU/GPU/PSS/frame-time comparison, actual 4K HDR playback and HDMI composition
remain **RUNTIME_TEST_REQUIRED**. No measured hardware performance claim is made.
The previous 2.49 APK and all pinned recovery kits are retained unchanged. A source
rollback can revert this change series; system-package uninstall/restore commands
are not prescribed or executed here.


### Compatibility implementation reference

AOSP ActivityThread resolves an alias to the real class for instantiation while
retaining the original incoming Intent component. The bridge checks both the
actual Activity class and a fixed alias allowlist, not arbitrary Intent extras.
Primary source: [ActivityThread.performLaunchActivity](https://android.googlesource.com/platform/frameworks/base/+/fc2be9c0d2beddfbff420d64c0af3d287327a2ee/core/java/android/app/ActivityThread.java).
The exact device PackageManager behavior remains a manual entry test.

### Physical performance acceptance (not executed)

Before replacing the currently accepted build, record the same launcher scene,
local 4K HDR clip and connected HDMI scene. For each, open/close MainSettings ten
times, visit the same two subpages, move D-pad focus twenty rows and adjust one
known-safe picture slider manually. Compare the candidate using the same clip,
scene and warmed application state; separate cold opening from warm opening.
Record visible dropped frames, audio interruption, slider response and any black
video surface. Secure video and HDMI overlay behavior must be observed directly.
Do not change display modes, GPU debug properties or video settings for this test.

`tools/collect_8054_menu_performance.ps1` optionally reads already-connected ADB
package/gfxinfo framestats/meminfo/CPU/layer-list once per manually selected scene.
It neither connects nor resets counters nor launches a screen. Run only with
owner authorization; screenshots/recording and repeated polling are not needed.
Compare matching measurement windows, frame-time distribution and PSS, rather
than aggregate counters from different session lengths. No numerical claim of
CPU/GPU/RAM or real video performance is made from the JVM suite.
