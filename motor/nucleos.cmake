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
