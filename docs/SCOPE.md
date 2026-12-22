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
Maxwell code → Eden's IR → optimisation passes → SPIR-V. Switch 2 code goes through the Ampere front end of
[Eden-NS2-Android](https://github.com/Vivsi1/Eden-NS2-Android) (GPL-3.0-or-later; `src/shader_recompiler/frontend/ampere`
and the changes it needs in the rest of the recompiler), added on top of this project's Eden patches by
`tools/patches/eden-zzzzzzzzzzz-switch2-ampere.patch`. Its lowering rewrites each Ampere program as Maxwell code (uniform
registers and scoreboard shadow copies in extra register banks, the native targets of indirect branches in an address
map after the code) that Eden's Maxwell front end then translates as any other, sharing the passes, the SPIR-V back end
and the caches.

The bridge is `runtime/recompiler/nvn_shader.cpp` (`lower_nvn2`): the NVN2 control section (0xd8 bytes, version 0xc9)
gives the stage (+0x56), the instructions' length (+0x38) and the c1 constant segment (+0x40..+0x44, where the jump
tables of `BRX` are); the code area starts with the 0x80-byte SPH in graphics stages, whose first 0x50 bytes keep
Maxwell's layout. `program.cpp` (`nvn2_to_nvn_layout`) keeps a copy of each control section with those fields also where
an NVN section has them, so the rest of the runtime reads both alike. Vertex, pixel and compute shaders only for now.

