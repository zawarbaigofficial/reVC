# Android dependency targets for reVC.
# Prebuilt SDL2 and OpenAL live in vendor/, libmpg123 is built by
# android/scripts/build-mpg123.sh (the CI workflow runs it too).

set(REVC_ANDROID_ROOT "${CMAKE_CURRENT_LIST_DIR}/../..")

get_filename_component(REVC_ANDROID_ROOT "${REVC_ANDROID_ROOT}" ABSOLUTE)

if(NOT ANDROID_ABI)
    message(FATAL_ERROR "AndroidConfig.cmake needs ANDROID_ABI (build through Gradle).")
endif()

# ---------------------------------------------------------------------------
# SDL2 (prebuilt, vendor/sdl2)
# ---------------------------------------------------------------------------
if(NOT TARGET SDL2::SDL2)
    set(REVC_SDL2_DIR "${REVC_ANDROID_ROOT}/vendor/sdl2")
    set(REVC_SDL2_LIB "${REVC_SDL2_DIR}/libs/Android/${ANDROID_ABI}/libSDL2.so")
    if(NOT EXISTS "${REVC_SDL2_LIB}")
        message(FATAL_ERROR "SDL2 for ${ANDROID_ABI} not found: ${REVC_SDL2_LIB}")
    endif()
    add_library(SDL2::SDL2 SHARED IMPORTED)
    set_target_properties(SDL2::SDL2 PROPERTIES
        IMPORTED_LOCATION "${REVC_SDL2_LIB}"
        INTERFACE_INCLUDE_DIRECTORIES "${REVC_SDL2_DIR}/include"
    )
    set(SDL2_FOUND TRUE)
endif()

# ---------------------------------------------------------------------------
# OpenAL-soft (prebuilt, vendor/openal-soft)
# ---------------------------------------------------------------------------
if(NOT TARGET OpenAL::OpenAL)
    set(REVC_OPENAL_DIR "${REVC_ANDROID_ROOT}/vendor/openal-soft")
    set(REVC_OPENAL_LIB "${REVC_OPENAL_DIR}/libs/Android/${ANDROID_ABI}/libopenal.so")
    if(NOT EXISTS "${REVC_OPENAL_LIB}")
        message(FATAL_ERROR "OpenAL for ${ANDROID_ABI} not found: ${REVC_OPENAL_LIB}")
    endif()
    add_library(OpenAL::OpenAL SHARED IMPORTED)
    set_target_properties(OpenAL::OpenAL PROPERTIES
        IMPORTED_LOCATION "${REVC_OPENAL_LIB}"
        INTERFACE_INCLUDE_DIRECTORIES "${REVC_OPENAL_DIR}/include"
    )
endif()

# ---------------------------------------------------------------------------
# libmpg123 (built per ABI by android/scripts/build-mpg123.sh)
# ---------------------------------------------------------------------------
if(NOT TARGET MPG123::libmpg123)
    set(REVC_MPG123_DIR "${REVC_ANDROID_ROOT}/prebuilt/mpg123/${ANDROID_ABI}")
    if(EXISTS "${REVC_MPG123_DIR}/lib/libmpg123.a")
        add_library(MPG123::libmpg123 STATIC IMPORTED)
        set_target_properties(MPG123::libmpg123 PROPERTIES
            IMPORTED_LOCATION "${REVC_MPG123_DIR}/lib/libmpg123.a"
            INTERFACE_INCLUDE_DIRECTORIES "${REVC_MPG123_DIR}/include"
        )
    else()
        message(FATAL_ERROR
            "libmpg123 for ${ANDROID_ABI} not found in ${REVC_MPG123_DIR}. "
            "Run android/scripts/build-mpg123.sh first.")
    endif()
endif()
