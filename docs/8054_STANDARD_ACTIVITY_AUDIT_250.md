# Exact 8054: panel and Activity migration, 2.50

## Before implementation

Baseline: 2.49 / source 22b45d7, documentation HEAD 2fbb975. Original APK
SHA-256 f8e0c6fe0f46e7eb8db651c31d85ef8b32a769b37e4dd0f96ed19a64725d74ee.
The original **binary Manifest in that APK** is the authority; the decoded
228 Manifest is an old modified one and must not be used as STOCK.

`tools/audit_8054_entrypoints.py` compares all component attributes and filters,
including permission/exported/launchMode/taskAffinity, and records method-local
class references, Intent calls and extras. String-only leads are explicitly
separate from proven calls. Locally retained evidence:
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

Remote: section KEYCODE_SETTINGS returns to original MainSettings;
KEYCODE_TV_INPUT opens original system.InputsActivity. Original FloatMenuService
special menu/secondary-controller requests remain untouched; they include OEM
geometry/focus lifecycle and must not be mechanically renamed. No framework
button remapping or service removal is performed in this change.

## Panel and performance constraints

One shared panel constant `0xBF000000`; existing palette.surface continues to
define row/control/focus colors. Only the outer panel draws the translucent fill;
fragment roots and inactive Activity content remain transparent/hidden. Dialogs
must not draw the same alpha color on window AND content. No Blur, RenderEffect,
software rendering, new offscreen layer or hardware-acceleration disable.
Existing dimensions/radii/shadow and 190 ms transition duration stay unchanged.

Static/UI tests can verify routes, extras, drawing ownership, alpha blending,
control colors and lifecycle. They cannot establish real CPU/GPU/frame time,
secure-video/HDMI composition or 4K HDR playback. Physical comparison against
2.49 remains RUNTIME_TEST_REQUIRED; no device access in this stage.

## Validation and release

Pending implementation/CI. Do not treat this plan as a passed build or runtime
measurement. Original APK/resources and special OEM services are retained.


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
