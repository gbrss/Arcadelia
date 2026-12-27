# FCEUmm (NES), compilado desde su código fuente como biblioteca aparte.
set(F ${CMAKE_CURRENT_LIST_DIR}/../terceros/fceumm/src)
set(C ${F}/drivers/libretro/libretro-common)
file(GLOB PLACAS ${F}/boards/*.c ${F}/input/*.c)
set(PRINCIPALES cart cheat crc32 fceu-endian fceu-memory fceu fds fds_apu file filter general
    input md5 nsf palette ppu sound state video vsuni ines unif x6502)
list(TRANSFORM PRINCIPALES PREPEND ${F}/)
list(TRANSFORM PRINCIPALES APPEND .c)
add_library(fceumm SHARED ${PLACAS} ${PRINCIPALES}
    ${F}/drivers/libretro/libretro.c ${F}/drivers/libretro/libretro_dipswitch.c
    ${C}/compat/compat_posix_string.c ${C}/compat/compat_snprintf.c ${C}/compat/compat_strcasestr.c
    ${C}/compat/compat_strl.c ${C}/compat/fopen_utf8.c ${C}/encodings/encoding_crc32.c
    ${C}/encodings/encoding_utf.c ${C}/features/features_cpu.c ${C}/file/file_path.c
    ${C}/file/file_path_io.c ${C}/streams/file_stream.c ${C}/string/rstrtod.c ${C}/string/stdstring.c
    ${C}/time/rtime.c ${C}/vfs/vfs_implementation.c)
target_include_directories(fceumm PRIVATE ${F}/drivers/libretro ${C}/include ${F} ${F}/input ${F}/boards)
target_compile_definitions(fceumm PRIVATE __LIBRETRO__ PATH_MAX=1024 FCEU_VERSION_NUMERIC=9901
    FRONTEND_SUPPORTS_RGB565 INLINE=inline)
target_compile_options(fceumm PRIVATE -w -O3)
target_link_libraries(fceumm m)

if(WIN32)
    # libretro-common usa esta constante de Windows y no todas las versiones de MinGW la traen.
    target_compile_definitions(fceumm PRIVATE _SH_DENYWR=0x20)
    set_target_properties(fceumm PROPERTIES PREFIX "lib")
endif()

if(NOT ANDROID)
    if(NOT WIN32)
        # Sin udev, SDL no se entera bien de los joysticks que se conectan.
        find_path(UDEV_H libudev.h)
        if(NOT UDEV_H)
            message(FATAL_ERROR "Falta libudev-dev")
        endif()
    endif()
    # SDL lee los joysticks en Windows y Linux. De ella solo se usa esa parte.
    foreach(parte AUDIO VIDEO RENDER GPU CAMERA SENSOR POWER DIALOG TRAY)
        set(SDL_${parte} OFF CACHE BOOL "" FORCE)
    endforeach()
    if(WIN32)
        # DirectInput lee los joysticks USB genéricos, y SDL solo lo incluye junto con esto.
        set(SDL_AUDIO ON CACHE BOOL "" FORCE)
    endif()
    set(SDL_STATIC ON CACHE BOOL "" FORCE)
    foreach(parte SHARED TEST_LIBRARY TESTS EXAMPLES INSTALL)
        set(SDL_${parte} OFF CACHE BOOL "" FORCE)
    endforeach()
    set(SDL_UNIX_CONSOLE_BUILD ON CACHE BOOL "" FORCE)
    add_subdirectory(${CMAKE_CURRENT_LIST_DIR}/../terceros/sdl ${CMAKE_BINARY_DIR}/sdl EXCLUDE_FROM_ALL)
endif()

# Los demás núcleos libres que vienen incluidos.
set(NUCLEOS fceumm)

# En Windows se llaman "libxxx.dll", como las demás bibliotecas.
function(preparar_nucleo nombre)
    target_compile_options(${nombre} PRIVATE -w -O3)
    # Que falte algo se note al compilar y no al abrir un juego.
    target_link_options(${nombre} PRIVATE -Wl,--no-undefined)
    target_link_libraries(${nombre} m)
    set_target_properties(${nombre} PROPERTIES PREFIX "lib")
    set(NUCLEOS ${NUCLEOS} ${nombre} PARENT_SCOPE)
endfunction()

# Gambatte (Game Boy y Game Boy Color).
set(G ${CMAKE_CURRENT_LIST_DIR}/../terceros/gambatte)
set(GC ${G}/libgambatte/libretro-common)
file(GLOB_RECURSE GAMBATTE_SRC ${G}/libgambatte/src/*.cpp)
add_library(gambatte SHARED ${GAMBATTE_SRC}
    ${G}/libgambatte/libretro/libretro.cpp ${G}/libgambatte/libretro/gambatte_log.c
    ${G}/libgambatte/libretro/blipper.c ${G}/libgambatte/libretro/cc_resampler.c
    ${GC}/compat/compat_posix_string.c ${GC}/compat/compat_snprintf.c ${GC}/compat/compat_strcasestr.c
    ${GC}/compat/compat_strl.c ${GC}/compat/fopen_utf8.c ${GC}/encodings/encoding_utf.c
    ${GC}/file/file_path.c ${GC}/file/file_path_io.c ${GC}/streams/file_stream.c
    ${GC}/streams/file_stream_transforms.c ${GC}/string/stdstring.c ${GC}/time/rtime.c
    ${GC}/vfs/vfs_implementation.c)
target_include_directories(gambatte PRIVATE ${G}/libgambatte/src ${G}/libgambatte/include ${G}/common
    ${G}/common/resample ${G}/libgambatte/libretro ${GC}/include)
target_compile_definitions(gambatte PRIVATE __LIBRETRO__ INLINE=inline HAVE_STDINT_H HAVE_INTTYPES_H
    VIDEO_RGB565 CC_RESAMPLER_NO_HIGHPASS)
preparar_nucleo(gambatte)

# Beetle PCE Fast (PC Engine), sin discos comprimidos.
set(P ${CMAKE_CURRENT_LIST_DIR}/../terceros/pcefast)
set(PM ${P}/mednafen)
set(PC ${P}/libretro-common)
set(PCE_PROPIOS general cdstream mempatcher okiadpcm file settings state mednafen-endian
    hw_misc/arcade_card/arcade_card pce_fast/pcecd_drive pce_fast/pcecd pce_fast/psg pce_fast/huc6280
    pce_fast/input pce_fast/vdc sound/Blip_Buffer cdrom/CDAccess cdrom/CDAccess_Image cdrom/CDAccess_CCD
    cdrom/audioreader cdrom/cdromif cdrom/CDUtility cdrom/lec cdrom/galois cdrom/l-ec cdrom/edc_crc32
    cdrom/recover-raw)
list(TRANSFORM PCE_PROPIOS PREPEND ${PM}/)
list(TRANSFORM PCE_PROPIOS APPEND .c)
file(GLOB TREMOR ${PM}/tremor/*.c)
list(FILTER TREMOR EXCLUDE REGEX "ivorbisfile_example")
add_library(pcefast SHARED ${P}/libretro.c ${PCE_PROPIOS} ${TREMOR}
    ${PC}/streams/file_stream.c ${PC}/streams/file_stream_transforms.c ${PC}/file/file_path.c
    ${PC}/file/retro_dirent.c ${PC}/lists/string_list.c ${PC}/lists/dir_list.c ${PC}/compat/compat_strl.c
    ${PC}/compat/compat_snprintf.c ${PC}/compat/compat_posix_string.c ${PC}/compat/compat_strcasestr.c
    ${PC}/compat/fopen_utf8.c ${PC}/encodings/encoding_utf.c ${PC}/encodings/encoding_crc32.c
    ${PC}/memmap/memalign.c ${PC}/string/stdstring.c ${PC}/time/rtime.c ${PC}/vfs/vfs_implementation.c)
target_include_directories(pcefast PRIVATE ${P} ${PM} ${PM}/include ${PM}/hw_sound ${PM}/hw_cpu
    ${PM}/hw_misc ${PC}/include)
target_compile_definitions(pcefast PRIVATE __LIBRETRO__ INLINE=inline WANT_PCE_FAST_EMU NEED_CD NEED_BPP=16
    FRONTEND_SUPPORTS_RGB565 MEDNAFEN_VERSION="0.9.26" MEDNAFEN_VERSION_NUMERIC=926 LSB_FIRST
    STDC_HEADERS NEED_TREMOR)
preparar_nucleo(pcefast)

# Stella 2014 (Atari 2600).
set(R ${CMAKE_CURRENT_LIST_DIR}/../terceros/stella2014)
add_library(stella SHARED
    ${R}/stella/src/common/Base.cxx ${R}/stella/src/common/Sound.cxx ${R}/stella/src/emucore/AtariVox.cxx
    ${R}/stella/src/emucore/Booster.cxx ${R}/stella/src/emucore/Cart.cxx ${R}/stella/src/emucore/CartARM.cxx
    ${R}/stella/src/emucore/Cart0840.cxx ${R}/stella/src/emucore/Cart0FA0.cxx ${R}/stella/src/emucore/Cart03E0.cxx
    ${R}/stella/src/emucore/CartWD.cxx ${R}/stella/src/emucore/Cart2K.cxx ${R}/stella/src/emucore/Cart3E.cxx
    ${R}/stella/src/emucore/Cart3EX.cxx ${R}/stella/src/emucore/Cart3EPlus.cxx ${R}/stella/src/emucore/Cart3F.cxx
    ${R}/stella/src/emucore/Cart4A50.cxx ${R}/stella/src/emucore/Cart4K.cxx ${R}/stella/src/emucore/Cart4KSC.cxx
    ${R}/stella/src/emucore/CartAR.cxx ${R}/stella/src/emucore/CartBF.cxx ${R}/stella/src/emucore/CartBFSC.cxx
    ${R}/stella/src/emucore/CartBUS.cxx ${R}/stella/src/emucore/CartCDF.cxx ${R}/stella/src/emucore/CartCM.cxx
    ${R}/stella/src/emucore/CartCTY.cxx ${R}/stella/src/emucore/CartCV.cxx ${R}/stella/src/emucore/CartDF.cxx
    ${R}/stella/src/emucore/CartDFSC.cxx ${R}/stella/src/emucore/CartDPC.cxx ${R}/stella/src/emucore/CartDPCPlus.cxx
    ${R}/stella/src/emucore/CartE0.cxx ${R}/stella/src/emucore/CartE7.cxx ${R}/stella/src/emucore/CartEF.cxx
    ${R}/stella/src/emucore/CartEnhanced.cxx ${R}/stella/src/emucore/CartEFSC.cxx ${R}/stella/src/emucore/CartF0.cxx
    ${R}/stella/src/emucore/CartF4.cxx ${R}/stella/src/emucore/CartF4SC.cxx ${R}/stella/src/emucore/CartF6.cxx
    ${R}/stella/src/emucore/CartF6SC.cxx ${R}/stella/src/emucore/CartF8.cxx ${R}/stella/src/emucore/CartF8SC.cxx
    ${R}/stella/src/emucore/CartFA.cxx ${R}/stella/src/emucore/CartFA2.cxx ${R}/stella/src/emucore/CartFC.cxx
    ${R}/stella/src/emucore/CartFE.cxx ${R}/stella/src/emucore/CartGL.cxx ${R}/stella/src/emucore/CartMC.cxx
    ${R}/stella/src/emucore/CartMDM.cxx ${R}/stella/src/emucore/CartMVC.cxx ${R}/stella/src/emucore/CartSB.cxx
    ${R}/stella/src/emucore/CartTVBoy.cxx ${R}/stella/src/emucore/CartUA.cxx ${R}/stella/src/emucore/CartX07.cxx
    ${R}/stella/src/emucore/CompuMate.cxx ${R}/stella/src/emucore/Console.cxx ${R}/stella/src/emucore/Control.cxx
    ${R}/stella/src/emucore/Driving.cxx ${R}/stella/src/emucore/Genesis.cxx ${R}/stella/src/emucore/Joystick.cxx
    ${R}/stella/src/emucore/Keyboard.cxx ${R}/stella/src/emucore/KidVid.cxx ${R}/stella/src/emucore/M6502.cxx
    ${R}/stella/src/emucore/M6532.cxx ${R}/stella/src/emucore/MD5.cxx ${R}/stella/src/emucore/MindLink.cxx
    ${R}/stella/src/emucore/MT24LC256.cxx ${R}/stella/src/emucore/NullDev.cxx ${R}/stella/src/emucore/Paddles.cxx
    ${R}/stella/src/emucore/QuadTari.cxx ${R}/stella/src/emucore/Props.cxx ${R}/stella/src/emucore/PropsSet.cxx
    ${R}/stella/src/emucore/Random.cxx ${R}/stella/src/emucore/SaveKey.cxx ${R}/stella/src/emucore/Serializer.cxx
    ${R}/stella/src/emucore/Settings.cxx ${R}/stella/src/emucore/StateManager.cxx ${R}/stella/src/emucore/Switches.cxx
    ${R}/stella/src/emucore/System.cxx ${R}/stella/src/emucore/TIA.cxx ${R}/stella/src/emucore/TIASnd.cxx
    ${R}/stella/src/emucore/TIATables.cxx ${R}/stella/src/emucore/TrackBall.cxx ${R}/libretro.cxx
    ${R}/stella/src/emucore/Thumbulator.c ${R}/libretro-common/compat/compat_posix_string.c
    ${R}/libretro-common/compat/compat_strcasestr.c ${R}/libretro-common/compat/compat_snprintf.c
    ${R}/libretro-common/compat/compat_strl.c ${R}/libretro-common/compat/fopen_utf8.c
    ${R}/libretro-common/encodings/encoding_utf.c ${R}/libretro-common/file/file_path.c
    ${R}/libretro-common/file/file_path_io.c ${R}/libretro-common/time/rtime.c
    ${R}/libretro-common/streams/file_stream.c ${R}/libretro-common/streams/file_stream_transforms.c
    ${R}/libretro-common/string/stdstring.c ${R}/libretro-common/vfs/vfs_implementation.c)
target_include_directories(stella PRIVATE ${R} ${R}/stella/src ${R}/stella/stubs ${R}/stella/src/emucore ${R}/stella/src/common ${R}/stella/src/gui ${R}/libretro-common/include)
target_compile_definitions(stella PRIVATE __LIBRETRO__ INLINE=inline FRONTEND_SUPPORTS_RGB565)
preparar_nucleo(stella)

# ProSystem (Atari 7800).
set(R ${CMAKE_CURRENT_LIST_DIR}/../terceros/prosystem)
add_library(prosystem SHARED
    ${R}/core/libretro.c ${R}/core/Bios.c ${R}/core/BupChip.c ${R}/core/Cartridge.c ${R}/core/Database.c
    ${R}/core/Hash.c ${R}/core/Maria.c ${R}/core/Memory.c ${R}/core/Palette.c ${R}/core/Pokey.c
    ${R}/core/ProSystem.c ${R}/core/Region.c ${R}/core/Riot.c ${R}/core/Sally.c ${R}/core/Tia.c
    ${R}/bupboop/coretone/channel.c ${R}/bupboop/coretone/coretone.c ${R}/bupboop/coretone/music.c
    ${R}/bupboop/coretone/sample.c ${R}/libretro-common/compat/compat_posix_string.c
    ${R}/libretro-common/compat/compat_strcasestr.c ${R}/libretro-common/compat/compat_snprintf.c
    ${R}/libretro-common/compat/compat_strl.c ${R}/libretro-common/compat/fopen_utf8.c
    ${R}/libretro-common/encodings/encoding_utf.c ${R}/libretro-common/file/file_path.c
    ${R}/libretro-common/file/file_path_io.c ${R}/libretro-common/streams/file_stream.c
    ${R}/libretro-common/streams/file_stream_transforms.c ${R}/libretro-common/string/stdstring.c
    ${R}/libretro-common/time/rtime.c ${R}/libretro-common/vfs/vfs_implementation.c)
target_include_directories(prosystem PRIVATE ${R}/core ${R}/libretro-common/include ${R}/bupboop/coretone)
target_compile_definitions(prosystem PRIVATE __LIBRETRO__ INLINE=inline FRONTEND_SUPPORTS_RGB565)
preparar_nucleo(prosystem)

# Handy (Atari Lynx). Trae su propio reemplazo de la BIOS.
set(R ${CMAKE_CURRENT_LIST_DIR}/../terceros/handy)
add_library(handy SHARED
    ${R}/lynx/lynxdec.cpp ${R}/lynx/cart.cpp ${R}/lynx/memmap.cpp ${R}/lynx/mikie.cpp ${R}/lynx/ram.cpp
    ${R}/lynx/rom.cpp ${R}/lynx/susie.cpp ${R}/lynx/system.cpp ${R}/lynx/eeprom.cpp ${R}/libretro/libretro.cpp
    ${R}/blip/Blip_Buffer.cpp ${R}/blip/Stereo_Buffer.cpp ${R}/libretro-common/compat/compat_posix_string.c
    ${R}/libretro-common/compat/compat_snprintf.c ${R}/libretro-common/compat/compat_strcasestr.c
    ${R}/libretro-common/compat/compat_strl.c ${R}/libretro-common/compat/fopen_utf8.c
    ${R}/libretro-common/encodings/encoding_utf.c ${R}/libretro-common/file/file_path.c
    ${R}/libretro-common/file/file_path_io.c ${R}/libretro-common/streams/file_stream.c
    ${R}/libretro-common/streams/file_stream_transforms.c ${R}/libretro-common/string/stdstring.c
    ${R}/libretro-common/time/rtime.c ${R}/libretro-common/vfs/vfs_implementation.c)
target_include_directories(handy PRIVATE ${R} ${R}/lynx ${R}/libretro ${R}/libretro-common/include)
target_compile_definitions(handy PRIVATE __LIBRETRO__ INLINE=inline HAVE_STRINGS_H HAVE_STDINT_H WANT_CRC32 FRONTEND_SUPPORTS_RGB565)
preparar_nucleo(handy)

# Beetle NeoPop (Neo Geo Pocket y Pocket Color).
set(R ${CMAKE_CURRENT_LIST_DIR}/../terceros/ngp)
add_library(neopop SHARED
    ${R}/mednafen/ngp/sound.cpp ${R}/mednafen/ngp/T6W28_Apu.cpp ${R}/mednafen/sound/Blip_Buffer.cpp
    ${R}/mednafen/mempatcher.cpp ${R}/mednafen/sound/Stereo_Buffer.cpp ${R}/mednafen/ngp/biosHLE.c
    ${R}/mednafen/ngp/bios.c ${R}/mednafen/ngp/flash.c ${R}/mednafen/ngp/dma.c ${R}/mednafen/ngp/gfx.c
    ${R}/mednafen/ngp/interrupt.c ${R}/mednafen/ngp/mem.c ${R}/mednafen/ngp/rom.c ${R}/mednafen/ngp/system.c
    ${R}/mednafen/ngp/TLCS-900h/TLCS900h_interpret.c ${R}/mednafen/ngp/TLCS-900h/TLCS900h_interpret_dst.c
    ${R}/mednafen/ngp/TLCS-900h/TLCS900h_interpret_reg.c
    ${R}/mednafen/ngp/TLCS-900h/TLCS900h_interpret_single.c
    ${R}/mednafen/ngp/TLCS-900h/TLCS900h_interpret_src.c ${R}/mednafen/ngp/TLCS-900h/TLCS900h_registers.c
    ${R}/mednafen/hw_cpu/z80-fuse/z80_ops.c ${R}/mednafen/hw_cpu/z80-fuse/z80.c ${R}/mednafen/ngp/rtc.c
    ${R}/mednafen/ngp/Z80_interface.c ${R}/mednafen/state.c ${R}/libretro.c
    ${R}/libretro-common/streams/file_stream.c ${R}/libretro-common/compat/fopen_utf8.c
    ${R}/libretro-common/compat/compat_strl.c ${R}/libretro-common/compat/compat_snprintf.c
    ${R}/libretro-common/encodings/encoding_utf.c ${R}/libretro-common/vfs/vfs_implementation.c
    ${R}/libretro-common/file/file_path.c ${R}/libretro-common/time/rtime.c
    ${R}/libretro-common/string/stdstring.c ${R}/libretro-common/compat/compat_posix_string.c
    ${R}/mednafen/settings.c)
target_include_directories(neopop PRIVATE ${R} ${R}/mednafen ${R}/mednafen/include ${R}/mednafen/intl ${R}/mednafen/hw_sound ${R}/mednafen/hw_cpu ${R}/mednafen/hw_misc ${R}/libretro-common/include)
target_compile_definitions(neopop PRIVATE __LIBRETRO__ INLINE=inline WANT_NGP_EMU WANT_16BPP FRONTEND_SUPPORTS_RGB565 MEDNAFEN_VERSION_NUMERIC=926 LSB_FIRST LOAD_FROM_MEMORY)
preparar_nucleo(neopop)

# Beetle Cygne (WonderSwan y WonderSwan Color).
set(R ${CMAKE_CURRENT_LIST_DIR}/../terceros/wswan)
add_library(cygne SHARED
    ${R}/mednafen/wswan/sound.c ${R}/mednafen/wswan/interrupt.c ${R}/mednafen/wswan/comm.c
    ${R}/mednafen/wswan/rtc.c ${R}/mednafen/wswan/gfx.c ${R}/mednafen/wswan/wswan-memory.c
    ${R}/mednafen/wswan/v30mz.c ${R}/mednafen/wswan/eeprom.c ${R}/mednafen/sound/Blip_Buffer.c
    ${R}/mednafen/state.c ${R}/mednafen/settings.c ${R}/libretro.c)
target_include_directories(cygne PRIVATE ${R} ${R}/mednafen ${R}/mednafen/include ${R}/libretro-common/include)
target_compile_definitions(cygne PRIVATE __LIBRETRO__ INLINE=inline WANT_16BPP FRONTEND_SUPPORTS_RGB565 MEDNAFEN_VERSION_NUMERIC=926 LSB_FIRST)
preparar_nucleo(cygne)

# Geolith (Neo Geo, juegos en .neo). La misma lista de archivos que su Makefile.
set(R ${CMAKE_CURRENT_LIST_DIR}/../terceros/geolith)
set(GEOLITH_SRC
    libretro/libretro.c deps/libretro-common/compat/compat_posix_string.c
    deps/libretro-common/compat/compat_strl.c deps/libretro-common/compat/fopen_utf8.c
    deps/libretro-common/encodings/encoding_utf.c deps/libretro-common/file/file_path.c
    deps/libretro-common/file/file_path_io.c deps/libretro-common/streams/file_stream.c
    deps/libretro-common/streams/file_stream_transforms.c deps/libretro-common/string/stdstring.c
    deps/libretro-common/time/rtime.c deps/libretro-common/vfs/vfs_implementation.c
    deps/libretro-common/formats/libchdr/libchdr_bitstream.c
    deps/libretro-common/formats/libchdr/libchdr_cdrom.c deps/libretro-common/formats/libchdr/libchdr_chd.c
    deps/libretro-common/formats/libchdr/libchdr_flac.c
    deps/libretro-common/formats/libchdr/libchdr_flac_codec.c
    deps/libretro-common/formats/libchdr/libchdr_huffman.c deps/libretro-common/formats/libchdr/libchdr_lzma.c
    deps/libretro-common/formats/libchdr/libchdr_zlib.c deps/libretro-common/formats/libchdr/libchdr_zstd.c
    deps/lzma/src/Alloc.c deps/lzma/src/CpuArch.c deps/lzma/src/LzFind.c deps/lzma/src/LzmaDec.c
    deps/lzma/src/LzmaEnc.c deps/miniz/miniz.c deps/speex/resample.c deps/zstd/lib/common/entropy_common.c
    deps/zstd/lib/common/error_private.c deps/zstd/lib/common/fse_decompress.c
    deps/zstd/lib/common/zstd_common.c deps/zstd/lib/common/xxhash.c deps/zstd/lib/decompress/huf_decompress.c
    deps/zstd/lib/decompress/zstd_ddict.c deps/zstd/lib/decompress/zstd_decompress.c
    deps/zstd/lib/decompress/zstd_decompress_block.c src/geo.c src/geo_cd.c src/geo_chd.c src/geo_cue.c
    src/geo_disc.c src/geo_lc8951.c src/geo_lspc.c src/geo_m68k.c src/geo_memcard.c src/geo_mixer.c
    src/geo_neo.c src/geo_rtc.c src/geo_serial.c src/geo_vfs.c src/geo_ymfm.c src/geo_z80.c src/m68k/m68kcpu.c
    src/m68k/m68kops.c src/ymfm/ymfm_adpcm.c src/ymfm/ymfm_opn.c src/ymfm/ymfm_ssg.c src/z80/z80.c)
list(TRANSFORM GEOLITH_SRC PREPEND ${R}/)
add_library(geolith SHARED ${GEOLITH_SRC})
target_include_directories(geolith PRIVATE ${CMAKE_CURRENT_LIST_DIR}/compat/geolith ${R}/deps
    ${R}/deps/libretro-common/include ${R}/deps/miniz ${R}/deps/lzma/include ${R}/deps/zstd/lib ${R}/src ${R}/libretro)
target_compile_definitions(geolith PRIVATE __LIBRETRO__ HAVE_ZLIB HAVE_7ZIP HAVE_DR_FLAC HAVE_FLAC HAVE_ZSTD
    ZSTD_DISABLE_ASM HAVE_CHDR Z7_ST _7ZIP_ST)
preparar_nucleo(geolith)
# libchdr declara su reserva de memoria con los tipos de zlib, no con los de miniz.
target_compile_options(geolith PRIVATE -Wno-incompatible-pointer-types)
if(CMAKE_C_COMPILER_ID MATCHES "Clang")
    target_compile_options(geolith PRIVATE -Wno-incompatible-function-pointer-types)
endif()
if(WIN32)
    target_compile_definitions(geolith PRIVATE _SH_DENYWR=0x20)
endif()

# mGBA (Game Boy Advance), con su propia receta reducida al núcleo libretro.
function(agregar_mgba)
    set(LIBMGBA_ONLY OFF)
    foreach(opcion BUILD_QT BUILD_SDL BUILD_SHARED BUILD_STATIC BUILD_GL BUILD_GLES2 BUILD_GLES3
            ENABLE_DEBUGGERS ENABLE_GDB_STUB ENABLE_SCRIPTING USE_EPOXY USE_EDITLINE USE_DISCORD_RPC)
        set(${opcion} OFF CACHE BOOL "" FORCE)
    endforeach()
    foreach(opcion BUILD_LIBRETRO SKIP_LIBRARY DISABLE_DEPS)
        set(${opcion} ON CACHE BOOL "" FORCE)
    endforeach()
    add_subdirectory(${CMAKE_CURRENT_LIST_DIR}/../terceros/mgba ${CMAKE_BINARY_DIR}/mgba EXCLUDE_FROM_ALL)
endfunction()
agregar_mgba()
set_target_properties(mgba_libretro PROPERTIES PREFIX "lib" OUTPUT_NAME "mgba" SUFFIX "${CMAKE_SHARED_LIBRARY_SUFFIX}")
target_compile_options(mgba_libretro PRIVATE -w)
list(APPEND NUCLEOS mgba_libretro)
if(NOT ANDROID)  # en el computador, todos juntos; en Android lo decide Gradle
    set_target_properties(mgba_libretro PROPERTIES LIBRARY_OUTPUT_DIRECTORY ${CMAKE_BINARY_DIR}
        RUNTIME_OUTPUT_DIRECTORY ${CMAKE_BINARY_DIR})
endif()
