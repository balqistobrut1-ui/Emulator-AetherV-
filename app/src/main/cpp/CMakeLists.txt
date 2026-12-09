cmake_minimum_required(VERSION 3.22.1)
project(aetherv_ps2 LANGUAGES C CXX)

set(CMAKE_CXX_STANDARD 17)
set(CMAKE_CXX_STANDARD_REQUIRED ON)

# Play!'s Header.cmake only detects the target platform when it is the
# top-level project. AetherV embeds Play! as a subdirectory, so declare the
# Android target explicitly before adding Play!'s root CMake project.
if(NOT ANDROID)
    message(FATAL_ERROR "AetherV's Play! engine must be configured with the Android NDK toolchain.")
endif()
set(TARGET_PLATFORM_ANDROID TRUE)

set(BUILD_TESTS OFF CACHE BOOL "Build Play! tests" FORCE)
set(BUILD_PLAY ON CACHE BOOL "Build Play! Android frontend" FORCE)
set(BUILD_PSFPLAYER OFF CACHE BOOL "Build PsfPlayer" FORCE)
set(BUILD_LIBRETRO_CORE OFF CACHE BOOL "Build Libretro Core" FORCE)
set(USE_AOT_CACHE OFF CACHE BOOL "Use AOT block cache" FORCE)
set(ENABLE_AMAZON_S3 OFF CACHE BOOL "Enable Amazon S3 support" FORCE)

set(PLAY_SOURCE_DIR "${CMAKE_CURRENT_LIST_DIR}/../../../../third_party/Play")
if(NOT EXISTS "${PLAY_SOURCE_DIR}/CMakeLists.txt" OR
   NOT EXISTS "${PLAY_SOURCE_DIR}/Source/ui_android/CMakeLists.txt")
    message(FATAL_ERROR "Play! source missing. Clone AetherV with --recurse-submodules.")
endif()

# Add the upstream root, not Source/ui_android directly. This lets Play!
# configure its core and Android frontend consistently. TARGET_PLATFORM_ANDROID
# ensures Framework_OpenGl selects GLES/EGL instead of desktop OpenGL/GLEW.
add_subdirectory(
    "${PLAY_SOURCE_DIR}"
    "${CMAKE_CURRENT_BINARY_DIR}/Play"
)
