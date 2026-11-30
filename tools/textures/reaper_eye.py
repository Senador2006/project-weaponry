"""Ceifadora's eye variants: now painted by tools/textures/grim_reaper.py together with the model
(the iris is drawn in each of the 9 positions instead of shifting pixels of a hand-made texture).
Kept so the old command still works:  python tools/textures/reaper_eye.py
"""
import os
import sys

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import grim_reaper  # noqa: E402

if __name__ == "__main__":
    grim_reaper.main()