NVN2 consumes a stage's code in `nvnProgramSetShaders`, as NVN does its control section: the game writes every shader
to the same staging memory and writes the next one over it right after, so `program.cpp` (`keep_nvn2_code`) copies the
code area there and the stage points at the copy. The translator refuses code that isn't the control section's stage.
Sometimes the staging holds another shader at that moment (a pixel shader's code under a vertex control, zeros; the
game sets programs from several threads at once): `nvn2_code_matches` checks the code against its control section (the
SPH of the stage, compute without one, and the closing self-branch where the control's length says), true for every
good shader of the dumps and false for every bad one. A stage that fails first waits up to 3 ms for its code to turn up (a pixel shader's does, in 0.2-0.6 ms), logging how long
it took and the game's call site; a vertex shader's is written by the same thread after the call returns
(main+0x4022c5c), so the stage is left pending: a thread re-reads the pending stages every 0.25 ms to catch the code before
the next shader goes over it, and its first uses skip the draw instead of translating what is there (up to 600 uses).
Pending stages are also copied when
the game flushes that memory or after the next program is set, if its own code is there by then (code another stage
was given is refused).

Compute shaders have only eight constant banks on this hardware: uniform buffers 0..4 are `c3`..`c7`, and NVN2 leaves
the address and size of each later one *i* at `c0[0x10 + 16·i]`. Unreal's uniform buffer 13 (the one graphics shaders
read as `c16`) holds raw buffer pointers and texture and image handles, so every compute shader reads it through
`c0[0xe0]` and then follows what it finds there. Eden's global-memory pass first rewrites those loads as reads of
bank 3 + *i* (`Environment::IndirectConstantBank`, `RewriteIndirectConstantLoads`, which also sees through the 16-bit
split multiplies and the loop Phis of the lowered code); the pointers and handles in it are then tracked like any other
constant buffer value, and the executor binds them as in graphics (`pointer_storage`, `resolve_bindless`, and
`resolve_image` for image handles in a game uniform buffer). Before this, the GPU-scene upload that fills the static
meshes' per-primitive data dropped every memory access, and 13 of the 14 compute shaders seen did not translate.

Every Switch 2 shader the game binds is saved once to `<data>/switch2_shaders/<print>.ctl` and `.code` (the bug report
carries them), and `CTRL=<print>.ctl shadertool <print>.code` translates one away from the phone.

## Plan

1. **Repository** (this): GOD EATER 3's runtime and app with its game-specific parts out, `p3r.ini`, the program's
   npdm read for its pool and system resource.
2. **CPU side**: run until the game's first NVN2 call. The SDK gaps above, filled as the logs show them.
3. **NVN2 API** over the executor: its objects, its command buffer and its queue, the new functions as needed.
4. **Ampere front end** for the translator: in (above). Next, what the game's own shaders need of it.
5. Then: the picture, performance (the MH Rise port's CPU work), mods (Unreal containers in `xrd777/Content/Paks/~mods/`).

Stages: vertex, pixel, geometry and compute are translated (NVN's stage numbers 0, 1, 2 and 5). P3R's only geometry
shader is Unreal's WriteToSliceMainGS, which writes `gl_Layer` for the instanced draws that fill volume textures; the
tonemapper's 32x32x32 colour grading LUT is one, and without it every slice landed in slice 0 (blown-out, crushed
colours in the station).

Unreal's own quality settings (runtime/src/nnsdk/ue_cvars.cpp): p3r.ini `ue_calidad` (1 balanced, 2 performance, 3
extreme), `ue_resolucion` (r.ScreenPercentage, 25..100, dynamic resolution off), `ue_salida` (r.SecondaryScreenPercentage.GameViewport: the size the scene is upscaled to before the UI, 100/83/67/50 for 1080p/900p/720p/540p) and `ue_cvars` ("name=value, ...") are written into the game's
console variables five times a second, both the game thread's and the render thread's copies. The variables' offsets
in main are this update's (build d6c415c3..., v262144), found once with Polar's dm/tools/ue_cvar.py; another main gets
nothing written. The presets follow Polar's measured ones (performance halved GPU time on the phone there).

Overlays the CPU writes in part (executor.cpp, keep_cpu_writes_in_overlays): at the start of each submit, every overlay
used in the last 8 submits keeps a copy of the game's bytes taken with its fingerprint (up to 8 MB each, 48 MB in all).
When the fingerprint changes, only the 256-byte blocks the CPU changed are copied into the overlay; the GPU's data in
the rest stays. P3R's GPU-scene lightmap buffer lost its compute-written scales to a CPU write elsewhere in the same
range and the scenery went orange/white until the game re-uploaded it. <datos>/sin_mezclar_cpu: the whole overlay goes, as before.

Two shaders the Ampere front end could not lower (tools/patches/eden-zzzzzzzzzzzz-nvn2-plop3-brx.patch). PLOP3.LUT with two
outputs (pixel 076e15cee4e64027: P0 = P1 & P0 and P1 = P1 | P0 in one instruction): each output is lowered on its own
from the predicates as they were (saved in R251, the new first output kept in R252 while the second is computed). A
switch whose index is clamped with ISETP + SEL instead of IMNMX (pixel f1a82c9ee79f9cc2, "Failed to track indirect
branch"): the bound is read from its MOV32I, or the table is measured when the bound comes from a constant buffer. The
second one is Hookshot's (ZuanCrisp/Zelda-OOT-Port, the Ocarina of Time Switch 2 port to PC, GPL-3), which hit it in
OoT's foliage programs. Of the 647 dumped programs (two dumps, with repeats) 587 now translate; the rest are dumps whose
code does not match their stage or their control section.

Frame captures (Settings → Debug → Bug report) also save the 3D textures the traced frame samples, as f<frame>_vol<k>:
the level 0 in .raw (a header of width, height, slices and VkFormat, then the texels) and, for RGBA8, RGBA8UI,
R11G11B10F and R8, a .ppm with the slices side by side. The scenery's ambient lighting is drawn from such a set (brick
atlases of 255x5xN in RGBA8, R11G11B10F and R8, with a 16x16xN RGBA8UI index), which compute shaders fill; the green,
overbright scenes of the 0.22 report start there or in the base pass that reads them.

Pixel colours kept finite on every GPU (nvnshader::Options::finite_colors, before only on Mali): a pixel shader's NaN
and +-Inf outputs become 0 and the rest is clamped to 65504. With the extreme preset (no bloom, no temporal AA, no eye
adaptation) the white wash over the strip mall went away, which points at a few bad pixels spread by those passes.
<data>/no_finite_colors at translation: as before. Unreal variables a preset stops setting get the game's own value back
(ue_cvars.cpp keeps it from before its first write); before, the extreme preset's 40 extra variables stayed until a restart.

Texel buffers of half floats or normalized integers that a shader declares unsigned (Eden's integer_textures: what it
reads is only used as bits): the GPU's texel fetch hands the shader 32-bit floats from them, so the copy is widened to
32-bit floats and viewed as R32..._UINT (executor.cpp, texel_as_float32). After a load, P3R's vertex shaders read an
R16_SFLOAT buffer this way, which Vulkan leaves undefined, and threw vertices across the screen.
<data>/sin_texel_float32 (at start): as before. The green of the 0.22-0.25 reports is the Dark Hour's own.
