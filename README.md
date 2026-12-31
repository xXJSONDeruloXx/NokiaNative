# NokiaNative

Native ARM Linux console preview for Nokia N900 Maemo 5 and N9 MeeGo 1.2 Harmattan. Runs the firmware's original 32-bit loader, glibc, BusyBox shell, Perl and package query tool directly on the Android kernel. The N900 profile includes the original calculator engine.

![Maemo calculator](docs/maemo.png)
![Harmattan package query](docs/harmattan.png)

This is a **partial userland**. There is no CPU emulation, guest kernel, virtual machine, root requirement or Android network permission. It does not start Hildon, MeeGo Touch, the phone services or the original graphical apps. The package listings describe the source firmware. Only 39 files are imported across both profiles.

## Setup

Use a device with hardware and kernel support for 32-bit ARM applications. ARM64-only devices are unsupported. The APK targets API 28 for the legacy ability to run private executables. Some Android policies may prevent installation or launching these old binaries.

1. Install [NokiaNative.apk](https://github.com/xXJSONDeruloXx/NokiaNative/releases/tag/v0.1.0) and extract the matching source release on Linux. No Nokia software is in this repository or the APK.
2. Provide local copies of the exact [N900](https://archive.org/details/nokia_N900) and [N9](https://archive.org/details/RM696) firmware below. Use only files you have permission to use.
3. On Linux with Python 3.12, git, e2fsprogs, liblzo2 and 10 GiB free, run the following as an ordinary user. The packer fetches a pinned revision of [harmattan-qemu](https://github.com/YZune/harmattan-qemu) for its Nokia sparse image extraction functions. No emulator is built or run.

```sh
python3 -m venv .venv
. .venv/bin/activate
pip install ubi-reader==0.8.16
python3 pack.py RX-51_2009SE_20.2010.36-2_PR_COMBINED_MR0_ARM.bin DFL61_HARMATTAN_40.2012.21-3_PR_LEGACY_001-OEM1-958_ARM.bin
```

4. Copy NokiaNative.zip to Downloads on your Android device. Open NokiaNative and select the file. The packer verifies both full image hashes and the extracted files. The app checks each entry before launching.

## Console

Each Run starts a fresh ash shell in the selected profile. Commands run with the app's permissions. This is not a chroot. Use relative paths for Nokia files. Absolute paths refer to Android. Only enter commands you trust. The app limits foreground command output to 32 KiB and waits six seconds. Avoid background jobs.

- `system` shows firmware identity, BusyBox revision and Android kernel.
- `bb ls -l lib` lists the imported runtime libraries.
- `packages` shows a sample and count from the firmware package database. `packages '*hildon*'` queries by name.
- `perl -v` identifies the original interpreter.
- `calc 7*6` invokes the Maemo calculator engine on N900.

## Validation

Tested on one Retroid Pocket Nova with ARM32 support. Verified both firmware extractions, import, profile switching, BusyBox system details, Perl 5.8.3 and 5.10.1, both package databases (1,741 and 1,069 records), and calculator output 42. Other devices and commands are unverified.

## Build

Windows PowerShell 7.4+, JDK 17+, ANDROID_HOME with Android SDK 35 and Build Tools 36.0.0. Run `./build.ps1`. The signing key stays under LocalAppData and the APK is written to out/. GPL-2.0-only applies to this project. Firmware components retain their original terms.
