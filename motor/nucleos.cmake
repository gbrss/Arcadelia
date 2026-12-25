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
