import subprocess, sys, time, vgamepad as vg
p = subprocess.Popen([sys.argv[1]]); time.sleep(3)
m = vg.VDS4Gamepad(); time.sleep(3)
for b in (vg.DS4_BUTTONS.DS4_BUTTON_CROSS, vg.DS4_BUTTONS.DS4_BUTTON_OPTIONS):
    m.press_button(b); m.update(); time.sleep(.3); m.release_button(b); m.update(); time.sleep(.3)
p.wait()
