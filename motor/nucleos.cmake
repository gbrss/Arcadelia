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
