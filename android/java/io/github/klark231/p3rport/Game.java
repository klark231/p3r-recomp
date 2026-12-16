package io.github.klark231.p3rport;

// What identifies this game in the user's files: the rest of the start screen is the same in every port.
// Lo que distingue a este juego en los archivos del usuario: el resto de la pantalla de inicio es igual en cada port.
final class Game {
    static final String NAME = "Persona 3 Reload";
    // The Switch 2 release (a 04… program ID): the only one on a Nintendo console
    static final long APP_ID = 0x040091C0232EE000L;
    // Versions are recognised by the build ID of the ExeFS main (bytes 0x40-0x53 of the NSO header). KNOWN_BUILDS:
    // {build ID, version, size of VERSION_FILE in that version's RomFS or null}. STRICT_VERSION: only those builds
    // (ports with address-specific patches); otherwise any build of the game is accepted with a notice.
    // The ExeFS this port was made from is update v262144 (SDK 19.3.5, Unreal Engine 4.27.2), build D6C415C3.
    static final String VERSION = "v262144";
    static final String BUILD_ID = "d6c415c3d1ff71490b10784f46ec5c2a00000000";
    static final String[][] KNOWN_BUILDS = {{"d6c415c3d1ff71490b10784f46ec5c2a00000000", "v262144", null}};
    static final boolean STRICT_VERSION = false;
    static final String VERSION_FILE = null;  // relative to the RomFS root (null: not checked)
    // The game reads everything under rom:/xrd777/ (its Unreal project: xrd777/Content/Paks/pakchunk*-Sage.pak, .utoc,
    // .ucas). The base game's RomFS is nearly empty: the update carries the whole game, so this is the update's RomFS.
    static final String ROMFS_MARKER = "xrd777";  // relative to the RomFS root
    static final String UPDATE_MARKER = null;  // only present with the update applied (null: not checked)
    // In the root of each DLC RomFS (? and * allowed). Persona 3 Reload's DLC RomFS hold only an empty file named after
    // the DLC (dlc_01_p4_yasogami_costume … dlc_110_sound_track_bundle): what they unlock is in the update already, the
    // game only asks which are installed (nn::aoc) and mounts them. Index = title ID - 040091C0232EF000 (1 .. 110).
    static final String DLC_MARKER = "dlc_*";
    // Files the ExeFS folder must contain besides main and main.npdm (the game's own libraries, loaded as they are):
    // subsdk0 is the movie player (NintendoSDK_movie).
    static final String[] EXEFS_EXTRA = {"subsdk0"};

    private Game() {}
}
