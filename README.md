

# CONVIA

**A local-network file sharing application for Android with browser-based receiving.**

CONVIA makes it possible to transfer files between devices without installing the application on the receiving device.

Scan a QR code, verify the session PIN, and access the shared files through a browser.

## Features

- **QR Code Connection:** Generate a session QR code for easy device pairing.
- **Browser-Based Receiving:** Receive files through a web browser without installing CONVIA on the second device.
- **Secure Sessions:** Session tokens, PIN verification, rate limiting and session expiration.
- **File Sharing:** Share files over a local network.
- **Quick Share:** Share text and clipboard content.
- **Transfer Management:** Monitor and manage active transfer sessions.
- **File Streaming:** Supports HTTP Range requests for efficient file transfers.
- **Session Controls:** Manually terminate sessions when finished.

## How It Works

1. Open CONVIA on the sending Android device.
2. Start a file-sharing session.
3. CONVIA starts a local Ktor server and generates a QR code.
4. The receiving device scans the QR code.
5. The browser opens the session interface.
6. Enter the session PIN to verify access.
7. Browse and receive the shared files.

Both devices should be connected to the same local network or mobile hotspot. Network isolation settings may prevent devices from communicating.

## Technology Stack

| Component | Technology |
|---|---|
| Language | Kotlin |
| UI | Jetpack Compose |
| Design | Material 3 |
| Networking | Ktor |
| Backend | Embedded Android server |
| Browser Interface | HTML, CSS, JavaScript |
| Architecture | Android client + browser receiver |
| Build System | Gradle |

## Architecture

```text
       ANDROID DEVICE A
       (CONVIA Sender)
              |
       Start Transfer Session
              |
       Embedded Ktor Server
              |
       Generate Session QR
              |
         Local Network
              |
       Scan QR Code
              |
       ANDROID DEVICE B
        (Web Browser)
              |
       PIN Verification
              |
       Browse Shared Files
              |
       Receive Files
```

## Security

CONVIA implements multiple security measures:

- 256-bit session token generation.
- PIN-based session verification.
- Rate limiting for verification attempts.
- Session expiration and manual termination.
- File access validation and path traversal protection.
- Automated security tests.

**Network note:** Transfers currently use local HTTP. The application is intended for trusted local networks. It does not provide end-to-end encryption, so sensitive transfers should use a suitably secured network.

## Getting Started

### Requirements

- Android Studio
- Android SDK
- JDK compatible with the project's Gradle configuration
- Android device or emulator

### Installation

1. Clone the repository:

```bash
git clone https://github.com/Shubhan-12/Convia.git
```

2. Open the project in Android Studio.

3. Allow Gradle to sync dependencies.

4. Connect an Android device or start an emulator.

5. Build and run the application.

### Generate Release AAB

On Windows:

```powershell
.\gradlew.bat clean
.\gradlew.bat bundleRelease
```

The generated bundle is normally located at:

```text
app/build/outputs/bundle/release/app-release.aab
```

## Project Structure

```text
Convia/
├── app/
│   └── src/
│       └── main/
│           ├── java/
│           ├── res/
│           └── assets/
├── docs/
├── gradle/
├── build.gradle.kts
├── settings.gradle.kts
└── README.md
```

## Project Goal

CONVIA explores a practical approach to cross-device file sharing using Android, local networking, QR-based pairing and a browser-based receiver.

The goal is to make file transfers simple while maintaining control over sessions and access.

---

**Developed by Shubhan Sriram**

