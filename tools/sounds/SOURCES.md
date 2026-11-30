# Sound sources

Most sounds in `src/main/resources/assets/betterpvp/sounds/` are synthesized from scratch by
`synth.py` (original, no third-party audio).

Three are recorded sounds, imported (mono, trimmed, normalized) by `import_sounds.py`:

| File | Source | License / note |
|---|---|---|
| `weapon/stab.ogg` | "Sword Slash 01" (Pixabay, file `u_xjrmmgxfru-sword-slash-01-266296.mp3`) | Pixabay Content License: free to use in projects, no attribution required; not to be redistributed as a standalone sound. |
| `weapon/mace_throw.ogg` | "Chains" (Pixabay, freesound community, file `freesound_community-chains-6909.mp3`), segment 5.05–6.30 s | Pixabay Content License (same as above). |
| `parry/success.ogg` | "Parry" from **ULTRAKILL**, via myinstants.com (`/media/sounds/parry-ultrakill.mp3`) | **Copyrighted game audio (ULTRAKILL, New Blood Interactive / Arsi "Hakita" Patala).** myinstants doesn't grant a license. Fine for private play; **replace it or get permission before publishing the mod.** The original synthesized parry can be restored by adding `"parry/success": parry_success` back to `SOUNDS` in `synth.py` and running it. |

The dual-wield finisher sounds (`finisher/dual_dash`, `dual_spin`, `dual_slash1`-`4`, `dual_cross`) and the
other finishers' signature sounds (`finisher/iai`, `sheathe`, `pierce`, `ground_slam`, `dive`,
`bow_release`, `arrow_impact`) are synthesized too. To regenerate only some sounds, list them after the ffmpeg path, e.g.
`python tools/sounds/synth.py <ffmpeg> finisher/dual_cross`. An ffmpeg build ships with the
`imageio-ffmpeg` Python package (`python -c "import imageio_ffmpeg; print(imageio_ffmpeg.get_ffmpeg_exe())"`).
