<p align="center"><img src="docs/icon.png" width="128" alt=""></p>

# Persona 3 Reload port (Android)

By **[klark231](https://github.com/klark231)**.

A native Android port of the Nintendo Switch 2 version of **Persona 3 Reload**, from **your own copy** of the game.
The game's own ARM64 code runs directly on the device's CPU, while this project reimplements the parts of the console
it talks to (the NN SDK, NVN2 graphics on Vulkan, audio, input, file system). It is built on the same runtime as my
GOD EATER 3 port ([klark231/ge3-recomp](https://github.com/klark231/ge3-recomp)), which is Unreal Engine 4 too.

> **Free, unofficial fan project.** Not affiliated with, endorsed or sponsored by the console maker or ATLUS / SEGA.
> All trademarks belong to their owners. This repository contains **no game code and no game assets**. To use it you
> need a copy of the game that you bought, with its files extracted on your own console.

## Status

**Version 0.0 — not playable.** The runtime is GOD EATER 3's with the Switch 2 pieces still to come: the game's
modules load and the SDK answers what it already knew, but the graphics (NVN2 and the Switch 2's shaders) are not
there yet. See [docs/SCOPE.md](docs/SCOPE.md) for what the game needs and the plan.

## What you need

- The game's **ExeFS** (`main`, `main.npdm`, `subsdk0`, `sdk`) of update **v262144** (program ID `040091C0232EE000`).
- The game's **RomFS** with the update applied (the folder with `xrd777/` in it: the base game's RomFS is nearly
  empty, the update carries the whole game).

Pick both on the start screen; the app finds them in the folder you choose.

## Reporting a problem

Settings → Debug → Bug report makes `p3r-report.zip` (log, settings and the shader cache list). Send that.

## Building

Pushes to `main` and `test` are built by GitHub Actions (`.github/workflows/build.yml`), signed with the
`RELEASE_KEYSTORE_B64` and `RELEASE_KS_PASS` secrets. Locally: `bash tools/setup.sh` then `bash tools/build_apk.sh`.

## License

See [LICENSE](LICENSE) and [THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md).
