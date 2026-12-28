# Odin Hub Pro

Android-based Samsung Odin firmware flashing hub with USB OTG Download Mode detection, BL/AP/CP/CSC/USERDATA file pickers, live progress bar, and Heimdall backend bridge.

## Features
- USB OTG Samsung Download Mode (`0x04E8`) auto-detection
- File pickers for BL, AP, CP, CSC, and USERDATA (`.tar`, `.tar.md5`, `.img`, `.bin`)
- Real-time log console and percentage progress bar
- Auto-extract & Heimdall flash bridge (Root required)

## Requirements & Setup
1. Rooted Android device (64-bit / `arm64-v8a`) + USB OTG cable.
2. Install Heimdall in Termux:
   ```bash
   pkg update && pkg install heimdall -y
