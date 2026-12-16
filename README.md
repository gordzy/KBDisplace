# Popper's KB Displace Indicator - Fabric 1.21.11, client-side

By Popper. Display only. Shows the angle of your last hit relative to where the target was (negative = aimed left, red; positive = right, blue). Sends nothing extra to the server.

- `/kbd` or `/kbdisplace` opens the settings (also from Mod Menu). `/kbd hud` moves the number, `/kbd toggle`, `/kbd clear`.
- Config: `config/kbdisplace.json`.

Practice dummy: `/kbd npc` (or the key in Controls) spawns a fake player only you can see. It runs away from you, takes knockback with vanilla's formulas, and hits on it count in the readout. Settings: run direction relative to you, speed, jumping. Nothing about it is sent to the server.
