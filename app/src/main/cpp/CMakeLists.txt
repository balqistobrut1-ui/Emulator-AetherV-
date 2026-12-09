cmake_minimum_required(VERSION 3.22.1)
project(aetherv_ps2 LANGUAGES C CXX)

set(CMAKE_CXX_STANDARD 17)
set(CMAKE_CXX_STANDARD_REQUIRED ON)

# Build the upstream Play! Android JNI target and its complete PS2 core.
set(BUILD_TESTS OFF CACHE BOOL "" FORCE)
set(BUILD_PLAY ON CACHE BOOL "" FORCE)
set(BUILD_PSFPLAYER OFF CACHE BOOL "" FORCE)
set(BUILD_LIBRETRO_CORE OFF CACHE BOOL "" FORCE)
set(USE_AOT_CACHE OFF CACHE BOOL "" FORCE)
set(ENABLE_AMAZON_S3 OFF CACHE BOOL "" FORCE)

set(PLAY_SOURCE_DIR "${CMAKE_CURRENT_LIST_DIR}/../../../../third_party/Play")
if(NOT EXISTS "${PLAY_SOURCE_DIR}/Source/ui_android/CMakeLists.txt")
    message(FATAL_ERROR "Play! source missing. Clone AetherV with --recurse-submodules.")
endif()

add_subdirectory(
    "${PLAY_SOURCE_DIR}/Source/ui_android"
    "${CMAKE_CURRENT_BINARY_DIR}/PlayAndroid"
)
