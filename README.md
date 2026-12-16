# KB Displace (Fabric 1.21.11, client-side)

- `/kbd` opens the settings (tabs: Spoof, Readout, Icon). `/kbd hud` moves the readout and icon.
- Readout: angle of your last hit relative to where the target was. Negative = aimed left (red), positive = right (blue).
- Spoof (X to toggle, rebind in the menu): sends a fake yaw right before each hit, then your real one. Scroll sets the angle.
- Config: `config/kbdisplace.json`.

Practice dummy: `/kbd npc` (or the key in Controls) spawns a fake player only you can see. It runs away from you, takes vanilla knockback, and counts in the readout. With spoof on, hits on it use your spoofed angle. Nothing about it is sent to the server.
