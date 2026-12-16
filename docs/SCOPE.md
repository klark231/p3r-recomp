# Persona 3 Reload: what the port has to give

Measured on the ExeFS of update v262144 with `tools/nso.py` (2026-12-16).

## The game

| | |
|---|---|
| Program ID | `040091C0232EE000` (a Switch 2 title: `04…`) |
| Engine | Unreal Engine 4.27.2 (project `xrd777`, ATLUS's *Sage* renderer), PhysX 3.4, CRIWARE |
| SDK | NintendoSDK 19.3.5, NVN2 |
| main.npdm | main thread stack 64 KB (the loader gives it at least 1 MB), system resource 80 MB |
| Memory | a Switch 2 application pool: the runtime gives 9 GB (`p3r.ini app_pool_mb` overrides it) |

| module | .text | .rodata | .data | .bss | imports | exports |
|---|--:|--:|--:|--:|--:|--:|
| main | 86.2 MB | 23.6 MB | 11.1 MB | 30.1 MB | 1084 | 78768 |
| subsdk0 (movie) | 1.5 MB | 0.8 MB | 0.1 MB | 0.1 MB | 377 | 3298 |
| sdk (replaced) | 7.5 MB | 5.8 MB | 0.3 MB | 1.4 MB | 8 | 27427 |

Instructions patched at load: 189 `mrs x, tpidr_el0` in main (as GOD EATER 3's), no `svc`, no direct counter reads.

## The SDK: 1263 functions

| group | functions | | group | functions |
|---|--:|---|---|--:|
| C (libc …) | 198 | | nn::async | 45 |
| libc++ | 112 | | C++ global | 44 |
| nn::os | 111 | | nnsocket | 36 |
| nn::codec | 102 | | nn::account | 32 |
| nn::movie | 75 | | nn::hid | 27 |
| nn::audio | 64 | | nn::ec, nn::oe, nn::friends | 20-21 each |
| nn::socket | 49 | | the rest | under 20 each |
| nn::fs | 46 | | | |

Against the GOD EATER 3 runtime this repository started from: about 450 have the exact same symbol, about 350 more
very likely (in files that only build for Android), about 460 not. Of those, the real work is `nn::codec` (76),
`nn::movie` (61, the video player in subsdk0) and `nn::async` (44, online: stubs). The loader turns anything missing
into a logged stub, so the first runs say what the game actually calls.

## Graphics: NVN2

The game asks `nvnBootstrapLoader` for 701 functions by name; about 340 are new to this runtime (mesh shaders, ray
tracing, DLSS, separate textures and samplers, transform feedback…). The game calls only part of them: the rest are
null-safe stubs. NVN2's structures are not NVN's either.

Its shaders are Ampere (SM86) machine code: 128-bit instructions after a 0x80-byte program header (Maxwell's: 64-bit
instructions after 0x50 bytes). The game keeps them inside its Unreal packages (`pakchunk*-Sage.pak` and the IoStore
`.utoc`/`.ucas`) in a layout no tool reads yet, so the runtime translates each one when the game hands it to NVN2, as
it already does for GOD EATER 3.

### The translator

The runtime's shader translator is Eden's shader recompiler (fetched by `tools/setup.sh`, `runtime/recompiler`):
Maxwell code → Eden's IR → optimisation passes → SPIR-V. The Switch 2 translator is a second front end into the same
IR: an Ampere decoder (instruction table, operands, predicates, the 128-bit control words) and a translator from its
opcodes to IR, sharing everything after it with Maxwell (the passes, the SPIR-V back end, the caches). Own code, in
C++, in this repository.

## Plan

1. **Repository** (this): GOD EATER 3's runtime and app with its game-specific parts out, `p3r.ini`, the program's
   npdm read for its pool and system resource.
2. **CPU side**: run until the game's first NVN2 call. The SDK gaps above, filled as the logs show them.
3. **NVN2 API** over the executor: its objects, its command buffer and its queue, the new functions as needed.
4. **Ampere front end** for the translator.
5. Then: the picture, performance (the MH Rise port's CPU work), mods (Unreal containers in `xrd777/Content/Paks/~mods/`).
