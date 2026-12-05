# PY-OS Cloud ☁️

PY-OS Cloud is a desktop-style workspace for the web and Android. It includes a File Manager for virtual files, Notes, Calculator, Settings, Mini Games, and PY-OS AI.

## Get the Android APK

The Android build is provided as a **ZIP file containing the APK**. You must extract the ZIP first; Android cannot install the ZIP itself.

### Download the ZIP from GitHub

1. Open the [PY-OS Cloud repository](https://github.com/zaydzaydfarhat-blip/py-os-cloud).
2. Tap **Actions**.
3. Open the latest successful Android build (look for a green check mark).
4. Scroll to **Artifacts** at the bottom of the workflow run.
5. Tap **py-os-cloud-debug-apk** to download it.
6. The download is a ZIP file, usually saved in your **Downloads** folder.

You can also open the [GitHub Actions page](https://github.com/zaydzaydfarhat-blip/py-os-cloud/actions) directly.

### Extract and install on Android

1. Open your tablet or phone's **Files** app.
2. Open **Downloads** and find `py-os-cloud-debug-apk.zip`.
3. Tap the ZIP and choose **Extract** (or **Unzip**). If your Files app does not offer this, use its archive/extract option.
4. Open the extracted folder.
5. Find **app-debug.apk** and tap it.
6. If Android asks, allow your file manager to **install unknown apps**, then return and tap the APK again.
7. Tap **Install** and wait for it to finish.
8. Open **PY-OS Cloud** from your apps list.

**Important:** Choose the APK named `app-debug.apk` inside the extracted folder. Do not try to install the ZIP file. Only install APKs you downloaded from this project's trusted GitHub repository.

## Build the Android app in Code on the Go

The repository root is now a Gradle project, so Code on the Go can open the cloned `py-os-cloud` folder directly and detect its Android app module.

1. In Code on the Go, open the cloned **py-os-cloud** folder (the repository root).
2. Allow Gradle sync to finish.
3. Select the **app** module.
4. Run the **assembleDebug** build task.
5. Code on the Go stores build outputs in its private app storage on recent releases. Use its **Export** command to save the APK to a folder you can access.

The app source and module build file remain in `android/app/`; the root Gradle settings include that folder as the `:app` module. The project now uses Android Gradle Plugin 9.3.1 and Chaquopy 17.2.0, which support Code on the Go's current toolchain. Java source compatibility remains 17.

The project has been updated for the current Code on the Go toolchain, but this change has not yet been verified by a successful build on your tablet. If sync or build still fails, share the first error shown in the Logs panel.

## Android backup export and import

- Tap **Export** to save a backup of your PY-OS Cloud data.
- Android opens the folder picker each time, so you can choose a different destination folder for every export.
- Choose a folder and tap **Use this folder** (the wording may differ by Android version), then confirm if Android asks for permission.
- The backup is saved as a `.pyos` file inside an `exports for py os cloud` folder in the destination you selected.
- To restore a backup, use **Import** and select the backup file.

Keep your backup files somewhere safe. Export backups before uninstalling the app or clearing its storage.

## Web version on Termux, Linux, or macOS

You need Python 3.10 or newer.

Clone the repository and start the app:

```sh
git clone https://github.com/zaydzaydfarhat-blip/py-os-cloud.git
cd py-os-cloud
python -m pyos_cloud
```

Open this address in a browser on the same device:

```text
http://127.0.0.1:8765
```

Stop the server with `Ctrl+C`.

Choose another local port if needed:

```sh
python -m pyos_cloud --port 9000
```

## Connect the web and Android versions

1. Start the Python server on the device that will store your shared PY-OS data.
2. In PY-OS, open **Settings**.
3. Enter the server address under **Cloud server URL**.
4. Use the same server address in the web version and Android app.

If you do not connect to a server, each version keeps its own local data. You can use backup export/import to move data manually.

The server uses localhost by default and does not include user accounts or sign-in protection. Keep it on your own device; do not expose it to the public internet or an untrusted network.

## PY-OS AI

The optional server AI feature uses the OpenAI API. The API key belongs on the Python server, not in the browser or APK.

Set it before starting the server:

```sh
export OPENAI_API_KEY="your-api-key"
export OPENAI_MODEL="gpt-5.5"
python -m pyos_cloud
```

Keep the key private. API use may cost money, so ask a parent or guardian to manage the account and spending limits. Without a server API key, the other desktop features can still be used; server AI chat will not be available.

## Saved data

The Python server stores shared state at:

```text
~/.py-os-cloud/state.json
```

Choose a different data folder with:

```sh
export PYOS_CLOUD_HOME="$HOME/my-pyos-data"
```

## Run tests

```sh
python -m unittest discover -s tests -v
```

## Project folders

- `pyos_cloud/` — Python core and local server.
- `web/` — browser desktop interface.
- `android/` — Android app source and module.
- `app/` — root Gradle alias for the Android app module used by mobile IDEs.
- `tests/` — automated tests.
