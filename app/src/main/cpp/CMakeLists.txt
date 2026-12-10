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

# Apply a small JNI safety patch to the pinned upstream Play! source. The upstream
# boot path previously called ResetVirtualMachine() outside its exception handler,
# allowing C++ exceptions to escape across JNI and terminate the Android process.
set(PLAY_JNI_SAFETY_PATCH "${CMAKE_CURRENT_LIST_DIR}/../../../../patches/play-android-jni-safety.patch")
execute_process(
    COMMAND git apply --ignore-space-change --ignore-whitespace --check "${PLAY_JNI_SAFETY_PATCH}"
    WORKING_DIRECTORY "${PLAY_SOURCE_DIR}"
    RESULT_VARIABLE PLAY_PATCH_CHECK
    OUTPUT_VARIABLE PLAY_PATCH_OUTPUT
    ERROR_VARIABLE PLAY_PATCH_ERROR
)
if(PLAY_PATCH_CHECK EQUAL 0)
    execute_process(
        COMMAND git apply --ignore-space-change --ignore-whitespace "${PLAY_JNI_SAFETY_PATCH}"
        WORKING_DIRECTORY "${PLAY_SOURCE_DIR}"
        RESULT_VARIABLE PLAY_PATCH_APPLY
    )
    if(NOT PLAY_PATCH_APPLY EQUAL 0)
        message(FATAL_ERROR "Failed to apply Play! Android JNI safety patch.")
    endif()
else()
    execute_process(
        COMMAND git apply --ignore-space-change --ignore-whitespace --reverse --check "${PLAY_JNI_SAFETY_PATCH}"
        WORKING_DIRECTORY "${PLAY_SOURCE_DIR}"
        RESULT_VARIABLE PLAY_PATCH_ALREADY_APPLIED
        OUTPUT_QUIET ERROR_QUIET
    )
    if(NOT PLAY_PATCH_ALREADY_APPLIED EQUAL 0)
        message(FATAL_ERROR "Play! JNI safety patch does not apply cleanly to the pinned source. git apply: ${PLAY_PATCH_ERROR}")
    endif()
endif()

# Add the upstream root, not Source/ui_android directly. This lets Play!
# configure its core and Android frontend consistently. TARGET_PLATFORM_ANDROID
# ensures Framework_OpenGl selects GLES/EGL instead of desktop OpenGL/GLEW.
add_subdirectory(
    "${PLAY_SOURCE_DIR}"
    "${CMAKE_CURRENT_BINARY_DIR}/Play"
)
